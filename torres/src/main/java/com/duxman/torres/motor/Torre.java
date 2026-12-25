package com.duxman.torres.motor;

/** Una torre construida. */
public final class Torre {
    public final TipoTorre tipo;
    public final int columna, fila;
    public final float x, y;
    int nivel = 1;
    int gastado;
    /** Construida o mejorada en esta pausa: si se vende antes de la oleada, devuelve todo. */
    boolean sinEstrenar = true;
    float recarga;
    /** Hacia dónde mira, en radianes. */
    public float angulo = (float) Math.PI / 2;

    Torre(TipoTorre tipo, int columna, int fila) {
        this.tipo = tipo;
        this.columna = columna;
        this.fila = fila;
        x = columna + .5f;
        y = fila + .5f;
        gastado = tipo.coste;
    }

    Torre copiar() {
        Torre t = new Torre(tipo, columna, fila);
        t.nivel = nivel;
        t.gastado = gastado;
        t.sinEstrenar = sinEstrenar;
        return t;
    }

    public int nivel() {
        return nivel;
    }

    public float alcance() {
        return tipo.alcance(nivel);
    }

    public int valorVenta() {
        return sinEstrenar ? gastado : gastado * 7 / 10;
    }
}
