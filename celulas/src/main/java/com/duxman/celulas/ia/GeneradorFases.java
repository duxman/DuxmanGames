package com.duxman.celulas.ia;

import com.duxman.celulas.motor.Fase;
import com.duxman.celulas.motor.Mapa;

/**
 * Prepara una fase: crea varios mapas, los juega imitando a la persona y se queda con el que sale
 * más reñido sin dejar de poder ganarse. Si todos se pierden, baja el nivel de los rivales.
 */
public final class GeneradorFases {
    private static final int MAPAS = 6;
    /** Tiempo que se puede dedicar a buscar, en milisegundos. Después vale lo mejor que se tenga. */
    private static final long PRISA = 3500;

    private GeneradorFases() {
    }

    public static Fase crear(int numero, ModeloJugador j, long semilla) {
        float nivel = j.exigencia(numero), persona = j.imitacion();
        // La parte de energía que debe quedarle a la persona en su peor momento: menos en fases avanzadas.
        float apuroBuscado = .8f - .45f * nivel;
        long fin = System.currentTimeMillis() + PRISA;
        Fase mejor = null;
        float peor = Float.MAX_VALUE;
        for (int vuelta = 0; mejor == null; vuelta++) {
            for (int i = 0; i < MAPAS && (mejor == null || System.currentTimeMillis() < fin); i++) {
                long s = semilla + vuelta * MAPAS + i;
                Mapa m = GeneradorMapas.crear(numero, s);
                Ensayo e = Ensayo.jugar(m, persona, nivel, s);
                boolean vale = e.ganada;
                if (!vale && System.currentTimeMillis() > fin && nivel <= .01f) {
                    // No debería pasar: los rivales ya van al mínimo.
                    vale = true;
                }
                // Que esté reñida y que no se haga ni muy corta ni muy larga.
                float falta = Math.abs(e.apuro - apuroBuscado) * 1.2f + Math.max(0, e.segundos - 130) / 60 + Math.max(0, 25 - e.segundos) / 20;
                if (vale && falta < peor) {
                    peor = falta;
                    mejor = new Fase(numero, s, nivel, Math.max(25, e.segundos), m);
                }
            }
            nivel = Math.max(0, nivel - .15f);
        }
        return mejor;
    }

    /** La misma fase otra vez, por ejemplo tras perderla, con rivales de otro nivel. */
    public static Fase rehacer(int numero, long semilla, float nivelRival, float marca) {
        return new Fase(numero, semilla, Math.max(0, Math.min(1, nivelRival)), marca, GeneradorMapas.crear(numero, semilla));
    }
}
