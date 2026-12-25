package com.duxman.multijuego.base;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;

/** La letra común a todos los juegos. */
public final class Letra implements Disposable {
    private final Texture textura;
    public final BitmapFont fuente;

    public Letra() {
        textura = new Texture(Gdx.files.internal("comun/letra.png"), true);
        textura.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        fuente = new BitmapFont(Gdx.files.internal("comun/letra.fnt"), new TextureRegion(textura));
        fuente.setUseIntegerPositions(false);
    }

    @Override
    public void dispose() {
        fuente.dispose();
        textura.dispose();
    }
}
