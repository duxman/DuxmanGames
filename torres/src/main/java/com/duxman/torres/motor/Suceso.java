package com.duxman.torres.motor;

/** Algo que ha pasado en la partida y que la pantalla debe mostrar. */
public final class Suceso {
    public enum Tipo { DISPARO, IMPACTO, EXPLOSION, HIELO, RAYO, LASER, MUERTE, ESCAPE, OLEADA_SUPERADA }

    public final Tipo tipo;
    public final float x, y, x2, y2;
    public final TipoTorre torre;
    public final TipoEnemigo enemigo;
    public final int cantidad;

    Suceso(Tipo tipo, float x, float y, float x2, float y2, TipoTorre torre, TipoEnemigo enemigo, int cantidad) {
        this.tipo = tipo;
        this.x = x;
        this.y = y;
        this.x2 = x2;
        this.y2 = y2;
        this.torre = torre;
        this.enemigo = enemigo;
        this.cantidad = cantidad;
    }
}
