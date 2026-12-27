package com.duxman.diamantes.motor;

/** Poder de una gema potenciadora. */
public enum Poder {
    NINGUNO,
    /** Rompe 1, 2 o 3 filas enteras. */
    FILA,
    /** Rompe 1, 2 o 3 columnas enteras. */
    COLUMNA,
    /** Rompe filas y columnas a la vez. */
    CRUZ,
    /** Rompe todas las gemas de un color. */
    ARCOIRIS
}
