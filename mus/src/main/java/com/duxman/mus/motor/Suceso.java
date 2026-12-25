package com.duxman.mus.motor;

/** Algo que se dice en la mesa. */
public final class Suceso {
    public final int asiento;
    public final String texto;
    /** Para el sonido: carta, paso, envite, ordago, si, no, reparto. */
    public final String clase;

    Suceso(int asiento, String clase, String texto) {
        this.asiento = asiento;
        this.clase = clase;
        this.texto = texto;
    }
}
