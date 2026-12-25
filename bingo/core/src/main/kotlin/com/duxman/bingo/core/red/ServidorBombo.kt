package com.duxman.bingo.core.red

import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * Lado del bombo: se anuncia en la wifi y atiende a los jugadores.
 * Los avisos llegan desde hilos de red; quien los recibe debe pasarlos al suyo.
 */
class ServidorBombo(
    private val alRecibir: (conexion: Long, mensaje: DeJugador) -> Unit,
    private val alCerrar: (conexion: Long) -> Unit,
    private val puerto: Int = Red.PUERTO,
    private val puertoAnuncio: Int = Red.PUERTO_ANUNCIO,
) {
    private val conexiones = ConcurrentHashMap<Long, Socket>()
    private val siguiente = AtomicLong(1)
    // Un solo hilo de envío mantiene el orden de los mensajes.
    private val envios = Executors.newSingleThreadExecutor { r -> Thread(r, "bingo-envios").apply { isDaemon = true } }
    @Volatile private var activo = false
    private var servidor: ServerSocket? = null

    /** Puerto real en el que escucha. */
    val puertoAbierto: Int get() = servidor?.localPort ?: -1

    @Throws(IOException::class)
    fun arrancar() {
        val s = ServerSocket()
        s.reuseAddress = true
        try { s.bind(InetSocketAddress(puerto)) } catch (e: IOException) { s.close(); throw e }
        servidor = s
        activo = true
        thread(isDaemon = true, name = "bingo-entrada") {
            while (activo) {
                val socket = try { s.accept() } catch (_: IOException) { break }
                if (conexiones.size >= MAX_CONEXIONES) { socket.close(); continue }
                val id = siguiente.getAndIncrement()
                conexiones[id] = socket
                thread(isDaemon = true, name = "bingo-jugador-$id") { atender(id, socket) }
            }
        }
        thread(isDaemon = true, name = "bingo-anuncio") {
            while (activo) {
                anunciar(s.localPort)
                try { Thread.sleep(1_500) } catch (_: InterruptedException) { break }
            }
        }
    }

    private fun atender(id: Long, socket: Socket) {
        try {
            socket.soTimeout = Red.SILENCIO_MS
            socket.tcpNoDelay = true
            val entrada = socket.getInputStream().buffered()
            while (activo) {
                val linea = Red.leerLinea(entrada) ?: break
                val mensaje = Red.json.decodeFromString<DeJugador>(linea)
                if (mensaje !is DeJugador.Latido) alRecibir(id, mensaje)
            }
        } catch (_: IOException) {
        } catch (_: IllegalArgumentException) { // JSON que no es nuestro
        } finally {
            cerrar(id)
            if (activo) alCerrar(id)
        }
    }

    fun enviar(conexion: Long, mensaje: DeBombo) {
        val socket = conexiones[conexion] ?: return
        if (!activo) return
        envios.execute {
            try { Red.escribir(socket.getOutputStream(), mensaje) } catch (_: IOException) { cerrar(conexion) }
        }
    }

    private fun cerrar(id: Long) {
        try { conexiones.remove(id)?.close() } catch (_: IOException) {}
    }

    fun parar() {
        activo = false
        try { servidor?.close() } catch (_: IOException) {}
        conexiones.keys.forEach(::cerrar)
        envios.shutdownNow()
    }

    /** El punto de acceso del móvil es una interfaz más, así que se anuncia por todas. */
    private fun anunciar(puertoTcp: Int) {
        val datos = "${Red.SALUDO} $puertoTcp".toByteArray()
        val interfaces = try { NetworkInterface.getNetworkInterfaces()?.toList().orEmpty() } catch (_: IOException) { return }
        for (red in interfaces) {
            try {
                if (!red.isUp || red.isPointToPoint) continue
                for (dir in red.interfaceAddresses) {
                    val local = dir.address as? Inet4Address ?: continue
                    DatagramSocket(InetSocketAddress(local, 0)).use { s ->
                        s.broadcast = true
                        listOfNotNull(InetAddress.getByName(Red.GRUPO), dir.broadcast).forEach { destino ->
                            // Hay móviles que no dejan salir uno de los dos por el punto de acceso.
                            try { s.send(DatagramPacket(datos, datos.size, destino, puertoAnuncio)) } catch (_: IOException) {}
                        }
                    }
                }
            } catch (_: IOException) {
            }
        }
    }

    private companion object { const val MAX_CONEXIONES = 100 }
}
