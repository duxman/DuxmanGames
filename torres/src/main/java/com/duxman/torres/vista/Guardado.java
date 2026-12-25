package com.duxman.torres.vista;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.duxman.multijuego.base.Ajustes;
import com.duxman.torres.ia.ModeloJugador;

/** Lo que se conserva al cerrar el juego. */
public final class Guardado {
    private final Preferences p = Gdx.app.getPreferences("torres");
    public final ModeloJugador jugador = new ModeloJugador();
    public int fase;
    public int estrellas;
    public boolean sonido;
    /** Partida a medias, o vacío. */
    public String partida;

    public Guardado() {
        fase = Math.max(1, p.getInteger("fase", 1));
        estrellas = p.getInteger("estrellas", 0);
        sonido = Ajustes.sonido();
        partida = p.getString("partida", "");
        jugador.habilidad = p.getFloat("habilidad", jugador.habilidad);
        jugador.ajuste = p.getFloat("ajuste", 0);
        jugador.derrotasSeguidas = p.getInteger("derrotas", 0);
    }

    public void guardar() {
        p.putInteger("fase", fase);
        p.putInteger("estrellas", estrellas);
        Ajustes.ponerSonido(sonido);
        p.putString("partida", partida);
        p.putFloat("habilidad", jugador.habilidad);
        p.putFloat("ajuste", jugador.ajuste);
        p.putInteger("derrotas", jugador.derrotasSeguidas);
        p.flush();
    }
}
