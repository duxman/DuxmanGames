package com.duxman.mus.red;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Cómo hablan los móviles, igual que en el bingo pero con otros puertos.
 *
 * <ul>
 * <li>Búsqueda: quien abre la mesa la anuncia por UDP, en multicast y en difusión, con
 *     {@code MUSDUX <puerto> <identificador> <sitios libres> <nombre>}.</li>
 * <li>Juego: una conexión TCP por jugador, con un mensaje JSON por línea. El invitado manda {@code hola}, {@code accion},
 *     {@code sena}, {@code listo}, {@code sitio} y {@code adios}; la mesa manda {@code foto}, {@code no} y {@code adios}.
 *     {@code que} pregunta por la mesa sin sentarse. Los dos mandan {@code latido}.</li>
 * </ul>
 */
final class Red {
    static final int PUERTO = 45795, PUERTO_ANUNCIO = 45796, VERSION = 1;
    static final String GRUPO = "239.255.77.91", SALUDO = "MUSDUX";
    static final long LATIDO = 2500;
    /** Sin noticias durante este tiempo, la conexión se da por perdida. */
    static final int SILENCIO = 10000;
    private static final int LINEA_MAXIMA = 8192;

    private Red() {
    }

    static void escribir(Socket s, String mensaje) throws IOException {
        byte[] b = (mensaje + "\n").getBytes(StandardCharsets.UTF_8);
        OutputStream o = s.getOutputStream();
        synchronized (s) {
            o.write(b);
            o.flush();
        }
    }

    /** Null al cerrarse la conexión. */
    static String leerLinea(InputStream e) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        while (true) {
            int c = e.read();
            if (c < 0) {
                return null;
            }
            if (c == '\n') {
                return new String(b.toByteArray(), StandardCharsets.UTF_8);
            }
            if (b.size() >= LINEA_MAXIMA) {
                throw new IOException("Mensaje demasiado largo");
            }
            b.write(c);
        }
    }

    /** Lee un mensaje. Lanza IOException si no es uno de los nuestros. */
    static JsonValue leer(String linea) throws IOException {
        try {
            JsonValue j = new JsonReader().parse(linea);
            if (j != null && j.isObject() && j.getString("t", null) != null) {
                return j;
            }
        } catch (RuntimeException e) {
            // Basura.
        }
        throw new IOException("Mensaje que no se entiende");
    }

    static void cerrar(java.io.Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException e) {
                // Ya estaba cerrada.
            }
        }
    }

    static Thread hilo(String nombre, Runnable r) {
        Thread t = new Thread(r, nombre);
        t.setDaemon(true);
        t.start();
        return t;
    }

    static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
