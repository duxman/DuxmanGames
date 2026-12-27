package com.duxman.diamantes.ia;

/**
 * Lo que la IA sabe de la persona que juega. Aprende con cada jugada y con cada fase
 * terminada; todo se queda en el móvil.
 */
public final class ModeloJugador {
    /** Calidad media de las jugadas hechas sin pista, de 0 a 1. */
    public float precision = 0.6f;
    /** Corrección aprendida de los resultados: positiva si gana más de lo previsto. */
    public float ajuste = 0;
    public int derrotasSeguidas = 0;
    public int ganadas = 0;
    public int jugadas = 0;

    /** Calidad media que saca alguien que mueve al azar; medida en las simulaciones. */
    private static final float CALIDAD_AZAR = 0.30f;

    public void anotarJugada(float calidad) {
        precision += (calidad - precision) * 0.04f;
    }

    public void anotarFase(boolean ganada, float probabilidadPrevista) {
        jugadas++;
        if (ganada) {
            ganadas++;
            derrotasSeguidas = 0;
        } else {
            derrotasSeguidas++;
        }
        ajuste += 0.15f * ((ganada ? 1 : 0) - probabilidadPrevista);
        ajuste = Math.max(-0.35f, Math.min(0.35f, ajuste));
    }

    /** Probabilidad con la que el jugador simulado encuentra la mejor jugada. */
    public float acierto() {
        float a = (precision - CALIDAD_AZAR) / (1 - CALIDAD_AZAR) + ajuste;
        return Math.max(0.05f, Math.min(0.98f, a));
    }

    /** Nivel de juego de 1 a 100, para enseñarlo. */
    public int nivel() {
        return Math.max(1, Math.min(100, Math.round(acierto() * 100)));
    }
}
