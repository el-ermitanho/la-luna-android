package io.github.el_ermitanho.laluna.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.el_ermitanho.laluna.app.nucleo.Conflictos
import io.github.el_ermitanho.laluna.app.nucleo.Textos

internal const val DIAS_REVISAR = 60L

// ======================= Día =======================

@Composable
internal fun PantallaRevisar(e: Estado, vm: LunaViewModel) {
    var todos by remember { mutableStateOf(false) }
    val desde = e.hoy.minusDays(7)
    val hasta = e.hoy.plusDays(DIAS_REVISAR)
    val lista = remember(e.datos, e.hoy, todos) { Conflictos.entre(e.datos, desde, hasta, ocultarVistos = !todos) }
    val porDia = lista.groupBy { it.fecha }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Choques y avisos de la semana pasada a los próximos $DIAS_REVISAR días.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text("Ver revisados", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(4.dp))
                Switch(todos, { todos = it })
            }
        }
        if (lista.isEmpty()) item {
            Text("Nada que revisar: no hay horas que se crucen ni actividades de antes o después que caigan en otros días marcados. ☾",
                Modifier.padding(16.dp))
        }
        porDia.forEach { (f, cs) ->
            item(key = "f-$f") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (if (f == e.hoy) "Hoy · " else "") + Textos.fechaLarga(f) + (if (f.isBefore(e.hoy)) " (pasado)" else ""),
                        Modifier.weight(1f), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary,
                    )
                    OutlinedButton(onClick = { vm.irA(f) }) { Text("Ver día") }
                }
            }
            items(cs, key = { it.clave }) { c ->
                val visto = c.clave in e.datos.vistos
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                when (c.clase) {
                                    Conflictos.Clase.SOLAPE -> "⚠ Se cruzan las horas"
                                    Conflictos.Clase.CRUCE -> "• Cae en otro día marcado"
                                    Conflictos.Clase.CERCA -> "• Actividad cerca de un día marcado"
                                },
                                fontWeight = FontWeight.Bold,
                                color = if (c.nivel == Conflictos.Nivel.CHOQUE) Choque() else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(c.texto, style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = { vm.visto(c.clave, !visto) }) { Text(if (visto) "Volver a avisar" else "Visto") }
                    }
                }
            }
        }
    }
}
