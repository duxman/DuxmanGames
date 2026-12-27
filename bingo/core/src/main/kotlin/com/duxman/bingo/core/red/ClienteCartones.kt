package com.duxman.bingo.core.red

import java.io.IOException
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Por dónde se llega al bombo. En Android hay que atar los sockets a la wifi: el punto de acceso
 * puede no tener internet y el sistema mandaría el tráfico por los datos móviles.
 */
interface Camino {
    fun atar(socket: Socket, destino: InetAddress) {}
    fun atar(socket: java.net.DatagramSocket) {}
    /** Direcciones que probar sin esperar anuncio. La puerta de enlace es el móvil que comparte la wifi. */
    fun candidatos(): List<InetAddress> = emptyList()
}

/** Lado de los cartones: busca el bombo, se conecta y se vuelve a conectar si se corta. */
class ClienteCartones(
    private val camino: Camino,
    private val alRecibir: (DeBombo) -> Unit,
    private val alConectar: (Boolean) -> Unit,
    private val puerto: Int = Red.PUERTO,
    private val puertoAnuncio: Int = Red.PUERTO_ANUNCIO,
) {
    @Volatile private var activo = false
    @Volatile private var hola: DeJugador.Hola? = null
    @Volatile private var socket: Socket? = null
    /** Cola de la conexión actual. Cada conexión estrena la suya para que el hilo de la anterior no le quite mensajes. */
    @Volatile private var cola: LinkedBlockingQueue<DeJugador>? = null

    fun arrancar(presentacion: DeJugador.Hola) {
        hola = presentacion
        activo = true
        thread(isDaemon = true, name = "bingo-cliente") {
            while (activo) {
                val destino = buscar()
                if (destino != null) try { conversar(destino) } catch (_: IOException) {}
                if (activo) try { Thread.sleep(700) } catch (_: InterruptedException) { break }
            }
        }
    }

    fun presentar(presentacion: DeJugador.Hola) {
        hola = presentacion
        cola?.add(presentacion)
    }

    fun cantar(premio: com.duxman.bingo.core.Premio) {
        cola?.add(DeJugador.Canto(premio))
    }

    fun parar() {
        activo = false
        try { socket?.close() } catch (_: IOException) {}
    }

    private fun buscar(): Socket? {
        for (d in camino.candidatos()) conectar(InetSocketAddress(d, puerto))?.let { return it }
        if (!activo) return null
        return escucharAnuncio()?.let { conectar(it) }
    }

    private fun conectar(destino: InetSocketAddress): Socket? {
        val s = Socket()
        return try {
            camino.atar(s, destino.address)
            s.connect(destino, 1_500)
            s
        } catch (_: IOException) {
            s.close(); null
        }
    }

    private fun escucharAnuncio(): InetSocketAddress? = try {
        MulticastSocket(null as java.net.SocketAddress?).use { s ->
            s.reuseAddress = true
            s.bind(InetSocketAddress(puertoAnuncio))
            camino.atar(s)
            val grupo = InetSocketAddress(InetAddress.getByName(Red.GRUPO), puertoAnuncio)
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().forEach { red ->
                try { if (red.isUp && red.supportsMulticast()) s.joinGroup(grupo, red) } catch (_: IOException) {}
            }
            s.soTimeout = 2_500
            val p = DatagramPacket(ByteArray(64), 64)
            s.receive(p)
            val partes = String(p.data, 0, p.length).trim().split(' ')
            val puertoTcp = partes.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..65535 }
            if (partes[0] == Red.SALUDO && puertoTcp != null) InetSocketAddress(p.address, puertoTcp) else null
        }
    } catch (_: IOException) {
        null
    }

    private fun conversar(s: Socket) {
        var avisado = false
        try {
            s.soTimeout = Red.SILENCIO_MS
            s.tcpNoDelay = true
            val pendientes = LinkedBlockingQueue<DeJugador>()
            socket = s
            if (!activo) return
            cola = pendientes
            hola?.let { pendientes.add(it) }
            thread(isDaemon = true, name = "bingo-cliente-envios") {
                try {
                    while (activo && !s.isClosed) {
                        val m = pendientes.poll(Red.LATIDO_MS, TimeUnit.MILLISECONDS)
                        if (!s.isClosed) Red.escribir<DeJugador>(s.getOutputStream(), m ?: DeJugador.Latido)
                    }
                } catch (_: IOException) {
                    try { s.close() } catch (_: IOException) {}
                }
            }
            val entrada = s.getInputStream().buffered()
            while (activo) {
                val linea = Red.leerLinea(entrada) ?: break
                val mensaje = try { Red.json.decodeFromString<DeBombo>(linea) } catch (_: IllegalArgumentException) { break }
                if (!avisado) { avisado = true; alConectar(true) }
                alRecibir(mensaje)
            }
        } finally {
            socket = null
            cola = null
            try { s.close() } catch (_: IOException) {}
            if (avisado) alConectar(false)
        }
    }
}
