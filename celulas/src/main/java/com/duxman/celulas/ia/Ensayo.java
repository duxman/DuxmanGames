package com.duxman.celulas.ia;

import com.duxman.celulas.motor.Fase;
import com.duxman.celulas.motor.Mapa;
import com.duxman.celulas.motor.Partida;

/** Una partida que la IA juega sola, imitando a la persona, para saber cómo es una fase. */
final class Ensayo {
    /** Si en este tiempo no gana nadie, el mapa se atasca y no sirve. */
    static final float LIMITE = 200;

    final boolean ganada;
    final float segundos;
    /** El momento más apurado: la menor parte de la energía que tuvo la persona. Vale 1 si va igualada. */
    final float apuro;

    private Ensayo(boolean ganada, float segundos, float apuro) {
        this.ganada = ganada;
        this.segundos = segundos;
        this.apuro = apuro;
    }

    static Ensayo jugar(Mapa mapa, float persona, float rival, long semilla) {
        Partida p = new Partida(mapa, Fase.vigor(rival));
        p.sucesos.clear();
        int colonias = 1;
        for (int d : mapa.dueno) {
            colonias = Math.max(colonias, d);
        }
        Estratega[] ia = new Estratega[colonias];
        for (int i = 0; i < colonias; i++) {
            ia[i] = new Estratega(i + 1, i == 0 ? persona : rival, semilla * 31 + i);
        }
        float apuro = 2, paso = .1f;
        while (!p.terminada() && p.segundos() < LIMITE) {
            for (Estratega e : ia) {
                e.avanzar(p, paso);
            }
            p.paso(paso);
            p.sucesos.clear();
            float mia = 0, toda = 0;
            for (int i = 0; i < mapa.n; i++) {
                if (p.dueno[i] != Partida.NADIE) {
                    toda += p.energia[i];
                    mia += p.dueno[i] == Partida.PERSONA ? p.energia[i] : 0;
                }
            }
            apuro = Math.min(apuro, colonias * mia / Math.max(1, toda));
        }
        return new Ensayo(p.ganada(), p.segundos(), apuro);
    }
}
