package com.duxman.mus.motor;

/** Una carta es un número de 0 a 39: diez por palo. */
public final class Carta {
    public static final int CUANTAS = 40;
    public static final int OROS = 0, COPAS = 1, ESPADAS = 2, BASTOS = 3;
    private static final int[] NUMEROS = {1, 2, 3, 4, 5, 6, 7, 10, 11, 12};

    private Carta() {
    }

    public static int numero(int carta) {
        return NUMEROS[carta % 10];
    }

    public static int palo(int carta) {
        return carta / 10;
    }

    public static int de(int numero, int palo) {
        return palo * 10 + (numero <= 7 ? numero - 1 : numero - 3);
    }
}
