package com.duxman.torres.motor;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Una oleada: varios grupos y la resistencia de sus enemigos. */
public final class Oleada {
    public final List<Grupo> grupos;
    /** Por cuánto se multiplica la vida de cada enemigo. */
    public final float dureza;

    public Oleada(List<Grupo> grupos, float dureza) {
        this.grupos = Collections.unmodifiableList(grupos);
        this.dureza = dureza;
    }

    /** Cuántos enemigos hay de cada tipo. */
    public Map<TipoEnemigo, Integer> recuento() {
        Map<TipoEnemigo, Integer> m = new EnumMap<TipoEnemigo, Integer>(TipoEnemigo.class);
        for (Grupo g : grupos) {
            Integer hay = m.get(g.tipo);
            m.put(g.tipo, g.cantidad + (hay == null ? 0 : hay));
        }
        return m;
    }

    public int total() {
        int n = 0;
        for (Grupo g : grupos) {
            n += g.cantidad;
        }
        return n;
    }
}
