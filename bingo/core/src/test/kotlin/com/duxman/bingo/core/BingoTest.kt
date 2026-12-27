package com.duxman.bingo.core

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.util.Random

class BingoTest {
    private fun k(serie: Int) = Carton.desde(Codigo(serie)).clave

    @Test fun `los cartones cumplen el formato de 90 bolas`() {
        repeat(20_000) { i ->
            val c = Carton.desde(Codigo(i * 50 + 7))
            assertEquals(15, c.numeros.size)
            c.filas.forEach { assertEquals(9, it.size); assertEquals(5, it.count { n -> n != null }) }
            for (col in 0..8) {
                val n = c.filas.mapNotNull { it[col] }
                assertTrue(n.size in 1..2)
                assertEquals(n.sorted(), n)
                n.forEach { assertEquals(col, if (it == 90) 8 else it / 10) }
            }
        }
    }

    @Test fun `un codigo da siempre el mismo carton`() {
        // Valores fijados: si esta prueba falla, los códigos ya repartidos han dejado de valer.
        assertEquals(GOLDEN, Carton.desde(Codigo(123456)).filas.joinToString("/") { f -> f.joinToString(",") { (it ?: 0).toString() } })
    }

    @Test fun `apenas hay cartones repetidos entre codigos`() {
        val vistos = HashSet<Set<Int>>()
        repeat(100_000) { vistos += Carton.desde(Codigo(it)).numeros }
        assertEquals(100_000, vistos.size)
    }

    @Test fun `los numeros salen repartidos por igual`() {
        val veces = IntArray(91)
        repeat(100_000) { i -> Carton.desde(Codigo(i)).numeros.forEach { veces[it]++ } }
        // La primera columna tiene 9 números, la última 11 y el resto 10.
        for (n in 10..79) assertEquals("número $n", 16_667.0, veces[n].toDouble(), 700.0)
    }

    @Test fun `crea de uno a cinco cartones distintos`() {
        for (n in 1..5) assertEquals(n, Carton.crear(n).map { it.codigo }.toSet().size)
        assertThrows(IllegalArgumentException::class.java) { Carton.crear(6) }
        assertThrows(IllegalArgumentException::class.java) { Carton.crear(0) }
    }

    @Test fun `el codigo detecta erratas`() {
        val r = Random(1)
        repeat(500) {
            val c = Codigo(r.nextInt(Codigo.SERIES))
            assertEquals(c, Codigo.leer(c.toString()))
            val s = c.cifras
            for (i in s.indices) for (d in '0'..'9') if (d != s[i]) assertNull(Codigo.leer(s.replaceRange(i, i + 1, "$d")))
            for (i in 0 until 6) if (s[i] != s[i + 1]) assertNull(Codigo.leer(s.take(i) + s[i + 1] + s[i] + s.drop(i + 2)))
        }
        assertNull(Codigo.leer("123"))
    }

    @Test fun `salen las 90 bolas sin repetir`() {
        var p = Partida(0)
        repeat(90) { p = p.sacarBola() }
        assertEquals((1..90).toList(), p.bolas.sorted())
        assertFalse(p.puedeSacar)
        assertEquals(p, p.sacarBola())
    }

    @Test fun `comprueba linea y bingo y en que bola`() {
        val c = Carton.desde(Codigo(42))
        val fuera = (1..90).first { it !in c.numeros }
        val fila = c.filas[1].filterNotNull()
        var p = Partida(0, bolas = fila.take(4) + fuera)
        assertNull(p.comprobar(c))
        assertEquals(p, p.apuntar(Ganador("Ana", k(42))))
        p = p.copy(bolas = p.bolas + fila[4] + (c.numeros - fila.toSet()).first())
        assertEquals(6, p.comprobar(c))
        p = p.apuntar(Ganador("Ana", k(42))).repartir()
        assertEquals(Premio.BINGO, p.enJuego)
        assertNull(p.comprobar(c))
        p = p.copy(bolas = p.bolas + (c.numeros - p.bolas.toSet()))
        assertEquals(p.bolas.size, p.comprobar(c))
        p = p.apuntar(Ganador("Ana", k(42))).repartir()
        assertTrue(p.terminada)
        assertFalse(p.puedeSacar)
    }

    @Test fun `reparte a partes iguales sin perder centimos`() {
        var p = Partida(0, precioCarton = 150, cartonesAparte = 13, porcentajeLinea = 30, bolas = (1..90).toList())
        assertEquals(1950, p.bote)
        assertEquals(585, p.importeLinea)
        repeat(4) { p = p.apuntar(Ganador("J$it", k(it))) }
        assertFalse(p.puedeSacar)
        p = p.repartir()
        val linea = p.repartoDe(Premio.LINEA)!!
        assertEquals(146, linea.porGanador)
        assertEquals(1, linea.sobrante)
        assertEquals(1366, p.importeBingo)
        p = p.apuntar(Ganador("X", k(1))).repartir()
        assertEquals(1950, Contador.de(listOf(p)).repartido)
        assertEquals(Contador(1, 4, 1, 1950), Contador.de(listOf(p)))
    }

    @Test fun `el mismo carton no cobra dos veces y se puede deshacer`() {
        val c = Carton.desde(Codigo(9))
        var p = Partida(0, bolas = c.numeros.toList())
        p = p.apuntar(Ganador("A", k(9))).apuntar(Ganador("B", k(9)))
        assertEquals(1, p.aspirantes.size)
        val repartida = p.repartir()
        assertTrue(repartida.puedeDeshacerReparto)
        assertEquals(p, repartida.deshacerReparto())
        assertFalse(repartida.sacarBola().puedeDeshacerReparto)
    }

    @Test fun `los jugadores se inscriben hasta la primera bola`() {
        var p = Partida(0, cartonesAparte = 2).inscribir(Jugador("a", "Ana", listOf(k(1), k(2))))
        assertEquals(4, p.cartonesVendidos)
        assertEquals("cartón de otra persona", p, p.inscribir(Jugador("b", "Beto", listOf(k(2), k(3)))))
        assertEquals("más de cinco", p, p.inscribir(Jugador("b", "Beto", (10..15).map(::k))))
        assertEquals("serie falsa", p, p.inscribir(Jugador("b", "Beto", listOf("nada"))))
        p = p.inscribir(Jugador("a", "Ana", listOf(k(5))))
        assertEquals(3, p.cartonesVendidos)
        p = p.sacarBola()
        assertEquals(p, p.inscribir(Jugador("b", "Beto", listOf(k(3)))))
        assertEquals(p, p.quitarJugador("a"))
    }

    @Test fun `cantar solo vale con el premio hecho`() {
        val c = Carton.desde(Codigo(7))
        var p = Partida(0).inscribir(Jugador("a", "Ana", listOf(k(7), k(8)))).copy(bolas = listOf(c.numeros.first()))
        assertEquals(p, p.cantar("a"))
        p = p.copy(bolas = c.filas[0].filterNotNull())
        assertEquals(p, p.cantar("otro"))
        assertEquals(listOf(Ganador("Ana", k(7))), p.cantar("a").aspirantes)
        assertEquals(p.cantar("a"), p.cantar("a").cantar("a"))
    }

    @Test fun `un carton de papel se registra, juega y gana`() {
        val papel = Carton.dePapel(Carton.desde(Codigo(77)).filas.map { it.filterNotNull() })!!
        assertEquals(papel.filas, Carton.deClave(papel.clave)!!.filas)
        listOf("", "1/2/3", "a,b/c/d", papel.clave.drop(2)).forEach { assertNull(it, Carton.deClave(it)) }
        var p = Partida(0).inscribir(Jugador("a", "Ana", listOf(papel.clave, k(3))))
        assertEquals(2, p.cartonesVendidos)
        assertEquals("Ana", p.jugadorDe(papel.clave)?.nombre)
        p = p.copy(bolas = papel.numeros.toList()).cantar("a")
        assertEquals(papel.clave, p.aspirantes.single().clave)
    }

    @Test fun `la partida se guarda y se recupera`() {
        val p = Partida(5, bolas = (1..90).toList()).apuntar(Ganador("Ana", k(1))).repartir()
        assertEquals(p, Json.decodeFromString<Partida>(Json.encodeToString(Partida.serializer(), p)))
    }

    @Test fun `lee y escribe dinero`() {
        assertEquals(150L, Dinero.leer("1,5")); assertEquals(150L, Dinero.leer("1.50")); assertEquals(200L, Dinero.leer("2"))
        assertEquals(5L, Dinero.leer("0,05")); assertEquals(100L, Dinero.leer("1,"))
        listOf("", "a", "-1", "1,234", "1,2,3").forEach { assertNull(it, Dinero.leer(it)) }
        assertEquals("1.234,05\u00A0€", Dinero.texto(123405)); assertEquals("2,00\u00A0€", Dinero.texto(200))
    }

    private companion object { const val GOLDEN = "0,12,20,30,41,0,0,0,80/9,0,0,0,49,0,60,77,85/0,13,25,39,0,58,68,0,0" }
}
