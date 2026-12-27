package com.duxman.celulas.motor;

/** Energía suelta de un camino cortado, que viaja hasta una célula. */
public final class Gota {
    public final int dueno, hacia;
    public final float energia;
    public float x, y;

    Gota(int dueno, int hacia, float energia, float x, float y) {
        this.dueno = dueno;
        this.hacia = hacia;
        this.energia = energia;
        this.x = x;
        this.y = y;
    }

    Gota copiar() {
        return new Gota(dueno, hacia, energia, x, y);
    }
}
