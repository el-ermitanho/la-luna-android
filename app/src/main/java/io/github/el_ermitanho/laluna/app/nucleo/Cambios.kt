package io.github.el_ermitanho.laluna.app.nucleo

/**
 * Cuándo cambió cada cosa, para poder unir dos copias (este celular, el PC, un respaldo viejo) sin perder nada.
 *
 * [Datos.cambios] guarda, por clave, el momento (epoch ms) del último cambio: `suelta:<id>`, `tipo:<id>`, `rutina:<id>`,
 * `hecha:<clave>`, `omitida:<clave>` y `visto:<clave>`. Si una clave tiene fecha pero ya no está en los datos, **se borró**
 * (o se desmarcó) en ese momento: así un borrado también viaja y lo borrado no vuelve.
 *
 * El mismo cálculo está en La Luna para Windows; los casos de `src/test/resources/casos` comprueban que coincidan.
 */
object Cambios {
    private const val SUELTA = "suelta:"
    private const val TIPO = "tipo:"
    private const val RUTINA = "rutina:"
    private const val HECHA = "hecha:"
    private const val OMITIDA = "omitida:"
    private const val VISTO = "visto:"

    /** Todo lo que hay en [d], por clave. Lo que es solo «está o no está» vale true. */
    private fun contenido(d: Datos): Map<String, Any> {
        val m = LinkedHashMap<String, Any>()
        d.sueltas.forEach { m[SUELTA + it.id] = it }
        d.tipos.forEach { m[TIPO + it.id] = it }
        d.rutinas.forEach { m[RUTINA + it.id] = it }
        d.hechas.forEach { m[HECHA + it] = true }
        d.omitidas.forEach { m[OMITIDA + it] = true }
        d.vistos.forEach { m[VISTO + it] = true }
        return m
    }

    /** [despues] con la fecha [ahora] en todo lo que cambió, se agregó o se quitó respecto a [antes]. */
    fun sellar(antes: Datos, despues: Datos, ahora: Long): Datos {
        val a = contenido(antes)
        val b = contenido(despues)
        val sellos = LinkedHashMap(antes.cambios)
        for (k in a.keys + b.keys) if (a[k] != b[k]) sellos[k] = ahora
        return despues.copy(cambios = sellos)
    }

    /**
     * Suma [otro] a [datos]. Si [otro] trae fechas de cambio, en cada cosa gana la versión más reciente, también si es un
     * borrado. Si no trae (un plan armado en otra parte o un respaldo viejo), no borra nada: agrega lo nuevo, actualiza lo
     * que tiene el mismo id y conserva lo hecho.
     */
    fun unir(datos: Datos, otro: Datos, ahora: Long): Datos {
        if (otro.cambios.isEmpty()) {
            val suma = Datos(
                sueltas = sumar(datos.sueltas, otro.sueltas) { it.id },
                tipos = sumar(datos.tipos, otro.tipos) { it.id },
                rutinas = sumar(datos.rutinas, otro.rutinas) { it.id },
                hechas = datos.hechas + otro.hechas,
                omitidas = datos.omitidas + otro.omitidas,
                vistos = datos.vistos + otro.vistos,
            )
            return sellar(datos, suma, ahora)
        }
        val sellos = LinkedHashMap(datos.cambios)
        otro.cambios.forEach { (k, v) -> sellos[k] = maxOf(v, sellos[k] ?: 0L) }
        fun <T> gana(prefijo: String, a: List<T>, b: List<T>, id: (T) -> String): List<T> {
            val deA = a.associateBy(id)
            val deB = b.associateBy(id)
            return (deA.keys + deB.keys).mapNotNull { i ->
                val ta = datos.cambios[prefijo + i] ?: 0L
                val tb = otro.cambios[prefijo + i] ?: 0L
                when {
                    ta > tb -> deA[i]
                    tb > ta -> deB[i]
                    else -> deB[i] ?: deA[i]
                }
            }
        }
        fun marcas(prefijo: String, a: Set<String>, b: Set<String>) = gana(prefijo, a.toList(), b.toList()) { it }.toSet()
        return Datos(
            sueltas = gana(SUELTA, datos.sueltas, otro.sueltas) { it.id },
            tipos = gana(TIPO, datos.tipos, otro.tipos) { it.id },
            rutinas = gana(RUTINA, datos.rutinas, otro.rutinas) { it.id },
            hechas = marcas(HECHA, datos.hechas, otro.hechas),
            omitidas = marcas(OMITIDA, datos.omitidas, otro.omitidas),
            vistos = marcas(VISTO, datos.vistos, otro.vistos),
            cambios = sellos,
        )
    }

    /** Quita las fechas de lo que ya no está y se borró antes de [antesDe] (epoch ms). */
    fun limpiar(datos: Datos, antesDe: Long): Datos {
        val hay = contenido(datos).keys
        return datos.copy(cambios = datos.cambios.filter { (k, v) -> k in hay || v >= antesDe })
    }

    private fun <T> sumar(actuales: List<T>, nuevos: List<T>, id: (T) -> String): List<T> {
        val r = LinkedHashMap<String, T>()
        actuales.forEach { r[id(it)] = it }
        nuevos.forEach { r[id(it)] = it }
        return r.values.toList()
    }
}
