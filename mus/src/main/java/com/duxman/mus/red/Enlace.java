package com.duxman.mus.red;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;
import java.util.Collections;
import java.util.List;

/**
 * Cómo se usa la wifi. En Android hay que atar las conexiones a ella: puede no tener internet y el sistema
 * las mandaría por los datos móviles.
 */
public class Enlace {
    /** Se va a jugar en red. */
    public void empezar() {
    }

    public void acabar() {
    }

    public void atar(Socket s, InetAddress destino) {
    }

    public void atar(DatagramSocket s) {
    }

    /** Direcciones en las que preguntar aunque no llegue ningún anuncio, como el móvil que comparte la wifi. */
    public List<InetAddress> candidatos() {
        return Collections.emptyList();
    }
}
