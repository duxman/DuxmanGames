package com.duxman.diamantes.vista;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.duxman.multijuego.base.Letra;

/** Gráficos, letra y sonidos. */
public final class Recursos implements Disposable {
    public static final Color[] COLORES = {
        Color.valueOf("ff4d70"), Color.valueOf("2fdc84"), Color.valueOf("5a96ff"),
        Color.valueOf("ffc933"), Color.valueOf("bf6bff"), Color.valueOf("c8efff")
    };

    private final TextureAtlas atlas;
    private final Letra fuente = new Letra();
    public final BitmapFont letra = fuente.fuente;
    public final TextureRegion[] gemas = new TextureRegion[6];
    public final TextureRegion[] filas = new TextureRegion[4];
    public final TextureRegion[] columnas = new TextureRegion[4];
    public final TextureRegion[] cruces = new TextureRegion[4];
    public final TextureRegion[] hielo = new TextureRegion[3];
    public final TextureRegion arcoiris, casilla, resplandor, rayo, fragmento, blanco;
    public final TextureRegion pausa, pista, estrella, bien;
    public final NinePatch panel;
    public final Sound romper, mover, error, crear, rayoSonido, ganar, perder, boton;
    public boolean conSonido = true;

    public Recursos() {
        atlas = new TextureAtlas(Gdx.files.internal("diamantes/juego.atlas"));
        for (int i = 0; i < gemas.length; i++) {
            gemas[i] = region("gema" + i);
        }
        for (int i = 1; i <= 3; i++) {
            filas[i] = region("fila" + i);
            columnas[i] = region("columna" + i);
            cruces[i] = region("cruz" + i);
        }
        hielo[1] = region("hielo1");
        hielo[2] = region("hielo2");
        arcoiris = region("arcoiris");
        casilla = region("casilla");
        resplandor = region("resplandor");
        rayo = region("rayo");
        fragmento = region("fragmento");
        blanco = region("blanco");
        pausa = region("icono_pausa");
        pista = region("icono_pista");
        estrella = region("icono_estrella");
        bien = region("icono_bien");
        panel = atlas.createPatch("panel");

        romper = sonido("romper");
        mover = sonido("mover");
        error = sonido("error");
        crear = sonido("crear");
        rayoSonido = sonido("rayo");
        ganar = sonido("ganar");
        perder = sonido("perder");
        boton = sonido("boton");
    }

    private TextureRegion region(String nombre) {
        TextureRegion r = atlas.findRegion(nombre);
        if (r == null) {
            throw new IllegalStateException("Falta el gráfico " + nombre);
        }
        return r;
    }

    private static Sound sonido(String nombre) {
        return Gdx.audio.newSound(Gdx.files.internal("diamantes/sonidos/" + nombre + ".wav"));
    }

    public void sonar(Sound s, float volumen, float tono) {
        if (conSonido) {
            s.play(volumen, tono, 0);
        }
    }

    @Override
    public void dispose() {
        atlas.dispose();
        fuente.dispose();
        for (Sound s : new Sound[] {romper, mover, error, crear, rayoSonido, ganar, perder, boton}) {
            s.dispose();
        }
    }
}
