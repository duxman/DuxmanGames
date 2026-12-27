package com.duxman.multijuego.escritorio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.Vector2;
import com.duxman.mus.JuegoMus;
import com.duxman.mus.ia.Inteligencia;
import com.duxman.mus.ia.Temperamento;
import com.duxman.mus.mesa.Foto;
import com.duxman.mus.motor.Accion;
import com.duxman.mus.motor.Fase;
import com.duxman.mus.motor.Partida;

import java.util.HashSet;
import java.util.Set;

/**
 * Juega sola con toques simulados y guarda capturas. Argumentos: carpeta, ancho, alto y modo: «solo», «abre»
 * (abre una mesa y espera a alguien) o «entra» (se une a la mesa de otra ventana).
 */
public final class PruebaMus extends JuegoMus {
    private final String carpeta, modo;
    private final Set<String> hechas = new HashSet<String>();
    private Pantalla anterior;
    private int esperar, capturas, toques, sinEfecto, manos, manoVista;
    private Inteligencia ia;
    private float reloj;

    private PruebaMus(String[] a) {
        super(new SinMenu(), new EnlaceLocal());
        carpeta = a[0];
        modo = a[3];
    }

    public static void main(String[] a) {
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setWindowedMode(Integer.parseInt(a[1]), Integer.parseInt(a[2]));
        c.useVsync(false);
        c.setForegroundFPS(0);
        c.disableAudio(true);
        // Cada ventana, con sus datos: si no, serían la misma persona.
        c.setPreferencesConfig(".prefs-prueba-" + a[3], com.badlogic.gdx.Files.FileType.External);
        new Lwjgl3Application(new PruebaMus(a), c);
    }

    @Override
    public void create() {
        Preferences p = Gdx.app.getPreferences("mus");
        p.clear();
        p.putString("nombre", modo.equals("entra") ? "Berta" : modo.equals("abre") ? "Ana" : "");
        p.putInteger("personaje0", modo.equals("entra") ? 4 : 5);
        p.putInteger("tantos", 25);
        p.putInteger("juegos", modo.equals("solo") ? 2 : 1);
        p.flush();
        super.create();
    }

    @Override
    public void render() {
        super.render();
        // El tiempo de la mesa corre más deprisa para acabar antes.
        for (int i = 0; mesa() != null && i < 3; i++) {
            mesa().avanzar(.02f);
        }
        reloj += Gdx.graphics.getDeltaTime();
        if (reloj > 900) {
            throw new IllegalStateException("No acaba: " + pantalla());
        }
        if (pantalla() != anterior) {
            anterior = pantalla();
            esperar = 30;
            return;
        }
        if (esperar-- > 0) {
            return;
        }
        esperar = 6;
        switch (pantalla()) {
            case INICIO:
                unaFoto("inicio");
                if (hechas.add("ver reglas")) {
                    pulsar(Orden.REGLAS, 0, null);
                } else if (hechas.add("ver señas")) {
                    pulsar(Orden.SENAS, 0, null);
                } else {
                    pulsar(modo.equals("solo") ? Orden.JUGAR : modo.equals("abre") ? Orden.ABRIR_MESA : Orden.BUSCAR, 0, null);
                }
                break;
            case REGLAS:
                if (hechas.add("cambiar")) {
                    pulsar(Orden.TEMPERAMENTO, 1, null);
                    pulsar(Orden.REAL, 1, null);
                    pulsar(Orden.PERSONAJE, 9, null);
                    break;
                }
                unaFoto("reglas");
                pulsar(Orden.INICIO, 0, null);
                break;
            case SENAS:
                unaFoto("senas");
                pulsar(centro(Orden.INICIO, 0, null) == null ? Orden.MENU : Orden.INICIO, 0, null);
                break;
            case BUSCAR:
                unaFoto("buscando");
                if (mesasEncontradas() > 0) {
                    super.render();
                    unaFoto("encontrada");
                    pulsar(Orden.UNIRSE, 0, null);
                }
                break;
            case SALA:
                sala();
                break;
            case PARTIDA:
                jugar();
                break;
            case MENU:
                unaFoto("menu");
                pulsar(Orden.CONTINUAR, 0, null);
                break;
            default:
                break;
        }
    }

    private void sala() {
        if (foto() == null) {
            return;
        }
        unaFoto("sala");
        if (modo.equals("abre") && foto().esPersona(3)) {
            unaFoto("sala_llena");
            pulsar(Orden.EMPEZAR, 0, null);
        } else if (modo.equals("entra") && foto().yo == 2) {
            pulsar(Orden.SENTARSE, 3, null);
            esperar = 60;
        }
    }

    private void jugar() {
        Foto f = foto();
        if (f == null || f.fase == null) {
            return;
        }
        if (f.descubiertas) {
            esperar = 90;
            if (manoVista != f.numero) {
                manoVista = f.numero;
                manos++;
                return;
            }
            if (manos <= 3 || f.ganador >= 0) {
                foto("cuentas");
            }
            if (f.terminado) {
                System.out.println("FIN " + modo + ": " + manos + " manos, " + toques + " toques, " + sinEfecto + " sin efecto, juegos "
                    + f.juegos[0] + "-" + f.juegos[1]);
                Gdx.app.exit();
                return;
            }
            pulsar(Orden.LISTO, 0, null);
            return;
        }
        for (int i = 0; i < 4; i++) {
            if (f.senas[i] != 0 && i != f.yo) {
                unaFoto("sena_" + i);
            }
        }
        if (f.propuesto >= Partida.ORDAGO) {
            unaFoto("ordago");
        }
        if (!f.meToca()) {
            unaFoto(f.fase == Fase.LANCE ? "hablan" : "mus_otros");
            return;
        }
        if (hechas.add("pausa")) {
            pulsar(Orden.MENU, 0, null);
            return;
        }
        if (hechas.add("seña")) {
            pulsar(Orden.HACER_SENA, 0, null);
            return;
        }
        if (hechas.add("consejo " + f.fase + (f.ultimoEnvite >= 0))) {
            pulsar(Orden.CONSEJO, 0, null);
            esperar = 25;
            return;
        }
        unaFoto("toca_" + f.fase + (f.ultimoEnvite >= 0 ? "_contesta" : ""));
        if (ia == null) {
            ia = new Inteligencia(f.reglas, 5);
        }
        Inteligencia.Decision d = ia.decidir(f, Temperamento.ARRIESGADO, null);
        toques++;
        if (d.accion == Accion.DESCARTAR) {
            for (int i = 0; i < 4; i++) {
                if (((d.valor ^ vistaMesa().elegidas) & 1 << i) != 0) {
                    tocar(vistaMesa().centroCarta(i));
                }
            }
            super.render();
            unaFoto("tirar");
            pulsar(Orden.HACER, 0, d.accion);
        } else if (d.accion == Accion.ORDAGO) {
            pulsar(Orden.ORDAGO, 0, null);
            super.render();
            unaFoto("seguro");
            pulsar(Orden.ORDAGO, 0, null);
        } else {
            for (int i = 2; d.accion == Accion.ENVIDAR && i < d.valor; i++) {
                pulsar(Orden.MAS, 0, null);
            }
            pulsar(Orden.HACER, 0, d.accion);
        }
        super.render();
        if (modo.equals("solo") || modo.equals("abre")) {
            sinEfecto += foto() == f ? 1 : 0;
        } else {
            // La respuesta tarda lo que tarde la red.
            esperar = 40;
        }
    }

    private void tocar(Vector2 v) {
        vista().project(v);
        int x = (int) v.x, y = Gdx.graphics.getHeight() - (int) v.y;
        Gdx.input.getInputProcessor().touchDown(x, y, 0, 0);
        Gdx.input.getInputProcessor().touchUp(x, y, 0, 0);
    }

    private void pulsar(Orden o, int dato, Accion a) {
        Vector2 c = centro(o, dato, a);
        if (c == null) {
            System.out.println("No está el botón " + o + " " + a + " en " + pantalla());
            return;
        }
        tocar(c);
    }

    private void unaFoto(String nombre) {
        if (hechas.add("foto " + nombre)) {
            foto(nombre);
        }
    }

    private void foto(String nombre) {
        Pixmap px = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(new FileHandle(carpeta + "/" + String.format("%02d", capturas++) + "_" + nombre + ".png"), px, 1, true);
        px.dispose();
    }
}
