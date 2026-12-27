package com.duxman.torres.ia;

import com.duxman.torres.motor.Fase;
import com.duxman.torres.motor.Mapa;
import com.duxman.torres.motor.Oleada;
import com.duxman.torres.motor.Partida;

import java.util.Random;

/**
 * Crea fases sin fin. Para saber cómo de duro puede ser un mapa, la IA lo juega entero varias
 * veces y busca la dureza máxima que ella misma aguanta; la fase pide solo una parte.
 */
public final class GeneradorFases {
    private static final int TANTEOS = 7;

    private GeneradorFases() {
    }

    public static Fase crear(int numero, ModeloJugador jugador) {
        return crear(numero, jugador.exigencia(numero));
    }

    /** La misma fase de una partida guardada, sin volver a medirla. */
    public static Fase rehacer(int numero, float fuerza) {
        return base(numero).conFuerza(fuerza);
    }

    static Fase crear(int numero, float exigencia) {
        Fase base = base(numero);
        return base.conFuerza(durezaMaxima(base) * exigencia);
    }

    private static Fase base(int numero) {
        long semilla = numero * 7919L + 13;
        Mapa mapa = GeneradorMapas.crear(numero, new Random(semilla));
        return new Fase(numero, semilla, mapa, 1);
    }

    /** Dureza a la que la IA empieza a perder, buscada por mitades. */
    static float durezaMaxima(Fase base) {
        double bajo = Math.log(.2), alto = Math.log(12);
        for (int i = 0; i < TANTEOS; i++) {
            double medio = (bajo + alto) / 2;
            Fase f = base.conFuerza((float) Math.exp(medio));
            // Dos series de oleadas distintas, para que no decida la suerte.
            if (gana(f, 1) && gana(f, 2)) {
                bajo = medio;
            } else {
                alto = medio;
            }
        }
        return (float) Math.exp(bajo);
    }

    private static boolean gana(Fase f, long serie) {
        Partida p = new Partida(f);
        Estratega e = new Estratega(f);
        Random azar = new Random(f.semilla + serie);
        while (!p.terminada()) {
            Oleada o = Recetas.alAzar(f, p.superadas(), azar);
            e.gastar(p, o);
            p.empezarOleada(o, 0);
            p.terminarOleada();
        }
        return p.ganada();
    }
}
