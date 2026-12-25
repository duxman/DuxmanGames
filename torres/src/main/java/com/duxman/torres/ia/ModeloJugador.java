package com.duxman.torres.ia;

import com.duxman.torres.motor.Fase;

/** Lo que la IA ha aprendido de cómo juega la persona. */
public final class ModeloJugador {
    /** De 0 a 100. Es lo que se enseña como «nivel de juego». */
    public float habilidad = 40;
    /** Cuánto se endurecen o ablandan las fases respecto a lo previsto. */
    public float ajuste;
    public int derrotasSeguidas;

    /** Parte de la dureza máxima superable que se pide en una fase. */
    public float exigencia(int fase) {
        float base = .42f + .38f * (1 - (float) Math.exp(-(fase - 1) / 9f));
        return Math.max(.35f, Math.min(.95f, base + ajuste));
    }

    public void ganar(int fase, int vidas) {
        float v = vidas / (float) Fase.VIDAS;
        float nota = 100 * Math.min(1, (.15f + exigencia(fase)) * (.65f + .4f * v));
        habilidad += (nota - habilidad) * .3f;
        ajuste = limitar(ajuste + (v - .55f) * .07f);
        derrotasSeguidas = 0;
    }

    /** @param parte oleadas superadas entre las que había */
    public void perder(int fase, float parte) {
        float nota = 100 * exigencia(fase) * .6f * parte;
        habilidad += Math.min(0, nota - habilidad) * .15f;
        derrotasSeguidas++;
        ajuste = limitar(ajuste - .05f - .02f * Math.min(3, derrotasSeguidas));
    }

    private static float limitar(float a) {
        return Math.max(-.3f, Math.min(.15f, a));
    }
}
