package com.duxman.mus.motor;

public enum Lance {
    GRANDE("Grande", "a la grande"), CHICA("Chica", "a la chica"), PARES("Pares", "a pares"), JUEGO("Juego", "a juego"), PUNTO("Punto", "al punto");

    public final String nombre, donde;

    Lance(String nombre, String donde) {
        this.nombre = nombre;
        this.donde = donde;
    }
}
