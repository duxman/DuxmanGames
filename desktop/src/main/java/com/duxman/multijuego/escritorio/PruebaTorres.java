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
import com.duxman.torres.JuegoTorres;
import com.duxman.torres.ia.Estratega;
import com.duxman.torres.motor.TipoTorre;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Juega sola con toques simulados y guarda capturas. Argumentos: carpeta, fase inicial,
 * partidas, ancho, alto y, si se quiere, «mal» para que solo ponga dos torres y pierda.
 */
public final class PruebaTorres extends JuegoTorres {
    private final String carpeta;
    private final int faseInicial, partidas;
    private final boolean mal;
    private final Set<String> hechas = new HashSet<String>();
    private Estratega estratega;
    private Pantalla anterior;
    private int esperar, capturas, terminadas, fotogramas, compras;
    private int vistaOleada = -1;

    private PruebaTorres(String[] a) {
        super(new SinMenu());
        carpeta = a[0];
        faseInicial = Integer.parseInt(a[1]);
        partidas = Integer.parseInt(a[2]);
        mal = a.length > 5 && a[5].equals("mal");
    }

    public static void main(String[] a) {
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setWindowedMode(Integer.parseInt(a[3]), Integer.parseInt(a[4]));
        c.useVsync(false);
        c.setForegroundFPS(0);
        c.disableAudio(true);
        new Lwjgl3Application(new PruebaTorres(a), c);
    }

    @Override
    public void create() {
        Preferences p = Gdx.app.getPreferences("torres");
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
            esperar = 40;
            estratega = null;
            return;
        }
        if (esperar-- > 0) {
            return;
        }
        esperar = 2;
        switch (pantalla()) {
            case INICIO:
                foto("inicio");
                pulsar("JUGAR", null);
                break;
            case PARTIDA:
                jugar();
                break;
            case GANADA:
            case PERDIDA:
                foto(pantalla().name().toLowerCase(Locale.ROOT));
                System.out.println("fase " + partida().fase.numero + " " + pantalla() + " vidas=" + partida().vidas()
                    + " torres=" + partida().torres.size());
                if (++terminadas >= partidas) {
                    System.out.println("FIN fotogramas=" + fotogramas);
                    Gdx.app.exit();
                } else {
                    vistaOleada = -1;
                    compras = 0;
                    pulsar(centro("SIGUIENTE", null) != null ? "SIGUIENTE" : "REPETIR", null);
                }
                break;
            default:
                break;
        }
    }

    private void jugar() {
        if (partida().enOleada()) {
            if (vistaOleada != partida().superadas() && partida().enemigos.size() >= 6 && partida().enemigos.get(0).recorrido > 6) {
                vistaOleada = partida().superadas();
                foto("oleada" + (vistaOleada + 1));
            }
            return;
        }
        if (partida().terminada() || plan() == null) {
            return;
        }
        if (compras == 0) {
            pulsar("VELOCIDAD", null);
            pulsar("VELOCIDAD", null);
        }
        if (estratega == null) {
            estratega = new Estratega(partida().fase);
        }
        Estratega.Consejo c = mal && compras > 2 ? null : estratega.mejor(partida(), plan().oleada, true);
        if (c == null) {
            pulsar("OLEADA", null);
            return;
        }
        compras++;
        float x = mapa().px(c.columna + .5f), y = mapa().py(c.fila + .5f);
        if (c.torre != null) {
            if (mapa().elegida == c.torre) {
                unaFoto("ficha");
                pulsar("MEJORAR", null);
            } else {
                pulsar(x, y);
            }
        } else if (compras % 2 == 0) {
            // Arrastrando la carta; la torre cae una casilla por encima del dedo.
            Vector2 d = centro("CARTA", c.tipo);
            if (d == null) {
                pulsar("CERRAR", null);
                return;
            }
            InputProcessor in = Gdx.input.getInputProcessor();
            Vector2 a = enPantalla(d.x, d.y), b = enPantalla(x, y - (mapa().py(1) - mapa().py(0)));
            in.touchDown((int) a.x, (int) a.y, 0, 0);
            in.touchDragged((int) b.x, (int) b.y, 0);
            if (!hechas.contains("arrastre")) {
                super.render();
                unaFoto("arrastre");
            }
            in.touchUp((int) b.x, (int) b.y, 0, 0);
        } else if (centro("CARTA", c.tipo) == null) {
            pulsar("CERRAR", null);
        } else {
            pulsar("CARTA", c.tipo);
            super.render();
            pulsar(x, y);
        }
    }

    private Vector2 enPantalla(float x, float y) {
        Vector2 v = vista().project(new Vector2(x, y));
        v.y = Gdx.graphics.getHeight() - v.y;
        return v;
    }

    private void pulsar(String accion, TipoTorre t) {
        Vector2 v = centro(accion, t);
        if (v != null) {
            pulsar(v.x, v.y);
        }
    }

    private void pulsar(float x, float y) {
        Vector2 v = enPantalla(x, y);
        Gdx.input.getInputProcessor().touchDown((int) v.x, (int) v.y, 0, 0);
        Gdx.input.getInputProcessor().touchUp((int) v.x, (int) v.y, 0, 0);
    }

    private void unaFoto(String nombre) {
        if (hechas.add(nombre)) {
            foto(nombre);
        }
    }

    private void foto(String nombre) {
        Pixmap px = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(new FileHandle(carpeta + "/" + String.format("%02d", capturas++) + "_f" + (partida() == null ? 0 : partida().fase.numero)
            + "_" + nombre + ".png"), px, 1, true);
        px.dispose();
    }
}
