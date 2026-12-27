package com.duxman.bingo.core

/**
 * Cartón de bingo español de 90 bolas: 3 filas de 9 columnas con 15 números,
 * 5 por fila y uno o dos por columna.
 *
 * El cartón sale siempre del mismo modo a partir de su [codigo]. Así la app del bombo
 * lo reconstruye con solo teclear el código, sin conexión entre los móviles.
 */
class Carton private constructor(
    /** Null en los cartones de papel que no ha creado la app. */
    val codigo: Codigo?,
    val filas: List<List<Int?>>,
) {
    /** Texto que identifica el cartón entre las dos apps: su código o, si es de papel, sus números. */
    val clave: String get() = codigo?.cifras ?: filas.joinToString("/") { it.filterNotNull().joinToString(",") }

    val numeros: Set<Int> = filas.flatten().filterNotNull().toSet()

    /** Cuántas bolas habían salido al completar la primera línea, o null si aún no hay línea. */
    fun bolaDeLinea(bolas: List<Int>): Int? =
        filas.mapNotNull { fila -> completadoEn(fila.filterNotNull(), bolas) }.minOrNull()

    /** Cuántas bolas habían salido al completar el cartón, o null si aún no hay bingo. */
    fun bolaDeBingo(bolas: List<Int>): Int? = completadoEn(numeros, bolas)

    private fun completadoEn(buscados: Collection<Int>, bolas: List<Int>): Int? {
        val posiciones = buscados.map { bolas.indexOf(it) }
        return if (posiciones.any { it < 0 }) null else posiciones.max() + 1
    }

    companion object {
        /** Inverso de [clave]. Null si el texto no describe un cartón válido. */
        fun deClave(clave: String): Carton? =
            if ('/' in clave) dePapel(clave.split('/').map { f -> f.split(',').map { it.toIntOrNull() ?: 0 } })
            else Codigo.leer(clave)?.let(::desde)

        /** IMPORTANTE: si cambia este algoritmo, los códigos ya repartidos dejan de valer. */
        fun desde(codigo: Codigo): Carton {
            val azar = Azar(codigo.serie.toLong())
            val ocupadas = plantilla(azar)
            val porColumna = (0..8).map { c ->
                val desde = if (c == 0) 1 else c * 10
                val hasta = if (c == 8) 90 else c * 10 + 9
                val cuantos = ocupadas.count { it[c] }
                azar.baraja((desde..hasta).toList()).take(cuantos).sorted().iterator()
            }
            val filas = ocupadas.map { fila ->
                fila.mapIndexed { c, ocupada -> if (ocupada) porColumna[c].next() else null }
            }
            return Carton(codigo, filas)
        }

        /**
         * Cartón de papel a partir de los números de cada fila. Null si no cuadra: han de ser tres
         * filas de cinco, sin repetir y, dentro de cada fila, cada número en una columna distinta.
         */
        fun dePapel(filas: List<List<Int>>): Carton? {
            if (filas.size != 3 || filas.any { !filaCorrecta(it) }) return null
            if (filas.flatten().toSet().size != 15) return null
            return Carton(null, filas.map { fila -> (0..8).map { c -> fila.firstOrNull { columnaDe(it) == c } } })
        }

        fun filaCorrecta(fila: List<Int>): Boolean =
            fila.size == 5 && fila.all { it in 1..90 } && fila.map(::columnaDe).toSet().size == 5

        private fun columnaDe(numero: Int) = if (numero == 90) 8 else numero / 10

        /** Seis columnas con dos números y tres con uno, hasta que cada fila tenga cinco. */
        private fun plantilla(azar: Azar): List<List<Boolean>> {
            while (true) {
                val conUno = azar.baraja((0..8).toList()).take(3).toSet()
                val columnas = (0..8).map { c ->
                    val elegida = azar.menorQue(3)
                    List(3) { f -> if (c in conUno) f == elegida else f != elegida }
                }
                val filas = List(3) { f -> columnas.map { it[f] } }
                if (filas.all { fila -> fila.count { it } == 5 }) return filas
            }
        }

        /** Crea [cuantos] cartones distintos. */
        fun crear(cuantos: Int, aleatorio: java.util.Random = java.security.SecureRandom()): List<Carton> {
            require(cuantos in 1..MAXIMO) { "Se pueden crear de 1 a $MAXIMO cartones" }
            val series = linkedSetOf<Int>()
            while (series.size < cuantos) series += aleatorio.nextInt(Codigo.SERIES)
            return series.map { desde(Codigo(it)) }
        }

        const val MAXIMO = 5
    }
}

/** Generador SplitMix64 propio, para que un código dé el mismo cartón en cualquier versión de Android. */
internal class Azar(semilla: Long) {
    private var estado = semilla

    private fun siguiente(): Long {
        estado += -0x61c8864680b583ebL
        var z = estado
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun menorQue(limite: Int): Int = ((siguiente() ushr 1) % limite).toInt()

    fun <T> baraja(lista: List<T>): List<T> {
        val r = lista.toMutableList()
        for (i in r.lastIndex downTo 1) {
            val j = menorQue(i + 1)
            val t = r[i]; r[i] = r[j]; r[j] = t
        }
        return r
    }
}

/** Seis cifras de serie más una de control (Damm), que detecta los errores al teclear. */
data class Codigo(val serie: Int) {
    init { require(serie in 0 until SERIES) }

    val cifras: String get() = serie.toString().padStart(6, '0').let { it + control(it) }

    override fun toString(): String = cifras.take(3) + "-" + cifras.drop(3)

    companion object {
        const val SERIES = 1_000_000
        const val LARGO = 7

        /** Devuelve null si el texto no es un código válido. */
        fun leer(texto: String): Codigo? {
            val c = texto.filter { it in '0'..'9' }
            if (c.length != LARGO || control(c) != 0) return null
            return Codigo(c.take(6).toInt())
        }

        private fun control(cifras: String): Int =
            cifras.fold(0) { acumulado, c -> TABLA[acumulado][c - '0'] - '0' }

        private val TABLA = arrayOf(
            "0317598642", "7092154863", "4206871359", "1750983426", "6123045978",
            "3674209581", "5869720134", "8945362017", "9438617205", "2581436790",
        )
    }
}
