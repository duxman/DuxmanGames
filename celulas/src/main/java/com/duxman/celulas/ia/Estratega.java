package com.duxman.celulas.ia;

import com.duxman.celulas.motor.Camino;
import com.duxman.celulas.motor.Mapa;
import com.duxman.celulas.motor.Partida;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Decide por una colonia. Reúne las jugadas que parecen buenas, prueba cada una en una copia de la partida
 * unos segundos hacia delante y se queda con la que mejor la deja. Lo usan los rivales, los consejos y
 * la persona imaginaria con la que se prueban las fases.
 */
public final class Estratega {
    /** Segundos que mira hacia delante y paso con el que los simula. */
    private static final float HORIZONTE = 20, PASO = .2f;
    /** Lo que vale tener una célula, además de su energía. */
    private static final float VALOR_CELULA = 45;

    /** Lo que importa lo ajeno frente a lo propio. */
    private static final float PESO = 1;

    /** Una orden: abrir un camino o cortarlo. */
    public static final class Jugada implements Comparable<Jugada> {
        public final int de, a;
        /** -1 si es abrir. Si es cortar, por dónde. */
        public final float corte;
        /** Refuerzo que se recoge antes para hacer sitio al camino nuevo, o -1. */
        final int suelta;
        final float interes;

        Jugada(int de, int a, float corte, int suelta, float interes) {
            this.de = de;
            this.suelta = suelta;
            this.a = a;
            this.corte = corte;
            this.interes = interes;
        }

        public boolean abre() {
            return corte < 0;
        }

        public boolean hacer(Partida p, int quien) {
            if (suelta >= 0) {
                Camino viejo = p.camino(de, suelta);
                if (viejo != null) {
                    p.cortar(quien, viejo, 1);
                }
            }
            if (abre()) {
                return p.abrir(quien, de, a);
            }
            Camino c = p.camino(de, a);
            return c != null && p.cortar(quien, c, corte);
        }

        @Override
        public int compareTo(Jugada o) {
            return Float.compare(o.interes, interes);
        }
    }

    private final int quien;
    private final float nivel;
    private final Random azar;
    private float espera;

    /** @param nivel de 0 a 1: con más nivel decide más a menudo, compara más jugadas y se equivoca menos */
    public Estratega(int quien, float nivel, long semilla) {
        this.quien = quien;
        this.nivel = Math.max(0, Math.min(1, nivel));
        azar = new Random(semilla);
        // Los primeros segundos son para mirar el mapa.
        espera = 1.5f + 2.5f * (1 - this.nivel) + azar.nextFloat();
    }

    /** Deja pasar el tiempo y, cuando le toca, hace una jugada. */
    public void avanzar(Partida p, float dt) {
        espera -= dt;
        if (espera > 0 || p.terminada()) {
            return;
        }
        espera = (5.5f - 4.6f * nivel) * (.7f + .6f * azar.nextFloat());
        Jugada j = mejor(p);
        if (j != null) {
            j.hacer(p, quien);
        }
    }

    /** La mejor jugada ahora mismo, o null si lo mejor es esperar. */
    public Jugada mejor(Partida p) {
        List<Jugada> todas = candidatas(p);
        if (todas.isEmpty()) {
            return null;
        }
        Collections.sort(todas);
        int cuantas = Math.min(todas.size(), 6 + Math.round(18 * nivel));
        float mejor = valorTras(p, null) + 1;
        Jugada elegida = null;
        for (int i = 0; i < cuantas; i++) {
            Jugada j = todas.get(i);
            float v = valorTras(p, j) + (float) azar.nextGaussian() * 34 * (1 - nivel) * (1 - nivel);
            if (v > mejor) {
                mejor = v;
                elegida = j;
            }
        }
        return elegida;
    }

    private List<Jugada> candidatas(Partida p) {
        Mapa m = p.mapa;
        List<Jugada> todas = new ArrayList<Jugada>();
        float[] recibe = new float[m.n];
        for (Camino c : p.caminos) {
            if (p.dueno[c.de] == quien && p.dueno[c.a] != quien) {
                recibe[c.a] += Partida.ritmo(p.energia[c.de]);
            }
        }
        for (int de = 0; de < m.n; de++) {
            if (p.dueno[de] != quien) {
                continue;
            }
            for (int a = 0; a < m.n; a++) {
                Partida.Pega pega = p.pega(quien, de, a);
                int suelta = -1;
                if (pega == Partida.Pega.LLENA && p.dueno[a] != quien && p.energia[de] > p.precio(de, a) + 5) {
                    suelta = refuerzo(p, de);
                }
                if (pega != Partida.Pega.NINGUNA && suelta < 0) {
                    continue;
                }
                float lejos = m.distancia(de, a), i = p.energia[de] * .2f - lejos * 3;
                if (p.dueno[a] == quien) {
                    // Reforzar: interesa si la atacan, o para acercar energía al frente.
                    i += (p.atacada[a] > 0 ? 25 : -14) + (m.tope[a] - p.energia[a]) * .1f;
                } else {
                    // Mejor las que caen pronto, y rematar lo ya empezado.
                    i += 30 - p.energia[a] * .5f + recibe[a] * 4 + (p.dueno[a] == Partida.NADIE ? 6 : 10) + (p.capsulas[a] != null ? 8 : 0);
                    Camino ataque = p.camino(a, de);
                    if (ataque != null) {
                        // Devolver un ataque es gratis y casi siempre conviene.
                        i += 40;
                    }
                }
                todas.add(new Jugada(de, a, -1, suelta, i));
            }
        }
        for (Camino c : p.caminos) {
            if (p.dueno[c.de] != quien || !c.conectado && !c.choca) {
                continue;
            }
            boolean ajena = p.dueno[c.a] != quien;
            // Lanzarlo todo remata a una célula que ya casi no tiene energía.
            todas.add(new Jugada(c.de, c.a, .03f, -1, ajena ? c.carga() >= p.energia[c.a] ? 60 : 8 : 4));
            todas.add(new Jugada(c.de, c.a, 1, -1, p.atacada[c.de] > 0 ? 22 : ajena ? 0 : p.parado(c) ? 40 : 12));
        }
        return todas;
    }

    /** Una célula propia a la que esta refuerza, o -1. */
    private int refuerzo(Partida p, int de) {
        for (Camino c : p.caminos) {
            if (c.de == de && c.conectado && p.dueno[c.a] == quien) {
                return c.a;
            }
        }
        return -1;
    }

    private float valorTras(Partida p, Jugada j) {
        Partida copia = p.copiar();
        if (j != null && !j.hacer(copia, quien)) {
            return -1e6f;
        }
        for (float t = 0; t < HORIZONTE; t += PASO) {
            copia.paso(PASO);
        }
        return valor(copia);
    }

    /** Lo buena que es una situación para esta colonia. */
    private float valor(Partida p) {
        float v = 0;
        // Cuanto más dura la partida, menos vale guardar energía y más gastarla en atacar.
        float ahorro = Math.max(.15f, .7f - Math.max(0, p.segundos() - 60) / 150);
        for (int i = 0; i < p.mapa.n; i++) {
            if (p.dueno[i] == quien) {
                v += VALOR_CELULA + p.mapa.tope[i] * .15f + p.energia[i] * ahorro;
            } else if (p.dueno[i] == Partida.NADIE) {
                // Gastar una célula de nadie acerca su conquista, pero solo si es uno quien la está gastando.
                v -= (atacadaPor(p, i) ? p.energia[i] : p.mapa.energia[i]) * 1.1f + (p.capsulas[i] != null ? 12 : 0);
            } else {
                v -= (VALOR_CELULA + p.energia[i]) * PESO;
            }
        }
        for (Camino c : p.caminos) {
            boolean mio = p.dueno[c.de] == quien;
            v += (mio ? ahorro : -.4f) * c.carga();
            if (mio && p.parado(c)) {
                // Ocupa sitio y no sirve de nada.
                v -= 5;
            }
        }
        return v;
    }

    private boolean atacadaPor(Partida p, int celula) {
        for (int i = 0; i < p.caminos.size(); i++) {
            Camino c = p.caminos.get(i);
            if (c.a == celula && p.dueno[c.de] == quien) {
                return true;
            }
        }
        return false;
    }
}
