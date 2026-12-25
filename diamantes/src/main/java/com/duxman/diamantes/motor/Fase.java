package com.duxman.diamantes.motor;

import java.util.Random;

/** Definición de una fase: forma del tablero, objetivos y movimientos. */
public final class Fase {
    public int numero;
    public boolean dificil;
    public int colores;
    public int grosor;
    public boolean[][] hueco;
    public int[][] hielo;
    /** Gemas de cada color que hay que romper (0 = no es objetivo). */
    public int[] recoger;
    /** Puntos que hay que alcanzar (0 = no es objetivo). */
    public int puntos;
    public int movimientos;
    /** Probabilidad de ganar que la IA ha calculado para este jugador. */
    public float probabilidad;

    public Tablero nuevoTablero(Random azar) {
        return new Tablero(hueco, hielo, colores, grosor, azar);
    }

    public int capasHielo() {
        int n = 0;
        for (int[] fila : hielo) {
            for (int h : fila) {
                n += h;
            }
        }
        return n;
    }

    /** Grosor de las potenciadoras: 1 línea al principio, 2 desde la fase 11 y 3 desde la 26. */
    public static int grosorDe(int numero) {
        return numero <= 10 ? 1 : numero <= 25 ? 2 : 3;
    }
}
