package com.duxman.torres.motor;

/** Enemigos iguales que salen uno tras otro. */
public final class Grupo {
    public final TipoEnemigo tipo;
    public final int cantidad;
    /** Segundos entre uno y otro, y segundos hasta que sale el primero. */
    public final float cada, espera;

    public Grupo(TipoEnemigo tipo, int cantidad, float cada, float espera) {
        this.tipo = tipo;
        this.cantidad = cantidad;
        this.cada = cada;
        this.espera = espera;
    }
}
