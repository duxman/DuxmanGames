package com.duxman.torres.vista;

import com.badlogic.gdx.graphics.Color;

/** Paisajes. Cambian cada tres fases. */
public enum Ambiente {
    PRADERA("Pradera", "84c65e", "78ba54", "f2d8a2", "5fa544", "arbol", "roca"),
    DESIERTO("Desierto", "eec988", "e6bf7c", "c98d58", "d2a660", "cactus", "roca"),
    NIEVE("Nieve", "e2edf8", "d6e4f2", "a9b8d2", "bfd2e6", "pino", "roca"),
    VOLCAN("Volcán", "5a4a62", "524259", "a68a86", "7a4a4e", "cristal", "roca");

    public final String nombre;
    public final Color suelo, suelo2, camino, mata;
    final String[] obstaculos;

    Ambiente(String nombre, String suelo, String suelo2, String camino, String mata, String... obstaculos) {
        this.nombre = nombre;
        this.suelo = Color.valueOf(suelo);
        this.suelo2 = Color.valueOf(suelo2);
        this.camino = Color.valueOf(camino);
        this.mata = Color.valueOf(mata);
        this.obstaculos = obstaculos;
    }

    public static Ambiente de(int fase) {
        return values()[(fase - 1) / 3 % values().length];
    }
}
