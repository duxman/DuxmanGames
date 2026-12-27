package com.duxman.multijuego.base;

import com.badlogic.gdx.ApplicationListener;

/**
 * Lo que el menú necesita saber de un juego. La portada es la imagen «portada_» + id del atlas del menú.
 * El juego recibe el mismo ciclo de vida que si fuera una app suelta y debe soltar todo en dispose().
 */
public abstract class Ficha {
    public final String id, nombre, lema;
    /** Los botones de su tarjeta. */
    public final String[] acciones;

    protected Ficha(String id, String nombre, String lema) {
        this(id, nombre, lema, "Jugar");
    }

    Ficha(String id, String nombre, String lema, String... acciones) {
        this.id = id;
        this.nombre = nombre;
        this.lema = lema;
        this.acciones = acciones;
    }

    /** Frase corta con lo conseguido hasta ahora. Se lee cada vez que se enseña el menú. */
    public abstract String progreso();

    public abstract ApplicationListener crear(Anfitrion anfitrion);
}
