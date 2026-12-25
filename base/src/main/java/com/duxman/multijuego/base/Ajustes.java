package com.duxman.multijuego.base;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/** Ajustes comunes a todos los juegos. */
public final class Ajustes {
    private Ajustes() {
    }

    private static Preferences p() {
        return Gdx.app.getPreferences("ajustes");
    }

    public static boolean sonido() {
        return p().getBoolean("sonido", true);
    }

    public static void ponerSonido(boolean si) {
        p().putBoolean("sonido", si).flush();
    }
}
