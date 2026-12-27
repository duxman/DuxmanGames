package com.duxman.mus.vista;

import com.badlogic.gdx.math.MathUtils;
import com.duxman.mus.motor.Sena;

/** Dibuja a la gente del pueblo: la cara es de cada uno y los ojos y la boca, comunes, hacen los gestos. */
public final class Rostro {
    /** Lado del dibujo y dónde caen ojos y boca (x, y desde arriba, ancho, alto), como en generar_mus.py. */
    private static final float LADO = 240;
    private static final float[] OJOS = {70, 66, 100, 80}, BOCA = {90, 142, 70, 60};

    private Rostro() {
    }

    /** {@code vida} es un reloj propio de cada uno: con él parpadean a destiempo. */
    public static void dibujar(Pincel p, int personaje, float x, float y, float tam, Sena sena, boolean habla, float vida) {
        float bota = habla ? Math.abs(MathUtils.sin(vida * 11)) * tam * .03f : 0;
        float x0 = x - tam / 2, y0 = y - tam / 2 + bota;
        p.batch.draw(p.r.caras[personaje], x0, y0, tam, tam);
        String ojos = vida % 3.7f < .13f ? "cerrados" : "normal", boca = habla && vida % .3f < .17f ? "habla" : "normal";
        switch (sena) {
            case TREINTA_Y_UNA:
                ojos = "guino";
                break;
            case DUPLES:
                ojos = "cejas";
                break;
            case CIEGO:
                ojos = "cerrados";
                break;
            case MEDIAS:
                boca = "torcida";
                break;
            case DOS_REYES:
                boca = "muerde";
                break;
            case TRES_REYES:
                boca = "muerde_lado";
                break;
            case DOS_ASES:
                boca = "lengua";
                break;
            case TRES_ASES:
                boca = "lengua_lado";
                break;
            default:
                break;
        }
        gesto(p, "ojos_" + ojos, OJOS, x0, y0, tam / LADO);
        gesto(p, "boca_" + boca, BOCA, x0, y0, tam / LADO);
    }

    private static void gesto(Pincel p, String nombre, float[] c, float x0, float y0, float k) {
        p.batch.draw(p.r.gesto(nombre), x0 + c[0] * k, y0 + (LADO - c[1] - c[3]) * k, c[2] * k, c[3] * k);
    }
}
