package com.duxman.diamantes.ia;

import com.duxman.diamantes.motor.Fase;
import com.duxman.diamantes.motor.Movimiento;
import com.duxman.diamantes.motor.Paso;
import com.duxman.diamantes.motor.Progreso;
import com.duxman.diamantes.motor.Tablero;

import java.util.Arrays;
import java.util.Random;

/**
 * Crea fases sin fin. El número de fase decide la forma y los objetivos; después la IA juega
 * la fase muchas veces imitando a la persona y fija los movimientos para que la probabilidad
 * de ganar sea la buscada.
 */
public final class GeneradorFases {
    private static final int F = Tablero.FILAS;
    private static final int C = Tablero.COLUMNAS;
    private static final int PARTIDAS_PRUEBA = 10;
    private static final int PARTIDAS_FINALES = 60;
    private static final int TOPE = 70;
    static final int MOV_MIN = 8;
    static final int MOV_MAX = 45;

    private GeneradorFases() {
    }

    public static Fase generar(int numero, ModeloJugador jugador) {
        float acierto = jugador.acierto();
        Random simulacion = new Random(numero * 31L + jugador.jugadas);
        int duracion = duracion(numero);

        // Primero se ajusta el tamaño de los objetivos para que la fase dure lo previsto.
        float escala = 1;
        Fase fase = construir(numero, escala);
        for (int i = 0; i < 4; i++) {
            int mediana = percentil(simular(fase, acierto, PARTIDAS_PRUEBA, simulacion), 0.5f);
            float factor = duracion / (float) Math.max(1, mediana);
            if (factor > 0.8f && factor < 1.25f) {
                break;
            }
            escala = Math.max(0.15f, Math.min(8, escala * factor));
            fase = construir(numero, escala);
        }

        // Después se eligen los movimientos según lo que han necesitado las partidas simuladas.
        float objetivo = objetivo(numero, jugador);
        int[] usados = simular(fase, acierto, PARTIDAS_FINALES, simulacion);
        for (int i = 0; i < 6 && percentil(usados, objetivo) > MOV_MAX; i++) {
            // Se haría eterna: se recortan los objetivos en lugar de dejarla casi imposible.
            escala *= 0.7f;
            fase = construir(numero, escala);
            usados = simular(fase, acierto, PARTIDAS_FINALES, simulacion);
        }
        fase.movimientos = Math.max(MOV_MIN, Math.min(MOV_MAX, percentil(usados, objetivo)));
        int ganadas = 0;
        for (int u : usados) {
            if (u <= fase.movimientos) {
                ganadas++;
            }
        }
        fase.probabilidad = ganadas / (float) usados.length;
        return fase;
    }

    /** Probabilidad de ganar que se busca: fácil al empezar, más exigente cada 5 fases. */
    static float objetivo(int numero, ModeloJugador jugador) {
        float p = Math.max(0.68f, 0.96f - 0.02f * (numero - 1));
        if (esDificil(numero)) {
            p -= 0.15f;
        }
        return Math.min(0.97f, p + 0.1f * jugador.derrotasSeguidas);
    }

    static boolean esDificil(int numero) {
        return numero % 5 == 0;
    }

    /** Movimientos que debería necesitar una partida normal. */
    static int duracion(int numero) {
        return Math.min(24, 11 + numero / 2) + numero * 7 % 5 - 2;
    }

    static int[] simular(Fase fase, float acierto, int partidas, Random azar) {
        int[] usados = new int[partidas];
        for (int i = 0; i < partidas; i++) {
            usados[i] = jugar(fase, acierto, TOPE, azar);
        }
        Arrays.sort(usados);
        return usados;
    }

    /** Movimientos que necesita una partida simulada; {@code tope + 1} si no lo consigue. */
    static int jugar(Fase fase, float acierto, int tope, Random azar) {
        Tablero t = fase.nuevoTablero(azar);
        Progreso falta = new Progreso(fase);
        for (int n = 1; n <= tope; n++) {
            Movimiento m = Estratega.comoPersona(t, falta, acierto, azar);
            t.intercambiar(m);
            Paso p;
            while ((p = t.resolver()) != null) {
                falta.sumar(p);
            }
            if (falta.completado()) {
                return n;
            }
            if (t.movimientos().isEmpty()) {
                t.barajar();
            }
        }
        return tope + 1;
    }

    private static int percentil(int[] ordenados, float p) {
        int i = (int) Math.ceil(p * ordenados.length) - 1;
        return ordenados[Math.max(0, Math.min(ordenados.length - 1, i))];
    }

    // ------------------------------------------------------- forma y objetivos

    /** La misma fase y escala dan siempre el mismo tablero y los mismos objetivos. */
    static Fase construir(int numero, float escala) {
        Random r = new Random(numero * 7919L + 12345);
        Fase fase = new Fase();
        fase.numero = numero;
        fase.dificil = esDificil(numero);
        fase.colores = numero <= 6 || r.nextInt(4) == 0 ? 5 : 6;
        fase.grosor = Fase.grosorDe(numero);
        fase.hueco = numero <= 3 ? new boolean[F][C] : forma(r);
        fase.hielo = new int[F][C];
        fase.recoger = new int[fase.colores];

        // 0: puntos, 1: recoger, 2: hielo, 3: recoger y hielo, 4: puntos y hielo
        int tipo = numero == 1 ? 1 : numero == 2 ? 0 : numero == 3 ? 2 : r.nextInt(5);
        boolean conHielo = tipo >= 2;
        boolean conRecoger = tipo == 1 || tipo == 3;
        float reparto = tipo >= 3 ? 0.6f : 1;
        // Se decide todo lo aleatorio antes de escalar, para que la escala no cambie la fase.
        int cuantosColores = 1 + r.nextInt(numero < 8 ? 2 : 3);
        int primero = r.nextInt(fase.colores);
        long semillaHielo = r.nextLong();
        if (conRecoger) {
            for (int i = 0; i < cuantosColores; i++) {
                fase.recoger[(primero + i * 2) % fase.colores] =
                    Math.max(6, Math.round(34 * escala * reparto / cuantosColores));
            }
        }
        if (tipo == 0 || tipo == 4) {
            fase.puntos = Math.max(300, Math.round(18 * escala * reparto) * 100);
        }
        if (conHielo) {
            ponerHielo(fase, Math.max(4, Math.round(22 * escala * reparto)), new Random(semillaHielo));
        }
        return fase;
    }

    /** Quita casillas de forma simétrica, sin dejar ninguna fuera de una línea de tres. */
    private static boolean[][] forma(Random r) {
        for (int intento = 0; intento < 20; intento++) {
            boolean[][] h = new boolean[F][C];
            int estilo = r.nextInt(5);
            if (estilo == 0) {
                return h;
            }
            int grupos = 1 + r.nextInt(4);
            for (int i = 0; i < grupos; i++) {
                int f = estilo == 1 ? 0 : r.nextInt(F);
                int c = estilo == 1 ? i : r.nextInt(C / 2);
                h[f][c] = true;
                h[f][C - 1 - c] = true;
                if (estilo >= 3 || estilo == 1) {
                    h[F - 1 - f][c] = true;
                    h[F - 1 - f][C - 1 - c] = true;
                }
            }
            if (formaValida(h)) {
                return h;
            }
        }
        return new boolean[F][C];
    }

    static boolean formaValida(boolean[][] h) {
        int libres = 0;
        for (int f = 0; f < F; f++) {
            for (int c = 0; c < C; c++) {
                if (h[f][c]) {
                    continue;
                }
                libres++;
                if (largo(h, f, c, 0, 1) < 3 && largo(h, f, c, 1, 0) < 3) {
                    return false;
                }
            }
        }
        return libres >= 54;
    }

    private static int largo(boolean[][] h, int f, int c, int df, int dc) {
        int n = 1;
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 1; Tablero.dentro(f + s * k * df, c + s * k * dc)
                && !h[f + s * k * df][c + s * k * dc]; k++) {
                n++;
            }
        }
        return n;
    }

    /** Reparte capas de hielo en simetría, empezando por el centro o por abajo. */
    private static void ponerHielo(Fase fase, int capas, Random r) {
        final int estilo = r.nextInt(3);
        int casillas = 0;
        for (boolean[] fila : fase.hueco) {
            for (boolean hueco : fila) {
                casillas += hueco ? 0 : 1;
            }
        }
        capas = Math.min(capas, casillas * 2);
        float[][] orden = new float[F][C];
        for (int f = 0; f < F; f++) {
            for (int c = 0; c < C / 2; c++) {
                float v = r.nextFloat() * 1.5f;
                if (estilo == 0) {
                    v += Math.abs(f - (F - 1) / 2f) + Math.abs(c - (C - 1) / 2f);
                } else if (estilo == 1) {
                    v += F - f;
                } else {
                    v += (f + c) % 2 * 10;
                }
                orden[f][c] = v;
                orden[f][C - 1 - c] = v;
            }
        }
        for (int capa = 1; capa <= 2 && capas > 0; capa++) {
            while (capas > 0) {
                int mf = -1;
                int mc = -1;
                for (int f = 0; f < F; f++) {
                    for (int c = 0; c < C; c++) {
                        if (!fase.hueco[f][c] && fase.hielo[f][c] < capa
                            && (mf < 0 || orden[f][c] < orden[mf][mc])) {
                            mf = f;
                            mc = c;
                        }
                    }
                }
                if (mf < 0) {
                    break;
                }
                fase.hielo[mf][mc]++;
                capas--;
            }
        }
    }
}
