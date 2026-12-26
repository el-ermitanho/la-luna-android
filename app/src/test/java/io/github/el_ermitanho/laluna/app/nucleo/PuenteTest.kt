package io.github.el_ermitanho.laluna.app.nucleo

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PuenteTest {
    private fun clase(id: String, dia: String, titulo: String = id) = Suelta(id, titulo, LocalDate.parse(dia))
    private val plan = Datos(sueltas = listOf(clase("c1", "2027-01-04"), clase("c2", "2027-01-05")))
    private val cita = Suelta("cita", "Cita médica", LocalDate.parse("2027-01-04"), nota = "privado")
    private val mio = Datos(
        sueltas = listOf(cita, clase("c1", "2027-01-08")), rutinas = listOf(Rutina("r1", "Medicamento", listOf(480))),
        hechas = setOf("s:cita", "s:c1", "r:r1:480:2027-01-04"),
        cambios = mapOf("suelta:cita" to 5L, "suelta:c1" to 7L, "hecha:s:c1" to 8L, "hecha:s:cita" to 9L, "rutina:r1" to 3L),
    )

    @Test fun `solo salen las clases del plan`() {
        val sale = Puente.paraEnviar(mio, plan)
        assertEquals("""{"app":"la-luna","version":1,"sueltas":[{"id":"c1","fecha":"2027-01-08"}],"hechas":["s:c1"],"cambios":{"suelta:c1":7,"hecha:s:c1":8}}""", sale)
        listOf("cita", "Medicamento", "privado", "r1").forEach { assertFalse(it, sale.contains(it)) }
    }

    @Test fun `lo que llega solo toca las clases del plan`() {
        val malo = plan.copy(tipos = listOf(TipoDia("t", "Intruso", 0)), hechas = setOf("s:c2", "s:otra"), cambios = mapOf("suelta:cita" to 99L, "rutina:r1" to 99L, "hecha:s:c2" to 9L))
        val r = Puente.unir(mio, malo, 100)
        assertEquals(cita, r.sueltas.first { it.id == "cita" })
        assertEquals(mio.rutinas, r.rutinas)
        assertEquals(emptyList<TipoDia>(), r.tipos)
        assertEquals(mio.hechas + "s:c2", r.hechas)
    }

    @Test fun `gana lo ultimo que se movio y lo nuevo se agrega`() {
        assertEquals("2027-01-08", Puente.unir(mio, plan, 100).sueltas.first { it.id == "c1" }.fecha.toString())
        assertEquals("2027-01-05", Puente.unir(mio, plan, 100).sueltas.first { it.id == "c2" }.fecha.toString())
        assertEquals("2027-01-04", Puente.unir(mio, plan.copy(cambios = mapOf("suelta:c1" to 50L)), 100).sueltas.first { it.id == "c1" }.fecha.toString())
    }

    @Test fun `una clase borrada aqui no vuelve, y repetir no cambia nada`() {
        val sin = Cambios.sellar(mio, mio.copy(sueltas = listOf(cita)), 60)
        val r = Puente.unir(sin, plan, 100)
        assertEquals(listOf("cita", "c2"), r.sueltas.map { it.id })
        assertEquals(r, Puente.unir(r, plan, 200))
    }

    @Test fun `desmarcar en El Buey desmarca aqui`() =
        assertFalse("s:c1" in Puente.unir(mio, plan.copy(cambios = mapOf("hecha:s:c1" to 50L)), 100).hechas)

    @Test fun `solo se conecta a la red de la casa y con https`() {
        assertEquals(Conexion("https://192.168.1.5:8443", "ABCD-2345"), Puente.leerEnlace("https://192.168.1.5:8443/", "abcd-2345"))
        listOf(
            "http://192.168.1.5:8080", "https://malo.com", "https://8.8.8.8", "https://192.168.1.5.malo.com", "https://192.168.1.5@malo.com",
            "https://192.168.1.5:8443/otra", "https://192.168.1.5?x=1", "https://192.168.1", "https://192.168.1.500", "https://172.32.0.1", "", null,
        ).forEach { assertNull("$it", Puente.leerEnlace(it, "ABCD-2345")) }
        assertNull(Puente.leerEnlace("https://192.168.1.5:8443", "x"))
    }
}
