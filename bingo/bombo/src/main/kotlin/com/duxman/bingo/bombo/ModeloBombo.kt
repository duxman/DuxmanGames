package com.duxman.bingo.bombo

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.duxman.bingo.core.Contador
import com.duxman.bingo.core.Jugador
import com.duxman.bingo.core.Motes
import com.duxman.bingo.core.Partida
import com.duxman.bingo.core.nombres
import com.duxman.bingo.core.red.DeBombo
import com.duxman.bingo.core.red.DeJugador
import com.duxman.bingo.core.red.ServidorBombo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.IOException

class ModeloBombo(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("bingo", 0)
    private val json = Json { ignoreUnknownKeys = true }
    private val principal = Handler(Looper.getMainLooper())
    private val sonido = Sonido(app)

    var partida by mutableStateOf(leer("partida") ?: Partida(System.currentTimeMillis()))
        private set
    val anteriores = mutableStateListOf<Partida>().apply { addAll(leer<List<Partida>>("anteriores").orEmpty()) }
    val contador: Contador get() = Contador.de(anteriores + partida)

    var voz by mutableStateOf(prefs.getBoolean("voz", true)); private set
    var motes by mutableStateOf(prefs.getBoolean("motes", true)); private set
    var efectos by mutableStateOf(prefs.getBoolean("efectos", true)); private set
    var pausa by mutableStateOf(prefs.getInt("pausa", 5)); private set

    /** El bombo está dando vueltas y la bola aún no ha salido. */
    var girando by mutableStateOf(false); private set
    var automatico by mutableStateOf(false); private set
    private var giro: Job? = null

    /** Jugadores conectados ahora mismo: conexión -> presentación. */
    val conectados = mutableStateMapOf<Long, DeJugador.Hola>()
    var errorRed by mutableStateOf(false); private set
    private var servidor: ServidorBombo? = null

    init { abrirRed() }

    private inline fun <reified T> leer(clave: String): T? =
        prefs.getString(clave, null)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private fun cambiar(nueva: Partida) {
        if (nueva == partida) return
        partida = nueva
        prefs.edit { putString("partida", json.encodeToString(nueva)) }
        difundir()
    }

    // --- Bolas ---

    fun sacar() {
        if (girando || !partida.puedeSacar) return
        giro = viewModelScope.launch { sacarUna() }
    }

    private suspend fun sacarUna() {
        try {
            girando = true
            val inicio = partida.inicio
            sonido.callar()
            if (efectos) sonido.giro()
            delay(if (efectos) GIRO_MS else 350)
            // Alguien pudo cantar mientras giraba: entonces no sale bola.
            if (!partida.puedeSacar || partida.inicio != inicio) return
            cambiar(partida.sacarBola())
        } finally {
            girando = false
        }
        val bola = partida.ultimaBola ?: return
        if (efectos) { sonido.salida(); delay(450) }
        if (voz) sonido.decir(bola, if (motes) Motes.de(bola) else null)
    }

    fun ponerAutomatico(si: Boolean) {
        automatico = si
        if (!si) return // la bola que esté girando termina de salir
        val anterior = giro
        giro = viewModelScope.launch {
            anterior?.join()
            while (automatico && partida.puedeSacar) {
                sacarUna()
                // La voz puede tardar más que la pausa elegida: espera a que acabe.
                delay(pausa * 1000L)
                while (sonido.hablando) delay(200)
            }
            automatico = false
        }
    }

    // --- Premios ---

    fun apuntar(g: com.duxman.bingo.core.Ganador) { automatico = false; cambiar(partida.apuntar(g)) }
    fun quitarAspirante(i: Int) = cambiar(partida.quitarAspirante(i))
    fun repartir() { if (partida.aspirantes.isNotEmpty()) { cambiar(partida.repartir()); if (efectos) sonido.premio() } }
    fun deshacerReparto() = cambiar(partida.deshacerReparto())

    // --- Ajustes ---

    fun ponerDinero(precio: Long = partida.precioCarton, aparte: Int = partida.cartonesAparte, linea: Int = partida.porcentajeLinea) {
        if (partida.dineroEditable) cambiar(partida.copy(precioCarton = precio, cartonesAparte = aparte, porcentajeLinea = linea))
    }
    fun ponerVoz(v: Boolean) { voz = v; if (!v) sonido.callar(); prefs.edit { putBoolean("voz", v) } }
    fun ponerMotes(v: Boolean) { motes = v; prefs.edit { putBoolean("motes", v) } }
    fun ponerEfectos(v: Boolean) { efectos = v; prefs.edit { putBoolean("efectos", v) } }
    fun ponerPausa(v: Int) { pausa = v; prefs.edit { putInt("pausa", v) } }

    fun nuevaPartida() {
        automatico = false
        giro?.cancel()
        if (partida.repartos.isNotEmpty()) {
            anteriores.add(0, partida)
            prefs.edit { putString("anteriores", json.encodeToString(anteriores.toList())) }
        }
        val limpia = Partida(System.currentTimeMillis(), partida.precioCarton, porcentajeLinea = partida.porcentajeLinea)
        cambiar(conectados.values.filter { it.claves.isNotEmpty() }.fold(limpia) { p, h -> p.inscribir(h.jugador()) })
    }

    fun borrarHistorial() {
        anteriores.clear()
        prefs.edit { remove("anteriores") }
    }

    // --- Wifi ---

    fun abrirRed() {
        if (servidor != null) return
        val s = ServidorBombo(
            alRecibir = { c, m -> principal.post { recibir(c, m) } },
            alCerrar = { c -> principal.post { conectados.remove(c) } },
        )
        // Android no deja abrir la red en el hilo de la pantalla.
        kotlin.concurrent.thread {
            val bien = try { s.arrancar(); true } catch (_: IOException) { false }
            principal.post { errorRed = !bien; if (!bien) servidor = null }
        }
        servidor = s
    }

    private fun DeJugador.Hola.jugador() = Jugador(id, nombre.trim().take(24).ifEmpty { "Sin nombre" }, claves)

    fun estaConectado(id: String) = conectados.values.any { it.id == id }

    /** Registra un cartón de quien juega sin móvil. Devuelve false si no se puede. */
    fun registrar(nombre: String, clave: String): Boolean {
        val antes = partida
        cambiar(partida.inscribir(Jugador(SIN_MOVIL + java.util.UUID.randomUUID(), nombre, listOf(clave))))
        return partida != antes
    }

    fun quitarJugador(id: String) = cambiar(partida.quitarJugador(id))

    private fun recibir(conexion: Long, m: DeJugador) {
        when (m) {
            is DeJugador.Hola -> {
                conectados[conexion] = m
                val antes = partida
                cambiar(if (m.claves.isEmpty()) partida.quitarJugador(m.id) else partida.inscribir(m.jugador()))
                if (partida == antes) servidor?.enviar(conexion, estadoPara(m.id))
            }
            is DeJugador.Canto -> {
                val id = conectados[conexion]?.id ?: return
                val antes = partida.aspirantes
                if (m.premio == partida.enJuego) cambiar(partida.cantar(id))
                val claves = partida.jugadores.firstOrNull { it.id == id }?.claves.orEmpty()
                val bien = partida.aspirantes.any { it.clave in claves }
                if (bien) {
                    automatico = false
                    if (partida.aspirantes != antes && efectos) sonido.premio()
                }
                servidor?.enviar(conexion, DeBombo.Respuesta(m.premio, bien))
            }
            DeJugador.Latido -> Unit
        }
    }

    private fun difundir() = conectados.forEach { (c, h) -> servidor?.enviar(c, estadoPara(h.id)) }

    private fun estadoPara(id: String) = partida.run {
        DeBombo.Estado(
            partida = inicio, bolas = bolas, enJuego = enJuego,
            importeLinea = importeLinea, importeBingo = importeBingo, precioCarton = precioCarton,
            misClaves = jugadores.firstOrNull { it.id == id }?.claves.orEmpty(),
            cantando = aspirantes.map { it.nombre }.distinct(),
            repartos = repartos.map { r -> DeBombo.Resumen(r.premio, r.ganadores.nombres(), r.porGanador) },
        )
    }

    init {
        // El latido evita que el jugador dé la conexión por perdida entre bola y bola.
        viewModelScope.launch { while (true) { delay(com.duxman.bingo.core.red.Red.LATIDO_MS); difundir() } }
    }

    override fun onCleared() { servidor?.parar(); sonido.cerrar() }

    companion object { const val GIRO_MS = 1_800L
        const val SIN_MOVIL = "sin-movil-" }
}
