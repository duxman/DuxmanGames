package com.duxman.mus.vista;

/** El pincel común con los gráficos del mus. */
public final class Pincel extends com.duxman.multijuego.base.Pincel {
    public final Recursos r;

    public Pincel(Recursos r) {
        super(r.letra, r.panel);
        this.r = r;
    }
}
