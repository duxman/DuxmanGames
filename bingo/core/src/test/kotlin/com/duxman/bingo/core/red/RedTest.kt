package com.duxman.bingo.core.red

import com.duxman.bingo.core.Premio
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit.SECONDS

class RedTest {
    private val recibido = LinkedBlockingQueue<Pair<Long, DeJugador>>()
    private val cerradas = LinkedBlockingQueue<Long>()
    private val mensajes = LinkedBlockingQueue<DeBombo>()
    private val conexion = LinkedBlockingQueue<Boolean>()
    private val hola = DeJugador.Hola("id", "Añ😀a", listOf("1", "2"))
    private val estado = DeBombo.Estado(1, listOf(4, 90), Premio.LINEA, 1, 2, 3, listOf("1", "2"))
    private var servidor = nuevoServidor(0)
    private var cliente: ClienteCartones? = null

    private fun nuevoServidor(puerto: Int) =
        ServidorBombo({ c, m -> recibido += c to m }, { cerradas += it }, puerto, ANUNCIO).also { it.arrancar() }

    private fun nuevoCliente(directo: Boolean, puerto: Int = servidor.puertoAbierto) {
        val camino = object : Camino {
            override fun candidatos() = if (directo) listOf(InetAddress.getLoopbackAddress()) else emptyList()
        }
        cliente = ClienteCartones(camino, { mensajes += it }, { conexion += it }, puerto, ANUNCIO).also { it.arrancar(hola) }
    }

    @After fun cerrar() { cliente?.parar(); servidor.parar() }

    @Test fun `conversan por la puerta de enlace`() {
        nuevoCliente(directo = true)
        val (id, m) = recibido.poll(5, SECONDS)!!
        assertEquals(hola, m)
        servidor.enviar(id, estado)
        assertEquals(estado, mensajes.poll(5, SECONDS))
        assertEquals(true, conexion.poll(5, SECONDS))
        cliente!!.cantar(Premio.LINEA)
        assertEquals(DeJugador.Canto(Premio.LINEA), recibido.poll(5, SECONDS)!!.second)
        servidor.enviar(id, DeBombo.Respuesta(Premio.LINEA, false))
        assertEquals(DeBombo.Respuesta(Premio.LINEA, false), mensajes.poll(5, SECONDS))
    }

    @Test fun `el anuncio basta para encontrar el bombo`() {
        nuevoCliente(directo = false, puerto = 1)
        assertEquals(hola, recibido.poll(10, SECONDS)?.second)
    }

    @Test fun `se reconecta si el bombo se reinicia`() {
        nuevoCliente(directo = true)
        val puerto = servidor.puertoAbierto
        servidor.enviar(recibido.poll(5, SECONDS)!!.first, estado)
        assertEquals(true, conexion.poll(5, SECONDS))
        servidor.parar()
        assertEquals(false, conexion.poll(5, SECONDS))
        servidor = nuevoServidor(puerto)
        assertEquals(hola, recibido.poll(15, SECONDS)?.second)
    }

    @Test fun `la basura cierra solo esa conexion`() {
        Socket(InetAddress.getLoopbackAddress(), servidor.puertoAbierto).use {
            it.getOutputStream().write("GET / HTTP/1.1\n".toByteArray())
            assertNotNull(cerradas.poll(5, SECONDS))
        }
        nuevoCliente(directo = true)
        assertNotNull(recibido.poll(5, SECONDS))
    }

    private companion object { const val ANUNCIO = 45999 }
}
