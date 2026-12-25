package com.duxman.torres.motor;

/** Las torres que se pueden construir. Distancias en casillas y tiempos en segundos. */
public enum TipoTorre {
    //        nombre      coste daño cadencia alcance zona perfora aire fase
    BALLESTA("Ballesta", 60, 10, 1.6f, 2.3f, 0, 0, true, 1, "Rápida y barata"),
    CANON("Cañón", 100, 29, .7f, 2.2f, 1f, .6f, false, 1, "Daña en grupo, no alcanza a los voladores"),
    HIELO("Hielo", 80, 6, 1f, 1.9f, .85f, 0, true, 2, "Frena a los enemigos"),
    RAYO("Rayo", 140, 18, 1.05f, 2.15f, 0, .4f, true, 3, "Salta entre varios enemigos"),
    LASER("Láser", 190, 72, .45f, 3.4f, 0, 1, true, 4, "Llega lejos y atraviesa corazas");

    /** Saltos que da el rayo además del primer blanco, y hasta qué distancia. */
    static final int SALTOS = 2;
    static final float DISTANCIA_SALTO = 1.6f;
    static final float DURA_FRIO = 1.7f;
    private static final float[] DANO = {1, 1.75f, 2.9f, 4.6f, 7.2f};
    private static final float[] PRECIO = {1, .9f, 1.5f, 2.4f, 3.8f};

    public final String nombre, resumen;
    public final int coste, fase;
    public final float cadencia, zona, perfora;
    public final boolean aire;
    private final float dano, alcance;

    TipoTorre(String nombre, int coste, float dano, float cadencia, float alcance, float zona,
              float perfora, boolean aire, int fase, String resumen) {
        this.nombre = nombre;
        this.coste = coste;
        this.dano = dano;
        this.cadencia = cadencia;
        this.alcance = alcance;
        this.zona = zona;
        this.perfora = perfora;
        this.aire = aire;
        this.fase = fase;
        this.resumen = resumen;
    }

    public float dano(int nivel) {
        return dano * DANO[nivel - 1];
    }

    public float alcance(int nivel) {
        return alcance + .15f * (nivel - 1);
    }

    /** Parte de la velocidad que quita el hielo. */
    public float freno(int nivel) {
        return this == HIELO ? .36f + .06f * (nivel - 1) : 0;
    }

    /** Lo que cuesta pasar de {@code nivel} al siguiente. */
    public int costeMejora(int nivel) {
        return Math.round(coste * PRECIO[nivel] / 5) * 5;
    }

    /** Daño que le queda a un disparo tras chocar con la coraza. */
    public float eficacia(TipoEnemigo e) {
        return e.vuela && !aire ? 0 : 1 - e.coraza * (1 - perfora);
    }
}
