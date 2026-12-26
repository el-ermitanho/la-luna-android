package io.github.el_ermitanho.laluna.app.buey

import io.github.el_ermitanho.laluna.app.nucleo.Conexion
import io.github.el_ermitanho.laluna.app.nucleo.Datos
import io.github.el_ermitanho.laluna.app.nucleo.Formato
import io.github.el_ermitanho.laluna.app.nucleo.Puente
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI

/** El PC respondió, pero no como se esperaba: 401 si la clave no es, 409 si El Buey todavía no tiene un plan. */
class RespuestaBuey(val codigo: Int) : IOException("El Buey respondió $codigo")

/** Habla con el servicio de El Buey. Bloquea: se llama fuera del hilo principal. */
object ClienteBuey {
    private const val ESPERA_MS = 6_000
    private const val MAXIMO = 3_000_000

    /** Pregunta qué clases tiene el plan, manda lo de aquí de esas clases y devuelve cómo quedaron. */
    fun compartir(c: Conexion, datos: Datos): Datos {
        val plan = Formato.deJson(pedir(c, null))
        return Formato.deJson(pedir(c, Puente.paraEnviar(datos, plan)))
    }

    private fun leer(entrada: InputStream): String {
        val todo = ByteArrayOutputStream()
        val trozo = ByteArray(16 * 1024)
        while (true) {
            val n = entrada.read(trozo)
            if (n < 0) return todo.toString("UTF-8")
            todo.write(trozo, 0, n)
            if (todo.size() > MAXIMO) throw IOException("Respuesta demasiado grande")
        }
    }

    private fun pedir(c: Conexion, cuerpo: String?): String {
        val con = URI(c.direccion + "/api/la-luna").toURL().openConnection() as HttpURLConnection
        try {
            con.connectTimeout = ESPERA_MS
            con.readTimeout = ESPERA_MS
            // La clave no debe seguir a nadie a otra dirección.
            con.instanceFollowRedirects = false
            con.setRequestProperty("Authorization", "Bearer ${c.clave}")
            if (cuerpo != null) {
                con.requestMethod = "POST"
                con.doOutput = true
                con.setRequestProperty("Content-Type", "application/json")
                con.outputStream.use { it.write(cuerpo.toByteArray()) }
            }
            if (con.responseCode != 200) throw RespuestaBuey(con.responseCode)
            return con.inputStream.use(::leer)
        } finally {
            con.disconnect()
        }
    }
}
