package com.duxman.diamantes.ia;

import com.duxman.diamantes.motor.Gema;
import com.duxman.diamantes.motor.Movimiento;
import com.duxman.diamantes.motor.Paso;
import com.duxman.diamantes.motor.Poder;
import com.duxman.diamantes.motor.Progreso;
import com.duxman.diamantes.motor.Tablero;

import java.util.List;
import java.util.Random;

/** Valora jugadas. Sirve para simular partidas, dar pistas y medir cómo juega la persona. */
public final class Estratega {
    private Estratega() {
    }

    /** Cuánto acerca una jugada a los objetivos, sin mirar qué gemas van a caer. */
    public static float valorar(Tablero tablero, Movimiento m, Progreso falta) {
        Tablero t = tablero.copiaACiegas();
        int[] recoger = falta.recoger.clone();
        boolean puntua = falta.puntos < falta.puntosObjetivo;
        float valor = 0;
        t.intercambiar(m);
        Paso p;
        while ((p = t.resolver()) != null) {
            for (Paso.Rotura r : p.roturas) {
                int color = r.gema.color;
                if (color != Gema.SIN_COLOR && recoger[color] > 0) {
                    recoger[color]--;
                    valor += 10;
                }
                valor -= 0.6f * valorDe(r.gema.poder);
            }
            for (Paso.Creacion c : p.creaciones) {
                valor += valorDe(c.gema.poder);
            }
            valor += 14 * p.hielos.size();
            valor += p.puntos * (puntua ? 0.2f : 0.02f);
        }
        return valor;
    }

    private static float valorDe(Poder poder) {
        switch (poder) {
            case FILA:
            case COLUMNA:
                return 18;
            case CRUZ:
                return 28;
            case ARCOIRIS:
                return 40;
            default:
                return 0;
        }
    }

    public static Movimiento mejor(Tablero tablero, Progreso falta) {
        Movimiento mejor = null;
        float max = Float.NEGATIVE_INFINITY;
        for (Movimiento m : tablero.movimientos()) {
            float v = valorar(tablero, m, falta);
            if (v > max) {
                max = v;
                mejor = m;
            }
        }
        return mejor;
    }

    /** Calidad de una jugada: 0 si era la peor posible, 1 si era la mejor. */
    public static float calidad(Tablero tablero, Movimiento elegido, Progreso falta) {
        float min = Float.POSITIVE_INFINITY;
        float max = Float.NEGATIVE_INFINITY;
        for (Movimiento m : tablero.movimientos()) {
            float v = valorar(tablero, m, falta);
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        float mia = valorar(tablero, elegido, falta);
        return max - min < 0.01f ? 1 : Math.max(0, Math.min(1, (mia - min) / (max - min)));
    }

    /** Juega como alguien que acierta la mejor jugada con probabilidad {@code acierto}. */
    static Movimiento comoPersona(Tablero tablero, Progreso falta, float acierto, Random azar) {
        if (azar.nextFloat() < acierto) {
            return mejor(tablero, falta);
        }
        List<Movimiento> lista = tablero.movimientos();
        return lista.get(azar.nextInt(lista.size()));
    }
}
