package io.github.el_ermitanho.laluna.app.nucleo

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Casos compartidos con La Luna para Windows (`src/test/resources/casos`, los mismos archivos en los dos repos): con los
 * mismos datos, las dos deben calcular exactamente lo mismo. Si cambia una regla a propósito, se actualizan en ambos.
 */
class CasosTest {
    private fun leer(n: String) = checkNotNull(javaClass.getResourceAsStream("/casos/$n")) { n }.use { String(it.readBytes(), Charsets.UTF_8) }.replace("\r\n", "\n")

    @Test fun `dias, conflictos y avisos`() =
        assertEquals(leer("completo.esperado.txt"), volcado(Formato.deJson(leer("completo.json")), LocalDate.parse("2026-12-10"), LocalDate.parse("2027-03-02")))

    @Test fun `unir copias`() = assertEquals(leer("unir.esperado.txt"), uniones(::leer))

    companion object {
        fun volcado(d: Datos, desde: LocalDate, hasta: LocalDate): String {
            val a = Recordatorios.Ajustes(actividades = true, minutosAntes = 10, resumen = true)
            val sb = StringBuilder()
            var x = desde
            while (!x.isAfter(hasta)) {
                val p = Agenda.progreso(d, x)
                sb.append("# $x ${Textos.fechaLarga(x)} ${p.hechas}/${p.total}\n")
                Agenda.instanciasConOmitidas(d, x).forEach {
                    sb.append("- ${it.clave} | ${Textos.franja(it.franja)} | ${it.titulo} | ${Textos.origen(it, d) ?: ""}\n")
                }
                Conflictos.delDia(d, x).forEach { sb.append("! ${it.clave} | ${it.nivel} | ${it.texto}\n") }
                Recordatorios.delDia(d, x, a).forEach { sb.append("@ ${it.momento} | ${it.titulo} | ${it.texto.replace("\n", " / ")} | ${it.clave}\n") }
                x = x.plusDays(1)
            }
            d.tipos.forEach { t -> t.repeticiones.forEach { sb.append("${t.nombre}: ${Textos.repeticion(it)}\n") } }
            d.rutinas.forEach { sb.append("${it.titulo}: ${Textos.rutina(it)}: ${Textos.horas(it.horasOrdenadas)}\n") }
            return sb.append(Formato.aJson(d)).append('\n').toString()
        }

        fun uniones(leer: (String) -> String): String {
            val a = Formato.deJson(leer("unir-a.json"))
            val b = Formato.deJson(leer("unir-b.json"))
            val plan = Formato.deJson(leer("plan.json"))
            return listOf(
                "a+b" to Cambios.unir(a, b, 999), "b+a" to Cambios.unir(b, a, 999), "a+plan" to Cambios.unir(a, plan, 999),
                "limpiar" to Cambios.limpiar(Cambios.unir(a, b, 999), 220),
            ).joinToString("") { (n, d) -> "$n\n${Formato.aJson(d)}\n" }
        }
    }
}
