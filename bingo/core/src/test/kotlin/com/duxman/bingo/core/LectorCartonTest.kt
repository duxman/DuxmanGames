package com.duxman.bingo.core

import com.duxman.bingo.core.LectorCarton.Lectura
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class LectorCartonTest {
    private val carton = Carton.desde(Codigo(77))
    private val esperadas = carton.filas.map { it.filterNotNull() }

    private fun foto(c: Carton, grados: Double, dy: Float = 0f): List<Trozo> {
        val a = Math.toRadians(grados)
        return c.filas.flatMapIndexed { f, fila ->
            fila.mapIndexedNotNull { col, n ->
                n?.let {
                    val x = col * 100.0; val y = f * 100.0 + dy
                    Trozo("$it", (x * cos(a) - y * sin(a)).toFloat(), (x * sin(a) + y * cos(a)).toFloat(), 50f, grados.toFloat())
                }
            }
        }.shuffled(java.util.Random(3))
    }

    @Test fun `lee un carton recto o torcido`() {
        for (g in listOf(0.0, 12.0, -20.0, 90.0)) assertEquals("$g", Lectura.Filas(esperadas), LectorCarton.leer(foto(carton, g)))
    }

    @Test fun `descarta la serie de la imprenta y corrige letras`() {
        val trozos = foto(carton, 0.0) + Trozo("BINGO", 300f, -200f, 60f) + Trozo("25", 700f, 400f, 30f)
        assertEquals(Lectura.Filas(esperadas), LectorCarton.leer(trozos))
        val fila = listOf("lO", "2I", "3S").mapIndexed { i, t -> Trozo(t, i * 100f, 0f, 50f) }
        // Sin ninguna cifra no se adivina nada: "lO" se queda fuera.
        assertEquals(Lectura.Nada, LectorCarton.leer(fila))
    }

    @Test fun `separa las casillas que vienen pegadas y quita las repetidas`() {
        fun pegado(texto: String, y: Float, vararg xs: Float) =
            Trozo(texto, 0f, y, 60f, 0f, texto.mapIndexed { i, c -> Letra("$c", xs[i], y, 60f) })
        val trozos = listOf(
            pegado("12|203041", 0f, 0f, 35f, 75f, 150f, 185f, 300f, 335f, 450f, 485f), Trozo("80", 1200f, 0f, 60f),
            Trozo("9", -150f, 180f, 60f), Trozo("9", -148f, 182f, 60f), Trozo("49", 450f, 180f, 60f),
            pegado("607785", 180f, 750f, 785f, 900f, 935f, 1050f, 1085f),
            pegado("03418", 500f, 0f, 20f, 40f, 60f, 80f),
        )
        assertEquals(Lectura.Filas(listOf(listOf(12, 20, 30, 41, 80), listOf(9, 49, 60, 77, 85))), LectorCarton.leer(trozos))
    }

    @Test fun `si se ve el codigo lo usa`() {
        assertEquals(Lectura.ConCodigo(Codigo(77)), LectorCarton.leer(foto(carton, 0.0) + Trozo("Cartón ${Codigo(77)}", 0f, 0f, 9f)))
    }

    @Test fun `avisa si salen varios cartones o ninguno`() {
        assertEquals(Lectura.VariosCartones, LectorCarton.leer(foto(carton, 0.0) + foto(Carton.desde(Codigo(5)), 0.0, 500f)))
        assertEquals(Lectura.Nada, LectorCarton.leer(emptyList()))
    }

    @Test fun `solo acepta cartones de papel que cuadren`() {
        assertEquals(carton.filas, Carton.dePapel(esperadas)!!.filas)
        assertNull(Carton.dePapel(esperadas.dropLast(1)))
        assertNull(Carton.dePapel(listOf(esperadas[0], esperadas[0], esperadas[1])))
        assertFalse(Carton.filaCorrecta(listOf(1, 12, 13, 40, 50)))
        assertTrue(Carton.filaCorrecta(listOf(80, 1, 12, 40, 50)))
    }
}
