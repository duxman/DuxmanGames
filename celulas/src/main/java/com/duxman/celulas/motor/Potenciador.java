package com.duxman.celulas.motor;

/** Ayudas que se guardan y se usan cuando se quiera. */
public enum Potenciador {
    ESCUDO("Escudo", "nada daña a esa célula durante " + (int) Potenciador.DURA_ESCUDO + " segundos", true),
    ENERGIA("Energía", "esa célula gana " + (int) Potenciador.CUANTA_ENERGIA, true),
    HIELO("Hielo", "los rivales se congelan " + (int) Potenciador.DURA_HIELO + " segundos", false),
    FURIA("Furia", "tus caminos llevan el doble durante " + (int) Potenciador.DURA_FURIA + " segundos", false);

    static final float DURA_ESCUDO = 10, CUANTA_ENERGIA = 40, DURA_HIELO = 6, DURA_FURIA = 10;

    public final String nombre, efecto;
    /** Si hay que elegir una célula propia o vale para toda la placa. */
    public final boolean conCelula;

    Potenciador(String nombre, String efecto, boolean conCelula) {
        this.nombre = nombre;
        this.efecto = efecto;
        this.conCelula = conCelula;
    }
}
