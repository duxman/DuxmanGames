package com.duxman.multijuego.escritorio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.Vector2;
import com.duxman.diamantes.JuegoDiamantes;
import com.duxman.diamantes.ia.Estratega;
import com.duxman.diamantes.motor.Movimiento;
import com.duxman.diamantes.motor.Poder;
import com.duxman.diamantes.motor.Tablero;

/**
 * Juega sola con toques simulados y guarda capturas. Argumentos: carpeta, fase inicial,
 * partidas, ancho y alto.
 */
public final class PruebaDiamantes extends JuegoDiamantes {
    private final String carpeta;
    private final int faseInicial;
    private final int partidas;
    private int jugadas, terminadas, capturas, esperar, fotogramas;
    private int trasDisparo = -1;
    private Pantalla anterior;

    private PruebaDiamantes(String carpeta, int faseInicial, int partidas) {
        super(new SinMenu());
        this.carpeta = carpeta;
        this.faseInicial = faseInicial;
        this.partidas = partidas;
    }

    public static void main(String[] a) {
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setWindowedMode(Integer.parseInt(a[3]), Integer.parseInt(a[4]));
        c.useVsync(false);
        c.setForegroundFPS(0);
        c.disableAudio(true);
        new Lwjgl3Application(new PruebaDiamantes(a[0], Integer.parseInt(a[1]), Integer.parseInt(a[2])), c);
    }

    @Override
    public void create() {
        Preferences p = Gdx.app.getPreferences("diamantes");
        p.clear();
        p.putInteger("fase", faseInicial);
        p.flush();
        super.create();
    }

    @Override
    public void render() {
        super.render();
        fotogramas++;
        if (pantalla() != anterior) {
            anterior = pantalla();
            esperar = 45;
            return;
        }
        if (trasDisparo >= 0 && trasDisparo-- == 0) {
            foto("poder");
        }
        if (esperar-- > 0) {
            return;
        }
        float cx = vista().getWorldWidth() / 2;
        float h = vista().getWorldHeight();
        switch (pantalla()) {
            case INICIO:
                foto("inicio");
                pulsar(cx, h * .25f);
                break;
            case PRESENTACION:
                if (faseCalculada()) {
                    foto("presentacion");
                    pulsar(cx, h / 2 - 370);
                }
                break;
            case PARTIDA:
                if (vistaTablero().estaQuieto()) {
                    jugar();
                }
                break;
            case GANADA:
            case PERDIDA:
                foto(pantalla().name().toLowerCase());
                System.out.println(pantalla() + " con " + jugadas + " jugadas");
                jugadas = 0;
                if (++terminadas >= partidas) {
                    System.out.println("FIN fotogramas=" + fotogramas);
                    Gdx.app.exit();
                } else {
                    pulsar(cx, h / 2 - 270);
                }
                break;
            default:
                break;
        }
        esperar = Math.max(esperar, 3);
    }

    private void jugar() {
        Tablero t = vistaTablero().tablero();
        Movimiento m = Estratega.mejor(t, progreso());
        if (jugadas % 6 == 3) {
            foto("partida");
        }
        jugadas++;
        if (t.gemas[m.f1][m.c1].poder != Poder.NINGUNO || t.gemas[m.f2][m.c2].poder != Poder.NINGUNO) {
            trasDisparo = 14;
        }
        InputProcessor in = Gdx.input.getInputProcessor();
        Vector2 a = pantallaDe(vistaTablero().xDe(m.c1), vistaTablero().yDe(m.f1));
        Vector2 b = pantallaDe(vistaTablero().xDe(m.c2), vistaTablero().yDe(m.f2));
        in.touchDown((int) a.x, (int) a.y, 0, 0);
        in.touchDragged((int) b.x, (int) b.y, 0);
        in.touchUp((int) b.x, (int) b.y, 0, 0);
    }

    private Vector2 pantallaDe(float x, float y) {
        Vector2 v = vista().project(new Vector2(x, y));
        v.y = Gdx.graphics.getHeight() - v.y;
        return v;
    }

    private void pulsar(float x, float y) {
        Vector2 v = pantallaDe(x, y);
        Gdx.input.getInputProcessor().touchDown((int) v.x, (int) v.y, 0, 0);
        Gdx.input.getInputProcessor().touchUp((int) v.x, (int) v.y, 0, 0);
    }

    private void foto(String nombre) {
        Pixmap px = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(new FileHandle(carpeta + "/" + String.format("%02d", capturas++) + "_" + nombre + ".png"), px, 1, true);
        px.dispose();
    }
}
