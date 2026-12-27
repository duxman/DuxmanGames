package com.duxman.multijuego.escritorio;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.duxman.multijuego.Catalogo;
import com.duxman.multijuego.Multijuego;

/** Abre el juego en una ventana, para probar sin móvil. */
public final class Escritorio {
    private Escritorio() {
    }

    public static void main(String[] args) {
        Runnable avisar = new Runnable() {
            @Override
            public void run() {
                System.out.println("El bingo solo se puede abrir en Android");
            }
        };
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setTitle("Multijuego");
        c.setWindowedMode(450, 900);
        c.useVsync(true);
        new Lwjgl3Application(new Multijuego(Catalogo.juegos(avisar, avisar, new EnlaceLocal())), c);
    }
}
