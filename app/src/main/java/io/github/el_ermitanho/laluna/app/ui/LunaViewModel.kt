package io.github.el_ermitanho.laluna.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.el_ermitanho.laluna.app.avisos.Avisos
import io.github.el_ermitanho.laluna.app.buey.BueyJob
import io.github.el_ermitanho.laluna.app.buey.ClienteBuey
import io.github.el_ermitanho.laluna.app.buey.RespuestaBuey
import io.github.el_ermitanho.laluna.app.datos.Ajustes
import io.github.el_ermitanho.laluna.app.datos.Almacen
import io.github.el_ermitanho.laluna.app.nucleo.Agenda
import io.github.el_ermitanho.laluna.app.nucleo.Cambios
import io.github.el_ermitanho.laluna.app.nucleo.Conexion
import io.github.el_ermitanho.laluna.app.nucleo.Datos
import io.github.el_ermitanho.laluna.app.nucleo.Formato
import io.github.el_ermitanho.laluna.app.nucleo.Puente
import io.github.el_ermitanho.laluna.app.nucleo.Recordatorios
import io.github.el_ermitanho.laluna.app.nucleo.Rutina
import io.github.el_ermitanho.laluna.app.nucleo.Suelta
import io.github.el_ermitanho.laluna.app.nucleo.Textos
import io.github.el_ermitanho.laluna.app.nucleo.TipoDia
import io.github.el_ermitanho.laluna.app.registro.Registro
import java.time.LocalDate
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Pestana { DIA, TIPOS, REVISAR }

/** Qué hacer con el archivo que llegó: sumarlo a lo que hay, cargarlo en lugar de lo que hay, o nada. */
enum class Importar { AGREGAR, REEMPLAZAR, CANCELAR }

data class Estado(
    val datos: Datos = Datos(),
    val hoy: LocalDate = LocalDate.now(),
    /** Día que se está viendo. */
    val dia: LocalDate = LocalDate.now(),
    val pestana: Pestana = Pestana.DIA,
    /** Tipo abierto en el editor (copia de trabajo; null = ninguno). */
    val editando: TipoDia? = null,
    val avisos: Recordatorios.Ajustes = Recordatorios.Ajustes(),
    /** Respaldo que llegó y espera confirmación para agregar o reemplazar. */
    val porImportar: Datos? = null,
    val buey: EstadoBuey = EstadoBuey.SIN_CONECTAR,
    /** Enlace de El Buey que espera confirmación. */
    val porConectar: Conexion? = null,
    val mensaje: String? = null,
)

class LunaViewModel(app: Application) : AndroidViewModel(app) {
    private val almacen = Almacen(app)
    private val ajustes = Ajustes(app)

    private val _estado = MutableStateFlow(
        Estado(datos = limpiar(almacen.cargar()), avisos = ajustes.avisos),
    )
    val estado: StateFlow<Estado> = _estado

    private fun limpiar(d: Datos) = Cambios.limpiar(
        Agenda.limpiarViejos(d, LocalDate.now().minusDays(DIAS_GUARDADOS)),
        System.currentTimeMillis() - DIAS_GUARDADOS * 24 * 60 * 60 * 1000,
    )

    private val ctx get() = getApplication<Application>()

    private var compartiendo: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) { Avisos.programar(ctx); BueyJob.programar(ctx) }
    }

    private fun cambiar(f: (Datos) -> Datos) {
        poner(_estado.value.datos.let { Cambios.sellar(it, f(it), System.currentTimeMillis()) })
        compartir(ESPERA_COMPARTIR_MS)
    }

    private fun poner(nuevo: Datos) {
        _estado.update { it.copy(datos = nuevo) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                almacen.guardar(nuevo)
            } catch (e: Exception) {
                Registro.error("ALMACEN", e)
            }
            Avisos.programar(ctx)
        }
    }

    fun mensaje(t: String) = _estado.update { it.copy(mensaje = t) }
    fun cerrarMensaje() = _estado.update { it.copy(mensaje = null) }

    /** Al volver a la app (puede haber cambiado el día). */
    fun refrescarHoy() {
        val h = LocalDate.now()
        if (h != _estado.value.hoy) _estado.update { it.copy(hoy = h, dia = if (it.dia == it.hoy) h else it.dia) }
        if (ajustes.conexion != null) viewModelScope.launch {
            // Lo que trajo el trabajo de cada hora mientras la app estaba atrás.
            val guardado = withContext(Dispatchers.IO) { almacen.cargar() }
            if (guardado.cambios.isNotEmpty()) sumar { Cambios.unir(it, guardado, System.currentTimeMillis()) }
            compartir()
        }
    }

    // ---- El Buey ----
    private fun sumar(f: (Datos) -> Datos) {
        val antes = _estado.value.datos
        val junto = f(antes)
        if (junto != antes) poner(junto)
    }

    /** Comparte las clases del plan con El Buey, si está conectado. Con [espera], junta varios cambios seguidos en un envío. */
    private fun compartir(espera: Long = 0) {
        val c = ajustes.conexion ?: return
        compartiendo?.cancel()
        compartiendo = viewModelScope.launch {
            delay(espera)
            if (_estado.value.buey != EstadoBuey.AL_DIA) _estado.update { it.copy(buey = EstadoBuey.BUSCANDO) }
            val datos = _estado.value.datos
            val r = withContext(Dispatchers.IO) { runCatching { ClienteBuey.compartir(c, datos) } }
            if (ajustes.conexion != c) return@launch
            // Se suma a lo que hay ahora, no a lo que se envió: pudo cambiar mientras respondía.
            r.onSuccess { plan -> sumar { Puente.unir(it, plan, System.currentTimeMillis()) } }
            val e = r.exceptionOrNull()
            // Sin el mensaje: trae la dirección del PC.
            Registro.evento("BUEY", if (e == null) "al día" else "no pude", "por" to e?.javaClass?.simpleName)
            _estado.update {
                it.copy(
                    buey = when {
                        e == null -> EstadoBuey.AL_DIA
                        e is SSLException -> EstadoBuey.SIN_CERTIFICADO
                        e is RespuestaBuey && e.codigo == 401 -> EstadoBuey.MALA_CLAVE
                        e is RespuestaBuey && e.codigo == 409 -> EstadoBuey.SIN_PLAN
                        else -> EstadoBuey.NO_ESTA
                    },
                )
            }
        }
    }

    fun compartirYa() = compartir()

    fun recibirEnlace(direccion: String?, clave: String?) {
        val c = Puente.leerEnlace(direccion, clave)
        if (c == null) mensaje("Ese enlace no es de El Buey.") else _estado.update { it.copy(porConectar = c) }
    }

    fun confirmarConectar(si: Boolean) {
        val c = _estado.value.porConectar ?: return
        _estado.update { it.copy(porConectar = null) }
        if (!si) return
        ajustes.conexion = c
        _estado.update { it.copy(buey = EstadoBuey.BUSCANDO) }
        BueyJob.programar(ctx)
        compartir()
    }

    /** Las clases se quedan aquí; solo dejan de compartirse. */
    fun desconectarBuey() {
        compartiendo?.cancel()
        ajustes.conexion = null
        BueyJob.programar(ctx)
        _estado.update { it.copy(buey = EstadoBuey.SIN_CONECTAR) }
    }

    // ---- Navegación ----
    fun pestana(p: Pestana) = _estado.update { it.copy(pestana = p) }
    fun irA(d: LocalDate) = _estado.update { it.copy(dia = d, pestana = Pestana.DIA) }
    fun moverDias(n: Long) = _estado.update { it.copy(dia = it.dia.plusDays(n)) }
    fun irAHoy() = _estado.update { it.copy(dia = LocalDate.now(), hoy = LocalDate.now()) }

    // ---- Día ----
    fun alternar(clave: String) = cambiar { Agenda.alternarHecha(it, clave) }
    fun omitir(clave: String) = cambiar { Agenda.omitir(it, clave) }
    fun restaurar(clave: String) = cambiar { Agenda.restaurar(it, clave) }
    fun guardarSuelta(s: Suelta) = cambiar { Agenda.guardarSuelta(it, s) }
    fun borrarSuelta(id: String) = cambiar { Agenda.borrarSuelta(it, id) }
    fun guardarRutina(r: Rutina) = cambiar { Agenda.guardarRutina(it, r) }
    fun borrarRutina(id: String) = cambiar { Agenda.borrarRutina(it, id) }
    fun marcarDia(tipoId: String, d: LocalDate) = cambiar { Agenda.marcarDia(it, tipoId, d) }
    fun quitarDia(tipoId: String, d: LocalDate) = cambiar { Agenda.quitarDia(it, tipoId, d) }
    fun visto(clave: String, si: Boolean = true) = cambiar { it.copy(vistos = if (si) it.vistos + clave else it.vistos - clave) }

    // ---- Tipos ----
    fun nuevoTipo() {
        val usados = _estado.value.datos.tipos.map { it.color }.toSet()
        val color = TipoDia.COLORES.firstOrNull { it !in usados } ?: TipoDia.COLORES.first()
        _estado.update { it.copy(editando = TipoDia(Formato.nuevoId(), "", color), pestana = Pestana.TIPOS) }
    }

    fun editarTipo(id: String) = _estado.update { e -> e.copy(editando = e.datos.tipo(id), pestana = Pestana.TIPOS) }
    fun cambiarEditando(t: TipoDia) = _estado.update { it.copy(editando = t) }
    fun cerrarEditor() = _estado.update { it.copy(editando = null) }

    fun guardarEditando() {
        val t = _estado.value.editando ?: return
        if (t.nombre.isBlank()) { mensaje("Ponle un nombre al tipo de día."); return }
        cambiar { Agenda.guardarTipo(it, t.copy(nombre = t.nombre.trim())) }
        _estado.update { it.copy(editando = null) }
    }

    fun borrarTipo(id: String) {
        cambiar { Agenda.borrarTipo(it, id) }
        _estado.update { it.copy(editando = null) }
    }

    // ---- Avisos ----
    fun cambiarAvisos(a: Recordatorios.Ajustes) {
        ajustes.avisos = a
        // Que no se disparen de golpe avisos viejos al activar.
        ajustes.avisadoHasta = System.currentTimeMillis()
        _estado.update { it.copy(avisos = a) }
        viewModelScope.launch(Dispatchers.IO) { Avisos.programar(ctx) }
    }

    // ---- Respaldo ----
    fun respaldo(): String = Formato.aJson(_estado.value.datos)

    fun recibirRespaldo(texto: String) {
        try {
            _estado.update { it.copy(porImportar = Formato.deJson(texto)) }
        } catch (e: Exception) {
            Registro.error("IMPORTAR", e)
            mensaje("No es un respaldo de La Luna: ${e.message}")
        }
    }

    fun confirmarImportar(modo: Importar) {
        val d = _estado.value.porImportar ?: return
        _estado.update { it.copy(porImportar = null) }
        if (modo == Importar.CANCELAR) return
        val agregar = modo == Importar.AGREGAR
        if (agregar) poner(Cambios.unir(_estado.value.datos, d, System.currentTimeMillis())) else cambiar { d }
        compartir(ESPERA_COMPARTIR_MS)
        Registro.evento("IMPORTAR", if (agregar) "agregado" else "reemplazado", "tipos" to d.tipos.size, "sueltas" to d.sueltas.size, "rutinas" to d.rutinas.size)
        mensaje("${if (agregar) "Agregado a lo que tenías" else "Respaldo cargado"}: ${Textos.cantidad(d.tipos.size, "tipo", "tipos")}, ${Textos.cantidad(d.sueltas.size, "actividad", "actividades")} y ${Textos.cantidad(d.rutinas.size, "rutina", "rutinas")}.")
    }

    private companion object {
        /** Los estados (hecho, omitido, visto) de hace más de un año se borran al abrir. */
        const val DIAS_GUARDADOS = 400L
        const val ESPERA_COMPARTIR_MS = 1_500L
    }
}
