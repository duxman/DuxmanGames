package com.duxman.torres.ia;

import com.duxman.torres.motor.Fase;
import com.duxman.torres.motor.Grupo;
import com.duxman.torres.motor.Oleada;
import com.duxman.torres.motor.TipoEnemigo;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Compone oleadas. Todas las de un mismo turno valen los mismos puntos, sea cual sea su mezcla. */
final class Recetas {
    private static final double CRECE = 1.15;

    private Recetas() {
    }

    static float dureza(Fase fase, int turno) {
        return fase.fuerza * (float) Math.pow(CRECE, turno);
    }

    private static float puntos(Fase fase, int turno) {
        return 9 + 2.4f * turno + .4f * Math.min(10, fase.numero - 1);
    }

    /** Tipos que pueden encabezar la oleada {@code turno} (la primera es la 0). */
    static List<TipoEnemigo> posibles(Fase fase, int turno) {
        List<TipoEnemigo> r = new ArrayList<TipoEnemigo>();
        for (TipoEnemigo t : TipoEnemigo.values()) {
            // El jefe solo sale al final, y nadie abre la partida con enemigos especiales.
            if (t != TipoEnemigo.JEFE && fase.numero >= t.fase && (t == TipoEnemigo.SOLDADO || turno >= t.fase - 1 || turno >= 3)) {
                r.add(t);
            }
        }
        return r;
    }

    static Oleada componer(Fase fase, int turno, TipoEnemigo principal, TipoEnemigo apoyo, Random azar) {
        float total = puntos(fase, turno);
        List<Grupo> g = new ArrayList<Grupo>();
        float espera = .3f;
        if (turno == fase.oleadas - 1 && fase.hayJefe()) {
            g.add(new Grupo(TipoEnemigo.JEFE, 1, 1, 2.5f));
            total *= .55f;
        }
        if (principal == apoyo) {
            agregar(g, principal, total, espera, turno);
        } else {
            float parte = .6f + .15f * azar.nextFloat();
            boolean antes = azar.nextBoolean();
            float dura = agregar(g, antes ? apoyo : principal, total * (antes ? 1 - parte : parte), espera, turno);
            agregar(g, antes ? principal : apoyo, total * (antes ? parte : 1 - parte), espera + dura * .55f, turno);
        }
        return new Oleada(g, dureza(fase, turno));
    }

    private static float agregar(List<Grupo> g, TipoEnemigo t, float puntos, float espera, int turno) {
        int n = Math.max(1, Math.round(puntos / t.puntos));
        float cada = cadencia(t) * (float) Math.pow(.97, turno);
        g.add(new Grupo(t, n, cada, espera));
        return n * cada;
    }

    private static float cadencia(TipoEnemigo t) {
        switch (t) {
            case CORREDOR: return .75f;
            case BLINDADO: return 1.7f;
            case VOLADOR: return 1;
            case ENJAMBRE: return .33f;
            case SANADOR: return 1.8f;
            default: return .85f;
        }
    }

    static Oleada alAzar(Fase fase, int turno, Random azar) {
        List<TipoEnemigo> p = posibles(fase, turno);
        return componer(fase, turno, p.get(azar.nextInt(p.size())), p.get(azar.nextInt(p.size())), azar);
    }
}
