package com.duxman.mus.motor;

/** Lo que se pacta antes de sentarse. No cambia durante el coto. */
public final class Reglas {
    public static final int SIN_REAL = 0, REAL_FIGURA = 1, REAL_SOTA_DE_OROS = 2;
    public static final int MAX_JUEGOS = 6;
    private static final int[] TANTOS = {20, 25, 30, 35, 40, 50};

    /** Los treses valen como reyes. */
    public final boolean ochoReyes;
    /** Los doses valen como ases (pitos). */
    public final boolean ochoPitos;
    /** Tantos (piedras) para ganar un juego. */
    public final int tantos;
    /** Juegos que hay que ganar para llevarse el coto. */
    public final int juegos;
    public final int real;
    public final boolean senas;

    public Reglas(boolean ochoReyes, boolean ochoPitos, int tantos, int juegos, int real, boolean senas) {
        this.ochoReyes = ochoReyes;
        this.ochoPitos = ochoPitos;
        this.tantos = Math.max(TANTOS[0], Math.min(TANTOS[TANTOS.length - 1], tantos));
        this.juegos = Math.max(1, Math.min(MAX_JUEGOS, juegos));
        this.real = Math.max(SIN_REAL, Math.min(REAL_SOTA_DE_OROS, real));
        this.senas = senas;
    }

    public static Reglas habituales() {
        return new Reglas(true, true, 40, 3, SIN_REAL, true);
    }

    /** Fuerza de una carta, del as (1) al rey (12). Los treses y doses dependen de lo pactado. */
    public int rango(int carta) {
        int n = Carta.numero(carta);
        return n == 3 && ochoReyes ? 12 : n == 2 && ochoPitos ? 1 : n;
    }

    /** Lo que suma para el juego y el punto. */
    public int valor(int carta) {
        return Math.min(10, rango(carta));
    }

    /** El siguiente número de tantos de los que se pueden elegir. */
    public static int otrosTantos(int actual, int paso) {
        int i = 0;
        while (i < TANTOS.length - 1 && TANTOS[i] < actual) {
            i++;
        }
        return TANTOS[Math.max(0, Math.min(TANTOS.length - 1, i + paso))];
    }
}
