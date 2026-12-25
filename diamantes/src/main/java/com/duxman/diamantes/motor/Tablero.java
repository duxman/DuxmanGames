package com.duxman.diamantes.motor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Reglas del juego, sin nada de gráficos. La fila 0 es la de arriba.
 * La IA usa esta misma clase para simular partidas, así que juega con las reglas reales.
 */
public final class Tablero {
    public static final int FILAS = 9;
    public static final int COLUMNAS = 8;
    public static final int PUNTOS_GEMA = 10;
    public static final int PUNTOS_HIELO = 20;

    public final Gema[][] gemas = new Gema[FILAS][COLUMNAS];
    public final int[][] hielo = new int[FILAS][COLUMNAS];
    public final boolean[][] hueco;
    public final int colores;
    /** Filas o columnas que rompen las potenciadoras creadas en esta fase. */
    public final int grosor;

    private final Random azar;
    /** Si es true entran gemas desconocidas, para que la IA no vea el futuro. */
    private final boolean aCiegas;
    private int cascada;
    private Movimiento ultimo;
    private boolean combinacionPendiente;

    public Tablero(boolean[][] hueco, int[][] hielo, int colores, int grosor, Random azar) {
        this.hueco = hueco;
        this.colores = colores;
        this.grosor = grosor;
        this.azar = azar;
        this.aCiegas = false;
        for (int f = 0; f < FILAS; f++) {
            System.arraycopy(hielo[f], 0, this.hielo[f], 0, COLUMNAS);
        }
        rellenarNuevo();
    }

    private Tablero(Tablero o) {
        hueco = o.hueco;
        colores = o.colores;
        grosor = o.grosor;
        azar = o.azar;
        aCiegas = true;
        for (int f = 0; f < FILAS; f++) {
            for (int c = 0; c < COLUMNAS; c++) {
                gemas[f][c] = o.gemas[f][c] == null ? null : o.gemas[f][c].copia();
                hielo[f][c] = o.hielo[f][c];
            }
        }
    }

    /** Copia para evaluar una jugada sin conocer las gemas que van a caer. */
    public Tablero copiaACiegas() {
        return new Tablero(this);
    }

    public static boolean dentro(int f, int c) {
        return f >= 0 && f < FILAS && c >= 0 && c < COLUMNAS;
    }

    public boolean jugable(int f, int c) {
        return dentro(f, c) && !hueco[f][c];
    }

    // ---------------------------------------------------------------- relleno

    private void rellenarNuevo() {
        do {
            for (int f = 0; f < FILAS; f++) {
                for (int c = 0; c < COLUMNAS; c++) {
                    if (hueco[f][c]) {
                        continue;
                    }
                    int color;
                    do {
                        color = azar.nextInt(colores);
                    } while ((colorEn(f, c - 1) == color && colorEn(f, c - 2) == color)
                        || (colorEn(f - 1, c) == color && colorEn(f - 2, c) == color));
                    gemas[f][c] = new Gema(color);
                }
            }
        } while (movimientos().isEmpty());
    }

    private int colorEn(int f, int c) {
        return jugable(f, c) && gemas[f][c] != null ? gemas[f][c].color : Gema.SIN_COLOR;
    }

    /** Mezcla las gemas hasta que haya jugada y ninguna combinación hecha. Conserva las potenciadoras. */
    public void barajar() {
        List<Gema> todas = new ArrayList<Gema>();
        for (int f = 0; f < FILAS; f++) {
            for (int c = 0; c < COLUMNAS; c++) {
                if (gemas[f][c] != null) {
                    todas.add(gemas[f][c]);
                }
            }
        }
        for (int intento = 0; ; intento++) {
            if (intento > 60) {
                // Con estos colores no sale: se repintan las gemas normales y se vuelve a probar.
                for (Gema g : todas) {
                    if (!g.esPotenciadora()) {
                        g.color = azar.nextInt(colores);
                    }
                }
            }
            Collections.shuffle(todas, azar);
            int i = 0;
            for (int f = 0; f < FILAS; f++) {
                for (int c = 0; c < COLUMNAS; c++) {
                    if (!hueco[f][c]) {
                        gemas[f][c] = todas.get(i++);
                    }
                }
            }
            if (!hayCombinacion() && !movimientos().isEmpty()) {
                return;
            }
        }
    }

    // ------------------------------------------------------------ movimientos

    public List<Movimiento> movimientos() {
        List<Movimiento> lista = new ArrayList<Movimiento>();
        for (int f = 0; f < FILAS; f++) {
            for (int c = 0; c < COLUMNAS; c++) {
                if (esValido(f, c, f, c + 1)) {
                    lista.add(new Movimiento(f, c, f, c + 1));
                }
                if (esValido(f, c, f + 1, c)) {
                    lista.add(new Movimiento(f, c, f + 1, c));
                }
            }
        }
        return lista;
    }

    public boolean esValido(int f1, int c1, int f2, int c2) {
        if (!jugable(f1, c1) || !jugable(f2, c2) || Math.abs(f1 - f2) + Math.abs(c1 - c2) != 1) {
            return false;
        }
        Gema a = gemas[f1][c1];
        Gema b = gemas[f2][c2];
        if (a == null || b == null) {
            return false;
        }
        if (seCombinan(a, b)) {
            return true;
        }
        if (a.color == b.color) {
            return false;
        }
        gemas[f1][c1] = b;
        gemas[f2][c2] = a;
        boolean ok = lineaEn(f1, c1) || lineaEn(f2, c2);
        gemas[f1][c1] = a;
        gemas[f2][c2] = b;
        return ok;
    }

    /** Dos potenciadoras, o un arcoíris con cualquier gema conocida, se activan al juntarlas. */
    private static boolean seCombinan(Gema a, Gema b) {
        if (a.poder == Poder.ARCOIRIS) {
            return b.poder == Poder.ARCOIRIS || b.color != Gema.SIN_COLOR;
        }
        if (b.poder == Poder.ARCOIRIS) {
            return a.color != Gema.SIN_COLOR;
        }
        return a.esPotenciadora() && b.esPotenciadora();
    }

    private boolean lineaEn(int f, int c) {
        int color = colorEn(f, c);
        if (color == Gema.SIN_COLOR) {
            return false;
        }
        return 1 + contar(f, c, 0, 1, color) + contar(f, c, 0, -1, color) >= 3
            || 1 + contar(f, c, 1, 0, color) + contar(f, c, -1, 0, color) >= 3;
    }

    private int contar(int f, int c, int df, int dc, int color) {
        int n = 0;
        while (colorEn(f + df * (n + 1), c + dc * (n + 1)) == color) {
            n++;
        }
        return n;
    }

    private boolean hayCombinacion() {
        for (int f = 0; f < FILAS; f++) {
            for (int c = 0; c < COLUMNAS; c++) {
                if (lineaEn(f, c)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Hace el intercambio. Hay que llamar después a {@link #resolver()} hasta que devuelva null. */
    public void intercambiar(Movimiento m) {
        Gema a = gemas[m.f1][m.c1];
        Gema b = gemas[m.f2][m.c2];
        combinacionPendiente = seCombinan(a, b);
        gemas[m.f1][m.c1] = b;
        gemas[m.f2][m.c2] = a;
        ultimo = m;
        cascada = 0;
    }

    // ------------------------------------------------------------- reacciones

    /** Resuelve una reacción completa (romper, crear, caer y rellenar), o devuelve null si está quieto. */
    public Paso resolver() {
        Paso paso = new Paso();
        boolean[][] romper = new boolean[FILAS][COLUMNAS];
        ArrayDeque<int[]> cola = new ArrayDeque<int[]>();
        boolean algo;
        if (combinacionPendiente) {
            combinacionPendiente = false;
            combinarPotenciadoras(paso, romper, cola);
            algo = true;
        } else {
            algo = buscarGrupos(paso, romper, cola);
        }
        if (!algo) {
            ultimo = null;
            return null;
        }
        cascada++;
        paso.cascada = cascada;

        while (!cola.isEmpty()) {
            int[] p = cola.poll();
            Gema g = gemas[p[0]][p[1]];
            if (g.esPotenciadora()) {
                int color = g.poder == Poder.ARCOIRIS ? colorMasComun() : g.color;
                disparar(paso, romper, cola, g.poder, p[0], p[1], g.grosor, color);
            }
        }

        for (int f = 0; f < FILAS; f++) {
            for (int c = 0; c < COLUMNAS; c++) {
                if (!romper[f][c]) {
                    continue;
                }
                paso.roturas.add(new Paso.Rotura(gemas[f][c], f, c));
                paso.puntos += PUNTOS_GEMA * cascada;
                gemas[f][c] = null;
                if (hielo[f][c] > 0) {
                    hielo[f][c]--;
                    paso.hielos.add(new int[] {f, c});
                    paso.puntos += PUNTOS_HIELO;
                }
            }
        }
        for (Paso.Creacion cr : paso.creaciones) {
            gemas[cr.f][cr.c] = cr.gema;
        }
        caer(paso);
        ultimo = null;
        return paso;
    }

    private void marcar(boolean[][] romper, ArrayDeque<int[]> cola, int f, int c) {
        if (jugable(f, c) && !romper[f][c] && gemas[f][c] != null) {
            romper[f][c] = true;
            cola.add(new int[] {f, c});
        }
    }

    private void disparar(Paso paso, boolean[][] romper, ArrayDeque<int[]> cola,
                          Poder poder, int f, int c, int ancho, int color) {
        paso.disparos.add(new Paso.Disparo(poder, f, c, ancho, color));
        if (poder == Poder.FILA || poder == Poder.CRUZ) {
            int ini = inicioFranja(f, ancho, FILAS);
            for (int i = ini; i < ini + ancho; i++) {
                for (int j = 0; j < COLUMNAS; j++) {
                    marcar(romper, cola, i, j);
                }
            }
        }
        if (poder == Poder.COLUMNA || poder == Poder.CRUZ) {
            int ini = inicioFranja(c, ancho, COLUMNAS);
            for (int j = ini; j < ini + ancho; j++) {
                for (int i = 0; i < FILAS; i++) {
                    marcar(romper, cola, i, j);
                }
            }
        }
        if (poder == Poder.ARCOIRIS) {
            for (int i = 0; i < FILAS; i++) {
                for (int j = 0; j < COLUMNAS; j++) {
                    if (color != Gema.SIN_COLOR && colorEn(i, j) == color) {
                        marcar(romper, cola, i, j);
                    }
                }
            }
        }
    }

    /** Primera línea de una franja de ese ancho que contiene a {@code centro} sin salirse. */
    public static int inicioFranja(int centro, int ancho, int total) {
        return Math.max(0, Math.min(total - ancho, centro - (ancho - 1) / 2));
    }

    private int colorMasComun() {
        int[] n = new int[colores];
        int mejor = Gema.SIN_COLOR;
        for (int f = 0; f < FILAS; f++) {
            for (int c = 0; c < COLUMNAS; c++) {
                int color = colorEn(f, c);
                if (color != Gema.SIN_COLOR) {
                    n[color]++;
                    if (mejor == Gema.SIN_COLOR || n[color] > n[mejor]) {
                        mejor = color;
                    }
                }
            }
        }
        return mejor;
    }

    private void combinarPotenciadoras(Paso paso, boolean[][] romper, ArrayDeque<int[]> cola) {
        Gema a = gemas[ultimo.f2][ultimo.c2]; // la que ha movido el jugador, ya en su destino
        Gema b = gemas[ultimo.f1][ultimo.c1];
        boolean arcoA = a.poder == Poder.ARCOIRIS;
        boolean arcoB = b.poder == Poder.ARCOIRIS;
        if (arcoA && arcoB) {
            // Dos arcoíris: se rompe el tablero entero.
            for (int color = 0; color < colores; color++) {
                paso.disparos.add(new Paso.Disparo(Poder.ARCOIRIS, ultimo.f2, ultimo.c2, 0, color));
            }
            // Los propios arcoíris no vuelven a dispararse.
            romper[ultimo.f1][ultimo.c1] = true;
            romper[ultimo.f2][ultimo.c2] = true;
            for (int f = 0; f < FILAS; f++) {
                for (int c = 0; c < COLUMNAS; c++) {
                    marcar(romper, cola, f, c);
                }
            }
            return;
        }
        if (arcoA || arcoB) {
            Gema otra = arcoA ? b : a;
            int fa = arcoA ? ultimo.f2 : ultimo.f1;
            int ca = arcoA ? ultimo.c2 : ultimo.c1;
            romper[fa][ca] = true;
            if (otra.esPotenciadora()) {
                // Todas las gemas de ese color heredan el poder y se disparan.
                for (int f = 0; f < FILAS; f++) {
                    for (int c = 0; c < COLUMNAS; c++) {
                        if (colorEn(f, c) == otra.color && !gemas[f][c].esPotenciadora()) {
                            gemas[f][c].poder = otra.poder;
                            gemas[f][c].grosor = otra.grosor;
                        }
                    }
                }
            }
            disparar(paso, romper, cola, Poder.ARCOIRIS, fa, ca, 0, otra.color);
            return;
        }
        marcar(romper, cola, ultimo.f2, ultimo.c2);
        marcar(romper, cola, ultimo.f1, ultimo.c1);
        // Dos potenciadoras de la misma dirección: además se abre en cruz.
        if (a.poder == b.poder && a.poder != Poder.CRUZ) {
            disparar(paso, romper, cola, a.poder == Poder.FILA ? Poder.COLUMNA : Poder.FILA,
                ultimo.f2, ultimo.c2, a.grosor, a.color);
        }
    }

    private boolean buscarGrupos(Paso paso, boolean[][] romper, ArrayDeque<int[]> cola) {
        int[][] largoH = new int[FILAS][COLUMNAS];
        int[][] largoV = new int[FILAS][COLUMNAS];
        boolean hay = false;
        for (int f = 0; f < FILAS; f++) {
            for (int c = 0; c < COLUMNAS; c++) {
                int color = colorEn(f, c);
                if (color == Gema.SIN_COLOR) {
                    continue;
                }
                int h = 1 + contar(f, c, 0, 1, color) + contar(f, c, 0, -1, color);
                int v = 1 + contar(f, c, 1, 0, color) + contar(f, c, -1, 0, color);
                largoH[f][c] = h >= 3 ? h : 0;
                largoV[f][c] = v >= 3 ? v : 0;
                hay |= h >= 3 || v >= 3;
            }
        }
        if (!hay) {
            return false;
        }
        boolean[][] visto = new boolean[FILAS][COLUMNAS];
        for (int f = 0; f < FILAS; f++) {
            for (int c = 0; c < COLUMNAS; c++) {
                if (!visto[f][c] && largoH[f][c] + largoV[f][c] > 0) {
                    procesarGrupo(paso, romper, cola, largoH, largoV, visto, f, c);
                }
            }
        }
        return true;
    }

    private void procesarGrupo(Paso paso, boolean[][] romper, ArrayDeque<int[]> cola,
                               int[][] largoH, int[][] largoV, boolean[][] visto, int f0, int c0) {
        int color = colorEn(f0, c0);
        List<int[]> grupo = new ArrayList<int[]>();
        ArrayDeque<int[]> pendientes = new ArrayDeque<int[]>();
        visto[f0][c0] = true;
        pendientes.add(new int[] {f0, c0});
        int maxH = 0;
        int maxV = 0;
        int[] cruce = null;
        while (!pendientes.isEmpty()) {
            int[] p = pendientes.poll();
            grupo.add(p);
            int h = largoH[p[0]][p[1]];
            int v = largoV[p[0]][p[1]];
            maxH = Math.max(maxH, h);
            maxV = Math.max(maxV, v);
            if (h > 0 && v > 0) {
                cruce = p;
            }
            if (h > 0) {
                extender(pendientes, visto, p, 0, 1, color);
                extender(pendientes, visto, p, 0, -1, color);
            }
            if (v > 0) {
                extender(pendientes, visto, p, 1, 0, color);
                extender(pendientes, visto, p, -1, 0, color);
            }
        }
        for (int[] p : grupo) {
            marcar(romper, cola, p[0], p[1]);
        }

        Poder poder = Poder.NINGUNO;
        if (Math.max(maxH, maxV) >= 5) {
            poder = Poder.ARCOIRIS;
        } else if (cruce != null) {
            poder = Poder.CRUZ;
        } else if (maxH == 4) {
            poder = Poder.FILA;
        } else if (maxV == 4) {
            poder = Poder.COLUMNA;
        }
        if (poder == Poder.NINGUNO) {
            return;
        }
        int[] sitio = cruce != null ? cruce : grupo.get(grupo.size() / 2);
        for (int[] p : grupo) {
            // Nace donde el jugador ha soltado la gema.
            if (ultimo != null && ((p[0] == ultimo.f1 && p[1] == ultimo.c1)
                || (p[0] == ultimo.f2 && p[1] == ultimo.c2))) {
                sitio = p;
            }
        }
        Gema nueva = poder == Poder.ARCOIRIS
            ? new Gema(Gema.SIN_COLOR, poder, 0) : new Gema(color, poder, grosor);
        paso.creaciones.add(new Paso.Creacion(nueva, sitio[0], sitio[1]));
    }

    private void extender(ArrayDeque<int[]> pendientes, boolean[][] visto, int[] p,
                          int df, int dc, int color) {
        int f = p[0] + df;
        int c = p[1] + dc;
        while (colorEn(f, c) == color) {
            if (!visto[f][c]) {
                visto[f][c] = true;
                pendientes.add(new int[] {f, c});
            }
            f += df;
            c += dc;
        }
    }

    private void caer(Paso paso) {
        for (int c = 0; c < COLUMNAS; c++) {
            int destino = FILAS - 1;
            for (int f = FILAS - 1; f >= 0; f--) {
                if (gemas[f][c] == null) {
                    continue;
                }
                while (hueco[destino][c]) {
                    destino--;
                }
                if (destino != f) {
                    gemas[destino][c] = gemas[f][c];
                    gemas[f][c] = null;
                    paso.caidas.add(new Paso.Caida(gemas[destino][c], f, destino, c));
                }
                destino--;
            }
            int entrada = -1;
            for (int f = destino; f >= 0; f--) {
                if (hueco[f][c]) {
                    continue;
                }
                Gema g = new Gema(aCiegas ? Gema.SIN_COLOR : azar.nextInt(colores));
                gemas[f][c] = g;
                paso.caidas.add(new Paso.Caida(g, entrada--, f, c));
            }
        }
    }
}
