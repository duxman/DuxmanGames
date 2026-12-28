package com.duxman.celulas.motor;

/** Algo que ha pasado en la partida y que la pantalla enseña o hace sonar. */
public final class Suceso {
    public enum Tipo { ABRE, CONECTA, CORTA, CONQUISTA, LLEGA, SIN_ENERGIA, CAPSULA }

    public final Tipo tipo;
    public final int celula, dueno;
    /** En una conquista o al llegar energía, de quién era la célula justo antes. En una cápsula, qué potenciador lleva. */
    public final int antes;
    public final float energia;

    Suceso(Tipo tipo, int celula, int dueno, int antes, float energia) {
        this.tipo = tipo;
        this.celula = celula;
        this.dueno = dueno;
        this.antes = antes;
        this.energia = energia;
    }
}
