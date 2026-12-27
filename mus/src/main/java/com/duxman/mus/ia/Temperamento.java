package com.duxman.mus.ia;

/** Cómo juega la máquina. */
public enum Temperamento {
    //        nombre        corte  envida quiere  farol  brío  capricho órdago
    SEGURO("Seguro", "Solo envida con buenas cartas", 3.2f, .77f, .07f, .02f, .15f, 0, 0),
    ARRIESGADO("Arriesgado", "Envida fuerte y quiere casi todo", 2.3f, .64f, -.07f, .10f, .75f, .04f, .01f),
    FAROLERO("Farolero", "Envida sin llevar nada", 2.4f, .7f, 0, .3f, .5f, .04f, .03f),
    LOCO("Loco", "Nadie sabe qué hará", 1.3f, .63f, -.1f, .24f, .9f, .22f, .07f);

    public final String nombre, lema;
    /** Lo buena que debe ser la mano para cortar el mus. */
    final float corte;
    /** Con qué probabilidad de ganar envida. */
    final float envida;
    /** Cuánto más (o menos) exige para querer. */
    final float quiere;
    final float farol, brio, capricho, ordago;

    Temperamento(String nombre, String lema, float corte, float envida, float quiere, float farol, float brio, float capricho, float ordago) {
        this.nombre = nombre;
        this.lema = lema;
        this.corte = corte;
        this.envida = envida;
        this.quiere = quiere;
        this.farol = farol;
        this.brio = brio;
        this.capricho = capricho;
        this.ordago = ordago;
    }
}
