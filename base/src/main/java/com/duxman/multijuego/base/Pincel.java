package com.duxman.multijuego.base;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

/** Ayudas para dibujar paneles, textos y brillos. */
public class Pincel {
    /** Altura en píxeles con la que se generó la letra. */
    private static final float TAMANO_LETRA = 76f;

    public final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont letra;
    private final NinePatch panel;
    private final GlyphLayout medida = new GlyphLayout();
    private final Color tinte = new Color();

    public Pincel(BitmapFont letra, NinePatch panel) {
        this.letra = letra;
        this.panel = panel;
    }

    public void color(Color c, float alfa) {
        batch.setColor(c.r, c.g, c.b, c.a * alfa);
    }

    public void normal() {
        batch.setColor(Color.WHITE);
    }

    /** Modo luz: los colores se suman, para rayos y resplandores. */
    public void luz(boolean activa) {
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, activa ? GL20.GL_ONE : GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    public void centrado(TextureRegion t, float x, float y, float tam) {
        batch.draw(t, x - tam / 2, y - tam / 2, tam, tam);
    }

    public void girado(TextureRegion t, float x, float y, float ancho, float alto, float grados) {
        batch.draw(t, x - ancho / 2, y - alto / 2, ancho / 2, alto / 2, ancho, alto, 1, 1, grados);
    }

    public void panel(float x, float y, float ancho, float alto, Color c, float alfa) {
        color(c, alfa);
        float escala = Math.min(1, Math.min(ancho, alto) / 80f);
        panel.draw(batch, x, y, 0, 0, ancho / escala, alto / escala, escala, escala, 0);
        normal();
    }

    /** Escribe centrado en (x, y). Si no cabe en {@code maximo}, reduce la letra. */
    public void texto(String s, float x, float y, float tam, Color c, float alfa, float maximo) {
        float escala = escalaPara(s, tam, maximo);
        letra.getData().setScale(escala);
        tinte.set(c.r, c.g, c.b, c.a * alfa);
        letra.setColor(tinte);
        medida.setText(letra, s);
        letra.draw(batch, medida, x - medida.width / 2, y + letra.getCapHeight() / 2);
    }

    public void texto(String s, float x, float y, float tam, Color c) {
        texto(s, x, y, tam, c, 1, 1000);
    }

    private float escalaPara(String s, float tam, float maximo) {
        float escala = tam / TAMANO_LETRA;
        letra.getData().setScale(escala);
        medida.setText(letra, s);
        return medida.width > maximo ? escala * maximo / medida.width : escala;
    }

    public float ancho(String s, float tam) {
        letra.getData().setScale(tam / TAMANO_LETRA);
        medida.setText(letra, s);
        return medida.width;
    }
}
