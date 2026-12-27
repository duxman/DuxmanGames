package com.duxman.diamantes.motor;

/** Intercambio de dos casillas vecinas. */
public final class Movimiento {
    public final int f1, c1, f2, c2;

    public Movimiento(int f1, int c1, int f2, int c2) {
        this.f1 = f1;
        this.c1 = c1;
        this.f2 = f2;
        this.c2 = c2;
    }

    public boolean mismoQue(Movimiento o) {
        return (f1 == o.f1 && c1 == o.c1 && f2 == o.f2 && c2 == o.c2)
            || (f1 == o.f2 && c1 == o.c2 && f2 == o.f1 && c2 == o.c1);
    }
}
