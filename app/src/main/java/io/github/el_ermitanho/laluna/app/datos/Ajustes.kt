package io.github.el_ermitanho.laluna.app.datos

import android.content.Context
import io.github.el_ermitanho.laluna.app.nucleo.Conexion
import io.github.el_ermitanho.laluna.app.nucleo.Puente
import io.github.el_ermitanho.laluna.app.nucleo.Recordatorios

/** Ajustes de avisos y conexión con El Buey (fuera del respaldo: son de este celular). */
class Ajustes(ctx: Context) {
    private val p = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    var avisos: Recordatorios.Ajustes
        get() = Recordatorios.Ajustes(
            actividades = p.getBoolean("actividades", false),
            minutosAntes = p.getInt("minutosAntes", 10),
            resumen = p.getBoolean("resumen", false),
            horaResumen = p.getInt("horaResumen", 7 * 60),
        )
        set(a) {
            p.edit()
                .putBoolean("actividades", a.actividades)
                .putInt("minutosAntes", a.minutosAntes)
                .putBoolean("resumen", a.resumen)
                .putInt("horaResumen", a.horaResumen)
                .apply()
        }

    /** El PC con El Buey, si está conectado. */
    var conexion: Conexion?
        get() = Puente.leerEnlace(p.getString("bueyDireccion", null), p.getString("bueyClave", null))
        set(c) { p.edit().putString("bueyDireccion", c?.direccion).putString("bueyClave", c?.clave).apply() }

    /** Hasta qué momento (epoch ms) ya se mostraron avisos. */
    var avisadoHasta: Long
        get() = p.getLong("avisadoHasta", 0L)
        set(v) { p.edit().putLong("avisadoHasta", v).apply() }
}
