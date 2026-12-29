package io.github.el_ermitanho.laluna.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.el_ermitanho.laluna.app.nucleo.Agenda
import io.github.el_ermitanho.laluna.app.nucleo.Conflictos
import io.github.el_ermitanho.laluna.app.nucleo.Textos
import java.time.LocalDate
import io.github.el_ermitanho.arcanos.ui.Arcanos
import io.github.el_ermitanho.arcanos.ui.ArcanosColores

/** Tira de la semana: días con los colores de sus tipos y una marca si hay choques. */
@Composable
internal fun Semana(e: Estado, vm: LunaViewModel) {
    val lunes = e.dia.minusDays((e.dia.dayOfWeek.value - 1).toLong())
    Row(Modifier.fillMaxWidth().background(Arcanos.colores.noche).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { vm.moverDias(-7) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.width(32.dp)) { Text("«", color = Arcanos.colores.durazno) }
        (0L..6L).forEach { n ->
            val d = lunes.plusDays(n)
            DiaSemana(d, e, Modifier.weight(1f)) { vm.irA(d) }
        }
        TextButton(onClick = { vm.moverDias(7) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.width(32.dp)) { Text("»", color = Arcanos.colores.durazno) }
    }
    if (e.dia != e.hoy) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = vm::irAHoy) { Text("Volver a hoy") }
        }
    }
}

@Composable
private fun DiaSemana(d: LocalDate, e: Estado, mod: Modifier, onClick: () -> Unit) {
    val tipos = remember(e.datos, d) { Agenda.tiposDelDia(e.datos, d) }
    val conf = remember(e.datos, d) { Conflictos.delDia(e.datos, d).filter { it.clave !in e.datos.vistos } }
    val prog = remember(e.datos, d) { Agenda.progreso(e.datos, d) }
    val sel = d == e.dia
    Column(
        mod.padding(2.dp)
            .background(if (sel) Arcanos.colores.durazno else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val c = if (sel) Arcanos.colores.noche else Arcanos.colores.durazno
        Text(Textos.inicial(d.dayOfWeek), color = c, style = MaterialTheme.typography.labelSmall)
        Text(
            "${d.dayOfMonth}", color = c, fontWeight = if (d == e.hoy) FontWeight.ExtraBold else FontWeight.Normal,
            textDecoration = if (d == e.hoy) TextDecoration.Underline else null,
        )
        Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            tipos.take(3).forEach { Punto(colorDe(it.color), 6.dp) }
        }
        Text(
            when {
                conf.any { it.nivel == Conflictos.Nivel.CHOQUE } -> "⚠"
                conf.isNotEmpty() -> "•"
                prog.completo -> "✓"
                else -> " "
            },
            // La semana va siempre sobre noche (o durazno si está elegida): el error del oscuro o del claro, según el fondo.
            color = if (conf.any { it.nivel == Conflictos.Nivel.CHOQUE }) (if (sel) ArcanosColores.claro.error else ArcanosColores.oscuro.error) else c,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
