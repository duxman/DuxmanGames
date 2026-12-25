package com.duxman.celulas.vista;

import com.badlogic.gdx.graphics.Color;

/** Fondos. Cambian cada tres fases. Son oscuros para que las células destaquen. */
public enum Ambiente {
    LAGUNA("0b2338", "14506a"),
    LABORATORIO("171638", "3a3a8c"),
    CORAL("2b1230", "713058"),
    MUSGO("0f2620", "2a5c40");

    public final Color fondo, luz;

    Ambiente(String fondo, String luz) {
        this.fondo = Color.valueOf(fondo);
        this.luz = Color.valueOf(luz);
    }

    public static Ambiente de(int fase) {
        return values()[(fase - 1) / 3 % values().length];
    }

    /** Fondo con luces y burbujas que suben despacio. */
    public void dibujar(Pincel p, float w, float h, float reloj) {
        p.color(fondo, 1);
        p.batch.draw(p.r.blanco, 0, 0, w, h);
        for (int i = 0; i < 6; i++) {
            float x = w * (.5f + .55f * (float) Math.sin(i * 2.4 + reloj * .05)), y = h * (.5f + .5f * (float) Math.cos(i * 1.7 + reloj * .04));
            p.color(luz, .42f);
            p.centrado(p.r.resplandor, x, y, 900 + 120 * (i % 3));
        }
        for (int i = 0; i < 22; i++) {
            float tam = 16 + i * 37 % 54, vel = 12 + tam * .35f;
            float y = (i * 397 % 1000 / 1000f * (h + 200) + reloj * vel) % (h + 200) - 100;
            float x = i * 619 % 1000 / 1000f * w + 14 * (float) Math.sin(reloj * .7 + i);
            p.color(Color.WHITE, .16f);
            p.centrado(p.r.burbuja, x, y, tam);
        }
        p.normal();
    }
}
