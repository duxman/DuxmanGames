package com.duxman.torres.motor;

/** Disparo en vuelo. Persigue a su blanco y, si este cae, sigue hasta donde estaba. */
public final class Proyectil {
    public static final float VELOCIDAD = 9;
    public final TipoTorre tipo;
    public final int nivel;
    final Enemigo blanco;
    public float x, y, antesX, antesY;
    float dx, dy;
    public float angulo;

    Proyectil(Torre t, Enemigo blanco) {
        tipo = t.tipo;
        nivel = t.nivel;
        this.blanco = blanco;
        x = antesX = t.x;
        y = antesY = t.y;
        dx = blanco.x;
        dy = blanco.y;
    }
}
