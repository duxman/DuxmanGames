package com.duxman.multijuego.base;

import com.badlogic.gdx.ApplicationListener;

/** Un juego que no está hecho con libGDX: se abre en su propia pantalla de Android, encima del menú. */
public abstract class FichaExterna extends Ficha {
    protected FichaExterna(String id, String nombre, String lema, String... acciones) {
        super(id, nombre, lema, acciones);
    }

    /** Abre la pantalla que corresponde a uno de los botones. */
    public abstract void abrir(int accion);

    @Override
    public final ApplicationListener crear(Anfitrion anfitrion) {
        throw new UnsupportedOperationException(id);
    }
}
