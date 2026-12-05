package io.github.el_ermitanho.laluna.app

import android.app.Application

class LunaApp : Application() {
    override fun onCreate() {
        // Antes que nada: traer los datos de la app vieja si migrar-apps.bat los dejó listos.
        Migracion.importar(this)
        super.onCreate()
    }
}
