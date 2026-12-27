package com.duxman.torres.ia;

import com.duxman.torres.motor.Fase;
import com.duxman.torres.motor.Grupo;
import com.duxman.torres.motor.Mapa;
import com.duxman.torres.motor.Oleada;
import com.duxman.torres.motor.Partida;
import com.duxman.torres.motor.TipoEnemigo;
import com.duxman.torres.motor.TipoTorre;
import com.duxman.torres.motor.Torre;

/**
 * Decide qué conviene construir o mejorar: compara el daño que cada opción haría a la próxima
 * oleada, según el trozo de camino que cubre, con lo que cuesta. Da los consejos al jugador y
 * también juega solo para medir la dificultad de las fases.
 */
public final class Estratega {
    /** Construir en una casilla libre, o mejorar {@code torre} si no es null. */
    public static final class Consejo {
        public final TipoTorre tipo;
        public final int columna, fila, coste;
        public final Torre torre;
        final float valor;

        Consejo(TipoTorre tipo, int columna, int fila, int coste, Torre torre, float valor) {
            this.tipo = tipo;
            this.columna = columna;
            this.fila = fila;
            this.coste = coste;
            this.torre = torre;
            this.valor = valor;
        }
    }

    private static final TipoEnemigo[] ENEMIGOS = TipoEnemigo.values();
    private static final TipoTorre[] TORRES = TipoTorre.values();

    private final Fase fase;
    private final int tramos, tramosVuelo;
    /** Tramos de camino y de vuelo cubiertos, por tipo, nivel y casilla. -1 si aún no se ha contado. */
    private final int[][][] cubre, cubreVuelo;
    private final float[] parte = new float[ENEMIGOS.length];
    private float dureza;

    public Estratega(Fase fase) {
        this.fase = fase;
        tramos = (int) (fase.mapa.largo / Mapa.TRAMO) + 1;
        tramosVuelo = (int) (fase.mapa.largoVuelo / Mapa.TRAMO) + 1;
        cubre = new int[TORRES.length][fase.nivelMaximo + 1][Mapa.COLUMNAS * Mapa.FILAS];
        cubreVuelo = new int[TORRES.length][fase.nivelMaximo + 1][Mapa.COLUMNAS * Mapa.FILAS];
        for (int[][] a : cubre) {
            for (int[] b : a) {
                java.util.Arrays.fill(b, -1);
            }
        }
    }

    private int contar(float x, float y, float radio, boolean vuelo) {
        int n = 0, total = vuelo ? tramosVuelo : tramos;
        for (int i = 0; i < total; i++) {
            if (dentro(x, y, radio, i, vuelo)) {
                n++;
            }
        }
        return n;
    }

    private boolean dentro(float x, float y, float radio, int tramo, boolean vuelo) {
        float dx = fase.mapa.x(tramo * Mapa.TRAMO, vuelo) - x, dy = fase.mapa.y(tramo * Mapa.TRAMO, vuelo) - y;
        return dx * dx + dy * dy <= radio * radio;
    }

    /** Reparto de la vida enemiga por tipos: mitad la próxima oleada, mitad lo que puede venir después. */
    private void medirAmenaza(Oleada proxima, int turno) {
        java.util.Arrays.fill(parte, 0);
        float total = 0;
        for (Grupo g : proxima.grupos) {
            total += g.cantidad * g.tipo.vida;
        }
        for (Grupo g : proxima.grupos) {
            parte[g.tipo.ordinal()] += .5f * g.cantidad * g.tipo.vida / total;
        }
        java.util.List<TipoEnemigo> luego = Recetas.posibles(fase, turno + 2);
        for (TipoEnemigo t : luego) {
            parte[t.ordinal()] += .5f / luego.size();
        }
        dureza = proxima.dureza;
    }

    /** Daño por segundo que hace de verdad una torre a un tipo de enemigo. */
    private float dps(TipoTorre t, int nivel, TipoEnemigo e) {
        float golpe = t.dano(nivel) * t.eficacia(e);
        if (golpe <= 0) {
            return 0;
        }
        float util = Math.min(1, e.vida * dureza / golpe);
        return golpe * t.cadencia * (.25f + .75f * util) * blancos(t, e);
    }

    /** Cuántos enemigos suele alcanzar cada disparo. */
    private static float blancos(TipoTorre t, TipoEnemigo e) {
        boolean zona = t.zona > 0;
        if (!zona && t != TipoTorre.RAYO) {
            return 1;
        }
        switch (e) {
            case ENJAMBRE: return zona ? 2.4f : 2.9f;
            case SOLDADO: return zona ? 1.5f : 2.4f;
            case CORREDOR: return zona ? 1.2f : 2.2f;
            case VOLADOR: return zona ? 1.2f : 2.2f;
            default: return zona ? 1.1f : 1.7f;
        }
    }

    private float valor(TipoTorre t, int nivel, int c, int f) {
        if (nivel == 0) {
            return 0;
        }
        int i = c * Mapa.FILAS + f, k = t.ordinal();
        if (cubre[k][nivel][i] < 0) {
            cubre[k][nivel][i] = contar(c + .5f, f + .5f, t.alcance(nivel), false);
            cubreVuelo[k][nivel][i] = contar(c + .5f, f + .5f, t.alcance(nivel), true);
        }
        float v = 0;
        for (int j = 0; j < parte.length; j++) {
            if (parte[j] > 0) {
                int tr = ENEMIGOS[j].vuela ? cubreVuelo[k][nivel][i] : cubre[k][nivel][i];
                v += parte[j] * dps(t, nivel, ENEMIGOS[j]) * tr;
            }
        }
        return v;
    }

    /**
     * La mejor compra, o null si no hay ninguna.
     *
     * @param soloPagable si es true, descarta lo que no se puede pagar ya
     */
    public Consejo mejor(Partida p, Oleada proxima, boolean soloPagable) {
        medirAmenaza(proxima, p.superadas());
        float[] fuego = new float[tramos];
        float[] frio = new float[tramos];
        repartirFuego(p, fuego, frio);
        Consejo mejor = null;
        for (int i = 0; i < p.torres.size(); i++) {
            Torre t = p.torres.get(i);
            if (p.alMaximo(t)) {
                continue;
            }
            int coste = t.tipo.costeMejora(t.nivel());
            if (soloPagable && coste > p.oro()) {
                continue;
            }
            float v = valor(t.tipo, t.nivel() + 1, t.columna, t.fila) - valor(t.tipo, t.nivel(), t.columna, t.fila);
            if (t.tipo == TipoTorre.HIELO) {
                v += valorFrio(t.columna, t.fila, t.nivel() + 1, fuego, frio);
            }
            if (mejor == null || v / coste > mejor.valor) {
                mejor = new Consejo(t.tipo, t.columna, t.fila, coste, t, v / coste);
            }
        }
        for (TipoTorre t : TORRES) {
            if (!fase.disponible(t) || soloPagable && t.coste > p.oro()) {
                continue;
            }
            for (int c = 0; c < Mapa.COLUMNAS; c++) {
                for (int f = 0; f < Mapa.FILAS; f++) {
                    if (!p.sePuedeConstruir(c, f)) {
                        continue;
                    }
                    float v = valor(t, 1, c, f);
                    if (t == TipoTorre.HIELO) {
                        v += valorFrio(c, f, 1, fuego, frio);
                    }
                    if (v > 0 && (mejor == null || v / t.coste > mejor.valor)) {
                        mejor = new Consejo(t, c, f, t.coste, null, v / t.coste);
                    }
                }
            }
        }
        return mejor;
    }

    /** Daño por segundo que ya recibe cada tramo del camino, y cuánto se frena en él. */
    private void repartirFuego(Partida p, float[] fuego, float[] frio) {
        for (int i = 0; i < p.torres.size(); i++) {
            Torre t = p.torres.get(i);
            float d = 0;
            for (int j = 0; j < parte.length; j++) {
                if (parte[j] > 0 && !ENEMIGOS[j].vuela) {
                    d += parte[j] * dps(t.tipo, t.nivel(), ENEMIGOS[j]);
                }
            }
            float freno = t.tipo.freno(t.nivel());
            for (int s = 0; s < tramos; s++) {
                if (dentro(t.x, t.y, t.alcance(), s, false)) {
                    fuego[s] += d;
                    frio[s] = Math.max(frio[s], freno);
                }
            }
        }
    }

    private float valorFrio(int c, int f, int nivel, float[] fuego, float[] frio) {
        float freno = TipoTorre.HIELO.freno(nivel), radio = TipoTorre.HIELO.alcance(nivel), v = 0;
        for (int s = 0; s < tramos; s++) {
            if (freno > frio[s] && dentro(c + .5f, f + .5f, radio, s, false)) {
                v += fuego[s] * (1 / (1 - freno) - 1 / (1 - frio[s]));
            }
        }
        // No todos los enemigos que pasan reciben un copo.
        return v * .7f;
    }

    /** Gasta el oro como lo haría un buen jugador. Si algo mucho mejor está cerca, ahorra. */
    public void gastar(Partida p, Oleada proxima) {
        for (int i = 0; i < 60; i++) {
            Consejo ya = mejor(p, proxima, true);
            if (ya == null) {
                return;
            }
            Consejo ideal = mejor(p, proxima, false);
            if (ideal.valor > ya.valor * 1.5f && p.superadas() > 0 && ideal.coste < p.oro() * 2) {
                return;
            }
            aplicar(p, ya);
        }
    }

    public static void aplicar(Partida p, Consejo c) {
        if (c.torre != null) {
            p.mejorar(c.torre);
        } else {
            p.construir(c.tipo, c.columna, c.fila);
        }
    }
}
