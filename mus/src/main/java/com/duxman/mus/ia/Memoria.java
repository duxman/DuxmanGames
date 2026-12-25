package com.duxman.mus.ia;

import com.duxman.mus.mesa.Foto;
import com.duxman.mus.motor.Jugada;
import com.duxman.mus.motor.Lance;

/**
 * Lo que la mesa va aprendiendo de cada jugador: si cuando envida suele llevar cartas.
 * Solo se fija en lo que se ve al enseñarlas, como haría una persona.
 */
public final class Memoria {
    public static final float AL_EMPEZAR = .6f;
    /** De 0 (siempre va de farol) a 1 (siempre lleva). */
    public final float[] credito = {AL_EMPEZAR, AL_EMPEZAR, AL_EMPEZAR, AL_EMPEZAR};

    public void aprender(Foto f, Inteligencia ia) {
        if (!f.descubiertas) {
            return;
        }
        for (Lance l : Lance.values()) {
            int j = f.envida[l.ordinal()];
            if (j >= 0) {
                float fuerza = ia.fuerza(new Jugada(f.cartas[j], f.reglas), l);
                credito[j] += (Math.max(0, Math.min(1, (fuerza - .3f) / .4f)) - credito[j]) * .22f;
            }
        }
    }

    public void olvidar(int asiento) {
        credito[asiento] = AL_EMPEZAR;
    }
}
