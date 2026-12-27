package com.duxman.bingo.core.red

import com.duxman.bingo.core.Premio
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Cómo hablan las dos apps por la wifi.
 *
 * - Búsqueda: el bombo se anuncia por UDP, en multicast y en difusión, con "BINGO90 <puerto>".
 * - Juego: una conexión TCP por jugador, con un mensaje JSON por línea.
 */
object Red {
    const val PUERTO = 45790
    const val PUERTO_ANUNCIO = 45791
    const val GRUPO = "239.255.77.90"
    const val SALUDO = "BINGO90"
    const val LATIDO_MS = 3_000L
    /** Sin noticias durante este tiempo, la conexión se da por perdida. */
    const val SILENCIO_MS = 10_000
    internal const val LINEA_MAXIMA = 16_384

    internal val json = Json { ignoreUnknownKeys = true }

    internal inline fun <reified T> escribir(salida: OutputStream, mensaje: T) {
        val bytes = (json.encodeToString(mensaje) + "\n").toByteArray()
        synchronized(salida) { salida.write(bytes); salida.flush() }
    }

    /** Lee una línea con tope de tamaño. Null al cerrarse la conexión. */
    internal fun leerLinea(entrada: InputStream): String? {
        val b = java.io.ByteArrayOutputStream()
        while (true) {
            val c = entrada.read()
            if (c < 0) return null
            if (c == '\n'.code) return b.toString("UTF-8")
            if (b.size() >= LINEA_MAXIMA) throw IOException("Mensaje demasiado largo")
            b.write(c)
        }
    }
}

@Serializable
sealed interface DeJugador {
    /** Me presento, o he cambiado de nombre o de cartones. */
    @Serializable @SerialName("hola")
    data class Hola(val id: String, val nombre: String, val claves: List<String>) : DeJugador

    @Serializable @SerialName("canto")
    data class Canto(val premio: Premio) : DeJugador

    @Serializable @SerialName("latido")
    data object Latido : DeJugador
}

@Serializable
sealed interface DeBombo {
    @Serializable @SerialName("estado")
    data class Estado(
        val partida: Long,
        val bolas: List<Int>,
        val enJuego: Premio?,
        val importeLinea: Long,
        val importeBingo: Long,
        val precioCarton: Long,
        /** Cartones de este jugador que juegan la partida. Vacío si no está inscrito. */
        val misClaves: List<String>,
        /** Alguien ha cantado y se está repartiendo el premio. */
        val cantando: List<String> = emptyList(),
        val repartos: List<Resumen> = emptyList(),
    ) : DeBombo

    @Serializable
    data class Resumen(val premio: Premio, val nombres: List<String>, val porGanador: Long)

    @Serializable @SerialName("respuesta")
    data class Respuesta(val premio: Premio, val correcto: Boolean) : DeBombo
}
