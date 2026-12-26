package io.github.el_ermitanho.laluna.app.datos

import android.content.Context
import io.github.el_ermitanho.laluna.app.nucleo.Datos
import io.github.el_ermitanho.laluna.app.nucleo.Formato
import io.github.el_ermitanho.laluna.app.registro.Registro
import java.io.File

/** Todo se guarda como un JSON en la memoria privada de la app (el mismo formato del respaldo). */
class Almacen(private val ctx: Context) {
    private val archivo = File(ctx.filesDir, "luna.json")

    fun cargar(): Datos = try {
        if (archivo.exists()) Formato.deJson(archivo.readText()) else Datos()
    } catch (e: Exception) {
        Registro.error("ALMACEN", e)
        // Un archivo dañado no debe impedir abrir la app: se aparta y se empieza de nuevo.
        archivo.renameTo(File(ctx.filesDir, "luna-danada-${System.currentTimeMillis()}.json"))
        Datos()
    }

    /** Escritura atómica: primero a un temporal y luego se renombra. */
    fun guardar(d: Datos): Unit = synchronized(CERROJO) {
        val tmp = File(ctx.filesDir, "luna.json.tmp")
        tmp.writeText(Formato.aJson(d))
        if (!tmp.renameTo(archivo)) {
            archivo.delete()
            tmp.renameTo(archivo)
        }
    }

    private companion object {
        /** Uno para toda la app: la pantalla y el trabajo de El Buey pueden guardar a la vez. */
        val CERROJO = Any()
    }
}
