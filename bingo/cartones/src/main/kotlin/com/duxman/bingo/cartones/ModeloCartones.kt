package com.duxman.bingo.cartones

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import com.duxman.bingo.core.Carton
import com.duxman.bingo.core.red.ClienteCartones
import com.duxman.bingo.core.red.DeBombo
import com.duxman.bingo.core.red.DeJugador
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class Guardado(
    val id: String = UUID.randomUUID().toString(),
    val nombre: String = "",
    val claves: List<String> = emptyList(),
    val tachados: Map<String, Set<Int>> = emptyMap(),
    val porWifi: Boolean = false,
    val marcarSolo: Boolean = true,
    /** Partida a la que corresponden las marcas. */
    val partida: Long = 0,
)

class ModeloCartones(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("cartones", 0)
    private val json = Json { ignoreUnknownKeys = true }
    private val principal = Handler(Looper.getMainLooper())
    private val red = RedWifi(app)
    private var cliente: ClienteCartones? = null

    var datos by mutableStateOf(
        prefs.getString("datos", null)?.let { runCatching { json.decodeFromString<Guardado>(it) }.getOrNull() } ?: Guardado(),
    )
        private set
    var estado by mutableStateOf<DeBombo.Estado?>(null); private set
    /** Contestación del bombo al último premio cantado. */
    var respuesta by mutableStateOf<DeBombo.Respuesta?>(null)
    private var visible = false

    init { guardar(datos) }

    val cartones: List<Carton> get() = datos.claves.mapNotNull(Carton::deClave)
    val inscrito: Boolean get() = estado?.misClaves?.isNotEmpty() == true
    /** Con la partida en marcha los cartones quedan fijos: son los que están pagados. */
    val editable: Boolean get() = estado?.let { !inscrito || it.bolas.isEmpty() || it.enJuego == null } ?: true

    fun marcados(c: Carton): Set<Int> {
        val salidas = estado?.takeIf { datos.marcarSolo && c.clave in it.misClaves }?.bolas.orEmpty()
        return datos.tachados[c.clave].orEmpty() + salidas.filter { it in c.numeros }
    }

    private fun guardar(nuevo: Guardado) {
        val presentar = nuevo.nombre != datos.nombre || nuevo.claves != datos.claves
        datos = nuevo
        prefs.edit { putString("datos", json.encodeToString(nuevo)) }
        if (presentar) cliente?.presentar(hola())
    }

    private fun hola() = DeJugador.Hola(datos.id, datos.nombre, datos.claves)

    fun ponerNombre(n: String) = guardar(datos.copy(nombre = n.take(24)))
    fun ponerMarcarSolo(v: Boolean) = guardar(datos.copy(marcarSolo = v))
    fun crear(cuantos: Int) { if (editable) guardar(datos.copy(claves = Carton.crear(cuantos).map { it.clave }, tachados = emptyMap())) }
    fun anadir(c: Carton) {
        if (editable && datos.claves.size < Carton.MAXIMO && c.clave !in datos.claves) guardar(datos.copy(claves = datos.claves + c.clave))
    }
    fun quitar(c: Carton) { if (editable) guardar(datos.copy(claves = datos.claves - c.clave, tachados = datos.tachados - c.clave)) }
    fun borrarMarcas() = guardar(datos.copy(tachados = emptyMap()))
    fun tocar(c: Carton, n: Int) {
        val antes = datos.tachados[c.clave].orEmpty()
        guardar(datos.copy(tachados = datos.tachados + (c.clave to if (n in antes) antes - n else antes + n)))
    }

    fun cantar() { estado?.enJuego?.let { cliente?.cantar(it) } }

    fun ponerWifi(v: Boolean) { guardar(datos.copy(porWifi = v)); ajustarRed() }
    fun alVerse(v: Boolean) { visible = v; ajustarRed() }

    private fun ajustarRed() {
        val hace = visible && datos.porWifi
        if (hace && cliente == null) {
            red.empezar()
            lateinit var este: ClienteCartones
            fun siSigue(hacer: () -> Unit) = principal.post { if (cliente === este) hacer() }
            este = ClienteCartones(
                camino = red,
                alRecibir = { m -> siSigue { recibir(m) } },
                alConectar = { si -> siSigue { if (!si) estado = null } },
            )
            cliente = este
            este.arrancar(hola())
        } else if (!hace) cliente?.let {
            cliente = null
            estado = null
            red.acabar()
            // Android no deja cerrar la conexión en el hilo de la pantalla.
            kotlin.concurrent.thread { it.parar() }
        }
    }

    private fun recibir(m: DeBombo) {
        when (m) {
            is DeBombo.Estado -> {
                if (m.partida != datos.partida) {
                    guardar(datos.copy(partida = m.partida, tachados = emptyMap()))
                    respuesta = null
                }
                estado = m
            }
            is DeBombo.Respuesta -> respuesta = m
        }
    }

    override fun onCleared() = alVerse(false)
}
