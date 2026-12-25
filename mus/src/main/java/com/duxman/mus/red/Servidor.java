package com.duxman.mus.red;

import com.badlogic.gdx.utils.JsonValue;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

/** Anuncia la mesa y atiende a los invitados. Lo que llega se queda en una cola que se vacía desde el hilo del juego. */
final class Servidor {
    static final class Aviso {
        final int conexion;
        /** Null si se ha cerrado la conexión. */
        final JsonValue mensaje;

        Aviso(int conexion, JsonValue mensaje) {
            this.conexion = conexion;
            this.mensaje = mensaje;
        }
    }

    private static final int MAXIMO = 12;

    private final Map<Integer, Socket> conexiones = new ConcurrentHashMap<Integer, Socket>();
    private final ConcurrentLinkedQueue<Aviso> avisos = new ConcurrentLinkedQueue<Aviso>();
    private final AtomicInteger siguiente = new AtomicInteger(1);
    // Un solo hilo de envío mantiene el orden.
    private final ExecutorService envios = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mus-envios");
        t.setDaemon(true);
        return t;
    });
    private final int puertoAnuncio;
    private final ServerSocket servidor;
    /** Lo que se cuenta de la mesa al anunciarla: identificador, sitios libres y nombre. */
    private volatile String anuncio;
    private volatile boolean activo = true;

    Servidor(int puerto, int puertoAnuncio, String anuncio) throws IOException {
        this.puertoAnuncio = puertoAnuncio;
        this.anuncio = anuncio;
        servidor = new ServerSocket();
        servidor.setReuseAddress(true);
        try {
            servidor.bind(new InetSocketAddress(puerto));
        } catch (IOException e) {
            Red.cerrar(servidor);
            throw e;
        }
        Red.hilo("mus-entrada", this::admitir);
        Red.hilo("mus-anuncio", () -> {
            while (activo) {
                anunciar();
                Red.dormir(1200);
            }
        });
        Red.hilo("mus-latido", () -> {
            while (activo) {
                for (Integer c : conexiones.keySet()) {
                    enviar(c, "{\"t\":\"latido\"}");
                }
                Red.dormir(Red.LATIDO);
            }
        });
    }

    int puerto() {
        return servidor.getLocalPort();
    }

    void anuncio(String nuevo) {
        anuncio = nuevo;
    }

    Aviso siguiente() {
        return avisos.poll();
    }

    private void admitir() {
        while (activo) {
            final Socket s;
            try {
                s = servidor.accept();
            } catch (IOException e) {
                break;
            }
            if (conexiones.size() >= MAXIMO) {
                Red.cerrar(s);
                continue;
            }
            final int id = siguiente.getAndIncrement();
            conexiones.put(id, s);
            Red.hilo("mus-invitado-" + id, () -> atender(id, s));
        }
    }

    private void atender(int id, Socket s) {
        try {
            s.setSoTimeout(Red.SILENCIO);
            s.setTcpNoDelay(true);
            InputStream e = new BufferedInputStream(s.getInputStream());
            String linea;
            while (activo && (linea = Red.leerLinea(e)) != null) {
                JsonValue m = Red.leer(linea);
                String t = m.getString("t");
                if (t.equals("que")) {
                    enviar(id, "{\"t\":\"mesa\",\"anuncio\":" + JsonTexto.de(anuncio) + "}");
                } else if (!t.equals("latido")) {
                    avisos.add(new Aviso(id, m));
                }
            }
        } catch (IOException e) {
            // Se fue o no era de los nuestros.
        } finally {
            cerrar(id);
            avisos.add(new Aviso(id, null));
        }
    }

    void enviar(int conexion, String mensaje) {
        Socket s = conexiones.get(conexion);
        if (s == null) {
            return;
        }
        try {
            envios.execute(() -> {
                try {
                    Red.escribir(s, mensaje);
                } catch (IOException e) {
                    cerrar(conexion);
                }
            });
        } catch (RejectedExecutionException e) {
            // Se está cerrando la mesa.
        }
    }

    /** Cierra después de mandar lo que quede. */
    void despedir(int conexion) {
        try {
            envios.execute(() -> cerrar(conexion));
        } catch (RejectedExecutionException e) {
            cerrar(conexion);
        }
    }

    private void cerrar(int id) {
        Red.cerrar(conexiones.remove(id));
    }

    /** Avisa a todos y cierra. No espera a la red: se puede llamar desde el hilo del juego. */
    void parar() {
        activo = false;
        for (Integer c : conexiones.keySet()) {
            enviar(c, "{\"t\":\"adios\"}");
        }
        try {
            envios.execute(() -> {
                for (Integer c : conexiones.keySet()) {
                    cerrar(c);
                }
            });
        } catch (RejectedExecutionException e) {
            // Ya estaba parado.
        }
        envios.shutdown();
        Red.hilo("mus-cierre", () -> Red.cerrar(servidor));
    }

    /** El punto de acceso del móvil es una interfaz más, así que se anuncia por todas. */
    private void anunciar() {
        byte[] b = (Red.SALUDO + " " + puerto() + " " + anuncio).getBytes(StandardCharsets.UTF_8);
        try {
            for (NetworkInterface red : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!red.isUp() || red.isPointToPoint()) {
                    continue;
                }
                for (InterfaceAddress d : red.getInterfaceAddresses()) {
                    if (d.getAddress() instanceof Inet4Address) {
                        anunciar(b, d);
                    }
                }
            }
        } catch (IOException | NullPointerException e) {
            // Sin red por ahora: se vuelve a probar dentro de un momento.
        }
    }

    private void anunciar(byte[] b, InterfaceAddress d) {
        try (DatagramSocket s = new DatagramSocket(new InetSocketAddress(d.getAddress(), 0))) {
            s.setBroadcast(true);
            // Hay móviles que no dejan salir uno de los dos por el punto de acceso.
            mandar(s, b, InetAddress.getByName(Red.GRUPO));
            if (d.getBroadcast() != null) {
                mandar(s, b, d.getBroadcast());
            }
        } catch (IOException e) {
            // Esta interfaz no sirve.
        }
    }

    private void mandar(DatagramSocket s, byte[] b, InetAddress destino) {
        try {
            s.send(new DatagramPacket(b, b.length, destino, puertoAnuncio));
        } catch (IOException e) {
            // Se prueba con el otro destino.
        }
    }
}
