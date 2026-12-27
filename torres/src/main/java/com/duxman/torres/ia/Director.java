package com.duxman.torres.ia;

import com.duxman.torres.motor.Fase;
import com.duxman.torres.motor.Oleada;
import com.duxman.torres.motor.Partida;
import com.duxman.torres.motor.TipoEnemigo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * El cerebro enemigo. Antes de cada oleada prueba varias mezclas contra una copia de las torres
 * que hay en el mapa, y elige más o menos dañina según la fase y el nivel del jugador.
 */
public final class Director {
    public static final class Plan {
        public final Oleada oleada;
        public final TipoEnemigo principal;
        /** True si la mezcla elegida es la que más daño hace a la defensa actual. */
        public final boolean puntoDebil;

        Plan(Oleada oleada, TipoEnemigo principal, boolean puntoDebil) {
            this.oleada = oleada;
            this.principal = principal;
            this.puntoDebil = puntoDebil;
        }
    }

    private static final class Prueba {
        Oleada oleada;
        TipoEnemigo principal;
        float tension;
    }

    private final Random azar;
    private final float agresividad;
    private TipoEnemigo anterior;

    /** @param habilidad nivel del jugador, de 0 a 100 */
    public Director(Fase fase, float habilidad) {
        azar = new Random(fase.semilla * 31 + 7);
        agresividad = Math.max(0, Math.min(1, .2f + .05f * (fase.numero - 1) + (habilidad - 50) / 250));
    }

    /** Prepara la próxima oleada. {@code p} no se toca; debe estar entre oleadas. */
    public Plan planear(Partida p) {
        int turno = p.superadas();
        List<TipoEnemigo> tipos = Recetas.posibles(p.fase, turno);
        if (tipos.size() > 1) {
            tipos.remove(anterior);
        }
        List<Prueba> pruebas = new ArrayList<Prueba>();
        for (TipoEnemigo t : tipos) {
            Prueba q = new Prueba();
            q.principal = t;
            q.oleada = Recetas.componer(p.fase, turno, t, tipos.get(azar.nextInt(tipos.size())), azar);
            if (tipos.size() > 1) {
                q.tension = tension(p, q.oleada);
            }
            pruebas.add(q);
        }
        Collections.sort(pruebas, new Comparator<Prueba>() {
            @Override
            public int compare(Prueba a, Prueba b) {
                return Float.compare(a.tension, b.tension);
            }
        });
        int ultimo = pruebas.size() - 1;
        float punto = agresividad + (azar.nextFloat() - .5f) * .4f;
        int i = Math.max(0, Math.min(ultimo, Math.round(punto * ultimo)));
        Prueba e = pruebas.get(i);
        anterior = e.principal;
        return new Plan(e.oleada, e.principal, i == ultimo && ultimo >= 2 && turno > 0);
    }

    /** Lo cerca que llegarían de la base, más las vidas que quitarían. */
    static float tension(Partida p, Oleada o) {
        Partida c = p.copiar();
        int antes = c.vidas();
        c.empezarOleada(o, 0);
        c.terminarOleada();
        return c.avanceMedio() + .15f * (antes - c.vidas());
    }
}
