package com.duxman.bingo.core

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Un trozo de texto encontrado en la foto, con su centro, su altura y la inclinación en grados. */
data class Trozo(
    val texto: String, val x: Float, val y: Float, val alto: Float, val angulo: Float = 0f,
    /** Cada letra por separado, si se conoce: permite partir los números que vienen pegados. */
    val letras: List<Letra> = emptyList(),
)

data class Letra(val texto: String, val x: Float, val y: Float, val alto: Float)

/** Convierte el texto suelto de una foto en las filas de un cartón. */
object LectorCarton {
    sealed interface Lectura {
        /** Cartón creado por la app: basta con su código. */
        data class ConCodigo(val codigo: Codigo) : Lectura
        /** Filas leídas, para que alguien las revise. Pueden venir incompletas. */
        data class Filas(val filas: List<List<Int>>) : Lectura
        data object VariosCartones : Lectura
        data object Nada : Lectura
    }

    fun leer(trozos: List<Trozo>): Lectura {
        val codigos = trozos.flatMap { t -> CODIGO.findAll(t.texto).mapNotNull { Codigo.leer(it.value) } }.distinct()
        if (codigos.size == 1) return Lectura.ConCodigo(codigos[0])
        if (codigos.size > 1) return Lectura.VariosCartones

        val numeros = sinRepetir(trozos.flatMap(::partir).mapNotNull { t -> numero(t.texto)?.let { it to t } })
        if (numeros.size < 5) return Lectura.Nada

        // Endereza la foto antes de separar las filas.
        val giro = Math.toRadians(-mediana(numeros.map { it.second.angulo }).toDouble())
        val puestos = numeros.map { (n, t) ->
            Puesto(n, (t.x * cos(giro) - t.y * sin(giro)).toFloat(), (t.x * sin(giro) + t.y * cos(giro)).toFloat())
        }.sortedBy { it.y }
        val salto = mediana(numeros.map { it.second.alto }) * 0.6f
        val filas = mutableListOf(mutableListOf(puestos.first()))
        for (p in puestos.drop(1)) {
            val media = filas.last().map { it.y }.average()
            if (p.y - media > salto) filas += mutableListOf(p) else filas.last() += p
        }
        // Un número suelto suele ser el número de serie o la marca de la imprenta.
        val buenas = filas.filter { it.size >= 3 }.map { f -> f.sortedBy { it.x }.map { it.n } }
        return when {
            buenas.isEmpty() -> Lectura.Nada
            buenas.size > 3 -> Lectura.VariosCartones
            else -> Lectura.Filas(buenas)
        }
    }

    /**
     * El lector junta casillas vecinas ("12|203041"). Dentro de un número las cifras van muy
     * seguidas, así que un hueco mayor que la altura de la letra separa dos casillas.
     */
    private fun partir(t: Trozo): List<Trozo> {
        if (t.letras.isEmpty()) return listOf(t)
        val grupos = mutableListOf<MutableList<Letra>>()
        var anterior: Letra? = null
        for (l in t.letras) {
            val a = anterior
            if (l.texto.length != 1 || !l.texto[0].isLetterOrDigit()) { anterior = null; continue }
            if (a == null || hypot(l.x - a.x, l.y - a.y) > maxOf(l.alto, a.alto)) grupos += mutableListOf(l) else grupos.last() += l
            anterior = l
        }
        return grupos.map { g ->
            Trozo(g.joinToString("") { it.texto }, g.map { it.x }.average().toFloat(), g.map { it.y }.average().toFloat(), g.maxOf { it.alto }, t.angulo)
        }
    }

    /** A veces la misma casilla sale leída dos veces. */
    private fun sinRepetir(numeros: List<Pair<Int, Trozo>>) = numeros.filterIndexed { i, (n, t) ->
        numeros.take(i).none { (m, o) -> m == n && hypot(o.x - t.x, o.y - t.y) < t.alto }
    }

    /** "5 12 34" -> [5, 12, 34] */
    fun leerFila(texto: String): List<Int> = Regex("""\d+""").findAll(texto).mapNotNull { it.value.toIntOrNull() }.toList()

    private data class Puesto(val n: Int, val x: Float, val y: Float)

    /** Admite las confusiones típicas entre letras y cifras. */
    private fun numero(texto: String): Int? {
        val t = texto.trim().trim('.', ',', '|', '\'')
        if (t.length !in 1..2 || t.none { it.isDigit() }) return null
        return t.map { CONFUSIONES[it] ?: it }.joinToString("").toIntOrNull()?.takeIf { it in 1..90 }
    }

    private fun mediana(v: List<Float>) = v.sorted()[v.size / 2]

    private val CODIGO = Regex("""(?<!\d)\d{3}\s?[-–]?\s?\d{4}(?!\d)""")
    private val CONFUSIONES = mapOf('O' to '0', 'o' to '0', 'l' to '1', 'I' to '1', 'S' to '5', 'B' to '8', 'Z' to '2')
}
