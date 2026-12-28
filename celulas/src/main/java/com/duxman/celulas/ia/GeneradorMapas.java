package com.duxman.celulas.ia;

import com.duxman.celulas.motor.Mapa;
import com.duxman.celulas.motor.Partida;
import com.duxman.celulas.motor.Potenciador;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Coloca células, colonias y barreras. Con el mismo número de fase y la misma semilla sale el mismo mapa. */
public final class GeneradorMapas {
    private static final float BORDE = 1.05f;

    private GeneradorMapas() {
    }

    public static int rivales(int fase) {
        // De vez en cuando se vuelve a uno o dos, para que no sean todas iguales.
        return fase < 4 ? 1 : fase < 9 ? 1 + fase % 2 : fase % 5 == 0 ? 1 : 2 + fase % 2;
    }

    public static Mapa crear(int fase, long semilla) {
        Random azar = new Random(semilla * 7919 + fase);
        for (int intento = 0; ; intento++) {
            // Si con barreras no sale un mapa bien unido, se va quitando alguna.
            Mapa m = probar(fase, azar, Math.max(0, barreras(fase) - intento / 15));
            if (m != null) {
                return m;
            }
        }
    }

    private static int barreras(int fase) {
        return fase < 6 ? 0 : Math.min(4, 1 + (fase - 6) / 5 + fase % 2);
    }

    private static Mapa probar(int fase, Random azar, int barreras) {
        int colonias = 1 + rivales(fase);
        int n = Math.min(14, 4 + fase / 2 + colonias - 2 + (fase > 3 ? azar.nextInt(3) : 0));
        float separa = n < 7 ? 2.7f : n < 11 ? 2.3f : 2f;
        List<float[]> puntos = new ArrayList<float[]>();
        for (int i = 0; i < 600 && puntos.size() < n; i++) {
            float px = BORDE + azar.nextFloat() * (Mapa.ANCHO - 2 * BORDE), py = BORDE + azar.nextFloat() * (Mapa.ALTO - 2 * BORDE);
            boolean cabe = true;
            for (float[] q : puntos) {
                cabe &= Math.hypot(px - q[0], py - q[1]) >= separa;
            }
            if (cabe) {
                puntos.add(new float[] {px, py});
            }
        }
        if (puntos.size() < n) {
            return null;
        }
        float[] x = new float[n], y = new float[n], tope = new float[n], energia = new float[n];
        int[] dueno = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = puntos.get(i)[0];
            y[i] = puntos.get(i)[1];
            float t = azar.nextFloat();
            tope[i] = t < .45f ? Partida.PEQUENA : t < .82f ? Partida.MEDIANA : Partida.GRANDE;
            energia[i] = Math.round(tope[i] * (.16f + .16f * azar.nextFloat()));
        }
        // La persona empieza abajo, donde llega el pulgar; los rivales, lo más lejos posible de los demás.
        int[] casa = new int[colonias];
        for (int i = 1; i < n; i++) {
            if (y[i] + Math.abs(x[i] - Mapa.ANCHO / 2) * .5f < y[casa[0]] + Math.abs(x[casa[0]] - Mapa.ANCHO / 2) * .5f) {
                casa[0] = i;
            }
        }
        for (int k = 1; k < colonias; k++) {
            float mejor = -1;
            for (int i = 0; i < n; i++) {
                float cerca = Float.MAX_VALUE;
                for (int j = 0; j < k; j++) {
                    cerca = Math.min(cerca, (float) Math.hypot(x[i] - x[casa[j]], y[i] - y[casa[j]]));
                }
                if (cerca > mejor) {
                    mejor = cerca;
                    casa[k] = i;
                }
            }
            if (mejor < 3.2f) {
                return null;
            }
        }
        for (int k = 0; k < colonias; k++) {
            dueno[casa[k]] = k + 1;
            tope[casa[k]] = Partida.MEDIANA;
            energia[casa[k]] = fase == 1 && k == 1 ? 26 : 40;
        }
        float[][] muros = new float[barreras][];
        for (int i = 0; i < barreras; i++) {
            muros[i] = barrera(x, y, azar);
            if (muros[i] == null) {
                return null;
            }
        }
        Mapa m = new Mapa(x, y, tope, dueno, energia, muros, capsulas(fase, dueno, azar.nextLong()));
        return m.conectado() && salidas(m, casa) ? m : null;
    }

    /** Reparte potenciadores entre las células de nadie: uno al principio y hasta tres más adelante. */
    private static Potenciador[] capsulas(int fase, int[] dueno, long semilla) {
        Random azar = new Random(semilla);
        Potenciador[] c = new Potenciador[dueno.length];
        int libres = 0;
        for (int d : dueno) {
            libres += d == Partida.NADIE ? 1 : 0;
        }
        int quedan = Math.min(libres, fase < 5 ? 1 : fase < 12 ? 2 : 3);
        while (quedan > 0) {
            int i = azar.nextInt(dueno.length);
            if (dueno[i] == Partida.NADIE && c[i] == null) {
                c[i] = Potenciador.values()[azar.nextInt(Potenciador.values().length)];
                quedan--;
            }
        }
        return c;
    }

    /** Cada colonia necesita al menos dos sitios adonde ir. */
    private static boolean salidas(Mapa m, int[] casa) {
        for (int c : casa) {
            int n = 0;
            for (int i = 0; i < m.n; i++) {
                n += m.libre(c, i) ? 1 : 0;
            }
            if (n < 2) {
                return false;
            }
        }
        return true;
    }

    private static float[] barrera(float[] x, float[] y, Random azar) {
        for (int i = 0; i < 60; i++) {
            float g = azar.nextFloat() * (float) Math.PI, l = .7f + azar.nextFloat() * .8f;
            float cx = 1.2f + azar.nextFloat() * (Mapa.ANCHO - 2.4f), cy = 2 + azar.nextFloat() * (Mapa.ALTO - 4);
            float dx = (float) Math.cos(g) * l, dy = (float) Math.sin(g) * l;
            float[] m = {cx - dx, cy - dy, cx + dx, cy + dy};
            boolean cabe = m[0] > .3f && m[2] > .3f && m[0] < Mapa.ANCHO - .3f && m[2] < Mapa.ANCHO - .3f;
            for (int k = 0; k < x.length; k++) {
                cabe &= com.duxman.celulas.motor.Geometria.aSegmento(x[k], y[k], m[0], m[1], m[2], m[3]) > 1.15f;
            }
            if (cabe) {
                return m;
            }
        }
        return null;
    }
}
