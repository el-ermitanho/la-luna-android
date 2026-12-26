package io.github.el_ermitanho.laluna.app.nucleo

import java.net.URI

/** El PC de la casa donde corre El Buey: su dirección segura y la clave que muestra. */
data class Conexion(val direccion: String, val clave: String)

/**
 * Lo que se comparte con [El Buey](https://github.com/el-ermitanho/el-buey), que lleva el plan de estudio.
 *
 * El Buey dice qué clases tiene el plan. De La Luna salen **solo esas**, con su fecha y si están hechas: nunca otras
 * actividades, tipos de día ni rutinas. Y lo que llega solo puede tocar esas clases.
 */
object Puente {
    private val CASA = Regex("""(10|192\.168|172\.(1[6-9]|2\d|3[01]))(\.\d{1,3})+""")
    private val CLAVE = Regex("[A-Z0-9]{4}-?[A-Z0-9]{4}")

    /**
     * Lee el enlace con que El Buey ofrece conectarse: `la-luna://conectar?direccion=https://192.168.1.5:8443&clave=ABCD-2345`.
     * Cualquier página puede abrir un enlace así: por eso solo se aceptan direcciones de la red de la casa, con https, y la
     * app pregunta antes de conectar.
     */
    fun leerEnlace(direccion: String?, clave: String?): Conexion? {
        val u = runCatching { URI(direccion.orEmpty().trim().trimEnd('/')) }.getOrNull() ?: return null
        val host = u.host ?: return null
        val c = clave.orEmpty().trim().uppercase()
        val deCasa = CASA.matches(host) && host.split('.').let { p -> p.size == 4 && p.all { it.toInt() <= 255 } }
        val limpia = u.scheme == "https" && u.userInfo == null && u.path.isNullOrEmpty() && u.query == null && u.fragment == null
        return if (deCasa && limpia && CLAVE.matches(c)) Conexion("https://$host" + (if (u.port > 0) ":${u.port}" else ""), c) else null
    }

    private fun hecha(id: String) = "s:$id"
    private fun claves(ids: Set<String>) = ids.flatMap { listOf("suelta:$it", "hecha:${hecha(it)}") }.toSet()

    /** Lo que El Buey necesita saber de sus clases. Sin títulos ni notas: ya los tiene. */
    fun paraEnviar(datos: Datos, plan: Datos): String {
        val ids = plan.sueltas.map { it.id }.toSet()
        val suyas = claves(ids)
        return Json.escribir(
            linkedMapOf(
                "app" to "la-luna",
                "version" to Formato.VERSION,
                "sueltas" to datos.sueltas.filter { it.id in ids }.map { linkedMapOf("id" to it.id, "fecha" to it.fecha.toString()) },
                "hechas" to ids.map(::hecha).filter { it in datos.hechas },
                "cambios" to datos.cambios.filterKeys { it in suyas },
            ),
        )
    }

    /**
     * Suma a [datos] las clases que mandó El Buey: en cada una gana lo último que se cambió, y una clase que borraste aquí no
     * vuelve. Lo que no es una clase del plan se descarta.
     */
    fun unir(datos: Datos, plan: Datos, ahora: Long): Datos {
        if (plan.sueltas.isEmpty()) return datos
        val ids = plan.sueltas.map { it.id }.toSet()
        val hechas = ids.map(::hecha).toSet()
        // Todas llevan fecha de cambio, aunque sea 0: sin ninguna, Cambios.unir lo tomaría por un plan nuevo y pisaría lo tuyo.
        val sellos = ids.associate { "suelta:$it" to 0L } + plan.cambios.filterKeys { it in claves(ids) }
        return Cambios.unir(datos, Datos(sueltas = plan.sueltas, hechas = plan.hechas.intersect(hechas), cambios = sellos), ahora)
    }
}
