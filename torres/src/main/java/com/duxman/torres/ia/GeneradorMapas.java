package com.duxman.torres.ia;

import com.duxman.torres.motor.Mapa;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Inventa el camino de cada fase: entra por arriba, serpentea sin tocarse y acaba en la base. */
public final class GeneradorMapas {
    private static final int[][] LADOS = {{0, -1}, {1, 0}, {-1, 0}, {0, 1}};
    private static final int FILA_BASE = 1;

    private GeneradorMapas() {
    }

    public static Mapa crear(int fase, Random azar) {
        // Un camino corto da menos tiempo para disparar. Las primeras fases son largas.
        int minimo = fase <= 3 ? 30 : 24;
        int maximo = minimo + 12;
        List<int[]> camino = null;
        for (int i = 0; i < 4000 && camino == null; i++) {
            camino = intentar(minimo, maximo, azar);
        }
        if (camino == null) {
            camino = serpiente();
        }
        return new Mapa(camino, obstaculos(camino, 7 + azar.nextInt(6), azar));
    }

    private static List<int[]> intentar(int minimo, int maximo, Random azar) {
        boolean[][] usado = new boolean[Mapa.COLUMNAS][Mapa.FILAS];
        List<int[]> camino = new ArrayList<int[]>();
        int c = 1 + azar.nextInt(Mapa.COLUMNAS - 2), f = Mapa.FILAS - 1;
        int[] rumbo = LADOS[0];
        camino.add(new int[] {c, f});
        usado[c][f] = true;
        // El primer paso es siempre hacia abajo, para que la entrada quede clara.
        while (camino.size() < maximo) {
            List<int[]> opciones = new ArrayList<int[]>();
            for (int[] l : LADOS) {
                if ((camino.size() > 1 || l == LADOS[0]) && cabe(usado, c + l[0], f + l[1])) {
                    opciones.add(l);
                    if (l == rumbo) {
                        opciones.add(l);
                        opciones.add(l);
                    }
                    if (l[1] == 0) {
                        opciones.add(l);
                    }
                }
            }
            if (opciones.isEmpty()) {
                return null;
            }
            rumbo = opciones.get(azar.nextInt(opciones.size()));
            c += rumbo[0];
            f += rumbo[1];
            camino.add(new int[] {c, f});
            usado[c][f] = true;
            if (f == FILA_BASE) {
                // En una esquina el castillo se saldría de la pantalla.
                boolean centrada = c > 0 && c < Mapa.COLUMNAS - 1;
                return centrada && camino.size() >= minimo ? camino : null;
            }
        }
        return null;
    }

    /** La casilla solo puede tocar el camino por la casilla de la que viene. */
    private static boolean cabe(boolean[][] usado, int c, int f) {
        if (c < 0 || c >= Mapa.COLUMNAS || f < FILA_BASE || f >= Mapa.FILAS || usado[c][f]) {
            return false;
        }
        int vecinos = 0;
        for (int[] l : LADOS) {
            int x = c + l[0], y = f + l[1];
            if (x >= 0 && x < Mapa.COLUMNAS && y >= 0 && y < Mapa.FILAS && usado[x][y]) {
                vecinos++;
            }
        }
        return vecinos == 1;
    }

    /** Camino fijo por si el azar no diera ninguno. */
    private static List<int[]> serpiente() {
        List<int[]> r = new ArrayList<int[]>();
        r.add(new int[] {1, 11});
        for (int c = 1; c <= 7; c++) {
            r.add(new int[] {c, 10});
        }
        r.add(new int[] {7, 9});
        r.add(new int[] {7, 8});
        for (int c = 7; c >= 1; c--) {
            r.add(new int[] {c, 7});
        }
        r.add(new int[] {1, 6});
        r.add(new int[] {1, 5});
        for (int c = 1; c <= 4; c++) {
            r.add(new int[] {c, 4});
        }
        r.add(new int[] {4, 3});
        r.add(new int[] {4, 2});
        r.add(new int[] {4, 1});
        return r;
    }

    private static List<int[]> obstaculos(List<int[]> camino, int cuantos, Random azar) {
        boolean[][] ocupado = new boolean[Mapa.COLUMNAS][Mapa.FILAS];
        for (int[] c : camino) {
            ocupado[c[0]][c[1]] = true;
        }
        List<int[]> r = new ArrayList<int[]>();
        while (r.size() < cuantos) {
            int c = azar.nextInt(Mapa.COLUMNAS), f = azar.nextInt(Mapa.FILAS);
            if (!ocupado[c][f]) {
                ocupado[c][f] = true;
                r.add(new int[] {c, f});
            }
        }
        return r;
    }
}
