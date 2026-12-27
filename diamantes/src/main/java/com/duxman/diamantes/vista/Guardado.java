package com.duxman.diamantes.vista;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.duxman.diamantes.ia.ModeloJugador;
import com.duxman.multijuego.base.Ajustes;

/** Lo que se conserva al cerrar el juego. */
public final class Guardado {
    private final Preferences p = Gdx.app.getPreferences("diamantes");
    public final ModeloJugador jugador = new ModeloJugador();
    public int fase;
    public long puntosTotales;
    public boolean sonido;

    public Guardado() {
        fase = Math.max(1, p.getInteger("fase", 1));
        puntosTotales = p.getLong("puntos", 0);
        sonido = Ajustes.sonido();
        jugador.precision = p.getFloat("precision", jugador.precision);
        jugador.ajuste = p.getFloat("ajuste", 0);
        jugador.derrotasSeguidas = p.getInteger("derrotas", 0);
        jugador.ganadas = p.getInteger("ganadas", 0);
        jugador.jugadas = p.getInteger("jugadas", 0);
    }

    public void guardar() {
        p.putInteger("fase", fase);
        p.putLong("puntos", puntosTotales);
        Ajustes.ponerSonido(sonido);
        p.putFloat("precision", jugador.precision);
        p.putFloat("ajuste", jugador.ajuste);
        p.putInteger("derrotas", jugador.derrotasSeguidas);
        p.putInteger("ganadas", jugador.ganadas);
        p.putInteger("jugadas", jugador.jugadas);
        p.flush();
    }
}
