package com.duxman.mus.red;

import com.badlogic.gdx.utils.JsonValue;
import com.duxman.mus.mesa.Foto;
import com.duxman.mus.mesa.Personaje;
import com.duxman.mus.motor.Accion;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Quien juega en la mesa de otro móvil. Si se corta la conexión, vuelve a llamar un rato y recupera su sitio. */
public final class Invitado {
    public enum Estado { CONECTANDO, DENTRO, SIN_SITIO, CERRADA, PERDIDA }

    /** Lo que se insiste antes de darla por perdida. */
    private static final long INSISTIR = 40_000_000_000L;

    private final Enlace enlace;
    private final InetSocketAddress donde;
    private final String hola;
    private volatile LinkedBlockingQueue<String> cola = new LinkedBlockingQueue<String>();
    private volatile Socket socket;
    private volatile boolean activo = true;
    private volatile Estado estado = Estado.CONECTANDO;
    private volatile Foto foto;

    public Invitado(Enlace enlace, Buscador.Encontrada mesa, String id, String nombre, Personaje personaje) {
        this.enlace = enlace;
        donde = mesa.donde;
        hola = "{\"t\":\"hola\",\"v\":" + Red.VERSION + ",\"id\":" + JsonTexto.de(id) + ",\"nombre\":" + JsonTexto.de(nombre)
            + ",\"personaje\":" + personaje.ordinal() + "}";
        Red.hilo("mus-invitado", this::vivir);
    }

    public Estado estado() {
        return estado;
    }

    /** Lo último que ha contado la mesa, o null. */
    public Foto foto() {
        return foto;
    }

    public void hacer(Accion a, int valor) {
        cola.add("{\"t\":\"accion\",\"a\":\"" + a.name() + "\",\"n\":" + valor + "}");
    }

    public void senalar() {
        cola.add("{\"t\":\"sena\"}");
    }

    public void listo() {
        cola.add("{\"t\":\"listo\"}");
    }

    public void sentarse(int asiento) {
        cola.add("{\"t\":\"sitio\",\"n\":" + asiento + "}");
    }

    /** Se levanta de la mesa. No espera a la red. */
    public void salir() {
        activo = false;
        final Socket s = socket;
        if (s != null) {
            Red.hilo("mus-salida", () -> {
                try {
                    // Si se cerrara ya, con algo sin leer, el sistema podría tirar la despedida: cierra la mesa.
                    Red.escribir(s, "{\"t\":\"adios\"}");
                    Red.dormir(1500);
                } catch (IOException e) {
                    // Da igual: la mesa lo notará.
                }
                Red.cerrar(s);
            });
        }
    }

    private void vivir() {
        long ultima = System.nanoTime();
        while (activo && (estado == Estado.CONECTANDO || estado == Estado.DENTRO)) {
            Socket s = new Socket();
            try {
                enlace.atar(s, donde.getAddress());
                s.connect(donde, 2000);
                conversar(s);
                ultima = System.nanoTime();
            } catch (IOException e) {
                // Se vuelve a intentar.
            } finally {
                socket = null;
                Red.cerrar(s);
            }
            if (estado == Estado.DENTRO) {
                estado = Estado.CONECTANDO;
                ultima = System.nanoTime();
            }
            if (estado == Estado.CONECTANDO && System.nanoTime() - ultima > INSISTIR) {
                estado = Estado.PERDIDA;
            }
            if (activo && estado == Estado.CONECTANDO) {
                Red.dormir(700);
            }
        }
    }

    private void conversar(final Socket s) throws IOException {
        s.setSoTimeout(Red.SILENCIO);
        s.setTcpNoDelay(true);
        final LinkedBlockingQueue<String> mia = new LinkedBlockingQueue<String>();
        mia.add(hola);
        cola = mia;
        socket = s;
        Red.hilo("mus-invitado-envios", () -> {
            try {
                while (activo && !s.isClosed()) {
                    String m = mia.poll(Red.LATIDO, TimeUnit.MILLISECONDS);
                    Red.escribir(s, m == null ? "{\"t\":\"latido\"}" : m);
                }
            } catch (IOException e) {
                Red.cerrar(s);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        InputStream e = new BufferedInputStream(s.getInputStream());
        String linea;
        while ((linea = Red.leerLinea(e)) != null) {
            if (!activo) {
                continue;
            }
            JsonValue m = Red.leer(linea);
            String t = m.getString("t");
            if (t.equals("foto")) {
                try {
                    foto = Foto.deJson(m);
                } catch (IllegalArgumentException x) {
                    throw new IOException(x);
                }
                estado = Estado.DENTRO;
            } else if (t.equals("no")) {
                estado = Estado.SIN_SITIO;
                return;
            } else if (t.equals("adios")) {
                estado = Estado.CERRADA;
                return;
            }
        }
    }
}
