package com.duxman.mus.motor;

/** Cómo va o cómo quedó un lance de la mano. */
public final class Resultado {
    public enum Estado {
        /** Aún no se ha jugado. */
        PENDIENTE,
        /** Todos pasan. */
        EN_PASO,
        /** Envite querido. */
        QUERIDO,
        /** Envite que no se quiso: el deje ya está cobrado. */
        NO_QUERIDO,
        /** Solo una pareja podía hablar. */
        SIN_RIVAL,
        /** Nadie tiene pares, o nadie tiene juego. */
        NO_HAY,
        ORDAGO
    }

    public Estado estado = Estado.PENDIENTE;
    /** Tantos en juego, o el deje si no se quiso. */
    public int tantos;
    /** Pareja que se llevó el deje o que gana el lance; -1 si aún no se sabe. */
    public int pareja = -1;
    /** El último que envidó, o -1. */
    public int envida = -1;
    /** Lo cobrado al contar, sin el deje. */
    public int cobrado;
}
