package com.duxman.torres.vista;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.TimeUtils;
import com.duxman.multijuego.base.Letra;
import com.duxman.torres.motor.TipoEnemigo;
import com.duxman.torres.motor.TipoTorre;

import java.util.HashMap;
import java.util.Map;

/** Gráficos, letra y sonidos. */
public final class Recursos implements Disposable {
    /** El mismo sonido no se repite antes de este tiempo: con muchas torres sería un estruendo. */
    private static final long ENTRE_SONIDOS = 70;
    private static final String[] SONIDOS = {"ballesta", "canon", "explosion", "hielo", "rayo", "laser", "muerte",
        "golpe", "construir", "mejorar", "vender", "error", "oleada", "superada", "ganar", "perder", "boton"};

    private final TextureAtlas atlas;
    private final Letra fuente = new Letra();
    private final Map<String, Sound> sonidos = new HashMap<String, Sound>();
    private final Map<String, Long> ultimo = new HashMap<String, Long>();
    public final BitmapFont letra = fuente.fuente;
    public final TextureRegion[] pies = new TextureRegion[TipoTorre.values().length];
    public final TextureRegion[] cabezas = new TextureRegion[pies.length];
    public final TextureRegion[] torres = new TextureRegion[pies.length];
    public final TextureRegion[] enemigos = new TextureRegion[TipoEnemigo.values().length];
    public final TextureRegion recto, curva, castillo, sombra, casilla, resplandor, rayo, alcance, fragmento, mata;
    public final TextureRegion flecha, bala, copo, moneda, blanco;
    public final TextureRegion pausa, jugar, pista, estrella, corazon, candado, mejorar, cerrar;
    public final NinePatch panel;
    public boolean conSonido = true;

    public Recursos() {
        atlas = new TextureAtlas(Gdx.files.internal("torres/juego.atlas"));
        for (TipoTorre t : TipoTorre.values()) {
            String n = t.name().toLowerCase(java.util.Locale.ROOT);
            pies[t.ordinal()] = region("pie_" + n);
            cabezas[t.ordinal()] = region("cabeza_" + n);
            torres[t.ordinal()] = region("torre_" + n);
        }
        for (TipoEnemigo t : TipoEnemigo.values()) {
            enemigos[t.ordinal()] = region("enemigo_" + t.name().toLowerCase(java.util.Locale.ROOT));
        }
        recto = region("camino_recto");
        curva = region("camino_curva");
        castillo = region("castillo");
        sombra = region("sombra");
        casilla = region("casilla");
        resplandor = region("resplandor");
        rayo = region("haz");
        alcance = region("alcance");
        fragmento = region("fragmento");
        mata = region("mata");
        flecha = region("flecha");
        bala = region("bala");
        copo = region("copo");
        moneda = region("moneda");
        // Solo el centro: así ningún borde se mezcla con lo que hay al lado en la hoja.
        blanco = new TextureRegion(region("blanco"), 16, 16, 8, 8);
        pausa = region("icono_pausa");
        jugar = region("icono_jugar");
        pista = region("icono_pista");
        estrella = region("icono_estrella");
        corazon = region("icono_corazon");
        candado = region("icono_candado");
        mejorar = region("icono_mejorar");
        cerrar = region("icono_cerrar");
        panel = atlas.createPatch("panel");

        for (String s : SONIDOS) {
            sonidos.put(s, Gdx.audio.newSound(Gdx.files.internal("torres/sonidos/" + s + ".wav")));
        }
    }

    TextureRegion region(String nombre) {
        TextureRegion r = atlas.findRegion(nombre);
        if (r == null) {
            throw new IllegalStateException("Falta el gráfico " + nombre);
        }
        return r;
    }

    public void sonar(String nombre, float volumen, float tono) {
        if (!conSonido) {
            return;
        }
        long ahora = TimeUtils.millis();
        Long antes = ultimo.get(nombre);
        if (antes == null || ahora - antes >= ENTRE_SONIDOS) {
            ultimo.put(nombre, ahora);
            sonidos.get(nombre).play(volumen, tono, 0);
        }
    }

    @Override
    public void dispose() {
        atlas.dispose();
        fuente.dispose();
        for (Sound s : sonidos.values()) {
            s.dispose();
        }
    }
}
