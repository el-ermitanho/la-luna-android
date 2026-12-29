package io.github.el_ermitanho.laluna.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.el_ermitanho.laluna.app.nucleo.Agenda
import io.github.el_ermitanho.laluna.app.nucleo.Conflictos
import io.github.el_ermitanho.laluna.app.nucleo.Formato
import io.github.el_ermitanho.laluna.app.nucleo.Instancia
import io.github.el_ermitanho.laluna.app.nucleo.Rutina
import io.github.el_ermitanho.laluna.app.nucleo.Suelta
import io.github.el_ermitanho.laluna.app.nucleo.Textos
import io.github.el_ermitanho.arcanos.ui.Arcanos

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PantallaDia(e: Estado, vm: LunaViewModel) {
    val ctx = LocalContext.current
    val d = e.datos
    val dia = e.dia
    val todas = remember(d, dia) { Agenda.instanciasConOmitidas(d, dia) }
    val visibles = todas.filter { it.clave !in d.omitidas }
    val omitidas = todas.filter { it.clave in d.omitidas }
    val conflictos = remember(d, dia) { Conflictos.delDia(d, dia) }
    val nivelDe = HashMap<String, Conflictos.Nivel>().apply {
        conflictos.forEach { c -> c.instancias.forEach { k -> if (this[k] != Conflictos.Nivel.CHOQUE) this[k] = c.nivel } }
    }
    val tiposHoy = Agenda.tiposDelDia(d, dia)
    val hechas = visibles.count { it.clave in d.hechas }

    var sueltaAbierta by remember { mutableStateOf<Pair<Suelta, Boolean>?>(null) }
    var instanciaAbierta by remember { mutableStateOf<Instancia?>(null) }
    var rutinaAbierta by remember { mutableStateOf<Pair<Rutina, Boolean>?>(null) }
    var quitarTipo by remember { mutableStateOf<String?>(null) }
    var verOmitidas by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Semana(e, vm) }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { vm.moverDias(-1) }) { Text("‹") }
                        Text(
                            (if (dia == e.hoy) "Hoy · " else "") + Textos.fechaLarga(dia),
                            Modifier.weight(1f).clickable { elegirFecha(ctx, dia) { vm.irA(it) } },
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        )
                        TextButton(onClick = { vm.moverDias(1) }) { Text("›") }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        tiposHoy.forEach { t ->
                            FilterChip(
                                selected = true, onClick = { quitarTipo = t.id },
                                label = { Text(t.nombre + "  ×") },
                                leadingIcon = { Punto(colorDe(t.color)) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colorDe(t.color).copy(alpha = 0.25f)),
                            )
                        }
                        val otros = d.tipos.filter { t -> tiposHoy.none { it.id == t.id } }
                        if (otros.isNotEmpty()) Menu("+ Marcar día como…", otros.map { t -> t.nombre to { vm.marcarDia(t.id, dia) } })
                        else if (d.tipos.isEmpty()) TextButton(onClick = vm::nuevoTipo) { Text("+ Crear un tipo de día") }
                    }
                    if (visibles.isNotEmpty()) {
                        LinearProgressIndicator(progress = { hechas.toFloat() / visibles.size }, modifier = Modifier.fillMaxWidth())
                        Text("$hechas de ${visibles.size} hechas" + if (hechas == visibles.size) " ✓" else "", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (conflictos.isNotEmpty()) {
                item {
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Para revisar", fontWeight = FontWeight.Bold)
                            conflictos.forEach { c ->
                                val visto = c.clave in d.vistos
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        (if (c.nivel == Conflictos.Nivel.CHOQUE) "⚠ " else "• ") + c.texto,
                                        Modifier.weight(1f),
                                        color = if (c.nivel == Conflictos.Nivel.CHOQUE && !visto) Choque() else Color.Unspecified,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    TextButton(onClick = { vm.visto(c.clave, !visto) }) { Text(if (visto) "Visto ✓" else "Visto") }
                                }
                            }
                        }
                    }
                }
            }
            if (visibles.isEmpty()) {
                item {
                    Text(
                        if (d.tipos.isEmpty() && d.sueltas.isEmpty() && d.rutinas.isEmpty())
                            "Agrega actividades con «+ Actividad», o crea tipos de día (Viaje, Trabajo…) en la pestaña «Tipos de día» para que sus actividades se carguen solas."
                        else "Nada para este día.",
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            items(visibles, key = { it.clave }) { i ->
                FilaInstancia(i, e, nivelDe[i.clave], onCheck = { vm.alternar(i.clave) }) {
                    if (i.sueltaId != null) d.sueltas.firstOrNull { it.id == i.sueltaId }?.let { sueltaAbierta = it to false }
                    else instanciaAbierta = i
                }
            }
            if (omitidas.isNotEmpty()) {
                item {
                    TextButton(onClick = { verOmitidas = !verOmitidas }, Modifier.padding(horizontal = 8.dp)) {
                        Text((if (verOmitidas) "▾ " else "▸ ") + "Quitadas solo este día (${omitidas.size})")
                    }
                }
                if (verOmitidas) items(omitidas, key = { "o-" + it.clave }) { i ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${Textos.franja(i.franja)} · ${i.titulo}", Modifier.weight(1f), textDecoration = TextDecoration.LineThrough)
                        TextButton(onClick = { vm.restaurar(i.clave) }) { Text("Devolver") }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { sueltaAbierta = Suelta(Formato.nuevoId(), "", dia) to true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = Arcanos.colores.durazno, contentColor = Arcanos.colores.noche,
        ) { Text("+ Actividad") }
    }

    sueltaAbierta?.let { (s, nueva) ->
        DialogoSuelta(s, nueva, vm::guardarSuelta, { vm.borrarSuelta(s.id) }, { sueltaAbierta = null }) { titulo ->
            sueltaAbierta = null
            val hora = s.franja.inicio ?: (8 * 60)
            rutinaAbierta = Rutina(Formato.nuevoId(), titulo, listOf(hora), desde = dia) to true
        }
    }
    rutinaAbierta?.let { (r, nueva) ->
        DialogoRutina(r, nueva, vm::guardarRutina, { vm.borrarRutina(r.id) }) { rutinaAbierta = null }
    }
    instanciaAbierta?.takeIf { it.esRutina }?.let { i ->
        val r = i.rutinaId?.let { d.rutina(it) }
        AlertDialog(
            onDismissRequest = { instanciaAbierta = null },
            title = { Text(i.titulo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(Textos.franja(i.franja) + " · " + (Textos.origen(i, d) ?: ""))
                    if (r != null) Text("${Textos.rutina(r)}: ${Textos.horas(r.horasOrdenadas)}.", style = MaterialTheme.typography.bodySmall)
                    if (i.nota.isNotBlank()) Text(i.nota, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.omitir(i.clave); instanciaAbierta = null }) { Text("Quitar solo esta vez") }
            },
            dismissButton = {
                Row {
                    if (r != null) TextButton(onClick = { instanciaAbierta = null; rutinaAbierta = r to false }) { Text("Editar") }
                    TextButton(onClick = { instanciaAbierta = null }) { Text("Cerrar") }
                }
            },
        )
    }
    instanciaAbierta?.takeIf { !it.esRutina }?.let { i ->
        val t = i.tipoId?.let { d.tipo(it) }
        AlertDialog(
            onDismissRequest = { instanciaAbierta = null },
            title = { Text(i.titulo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(Textos.franja(i.franja) + " · " + (Textos.origen(i, d) ?: ""))
                    if (i.nota.isNotBlank()) Text(i.nota, style = MaterialTheme.typography.bodySmall)
                    Text("Viene del tipo de día «${t?.nombre}». Puedes quitarla solo de este día o cambiarla en el tipo (para todos los días).",
                        style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.omitir(i.clave); instanciaAbierta = null }) { Text("Quitar solo este día") }
            },
            dismissButton = {
                Row {
                    if (t != null) TextButton(onClick = { instanciaAbierta = null; vm.editarTipo(t.id) }) { Text("Editar tipo") }
                    TextButton(onClick = { instanciaAbierta = null }) { Text("Cerrar") }
                }
            },
        )
    }
    quitarTipo?.let { id ->
        val t = d.tipo(id)
        if (t != null) Confirmar(
            "¿Quitar ${t.nombre} de este día?",
            "Se quitan sus actividades de este día y las de antes y después. " +
                (if (t.porRepeticion(dia)) "El día queda como excepción de la repetición." else ""),
            "Quitar", { vm.quitarDia(id, dia) },
        ) { quitarTipo = null }
    }
}

@Composable
private fun FilaInstancia(i: Instancia, e: Estado, nivel: Conflictos.Nivel?, onCheck: () -> Unit, onClick: () -> Unit) {
    val d = e.datos
    val hecha = i.clave in d.hechas
    val tipo = i.tipoId?.let { d.tipo(it) }
    val barra = tipo?.let { colorDe(it.color) } ?: MaterialTheme.colorScheme.primary
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable(onClick = onClick),
        border = if (nivel == Conflictos.Nivel.CHOQUE) BorderStroke(1.5.dp, Choque()) else null,
    ) {
        Row(Modifier.height(IntrinsicSize.Min).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(barra))
            Checkbox(checked = hecha, onCheckedChange = { onCheck() })
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    i.titulo, fontWeight = FontWeight.Medium,
                    textDecoration = if (hecha) TextDecoration.LineThrough else null,
                    color = if (hecha) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f) else Color.Unspecified,
                )
                val origen = Textos.origen(i, d)
                Text(
                    Textos.franja(i.franja) + (origen?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (i.nota.isNotBlank()) Text(i.nota, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
            when (nivel) {
                Conflictos.Nivel.CHOQUE -> Text("⚠", color = Choque(), modifier = Modifier.padding(end = 12.dp))
                Conflictos.Nivel.AVISO -> Text("•", color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(end = 12.dp))
                null -> Spacer(Modifier.width(12.dp))
            }
        }
    }
}

// ======================= Revisar =======================
