package com.duxman.multijuego.escritorio;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector2;
import com.duxman.multijuego.Catalogo;
import com.duxman.multijuego.Multijuego;
import com.duxman.multijuego.base.Ficha;
import com.duxman.multijuego.base.FichaExterna;

import java.util.ArrayList;
import java.util.List;

/**
 * Entra y sale de todos los juegos varias veces y comprueba que no quedan texturas sin soltar.
 * Argumentos: carpeta de capturas, ancho, alto, vueltas y, si se quiere, cuántas tarjetas enseñar
 * (repite los juegos, para ver cómo queda el menú cuando haya más).
 */
public final class PruebaMenu extends Multijuego {
    /** Las pantallas del bingo que se han pedido abrir: B de bombo y C de cartones. */
    private static String abiertas = "";

    private final List<Ficha> juegos;
    private final String carpeta;
    private final int vueltas, tarjetas;
    private int paso, esperar = 20, capturas, texturas = -1;

    private PruebaMenu(List<Ficha> juegos, String[] a) {
        super(juegos);
        this.juegos = juegos;
        carpeta = a[0];
        vueltas = Integer.parseInt(a[3]);
        tarjetas = juegos.size();
    }

    public static void main(String[] a) {
        Runnable bombo = new Runnable() {
            @Override
            public void run() {
                abiertas += "B";
            }
        };
        Runnable cartones = new Runnable() {
            @Override
            public void run() {
                abiertas += "C";
            }
        };
        List<Ficha> juegos = new ArrayList<Ficha>(Catalogo.juegos(bombo, cartones, new EnlaceLocal()));
        int n = a.length > 4 ? Integer.parseInt(a[4]) : juegos.size();
        for (int i = 0; juegos.size() < n; i++) {
            juegos.add(juegos.get(i));
        }
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setWindowedMode(Integer.parseInt(a[1]), Integer.parseInt(a[2]));
        c.useVsync(false);
        c.setForegroundFPS(60);
        c.disableAudio(true);
        new Lwjgl3Application(new PruebaMenu(juegos, a), c);
    }

    @Override
    public void render() {
        super.render();
        if (!quieto() || esperar-- > 0) {
            return;
        }
        esperar = 20;
        ApplicationListener j = juego();
        int i = paso / 2 % tarjetas;
        if (paso % 2 == 0) {
            exigir(j == null, "debería verse el menú");
            int hay = Texture.getNumManagedTextures();
            exigir(texturas < 0 || hay == texturas, "texturas sin soltar: " + texturas + " -> " + hay);
            texturas = hay;
            foto("menu");
            if (paso == 2 * tarjetas * vueltas) {
                System.out.println("FIN bien: " + paso / 2 + " entradas y salidas, " + hay + " texturas en el menú");
                Gdx.app.exit();
                return;
            }
            // Si la tarjeta no está a la vista, se arrastra la lista.
            Vector2 v = punto(centroBoton(i, 0));
            float alto = Gdx.graphics.getHeight();
            if (v.y > alto * .9f || v.y < alto * .25f) {
                float d = alto * .5f - v.y;
                int x = (int) v.x, y0 = (int) (alto * .5f);
                Gdx.input.getInputProcessor().touchDown(x, y0, 0, 0);
                Gdx.input.getInputProcessor().touchDragged(x, (int) (y0 + d / 2), 0);
                Gdx.input.getInputProcessor().touchDragged(x, (int) (y0 + d), 0);
                Gdx.input.getInputProcessor().touchUp(x, (int) (y0 + d), 0, 0);
                exigir(quieto(), "arrastrar no debe abrir un juego");
                v = punto(centroBoton(i, 0));
            }
            Gdx.input.getInputProcessor().touchDown((int) v.x, (int) v.y, 0, 0);
            Gdx.input.getInputProcessor().touchUp((int) v.x, (int) v.y, 0, 0);
            if (juegos.get(i) instanceof FichaExterna) {
                Vector2 o = punto(centroBoton(i, 1));
                Gdx.input.getInputProcessor().touchDown((int) o.x, (int) o.y, 0, 0);
                Gdx.input.getInputProcessor().touchUp((int) o.x, (int) o.y, 0, 0);
                exigir(abiertas.equals("BC") && quieto(), "el bingo abre: " + abiertas);
                abiertas = "";
                paso += 2;
                return;
            }
            exigir(!quieto(), "tocar la tarjeta " + i + " no abre nada");
        } else {
            exigir(j != null, "debería verse un juego");
            foto("juego" + i);
            if (paso / 2 / tarjetas % 2 == 0) {
                // Botón «Menú», arriba a la izquierda en todos los juegos.
                int x = (int) (Gdx.graphics.getWidth() * .145f), y = (int) (x * .55f);
                Gdx.input.getInputProcessor().touchDown(x, y, 0, 0);
                Gdx.input.getInputProcessor().touchUp(x, y, 0, 0);
            } else {
                Gdx.input.getInputProcessor().keyDown(Input.Keys.BACK);
            }
            exigir(!quieto(), "no se vuelve al menú");
        }
        paso++;
    }

    private static void exigir(boolean bien, String fallo) {
        if (!bien) {
            throw new IllegalStateException(fallo);
        }
    }

    private Vector2 punto(Vector2 v) {
        vistaMenu().project(v);
        v.y = Gdx.graphics.getHeight() - v.y;
        return v;
    }

    private void foto(String nombre) {
        if (capturas > 2 * tarjetas) {
            return;
        }
        Pixmap px = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(new FileHandle(carpeta + "/" + String.format("%02d", capturas++) + "_" + nombre + ".png"), px, 1, true);
        px.dispose();
    }
}
