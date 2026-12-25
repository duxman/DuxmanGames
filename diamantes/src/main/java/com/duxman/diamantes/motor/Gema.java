package com.duxman.diamantes.motor;

/** Una pieza del tablero. */
public final class Gema {
    /** Color de una gema que no combina con ninguna (arcoíris o desconocida). */
    public static final int SIN_COLOR = -1;

    public int color;
    public Poder poder;
    /** Número de filas o columnas que rompe su poder (1 a 3). */
    public int grosor;

    public Gema(int color, Poder poder, int grosor) {
        this.color = color;
        this.poder = poder;
        this.grosor = grosor;
    }

    public Gema(int color) {
        this(color, Poder.NINGUNO, 0);
    }

    public Gema copia() {
        return new Gema(color, poder, grosor);
    }

    public boolean esPotenciadora() {
        return poder != Poder.NINGUNO;
    }
}
