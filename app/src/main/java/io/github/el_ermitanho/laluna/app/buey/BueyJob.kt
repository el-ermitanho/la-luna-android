package io.github.el_ermitanho.laluna.app.buey

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import io.github.el_ermitanho.laluna.app.avisos.Avisos
import io.github.el_ermitanho.laluna.app.datos.Ajustes
import io.github.el_ermitanho.laluna.app.datos.Almacen
import io.github.el_ermitanho.laluna.app.nucleo.Puente
import io.github.el_ermitanho.laluna.app.registro.Registro
import kotlin.concurrent.thread

/**
 * Cada hora, con Wi-Fi, trae lo que se movió en El Buey aunque La Luna esté cerrada: si no, un aviso saldría a la hora vieja.
 * Lejos de la casa no encuentra el PC y no pasa nada.
 */
class BueyJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val conexion = Ajustes(this).conexion ?: return false
        thread {
            try {
                val almacen = Almacen(this)
                val plan = ClienteBuey.compartir(conexion, almacen.cargar())
                // Se vuelve a leer: pudo cambiar mientras respondía el PC.
                val antes = almacen.cargar()
                val junto = Puente.unir(antes, plan, System.currentTimeMillis())
                if (junto != antes) {
                    almacen.guardar(junto)
                    Avisos.programar(this)
                }
                Registro.evento("BUEY", "al día", "cambió" to (junto != antes))
            } catch (e: Exception) {
                // Sin el mensaje: trae la dirección del PC.
                Registro.evento("BUEY", "no pude", "por" to e.javaClass.simpleName)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    companion object {
        private const val ID = 1802
        private const val CADA_MS = 60 * 60_000L

        /** Lo programa si hay conexión y lo quita si no. Sigue después de reiniciar el celular. */
        fun programar(ctx: Context) {
            val js = ctx.getSystemService(JobScheduler::class.java) ?: return
            if (Ajustes(ctx).conexion == null) { js.cancel(ID); return }
            if (js.getPendingJob(ID) != null) return
            js.schedule(
                JobInfo.Builder(ID, ComponentName(ctx, BueyJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                    .setPeriodic(CADA_MS)
                    .setPersisted(true)
                    .build(),
            )
        }
    }
}
