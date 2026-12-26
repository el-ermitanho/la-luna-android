package io.github.el_ermitanho.laluna.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import io.github.el_ermitanho.arcanos.ui.ArcanosEspacios
import io.github.el_ermitanho.laluna.app.nucleo.Conexion

/** Cómo va la conexión con El Buey. */
enum class EstadoBuey(val texto: String) {
    SIN_CONECTAR("En el celular, abre El Buey: Ajustar → La Luna → Conectar La Luna."),
    BUSCANDO("Buscando tu PC…"),
    AL_DIA("Al día: las clases tienen las mismas fechas en las dos apps."),
    NO_ESTA("No encuentro tu PC. Comparto cuando aparezca."),
    SIN_CERTIFICADO("Falta instalar en el celular el certificado de El Buey."),
    MALA_CLAVE("La clave ya no sirve. Conecta otra vez desde El Buey."),
    SIN_PLAN("Conectado. Falta cargar tu plan en El Buey."),
}

/** Llegó un enlace para conectar. Se pregunta siempre: cualquier página podría abrir uno. */
@Composable
fun DialogoConectar(c: Conexion, elegir: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { elegir(false) },
        title = { Text("¿Conectar con El Buey?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp2)) {
                Text("Tu PC: ${c.direccion.removePrefix("https://")}")
                Text("Comparte solo las clases del plan: su fecha y si están hechas. Tus otras actividades y rutinas no salen de aquí.")
            }
        },
        confirmButton = { TextButton(onClick = { elegir(true) }) { Text("Conectar") } },
        dismissButton = { TextButton(onClick = { elegir(false) }) { Text("Cancelar") } },
    )
}

@Composable
fun DialogoBuey(estado: EstadoBuey, vm: LunaViewModel, cerrar: () -> Unit) {
    val conectado = estado != EstadoBuey.SIN_CONECTAR
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("El Buey") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp2)) {
                Text(estado.texto)
                if (!conectado) Text("Las clases que muevas allá se mueven aquí, y al revés.", style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            if (conectado) TextButton(onClick = vm::compartirYa, enabled = estado != EstadoBuey.BUSCANDO) { Text("Compartir ahora") }
            else TextButton(onClick = cerrar) { Text("Entendido") }
        },
        dismissButton = {
            if (conectado) {
                TextButton(onClick = { vm.desconectarBuey(); cerrar() }) { Text("Desconectar") }
                TextButton(onClick = cerrar) { Text("Cerrar") }
            }
        },
    )
}
