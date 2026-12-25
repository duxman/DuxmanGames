package com.duxman.multijuego.android;

import android.app.Activity;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.RouteInfo;
import android.net.wifi.WifiManager;
import android.view.WindowManager;

import com.duxman.mus.red.Enlace;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.Socket;
import java.util.Collections;
import java.util.List;

/** Lleva el mus por la wifi aunque no tenga internet y el móvil prefiera los datos, como hace el bingo. */
final class EnlaceWifi extends Enlace {
    private final Activity pantalla;
    private final ConnectivityManager redes;
    // Sin este permiso, muchos móviles descartan los anuncios multicast para ahorrar batería.
    private final WifiManager.MulticastLock multicast;
    private ConnectivityManager.NetworkCallback aviso;
    private volatile Network wifi;
    private volatile InetAddress puerta;

    EnlaceWifi(Activity pantalla) {
        this.pantalla = pantalla;
        redes = pantalla.getSystemService(ConnectivityManager.class);
        multicast = pantalla.getApplicationContext().getSystemService(WifiManager.class).createMulticastLock("mus");
        multicast.setReferenceCounted(false);
    }

    @Override
    public void empezar() {
        multicast.acquire();
        aviso = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network red) {
                wifi = red;
            }

            @Override
            public void onLinkPropertiesChanged(Network red, LinkProperties lp) {
                wifi = red;
                InetAddress nueva = null;
                for (RouteInfo r : lp.getRoutes()) {
                    if (r.isDefaultRoute() && r.getGateway() instanceof Inet4Address) {
                        nueva = r.getGateway();
                    }
                }
                puerta = nueva;
            }

            @Override
            public void onLost(Network red) {
                if (red.equals(wifi)) {
                    wifi = null;
                    puerta = null;
                }
            }
        };
        redes.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), aviso);
        encendida(true);
    }

    @Override
    public void acabar() {
        if (aviso != null) {
            redes.unregisterNetworkCallback(aviso);
            aviso = null;
        }
        multicast.release();
        wifi = null;
        puerta = null;
        encendida(false);
    }

    /** Si se apagara la pantalla mientras juegan otros, se cortaría la conexión. */
    private void encendida(final boolean si) {
        pantalla.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (si) {
                    pantalla.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                } else {
                    pantalla.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            }
        });
    }

    @Override
    public void atar(Socket s, InetAddress destino) {
        Network red = wifi;
        if (red != null && !destino.isLoopbackAddress()) {
            try {
                red.bindSocket(s);
            } catch (IOException e) {
                // Se prueba por el camino normal.
            }
        }
    }

    @Override
    public void atar(DatagramSocket s) {
        Network red = wifi;
        if (red != null) {
            try {
                red.bindSocket(s);
            } catch (IOException e) {
                // Se prueba por el camino normal.
            }
        }
    }

    /** El móvil que comparte la wifi es la puerta de enlace. */
    @Override
    public List<InetAddress> candidatos() {
        InetAddress p = puerta;
        return p == null ? Collections.<InetAddress>emptyList() : Collections.singletonList(p);
    }
}
