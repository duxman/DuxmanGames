package com.duxman.torres.motor;

/** Todo lo que define una fase. */
public final class Fase {
    public static final int VIDAS = 20;

    public final int numero;
    public final long semilla;
    public final Mapa mapa;
    public final int oleadas;
    public final int oroInicial;
    public final int nivelMaximo;
    /** Dureza de los enemigos, medida por la IA jugando antes este mismo mapa. */
    public final float fuerza;

    public Fase(int numero, long semilla, Mapa mapa, float fuerza) {
        this.numero = numero;
        this.semilla = semilla;
        this.mapa = mapa;
        this.fuerza = fuerza;
        oleadas = Math.min(14, 6 + (numero - 1) / 2);
        oroInicial = 200 + Math.min(100, 10 * (numero - 1));
        nivelMaximo = numero < 6 ? 3 : numero < 14 ? 4 : 5;
    }

    public Fase conFuerza(float f) {
        return new Fase(numero, semilla, mapa, f);
    }

    public boolean hayJefe() {
        return numero >= TipoEnemigo.JEFE.fase && numero % 2 == 1;
    }

    public boolean disponible(TipoTorre t) {
        return numero >= t.fase;
    }
}
