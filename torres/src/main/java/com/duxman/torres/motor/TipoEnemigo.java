package com.duxman.torres.motor;

/** Los enemigos. La velocidad va en casillas por segundo. */
public enum TipoEnemigo {
    //       nombre        vida  veloc. coraza vuela puntos vidas tamaño fase
    SOLDADO("Soldados", 40, 1f, 0, false, 1, 1, .62f, 1, "Soldados: sin sorpresas"),
    CORREDOR("Corredores", 27, 1.8f, 0, false, 1, 1, .54f, 1, "Corredores: pasan muy deprisa"),
    BLINDADO("Blindados", 85, .72f, .7f, false, 3, 2, .74f, 2, "Blindados: su coraza frena las flechas. Usa cañones"),
    VOLADOR("Voladores", 38, 1.05f, 0, true, 1.5f, 1, .66f, 2, "Voladores: van en línea recta y el cañón no les alcanza"),
    ENJAMBRE("Enjambre", 13, 1.25f, 0, false, .4f, 1, .42f, 3, "Enjambre: muchos y pequeños. Usa daño en grupo"),
    SANADOR("Sanadores", 65, .95f, 0, false, 2.5f, 1, .64f, 5, "Sanadores: curan a los que tienen cerca"),
    JEFE("Jefe", 800, .5f, .35f, false, 14, 8, 1.1f, 3, "Llega el jefe: si pasa, quita 8 vidas");

    public final String nombre, aviso;
    public final float vida, velocidad, coraza, puntos, tamano;
    public final boolean vuela;
    public final int vidas, fase;

    TipoEnemigo(String nombre, float vida, float velocidad, float coraza, boolean vuela, float puntos,
                int vidas, float tamano, int fase, String aviso) {
        this.nombre = nombre;
        this.vida = vida;
        this.velocidad = velocidad;
        this.coraza = coraza;
        this.vuela = vuela;
        this.puntos = puntos;
        this.vidas = vidas;
        this.tamano = tamano;
        this.fase = fase;
        this.aviso = aviso;
    }

    /** Oro que deja al caer. */
    public int oro() {
        return Math.round(puntos * 6);
    }
}
