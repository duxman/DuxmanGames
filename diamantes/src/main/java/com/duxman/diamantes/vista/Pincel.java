package com.duxman.diamantes.vista;

/** El pincel común, con los gráficos de este juego a mano. */
public final class Pincel extends com.duxman.multijuego.base.Pincel {
    public final Recursos r;

    public Pincel(Recursos r) {
        super(r.letra, r.panel);
        this.r = r;
    }
}
