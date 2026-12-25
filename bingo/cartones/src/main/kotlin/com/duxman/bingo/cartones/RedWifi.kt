package com.duxman.bingo.cartones

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import com.duxman.bingo.core.red.Camino
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.Socket

/** Lleva el juego por la wifi aunque no tenga internet y el móvil prefiera los datos. */
class RedWifi(contexto: Context) : Camino {
    private val redes = contexto.getSystemService(ConnectivityManager::class.java)
    // Sin este permiso, muchos móviles descartan los anuncios multicast para ahorrar batería.
    private val multicast = contexto.applicationContext.getSystemService(WifiManager::class.java)
        .createMulticastLock("bingo").apply { setReferenceCounted(false) }

    @Volatile private var wifi: Network? = null
    @Volatile private var puerta: InetAddress? = null

    private val aviso = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { wifi = network }
        override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) {
            wifi = network
            puerta = lp.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway
        }
        override fun onLost(network: Network) { if (network == wifi) { wifi = null; puerta = null } }
    }

    fun empezar() {
        multicast.acquire()
        val wifi = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        redes.registerNetworkCallback(wifi, aviso)
    }

    fun acabar() {
        redes.unregisterNetworkCallback(aviso)
        multicast.release()
        wifi = null
        puerta = null
    }

    override fun atar(socket: Socket, destino: InetAddress) { if (!destino.isLoopbackAddress) wifi?.bindSocket(socket) }
    override fun atar(socket: DatagramSocket) { wifi?.bindSocket(socket) }

    /** El móvil que comparte la wifi es la puerta de enlace; el propio móvil también puede llevar el bombo. */
    override fun candidatos() = listOfNotNull(puerta, InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
}
