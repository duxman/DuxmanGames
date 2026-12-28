package com.duxman.celulas.motor;

/** Dónde está cada célula y cada barrera, y entre qué células cabe un camino recto. No cambia durante la partida. */
public final class Mapa {
    /** Medidas del campo. Una unidad es más o menos el ancho de una célula pequeña. */
    public static final float ANCHO = 9, ALTO = 13;
    /** Lo cerca que puede pasar un camino del centro de otra célula y de una barrera. */
    private static final float HUECO_CELULA = .72f, HUECO_BARRERA = .22f;

    public final int n;
    public final float[] x, y;
    /** Energía máxima de cada célula: {@link Partida#PEQUENA}, {@link Partida#MEDIANA} o {@link Partida#GRANDE}. */
    public final float[] tope;
    /** De quién es cada célula al empezar (0 es de nadie) y con cuánta energía. */
    public final int[] dueno;
    public final float[] energia;
    /** Potenciador que lleva cada célula de nadie, o null. */
    public final Potenciador[] capsulas;
    /** Cada barrera es un segmento: x1, y1, x2, y2. */
    public final float[][] barreras;
    private final float[] distancia;
    private final boolean[] libre;

    public Mapa(float[] x, float[] y, float[] tope, int[] dueno, float[] energia, float[][] barreras) {
        this(x, y, tope, dueno, energia, barreras, new Potenciador[x.length]);
    }

    public Mapa(float[] x, float[] y, float[] tope, int[] dueno, float[] energia, float[][] barreras, Potenciador[] capsulas) {
        this.n = x.length;
        this.x = x;
        this.y = y;
        this.tope = tope;
        this.dueno = dueno;
        this.energia = energia;
        this.barreras = barreras;
        this.capsulas = capsulas;
        distancia = new float[n * n];
        libre = new boolean[n * n];
        for (int a = 0; a < n; a++) {
            for (int b = 0; b < n; b++) {
                distancia[a * n + b] = (float) Math.hypot(x[a] - x[b], y[a] - y[b]);
                libre[a * n + b] = a != b && despejado(a, b);
            }
        }
    }

    public float distancia(int a, int b) {
        return distancia[a * n + b];
    }

    /** Si cabe un camino recto entre dos células: no puede cruzar otra célula ni una barrera. */
    public boolean libre(int a, int b) {
        return libre[a * n + b];
    }

    private boolean despejado(int a, int b) {
        for (int c = 0; c < n; c++) {
            if (c != a && c != b && Geometria.aSegmento(x[c], y[c], x[a], y[a], x[b], y[b]) < HUECO_CELULA) {
                return false;
            }
        }
        for (float[] m : barreras) {
            if (Geometria.entreSegmentos(x[a], y[a], x[b], y[b], m[0], m[1], m[2], m[3]) < HUECO_BARRERA) {
                return false;
            }
        }
        return true;
    }

    /** Si desde la primera célula se puede llegar a todas las demás, de camino en camino. */
    public boolean conectado() {
        boolean[] visto = new boolean[n];
        int[] cola = new int[n];
        int fin = 1;
        visto[0] = true;
        for (int i = 0; i < fin; i++) {
            for (int b = 0; b < n; b++) {
                if (!visto[b] && libre(cola[i], b)) {
                    visto[b] = true;
                    cola[fin++] = b;
                }
            }
        }
        return fin == n;
    }
}
