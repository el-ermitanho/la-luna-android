package io.github.el_ermitanho.laluna.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.el_ermitanho.laluna.app.nucleo.Conflictos
import io.github.el_ermitanho.arcanos.ui.Arcanos

/** Color de los choques de horario: el error del tema. */
@Composable
fun Choque() = MaterialTheme.colorScheme.error

private enum class Ventana { AVISOS, BUEY, ACERCA }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(e: Estado, vm: LunaViewModel, a: Acciones) {
    val snack = remember { SnackbarHostState() }
    var ventana by remember { mutableStateOf<Ventana?>(null) }
    LaunchedEffect(e.mensaje) {
        e.mensaje?.let { snack.showSnackbar(it); vm.cerrarMensaje() }
    }
    val pendientes = remember(e.datos, e.hoy) { Conflictos.entre(e.datos, e.hoy, e.hoy.plusDays(DIAS_REVISAR)).size }

    val editando = e.editando
    if (editando != null) {
        EditorTipo(editando, e, vm)
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("XVIII · La Luna") },
                    actions = {
                        Menu(
                            "⋮",
                            listOf(
                                "Avisos" to { ventana = Ventana.AVISOS },
                                "El Buey" to { ventana = Ventana.BUEY },
                                "Exportar respaldo (JSON)" to a.compartirRespaldo,
                                "Importar respaldo" to a.abrirArchivo,
                                "Acerca de" to { ventana = Ventana.ACERCA },
                            ),
                            color = Arcanos.colores.durazno,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Arcanos.colores.noche, titleContentColor = Arcanos.colores.durazno),
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = e.pestana == Pestana.DIA, onClick = { vm.pestana(Pestana.DIA) },
                        icon = { Text("☾") }, label = { Text("Día") })
                    NavigationBarItem(selected = e.pestana == Pestana.TIPOS, onClick = { vm.pestana(Pestana.TIPOS) },
                        icon = { Text("◐") }, label = { Text("Tipos de día") })
                    NavigationBarItem(selected = e.pestana == Pestana.REVISAR, onClick = { vm.pestana(Pestana.REVISAR) },
                        icon = {
                            BadgedBox(badge = { if (pendientes > 0) Badge { Text(if (pendientes > 99) "99+" else "$pendientes") } }) { Text("⚠") }
                        },
                        label = { Text("Revisar") })
                }
            },
            snackbarHost = { SnackbarHost(snack) },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when (e.pestana) {
                    Pestana.DIA -> PantallaDia(e, vm)
                    Pestana.TIPOS -> PantallaTipos(e, vm)
                    Pestana.REVISAR -> PantallaRevisar(e, vm)
                }
            }
        }
    }

    e.porImportar?.let { DialogoImportar(it, vm::confirmarImportar) }
    e.porConectar?.let { DialogoConectar(it, vm::confirmarConectar) }
    when (ventana) {
        Ventana.AVISOS -> DialogoAvisos(e.avisos, a, vm::cambiarAvisos) { ventana = null }
        Ventana.BUEY -> DialogoBuey(e.buey, vm) { ventana = null }
        Ventana.ACERCA -> AlertDialog(
            onDismissRequest = { ventana = null },
            title = { Text("XVIII · La Luna 0.1") },
            text = {
                Text(
                    "Checks de las actividades de cada día. Los tipos de día (Viaje, Trabajo…) cargan solos sus actividades, " +
                        "también las de antes y después, y La Luna avisa si algo se cruza.\n\n" +
                        "Todo queda en este celular; si conectas El Buey, comparte con tu PC solo las clases del plan. Mantén presionado el ícono → «Enviar registro» para revisar errores.",
                )
            },
            confirmButton = { TextButton(onClick = { ventana = null }) { Text("Cerrar") } },
        )
        null -> {}
    }
}
