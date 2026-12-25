package com.duxman.multijuego.escritorio;

import com.duxman.mus.red.Enlace;

import java.net.InetAddress;
import java.util.Collections;
import java.util.List;

/** Para probar el mus en red con dos ventanas en el mismo ordenador. */
final class EnlaceLocal extends Enlace {
    @Override
    public List<InetAddress> candidatos() {
        return Collections.singletonList(InetAddress.getLoopbackAddress());
    }
}
