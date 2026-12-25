package com.duxman.celulas.motor;

/** Un mapa con sus rivales, ya probado por la IA. */
public final class Fase {
    public final int numero;
    /** Con qué se creó el mapa: con el mismo número y la misma semilla sale igual. */
    public final long semilla;
    /** Lo listos que son los rivales, de 0 a 1. */
    public final float nivelRival;
    /** Segundos que tardó en ganar la IA imitando a la persona. */
    public final float marca;
    public final Mapa mapa;
    /** Colonias rivales. Sus números van de 2 en adelante; el 1 es la persona. */
    public final int rivales;

    public Fase(int numero, long semilla, float nivelRival, float marca, Mapa mapa) {
        this.numero = numero;
        this.semilla = semilla;
        this.nivelRival = nivelRival;
        this.marca = marca;
        this.mapa = mapa;
        int m = 1;
        for (int d : mapa.dueno) {
            m = Math.max(m, d);
        }
        rivales = m - 1;
    }

    /** Lo que producen los rivales de este nivel, respecto a la persona. */
    public static float vigor(float nivelRival) {
        return Math.min(1, .65f + .6f * nivelRival);
    }

    public Partida nuevaPartida() {
        return new Partida(mapa, vigor(nivelRival));
    }

    /** Segundos para ganar tres o dos estrellas. */
    public int segundosPara(int estrellas) {
        return Math.round(marca * (estrellas == 3 ? 1.3f : 2.2f) / 5) * 5;
    }

    public int estrellas(float segundos) {
        return segundos <= segundosPara(3) ? 3 : segundos <= segundosPara(2) ? 2 : 1;
    }
}
