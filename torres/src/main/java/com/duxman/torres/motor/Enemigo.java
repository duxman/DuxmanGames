package com.duxman.torres.motor;

/** Un enemigo sobre el mapa. */
public final class Enemigo {
    public final TipoEnemigo tipo;
    public final float vidaMaxima;
    /** Separación del centro del camino, para que no vayan en fila india. */
    public final float desvio;
    public float vida, recorrido;
    public float x, y;
    /** Dónde estaba en el paso anterior, para dibujar el movimiento sin saltos. */
    public float antesX, antesY;
    public float frio, freno;
    public boolean fuera;
    /** Segundos desde el último golpe, para el parpadeo. */
    public float golpe = 9;

    Enemigo(TipoEnemigo tipo, float dureza, float desvio) {
        this.tipo = tipo;
        this.desvio = desvio;
        vida = vidaMaxima = tipo.vida * dureza;
    }

    public float velocidad() {
        return tipo.velocidad * (frio > 0 ? 1 - freno : 1);
    }
}
