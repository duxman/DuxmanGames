package com.duxman.celulas.motor;

/** Un camino recto que sale de una célula hacia otra. */
public final class Camino {
    public final int de, a;
    public final float largo;
    /** Hasta dónde ha llegado, de 0 a {@link #largo}. */
    public float avance;
    /** Ya toca la célula de destino y le lleva energía. */
    public boolean conectado;
    /** Ha chocado con el camino enemigo que viene de frente: los dos se empujan. */
    public boolean choca;

    Camino(int de, int a, float largo) {
        this.de = de;
        this.a = a;
        this.largo = largo;
    }

    Camino copiar() {
        Camino c = new Camino(de, a, largo);
        c.avance = avance;
        c.conectado = conectado;
        c.choca = choca;
        return c;
    }

    /** Energía que hay dentro del camino: la que costó abrirlo. */
    public float carga() {
        return avance * Partida.COSTE;
    }
}
