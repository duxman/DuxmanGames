package com.duxman.mus.motor;

import java.util.Arrays;

/** Lo que valen cuatro cartas. Cada lance queda en un número: gana el mayor. */
public final class Jugada {
    public static final int NADA = 0, PAR = 1, MEDIAS = 2, DUPLES = 3;
    /** Del peor al mejor juego. */
    private static final int[] ORDEN = {33, 34, 35, 36, 37, 38, 39, 40, 32, 31};

    /** 0, par, medias o duples. */
    public final int pares;
    public final int suma;
    public final boolean real;
    /** Cuántos reyes y ases (pitos) hay, contando treses y doses si se pactó. */
    public final int reyes, ases;
    private final int grande, chica, clavePares, claveJuego;

    public Jugada(int[] cartas, Reglas reglas) {
        int[] r = new int[4];
        int s = 0, nReyes = 0, nAses = 0, sietes = 0;
        boolean figura = false, sotaDeOros = false;
        for (int i = 0; i < 4; i++) {
            int c = cartas[i];
            r[i] = reglas.rango(c);
            s += reglas.valor(c);
            nReyes += r[i] == 12 ? 1 : 0;
            nAses += r[i] == 1 ? 1 : 0;
            sietes += r[i] == 7 ? 1 : 0;
            figura |= r[i] >= 10;
            sotaDeOros |= c == Carta.de(10, Carta.OROS);
        }
        Arrays.sort(r);
        reyes = nReyes;
        ases = nAses;
        suma = s;
        real = sietes == 3 && (reglas.real == Reglas.REAL_FIGURA && figura || reglas.real == Reglas.REAL_SOTA_DE_OROS && sotaDeOros);
        int g = 0, c = 0;
        for (int i = 0; i < 4; i++) {
            g = g * 13 + r[3 - i];
            c = c * 13 + 12 - r[i];
        }
        grande = g;
        chica = c;

        int tipo = NADA, alto = 0, bajo = 0;
        if (r[0] == r[1] && r[2] == r[3]) {
            tipo = DUPLES;
            alto = r[3];
            bajo = r[0];
        } else if (r[0] == r[2] || r[1] == r[3]) {
            tipo = MEDIAS;
            alto = r[1];
        } else {
            for (int i = 0; i < 3; i++) {
                if (r[i] == r[i + 1]) {
                    tipo = PAR;
                    alto = r[i];
                }
            }
        }
        pares = tipo;
        clavePares = tipo * 169 + alto * 13 + bajo;
        int j = 0;
        for (int i = 0; i < ORDEN.length; i++) {
            if (ORDEN[i] == s) {
                j = i + 1;
            }
        }
        claveJuego = real ? ORDEN.length + 1 : j;
    }

    public boolean tienePares() {
        return pares != NADA;
    }

    public boolean tieneJuego() {
        return suma >= 31;
    }

    /** Si puede hablar en ese lance. */
    public boolean entra(Lance l) {
        return l == Lance.PARES ? tienePares() : l != Lance.JUEGO || tieneJuego();
    }

    public int clave(Lance l) {
        switch (l) {
            case GRANDE:
                return grande;
            case CHICA:
                return chica;
            case PARES:
                return clavePares;
            case JUEGO:
                return claveJuego;
            default:
                return suma;
        }
    }

    /** Los tantos propios de la jugada: un par, 1; medias, 2; duples, 3; el 31, 3; otro juego, 2. */
    public int tantos(Lance l) {
        return l == Lance.PARES ? pares : l != Lance.JUEGO || !tieneJuego() ? 0 : suma == 31 ? 3 : 2;
    }

    public static String nombrePares(int tipo) {
        return tipo == DUPLES ? "duples" : tipo == MEDIAS ? "medias" : tipo == PAR ? "par" : "sin pares";
    }
}
