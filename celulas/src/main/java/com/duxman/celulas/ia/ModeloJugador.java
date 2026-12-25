package com.duxman.celulas.ia;

/** Lo que la IA ha aprendido de cómo juega la persona. */
public final class ModeloJugador {
    /** De 0 a 100. Es lo que se enseña como «nivel de juego». */
    public float habilidad = 40;
    /** Cuánto se endurecen o ablandan los rivales respecto a lo previsto para la fase. */
    public float ajuste;
    public int derrotasSeguidas;

    /** Lo listos que deben ser los rivales en una fase, de 0 a 1. */
    public float exigencia(int fase) {
        float base = .05f + .75f * (1 - (float) Math.exp(-(fase - 1) / 11f));
        return Math.max(0, Math.min(1, base + ajuste));
    }

    /** Nivel con el que la IA imita a la persona al probar una fase. */
    public float imitacion() {
        return .25f + .65f * habilidad / 100;
    }

    /** @param segundos lo que ha tardado la persona; {@code marca}, lo que tardó la IA imitándola */
    public void ganar(int fase, float segundos, float marca) {
        float rapidez = Math.max(0, Math.min(1.5f, marca / Math.max(1, segundos)));
        float nota = 100 * Math.min(1, (.25f + .75f * exigencia(fase)) * (.7f + .4f * rapidez));
        // Ganar no baja el nivel más que un poco: una fase fácil no demuestra que se juegue peor.
        habilidad += (nota - habilidad) * (nota > habilidad ? .3f : .05f);
        ajuste = limitar(ajuste + (rapidez - .45f) * .06f);
        derrotasSeguidas = 0;
    }

    public void perder(int fase, float segundos, float marca) {
        float aguante = Math.min(1, segundos / Math.max(1, marca * 1.5f));
        float nota = 100 * (.2f + .6f * exigencia(fase)) * (.5f + .5f * aguante);
        habilidad += Math.min(0, nota - habilidad) * .15f;
        derrotasSeguidas++;
        ajuste = limitar(ajuste - .05f - .02f * Math.min(3, derrotasSeguidas));
    }

    private static float limitar(float a) {
        return Math.max(-.45f, Math.min(.3f, a));
    }
}
