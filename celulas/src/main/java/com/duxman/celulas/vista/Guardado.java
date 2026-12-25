package com.duxman.celulas.vista;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.duxman.celulas.ia.GeneradorFases;
import com.duxman.celulas.ia.ModeloJugador;
import com.duxman.celulas.motor.Fase;
import com.duxman.multijuego.base.Ajustes;

/** Lo que se conserva al cerrar el juego. */
public final class Guardado {
    private final Preferences p = Gdx.app.getPreferences("celulas");
    public final ModeloJugador jugador = new ModeloJugador();
    public int fase;
    public int estrellas;
    public boolean sonido;
    /** Mapa ya elegido para la fase actual, para repetirlo igual. Sin mapa, la marca es 0. */
    private long semilla;
    private float nivelRival, marca;

    public Guardado() {
        fase = Math.max(1, p.getInteger("fase", 1));
        estrellas = p.getInteger("estrellas", 0);
        sonido = Ajustes.sonido();
        jugador.habilidad = p.getFloat("habilidad", jugador.habilidad);
        jugador.ajuste = p.getFloat("ajuste", 0);
        jugador.derrotasSeguidas = p.getInteger("derrotas", 0);
        semilla = p.getLong("semilla", 0);
        nivelRival = p.getFloat("rival", 0);
        marca = p.getFloat("marca", 0);
    }

    public void recordar(Fase f) {
        semilla = f.semilla;
        nivelRival = f.nivelRival;
        marca = f.marca;
        guardar();
    }

    public void olvidarMapa() {
        marca = 0;
    }

    /** Tras una derrota, el mismo mapa con rivales más flojos. */
    public void ablandar(float cuanto) {
        nivelRival = Math.max(0, nivelRival - cuanto);
    }

    public boolean hayMapa() {
        return marca > 0;
    }

    /** El mapa recordado, o null si hay que crear uno. */
    public Fase mapa() {
        return hayMapa() ? GeneradorFases.rehacer(fase, semilla, nivelRival, marca) : null;
    }

    public void guardar() {
        p.putInteger("fase", fase);
        p.putInteger("estrellas", estrellas);
        Ajustes.ponerSonido(sonido);
        p.putFloat("habilidad", jugador.habilidad);
        p.putFloat("ajuste", jugador.ajuste);
        p.putInteger("derrotas", jugador.derrotasSeguidas);
        p.putLong("semilla", semilla);
        p.putFloat("rival", nivelRival);
        p.putFloat("marca", marca);
        p.flush();
    }
}
