package com.duxman.multijuego.escritorio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.duxman.celulas.JuegoCelulas;
import com.duxman.celulas.ia.Estratega;
import com.duxman.celulas.motor.Mapa;
import com.duxman.celulas.motor.Partida;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Juega sola con toques simulados y guarda capturas. Argumentos: carpeta, fase inicial,
 * partidas, ancho, alto y, si se quiere, «mal» para que no haga nada y pierda.
 */
public final class PruebaCelulas extends JuegoCelulas {
    private final String carpeta;
    private final int faseInicial, partidas;
    private final boolean mal;
    private final Set<String> hechas = new HashSet<String>();
    private Pantalla anterior;
    private int esperar, capturas, terminadas, jugadas, contraataques, sinEfecto;
    private Estratega jugador;

    private PruebaCelulas(String[] a) {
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
        new Lwjgl3Application(new PruebaCelulas(a), c);
    }

    @Override
    public void create() {
        Preferences p = Gdx.app.getPreferences("celulas");
        p.clear();
        p.putInteger("fase", faseInicial);
        p.flush();
        super.create();
    }

    @Override
    public void render() {
        super.render();
        if (pantalla() != anterior) {
            anterior = pantalla();
            esperar = 25;
            return;
        }
        if (esperar-- > 0) {
            return;
        }
        switch (pantalla()) {
            case INICIO:
                foto("inicio");
                pulsar(Accion.JUGAR);
                break;
            case PARTIDA:
                jugar();
                break;
            case PAUSA:
                foto("pausa");
                pulsar(Accion.CONTINUAR);
                break;
            case GANADA:
            case PERDIDA:
                foto(pantalla().name().toLowerCase(Locale.ROOT));
                System.out.println("fase " + fase().numero + " " + pantalla() + " en " + Math.round(partida().segundos()) + " s (marca "
                    + Math.round(fase().marca) + "), jugadas " + jugadas + ", contraataques " + contraataques + ", sin efecto " + sinEfecto);
                jugador = null;
                jugadas = 0;
                if (++terminadas >= partidas) {
                    System.out.println("FIN");
                    Gdx.app.exit();
                } else {
                    pulsar(centro(Accion.SIGUIENTE) != null ? Accion.SIGUIENTE : Accion.OTRA_VEZ);
                }
                break;
            default:
                break;
        }
    }

    private void jugar() {
        float s = partida().segundos();
        String f = "f" + fase().numero;
        if (jugador == null) {
            jugador = new Estratega(Partida.PERSONA, .9f, 3);
            pulsar(Accion.VELOCIDAD);
            unaFoto(f + "_empieza");
        }
        if (partida().terminada()) {
            return;
        }
        for (int t : new int[] {12, 25, 45, 95}) {
            if (s > t) {
                unaFoto(f + "_a" + t);
            }
        }
        if (s > 15 && hechas.add("pausa")) {
            pulsar(Accion.PAUSA);
            return;
        }
        if (s > 20 && hechas.add("consejo")) {
            pulsar(Accion.CONSEJO);
            super.render();
            foto("consejo");
        }
        if (mal) {
            return;
        }
        if (centro(Accion.CONTRAATAQUE) != null) {
            unaFoto("ataque");
            pulsar(Accion.CONTRAATAQUE);
            super.render();
            super.render();
            contraataques++;
            if (centro(Accion.CONTRAATAQUE) != null) {
                sinEfecto++;
            }
            esperar = 8;
            return;
        }
        for (Accion a : new Accion[] {Accion.ESCUDO, Accion.ENERGIA, Accion.HIELO, Accion.FURIA}) {
            if (s > 14 + 4 * a.ordinal() - 4 * Accion.ESCUDO.ordinal() && hechas.add(f + a)) {
                pulsar(a);
                super.render();
                if (placa().eligiendo != null) {
                    for (int i = 0; i < fase().mapa.n; i++) {
                        if (partida().dueno[i] == Partida.PERSONA) {
                            unaFoto("eligiendo");
                            Vector2 v = enPantalla(placa().px(fase().mapa.x[i]), placa().py(fase().mapa.y[i]));
                            gesto(v, v, false);
                            break;
                        }
                    }
                }
                super.render();
                unaFoto("usa_" + a.name().toLowerCase(Locale.ROOT));
                esperar = 8;
                return;
            }
        }
        esperar = 12;
        Estratega.Jugada j = jugador.mejor(partida());
        if (j == null) {
            return;
        }
        jugadas++;
        Mapa m = fase().mapa;
        Vector2 a = enPantalla(placa().px(m.x[j.de]), placa().py(m.y[j.de])), b = enPantalla(placa().px(m.x[j.a]), placa().py(m.y[j.a]));
        if (j.abre()) {
            boolean cabe = partida().pega(Partida.PERSONA, j.de, j.a) == Partida.Pega.NINGUNA;
            if (jugadas % 3 == 0) {
                // Dos toques en vez de arrastrar.
                gesto(a, a, false);
                gesto(b, b, false);
            } else {
                gesto(a, b, hechas.add("arrastre"));
            }
            if (cabe && partida().camino(j.de, j.a) == null) {
                sinEfecto++;
            }
        } else {
            // Un tajo corto a través del camino, cerca de su célula o cerca de la punta.
            float t = j.corte < .5f ? .3f : .7f, dx = b.x - a.x, dy = b.y - a.y, l = (float) Math.hypot(dx, dy), d = 45f * Gdx.graphics.getWidth() / 900;
            float x = MathUtils.lerp(a.x, b.x, t), y = MathUtils.lerp(a.y, b.y, t);
            boolean habia = partida().camino(j.de, j.a) != null;
            gesto(new Vector2(x - dy / l * d, y + dx / l * d), new Vector2(x + dy / l * d, y - dx / l * d), false);
            super.render();
            unaFoto("corte");
            if (habia && partida().camino(j.de, j.a) != null) {
                sinEfecto++;
            }
        }
    }

    private void gesto(Vector2 a, Vector2 b, boolean foto) {
        InputProcessor in = Gdx.input.getInputProcessor();
        in.touchDown((int) a.x, (int) a.y, 0, 0);
        if (!a.equals(b)) {
            in.touchDragged((int) (a.x + b.x) / 2, (int) (a.y + b.y) / 2, 0);
            in.touchDragged((int) b.x, (int) b.y, 0);
            if (foto) {
                super.render();
                foto("arrastre");
            }
        }
        in.touchUp((int) b.x, (int) b.y, 0, 0);
    }

    private Vector2 enPantalla(float x, float y) {
        Vector2 v = vista().project(new Vector2(x, y));
        v.y = Gdx.graphics.getHeight() - v.y;
        return v;
    }

    private void pulsar(Accion accion) {
        Vector2 c = centro(accion);
        if (c != null) {
            Vector2 v = enPantalla(c.x, c.y);
            gesto(v, v, false);
        }
    }

    private void unaFoto(String nombre) {
        if (hechas.add(nombre)) {
            foto(nombre);
        }
    }

    private void foto(String nombre) {
        Pixmap px = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(new FileHandle(carpeta + "/" + String.format("%02d", capturas++) + "_" + nombre + ".png"), px, 1, true);
        px.dispose();
    }
}
