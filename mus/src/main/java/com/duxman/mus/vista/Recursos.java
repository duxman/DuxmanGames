package com.duxman.mus.vista;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.TimeUtils;
import com.duxman.multijuego.base.Letra;
import com.duxman.mus.mesa.Personaje;
import com.duxman.mus.motor.Carta;

import java.util.HashMap;
import java.util.Map;

/** Gráficos, letra y sonidos. */
public final class Recursos implements Disposable {
    private static final long ENTRE_SONIDOS = 90;
    private static final String[] SONIDOS = {"carta", "reparto", "paso", "envite", "ordago", "si", "no", "turno", "sena", "piedra",
        "ganar", "perder", "boton"};

    private final TextureAtlas atlas;
    private final Letra fuente = new Letra();
    private final Map<String, Sound> sonidos = new HashMap<String, Sound>();
    private final Map<String, Long> ultimo = new HashMap<String, Long>();
    private final Map<String, TextureRegion> gestos = new HashMap<String, TextureRegion>();
    public final BitmapFont letra = fuente.fuente;
    public final TextureRegion[] cartas = new TextureRegion[Carta.CUANTAS];
    public final TextureRegion[] caras = new TextureRegion[Personaje.values().length];
    public final TextureRegion dorso, amarraco, piedra, resplandor, blanco, pausa, pista, estrella, sena, wifi, flecha;
    public final NinePatch panel;
    public boolean conSonido = true;

    public Recursos() {
        atlas = new TextureAtlas(Gdx.files.internal("mus/juego.atlas"));
        for (int i = 0; i < cartas.length; i++) {
            cartas[i] = region("carta_" + i);
        }
        for (int i = 0; i < caras.length; i++) {
            caras[i] = region("cara_" + i);
        }
        for (String s : new String[] {"ojos_normal", "ojos_cejas", "ojos_guino", "ojos_cerrados", "boca_normal", "boca_habla", "boca_muerde",
            "boca_muerde_lado", "boca_lengua", "boca_lengua_lado", "boca_torcida"}) {
            gestos.put(s, region(s));
        }
        dorso = region("dorso");
        amarraco = region("amarraco");
        piedra = region("piedra");
        resplandor = region("resplandor");
        // Solo el centro: así al estirarlo el borde no se mezcla con lo que hay al lado en la hoja.
        blanco = new TextureRegion(region("blanco"), 16, 16, 8, 8);
        pausa = region("icono_pausa");
        pista = region("icono_pista");
        estrella = region("icono_estrella");
        sena = region("icono_sena");
        wifi = region("icono_wifi");
        flecha = region("icono_flecha");
        panel = atlas.createPatch("panel");
        for (String s : SONIDOS) {
            sonidos.put(s, Gdx.audio.newSound(Gdx.files.internal("mus/sonidos/" + s + ".wav")));
        }
    }

    private TextureRegion region(String nombre) {
        TextureRegion r = atlas.findRegion(nombre);
        if (r == null) {
            throw new IllegalStateException("Falta el gráfico " + nombre);
        }
        return r;
    }

    TextureRegion gesto(String nombre) {
        return gestos.get(nombre);
    }

    public void sonar(String nombre, float volumen) {
        Sound s = sonidos.get(nombre);
        if (!conSonido || s == null) {
            return;
        }
        long ahora = TimeUtils.millis();
        Long antes = ultimo.get(nombre);
        if (antes == null || ahora - antes >= ENTRE_SONIDOS) {
            ultimo.put(nombre, ahora);
            s.play(volumen);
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
