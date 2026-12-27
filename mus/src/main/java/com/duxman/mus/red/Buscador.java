package com.duxman.mus.red;

import com.duxman.mus.mesa.Mesa;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Busca mesas abiertas en la wifi: escucha los anuncios y pregunta a los candidatos. */
public final class Buscador {
    public static final class Encontrada {
        public final String id, nombre;
        public final int libres;
        final InetSocketAddress donde;
        private final long vista = System.nanoTime();

        Encontrada(String id, String nombre, int libres, InetSocketAddress donde) {
            this.id = id;
            this.nombre = nombre;
            this.libres = libres;
            this.donde = donde;
        }
    }

    private static final long CADUCA = 6_000_000_000L;

    private final Enlace enlace;
    private final int puerto, puertoAnuncio;
    private final Map<String, Encontrada> mesas = new LinkedHashMap<String, Encontrada>();
    private volatile boolean activo = true;
    private volatile MulticastSocket oido;

    public Buscador(Enlace enlace) {
        this(enlace, Red.PUERTO, Red.PUERTO_ANUNCIO);
    }

    Buscador(Enlace enlace, int puerto, int puertoAnuncio) {
        this.enlace = enlace;
        this.puerto = puerto;
        this.puertoAnuncio = puertoAnuncio;
        Red.hilo("mus-escucha", () -> {
            while (activo) {
                escuchar();
                Red.dormir(300);
            }
        });
        Red.hilo("mus-pregunta", () -> {
            while (activo) {
                for (InetAddress d : this.enlace.candidatos()) {
                    preguntar(d);
                }
                Red.dormir(1500);
            }
        });
    }

    public List<Encontrada> mesas() {
        synchronized (mesas) {
            long ahora = System.nanoTime();
            for (Encontrada e : new ArrayList<Encontrada>(mesas.values())) {
                if (ahora - e.vista > CADUCA) {
                    mesas.remove(e.id);
                }
            }
            return new ArrayList<Encontrada>(mesas.values());
        }
    }

    public void parar() {
        activo = false;
        MulticastSocket s = oido;
        if (s != null) {
            Red.hilo("mus-cierre", s::close);
        }
    }

    /** Anuncio: identificador, sitios libres y nombre, separados por espacios. */
    private void apuntar(String anuncio, InetAddress d, int puertoTcp) {
        String[] p = anuncio.trim().split(" ", 3);
        if (p.length < 3 || p[0].length() > 40 || puertoTcp < 1 || puertoTcp > 65535 || !p[1].matches("[0-4]")) {
            return;
        }
        synchronized (mesas) {
            if (mesas.size() < 20 || mesas.containsKey(p[0])) {
                mesas.put(p[0], new Encontrada(p[0], Mesa.limpiar(p[2], 14), Integer.parseInt(p[1]), new InetSocketAddress(d, puertoTcp)));
            }
        }
    }

    private void escuchar() {
        try (MulticastSocket s = new MulticastSocket((SocketAddress) null)) {
            oido = s;
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(puertoAnuncio));
            enlace.atar(s);
            InetSocketAddress grupo = new InetSocketAddress(InetAddress.getByName(Red.GRUPO), puertoAnuncio);
            for (NetworkInterface red : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                try {
                    if (red.isUp() && red.supportsMulticast()) {
                        s.joinGroup(grupo, red);
                    }
                } catch (IOException e) {
                    // Esa interfaz no admite multicast: queda la difusión.
                }
            }
            s.setSoTimeout(1000);
            byte[] b = new byte[256];
            // Cada poco se vuelve a abrir, por si ha cambiado la wifi.
            for (long fin = System.nanoTime() + 12_000_000_000L; activo && System.nanoTime() < fin; ) {
                DatagramPacket p = new DatagramPacket(b, b.length);
                try {
                    s.receive(p);
                } catch (SocketTimeoutException e) {
                    continue;
                }
                String[] t = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8).split(" ", 3);
                if (t.length == 3 && t[0].equals(Red.SALUDO) && t[1].matches("\\d{1,5}")) {
                    apuntar(t[2], p.getAddress(), Integer.parseInt(t[1]));
                }
            }
        } catch (IOException | NullPointerException e) {
            // Sin red por ahora.
        } finally {
            oido = null;
        }
    }

    private void preguntar(InetAddress d) {
        try (Socket s = new Socket()) {
            enlace.atar(s, d);
            s.connect(new InetSocketAddress(d, puerto), 1200);
            s.setSoTimeout(1500);
            Red.escribir(s, "{\"t\":\"que\"}");
            BufferedInputStream e = new BufferedInputStream(s.getInputStream());
            // Antes puede llegar un latido.
            for (int i = 0; i < 3; i++) {
                String l = Red.leerLinea(e);
                if (l == null) {
                    return;
                }
                com.badlogic.gdx.utils.JsonValue m = Red.leer(l);
                if (m.getString("t").equals("mesa")) {
                    apuntar(m.getString("anuncio", ""), d, puerto);
                    return;
                }
            }
        } catch (IOException e) {
            // Ahí no hay mesa.
        }
    }
}
