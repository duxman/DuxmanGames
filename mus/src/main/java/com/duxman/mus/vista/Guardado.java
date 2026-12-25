package com.duxman.mus.vista;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.duxman.multijuego.base.Ajustes;
import com.duxman.mus.ia.Memoria;
import com.duxman.mus.ia.Temperamento;
import com.duxman.mus.mesa.Mesa;
import com.duxman.mus.mesa.Personaje;
import com.duxman.mus.motor.Fase;
import com.duxman.mus.motor.Partida;
import com.duxman.mus.motor.Reglas;

import java.util.UUID;

/** Lo que se conserva al cerrar el juego. */
public final class Guardado {
    private static final Personaje[] AL_EMPEZAR = {Personaje.PASTOR, Personaje.GUARDIA, Personaje.BOTICARIO, Personaje.ALCALDE};

    private final Preferences p = Gdx.app.getPreferences("mus");
    /** Identifica este móvil en las mesas de los demás. */
    public final String id;
    public String nombre;
    public Reglas reglas;
    /** Quién se sienta en cada sitio. El 0 es la persona. */
    public final Personaje[] personajes = new Personaje[4];
    public final Temperamento[] temperamentos = new Temperamento[4];
    public int cotosJugados, cotosGanados;
    /** Lo que la máquina sabe de la persona. */
    public float credito;
    public boolean sonido;

    /** Coto sin terminar contra la máquina. */
    public boolean aMedias;
    private final int[] tantos = new int[2], juegos = new int[2];
    private int mano;

    public Guardado() {
        String guardada = p.getString("id", "");
        id = guardada.isEmpty() ? UUID.randomUUID().toString() : guardada;
        nombre = Mesa.limpiar(p.getString("nombre", ""), 12);
        Reglas r = Reglas.habituales();
        reglas = new Reglas(p.getBoolean("ochoReyes", r.ochoReyes), p.getBoolean("ochoPitos", r.ochoPitos), p.getInteger("tantos", r.tantos),
            p.getInteger("juegos", r.juegos), p.getInteger("real", r.real), p.getBoolean("senas", r.senas));
        for (int i = 0; i < 4; i++) {
            personajes[i] = Personaje.values()[p.getInteger("personaje" + i, AL_EMPEZAR[i].ordinal()) % Personaje.values().length];
            temperamentos[i] = Temperamento.values()[p.getInteger("temperamento" + i, personajes[i].temperamento.ordinal()) % Temperamento.values().length];
        }
        cotosJugados = p.getInteger("cotosJugados", 0);
        cotosGanados = p.getInteger("cotosGanados", 0);
        credito = p.getFloat("credito", Memoria.AL_EMPEZAR);
        sonido = Ajustes.sonido();
        aMedias = p.getBoolean("aMedias", false);
        mano = p.getInteger("mano", 0);
        for (int i = 0; i < 2; i++) {
            tantos[i] = p.getInteger("tantos" + i, 0);
            juegos[i] = p.getInteger("juegos" + i, 0);
        }
    }

    public void ponerReglas(Reglas r) {
        reglas = r;
        // Un coto empezado con otras reglas ya no vale.
        aMedias = false;
        guardar();
    }

    /** Apunta el marcador para poder seguir otro día. */
    public void apuntar(Partida m) {
        aMedias = !m.terminado();
        boolean contada = m.fase == Fase.RECUENTO;
        mano = contada ? m.mano + 1 & 3 : m.mano;
        for (int i = 0; i < 2; i++) {
            tantos[i] = contada && m.ganador >= 0 ? 0 : m.tantos[i];
            juegos[i] = m.juegos[i];
        }
        guardar();
    }

    public Partida seguir(java.util.Random azar) {
        return new Partida(reglas, azar, mano, tantos, juegos);
    }

    public void guardar() {
        p.putString("id", id).putString("nombre", nombre);
        p.putBoolean("ochoReyes", reglas.ochoReyes).putBoolean("ochoPitos", reglas.ochoPitos).putBoolean("senas", reglas.senas);
        p.putInteger("tantos", reglas.tantos).putInteger("juegos", reglas.juegos).putInteger("real", reglas.real);
        for (int i = 0; i < 4; i++) {
            p.putInteger("personaje" + i, personajes[i].ordinal());
            p.putInteger("temperamento" + i, temperamentos[i].ordinal());
        }
        p.putInteger("cotosJugados", cotosJugados).putInteger("cotosGanados", cotosGanados).putFloat("credito", credito);
        p.putBoolean("aMedias", aMedias).putInteger("mano", mano);
        for (int i = 0; i < 2; i++) {
            p.putInteger("tantos" + i, tantos[i]).putInteger("juegos" + i, juegos[i]);
        }
        p.flush();
        Ajustes.ponerSonido(sonido);
    }
}
