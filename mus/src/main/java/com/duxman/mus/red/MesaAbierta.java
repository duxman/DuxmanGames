package com.duxman.mus.red;

import com.badlogic.gdx.utils.JsonValue;
import com.duxman.mus.mesa.Mesa;
import com.duxman.mus.mesa.Personaje;
import com.duxman.mus.mesa.Puesto;
import com.duxman.mus.motor.Accion;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Abre la mesa de este móvil a los demás: los sienta, pasa sus jugadas a la mesa y les manda lo que ven.
 * Todo se hace desde {@link #atender()}, en el hilo del juego.
 */
public final class MesaAbierta {
    /** Orden en que se ofrecen los sitios: primero, el compañero de quien abre la mesa. */
    private static final int[] SITIOS = {2, 1, 3};

    private final Mesa mesa;
    private final Servidor servidor;
    private final String id = UUID.randomUUID().toString().substring(0, 8);
    /** Asiento de cada conexión que ya se ha presentado. */
    private final Map<Integer, Integer> asientos = new HashMap<Integer, Integer>();
    private int enviada = -1;

    public MesaAbierta(Mesa mesa) throws IOException {
        this(mesa, Red.PUERTO, Red.PUERTO_ANUNCIO);
    }

    MesaAbierta(Mesa mesa, int puerto, int puertoAnuncio) throws IOException {
        this.mesa = mesa;
        servidor = new Servidor(puerto, puertoAnuncio, anuncio());
    }

    int puerto() {
        return servidor.puerto();
    }

    private String anuncio() {
        int libres = 0;
        for (int a : SITIOS) {
            libres += mesa.puestos[a].persona ? 0 : 1;
        }
        return id + " " + libres + " " + mesa.puestos[0].comoSeLlama();
    }

    public void atender() {
        for (Servidor.Aviso a = servidor.siguiente(); a != null; a = servidor.siguiente()) {
            if (a.mensaje == null) {
                seFue(a.conexion);
            } else {
                try {
                    recibir(a.conexion, a.mensaje);
                } catch (IllegalArgumentException | IllegalStateException e) {
                    // Mensaje a medias o de otra versión: se ignora.
                }
            }
        }
        if (enviada != mesa.version()) {
            enviada = mesa.version();
            servidor.anuncio(anuncio());
            for (Map.Entry<Integer, Integer> e : asientos.entrySet()) {
                servidor.enviar(e.getKey(), mesa.foto(e.getValue()).aJson());
            }
        }
    }

    private void recibir(int conexion, JsonValue m) {
        String t = m.getString("t");
        Integer asiento = asientos.get(conexion);
        if (t.equals("hola")) {
            if (asiento == null) {
                sentar(conexion, m);
            }
            return;
        }
        if (asiento == null) {
            return;
        }
        if (t.equals("accion")) {
            mesa.hacer(asiento, Accion.valueOf(m.getString("a")), m.getInt("n"));
        } else if (t.equals("sena")) {
            mesa.senalar(asiento);
        } else if (t.equals("listo")) {
            mesa.listo(asiento);
        } else if (t.equals("sitio")) {
            cambiar(conexion, asiento, m.getInt("n"));
        } else if (t.equals("adios")) {
            asientos.remove(conexion);
            mesa.puestos[asiento].levantar();
            mesa.memoria.olvidar(asiento);
            mesa.cambio();
            servidor.despedir(conexion);
        }
    }

    private void sentar(int conexion, JsonValue m) {
        String quien = Mesa.limpiar(m.getString("id"), 40), nombre = Mesa.limpiar(m.getString("nombre"), 12);
        int p = m.getInt("personaje");
        int sitio = -1;
        if (m.getInt("v") == Red.VERSION && !quien.isEmpty() && p >= 0 && p < Personaje.values().length) {
            // Si ya tenía sitio, vuelve al suyo.
            for (int a : SITIOS) {
                if (mesa.puestos[a].persona && mesa.puestos[a].id.equals(quien)) {
                    sitio = a;
                }
            }
            for (int i = 0; sitio < 0 && i < SITIOS.length; i++) {
                sitio = mesa.puestos[SITIOS[i]].persona ? -1 : SITIOS[i];
            }
        }
        if (sitio < 0) {
            servidor.enviar(conexion, "{\"t\":\"no\"}");
            servidor.despedir(conexion);
            return;
        }
        final int a = sitio;
        asientos.values().removeIf(v -> v == a);
        mesa.puestos[sitio].sentar(quien, nombre, Personaje.values()[p]);
        asientos.put(conexion, sitio);
        mesa.cambio();
    }

    /** Solo se cambia de sitio antes de empezar. */
    private void cambiar(int conexion, int de, int a) {
        if (a < 1 || a > 3 || mesa.empezada() || mesa.puestos[a].persona) {
            return;
        }
        Puesto viejo = mesa.puestos[de];
        mesa.puestos[a].sentar(viejo.id, viejo.nombre, viejo.personaje);
        viejo.levantar();
        asientos.put(conexion, a);
        mesa.cambio();
    }

    private void seFue(int conexion) {
        Integer asiento = asientos.remove(conexion);
        if (asiento == null) {
            return;
        }
        if (mesa.empezada()) {
            // Se le guarda el sitio: mientras, juega la máquina.
            mesa.puestos[asiento].conectado = false;
        } else {
            mesa.puestos[asiento].levantar();
        }
        mesa.cambio();
    }

    /** Cierra la mesa a los demás y sus sitios pasan a la máquina. */
    public void cerrar() {
        servidor.parar();
        for (int a : SITIOS) {
            mesa.puestos[a].levantar();
        }
        mesa.cambio();
    }
}
