package com.duxman.bingo.core

import kotlinx.serialization.Serializable

@Serializable
enum class Premio { LINEA, BINGO }

@Serializable
data class Ganador(
    val nombre: String,
    /** [Carton.clave] del cartón premiado. */
    val clave: String,
)

/** "Ana (2 cartones), Beto": cada persona sale una vez aunque gane con varios. */
fun List<Ganador>.nombres(): List<String> =
    groupingBy { it.nombre }.eachCount().map { (n, veces) -> if (veces == 1) n else "$n ($veces cartones)" }

/** Alguien con cartones registrados, desde la app Cartones o apuntado en el bombo. */
@Serializable
data class Jugador(val id: String, val nombre: String, val claves: List<String>)

/** Un premio ya repartido. Todos los importes van en céntimos. */
@Serializable
data class Reparto(
    val premio: Premio,
    val importe: Long,
    val ganadores: List<Ganador>,
    val bolasSacadas: Int,
) {
    val porGanador: Long get() = importe / ganadores.size
    /** Céntimos que no se pueden dividir a partes iguales. */
    val sobrante: Long get() = importe % ganadores.size
}

@Serializable
data class Partida(
    val inicio: Long,
    val precioCarton: Long = 100,
    /** Cartones cobrados y sin registrar. */
    val cartonesAparte: Int = 0,
    val jugadores: List<Jugador> = emptyList(),
    val porcentajeLinea: Int = 50,
    val bolas: List<Int> = emptyList(),
    val aspirantes: List<Ganador> = emptyList(),
    val repartos: List<Reparto> = emptyList(),
) {
    val cartonesVendidos: Int get() = cartonesAparte + jugadores.sumOf { it.claves.size }
    val bote: Long get() = precioCarton * cartonesVendidos
    val importeLinea: Long get() = bote * porcentajeLinea / 100
    /** El bingo se lleva el resto del bote y los céntimos sueltos de la línea. */
    val importeBingo: Long get() = bote - importeLinea + (repartoDe(Premio.LINEA)?.sobrante ?: 0)

    fun importeDe(premio: Premio) = if (premio == Premio.LINEA) importeLinea else importeBingo
    fun repartoDe(premio: Premio) = repartos.firstOrNull { it.premio == premio }

    /** Premio que está en juego, o null si la partida ha terminado. */
    val enJuego: Premio? get() = Premio.entries.firstOrNull { repartoDe(it) == null }
    val terminada: Boolean get() = enJuego == null
    val ultimaBola: Int? get() = bolas.lastOrNull()

    /** No se saca otra bola con ganadores apuntados y el premio sin repartir. */
    val puedeSacar: Boolean get() = !terminada && aspirantes.isEmpty() && bolas.size < BOLAS
    /** El dinero no se puede tocar una vez repartido un premio. */
    val dineroEditable: Boolean get() = repartos.isEmpty()

    fun sacarBola(aleatorio: java.util.Random = java.security.SecureRandom()): Partida {
        if (!puedeSacar) return this
        val quedan = (1..BOLAS) - bolas.toSet()
        return copy(bolas = bolas + quedan[aleatorio.nextInt(quedan.size)])
    }

    /** Número de bolas con el que el cartón completó el premio en juego, o null si no lo tiene. */
    fun comprobar(carton: Carton): Int? = when (enJuego) {
        Premio.LINEA -> carton.bolaDeLinea(bolas)
        Premio.BINGO -> carton.bolaDeBingo(bolas)
        null -> null
    }

    fun apuntar(ganador: Ganador): Partida {
        if (terminada || bolas.isEmpty()) return this
        if (aspirantes.any { it.clave == ganador.clave }) return this
        val carton = Carton.deClave(ganador.clave) ?: return this
        if (comprobar(carton) == null) return this
        return copy(aspirantes = aspirantes + ganador)
    }

    /**
     * Registra los cartones de un jugador en esta partida. Solo hasta la primera bola: así nadie
     * puede buscarse un cartón a medida de los números que ya han salido.
     */
    fun inscribir(jugador: Jugador): Partida {
        if (bolas.isNotEmpty() || jugador.claves.size !in 1..Carton.MAXIMO) return this
        if (jugador.claves.any { Carton.deClave(it)?.clave != it }) return this
        if (jugador.claves.toSet().size != jugador.claves.size) return this
        val otros = jugadores.filter { it.id != jugador.id }
        if (otros.any { o -> o.claves.any { it in jugador.claves } }) return this
        val i = jugadores.indexOfFirst { it.id == jugador.id }
        return copy(
            jugadores = if (i < 0) jugadores + jugador else jugadores.toMutableList().also { it[i] = jugador },
        )
    }

    fun quitarJugador(id: String): Partida =
        if (bolas.isNotEmpty()) this else copy(jugadores = jugadores.filter { it.id != id })

    fun jugadorDe(clave: String): Jugador? = jugadores.firstOrNull { clave in it.claves }

    /** Un jugador canta el premio en juego: se apuntan todos sus cartones que lo tengan. */
    fun cantar(id: String): Partida {
        val jugador = jugadores.firstOrNull { it.id == id } ?: return this
        return jugador.claves.fold(this) { p, clave -> p.apuntar(Ganador(jugador.nombre, clave)) }
    }

    fun quitarAspirante(posicion: Int) = copy(aspirantes = aspirantes.filterIndexed { i, _ -> i != posicion })

    fun repartir(): Partida {
        val premio = enJuego ?: return this
        if (aspirantes.isEmpty()) return this
        return copy(
            repartos = repartos + Reparto(premio, importeDe(premio), aspirantes, bolas.size),
            aspirantes = emptyList(),
        )
    }

    /** El último reparto se puede corregir mientras no salga otra bola. */
    val puedeDeshacerReparto: Boolean
        get() = aspirantes.isEmpty() && repartos.lastOrNull()?.bolasSacadas == bolas.size

    fun deshacerReparto(): Partida =
        if (!puedeDeshacerReparto) this
        else copy(repartos = repartos.dropLast(1), aspirantes = repartos.last().ganadores)

    companion object { const val BOLAS = 90 }
}

/** Suma de todos los premios dados. */
data class Contador(val partidas: Int, val lineas: Int, val bingos: Int, val repartido: Long) {
    companion object {
        fun de(partidas: List<Partida>): Contador {
            val r = partidas.flatMap { it.repartos }
            return Contador(
                partidas = partidas.count { it.terminada },
                lineas = r.filter { it.premio == Premio.LINEA }.sumOf { it.ganadores.size },
                bingos = r.filter { it.premio == Premio.BINGO }.sumOf { it.ganadores.size },
                repartido = r.sumOf { it.porGanador * it.ganadores.size },
            )
        }
    }
}
