package com.duxman.celulas.vista;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.TimeUtils;
import com.duxman.celulas.motor.Potenciador;
import com.duxman.multijuego.base.Letra;

import java.util.HashMap;
import java.util.Map;

/** Gráficos, letra y sonidos. */
public final class Recursos implements Disposable {
    /** El mismo sonido no se repite antes de este tiempo. */
    private static final long ENTRE_SONIDOS = 90;
    /** Colores que hay: nadie, la persona y tres rivales. */
    static final int COLONIAS = 5;
    private static final String[] SONIDOS = {"abrir", "conectar", "cortar", "impacto", "llegar", "conquistar", "perdida",
        "error", "potenciador", "hueco", "alarma", "fiebre", "ganar", "perder", "boton"};

    private final TextureAtlas atlas;
    private final Letra fuente = new Letra();
    private final Map<String, Sound> sonidos = new HashMap<String, Sound>();
    private final Map<String, Long> ultimo = new HashMap<String, Long>();
    public final BitmapFont letra = fuente.fuente;
    public final TextureRegion[] bordes = new TextureRegion[COLONIAS];
    public final TextureRegion[] cuerpos = new TextureRegion[COLONIAS];
    public final TextureRegion tubo, bola, aro, burbuja, muro, dedo, resplandor, blanco;
    public final TextureRegion pausa, pista, estrella, tiempo, contra;
    public final TextureRegion[] potenciadores = new TextureRegion[Potenciador.values().length];
    public final NinePatch panel;
    public boolean conSonido = true;

    public Recursos() {
        atlas = new TextureAtlas(Gdx.files.internal("celulas/juego.atlas"));
        for (int i = 0; i < COLONIAS; i++) {
            bordes[i] = region("borde_" + i);
            cuerpos[i] = region("cuerpo_" + i);
        }
        // Solo el centro: así al estirarlos ningún borde se mezcla con lo que hay al lado en la hoja.
        tubo = new TextureRegion(region("tubo"), 6, 0, 4, 64);
        blanco = new TextureRegion(region("blanco"), 16, 16, 8, 8);
        bola = region("bola");
        aro = region("aro");
        burbuja = region("burbuja");
        muro = region("muro");
        dedo = region("dedo");
        resplandor = region("resplandor");
        pausa = region("icono_pausa");
        pista = region("icono_pista");
        estrella = region("icono_estrella");
        tiempo = region("icono_reloj");
        contra = region("icono_contra");
        for (Potenciador q : Potenciador.values()) {
            potenciadores[q.ordinal()] = region("icono_" + q.name().toLowerCase(java.util.Locale.ROOT));
        }
        panel = atlas.createPatch("panel");
        for (String s : SONIDOS) {
            sonidos.put(s, Gdx.audio.newSound(Gdx.files.internal("celulas/sonidos/" + s + ".wav")));
        }
    }

    private TextureRegion region(String nombre) {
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
