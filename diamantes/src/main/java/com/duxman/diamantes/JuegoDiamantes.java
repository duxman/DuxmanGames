package com.duxman.diamantes;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.duxman.diamantes.ia.GeneradorFases;
import com.duxman.diamantes.ia.ModeloJugador;
import com.duxman.diamantes.motor.Fase;
import com.duxman.diamantes.motor.Progreso;
import com.duxman.diamantes.vista.Guardado;
import com.duxman.diamantes.vista.Pincel;
import com.duxman.diamantes.vista.Recursos;
import com.duxman.diamantes.vista.VistaTablero;
import com.duxman.multijuego.base.Anfitrion;

import java.util.ArrayList;
import java.util.List;

/** Pantallas del juego: inicio, presentación de la fase, partida y resultado. */
public class JuegoDiamantes extends ApplicationAdapter implements VistaTablero.Oyente {
    public enum Pantalla { INICIO, PRESENTACION, PARTIDA, PAUSA, GANADA, PERDIDA }

    private static final int PISTAS_POR_FASE = 3;
    private static final int PUNTOS_POR_MOVIMIENTO = 100;

    private static final Color ARRIBA = Color.valueOf("2b1468");
    private static final Color ABAJO = Color.valueOf("0c0630");
    private static final Color PANEL = Color.valueOf("4a35a0");
    private static final Color PANEL_OSCURO = Color.valueOf("1c1050");
    private static final Color VERDE = Color.valueOf("23b26b");
    private static final Color MORADO = Color.valueOf("6d50d8");
    private static final Color SUAVE = Color.valueOf("cbbdff");
    private static final Color ORO = Color.valueOf("ffd04a");
    private static final Color ROJO = Color.valueOf("ff6b81");

    private enum Accion { JUGAR, EMPEZAR, SIGUIENTE, PAUSA, CONTINUAR, SONIDO, INICIO, MENU, PISTA }

    private static final class Boton {
        final Accion accion;
        final float x, y, ancho, alto;

        Boton(Accion accion, float x, float y, float ancho, float alto) {
            this.accion = accion;
            this.x = x;
            this.y = y;
            this.ancho = ancho;
            this.alto = alto;
        }

        boolean contiene(Vector2 v) {
            return Math.abs(v.x - x) <= ancho / 2 && Math.abs(v.y - y) <= alto / 2;
        }
    }

    private final Anfitrion anfitrion;
    private Recursos r;
    private Pincel p;
    private Guardado guardado;
    private VistaTablero tablero;
    private ExtendViewport vista;

    private Pantalla pantalla = Pantalla.INICIO;
    private final List<Boton> botones = new ArrayList<Boton>();
    private Accion pulsado;
    private final Vector2 toque = new Vector2();
    private float reloj, enPantalla;

    private volatile Fase faseLista;
    private int peticion;
    private Fase fase;
    private Progreso progreso;
    private int quedan;
    private int pistas;
    private float puntosVistos;
    private int estrellas;
    private int bono;
    private int nivelAntes;

    public JuegoDiamantes(Anfitrion anfitrion) {
        this.anfitrion = anfitrion;
    }

    @Override
    public void create() {
        r = new Recursos();
        p = new Pincel(r);
        guardado = new Guardado();
        r.conSonido = guardado.sonido;
        vista = new ExtendViewport(1080, 1920);
        tablero = new VistaTablero(p, this);
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        Gdx.input.setInputProcessor(new Entrada());
        prepararFase();
    }

    // ------------------------------------------------------------------ fases

    /** La IA calcula la fase en segundo plano para no parar la animación. */
    private void prepararFase() {
        faseLista = null;
        final int esta = ++peticion;
        final int numero = guardado.fase;
        final ModeloJugador j = new ModeloJugador();
        j.precision = guardado.jugador.precision;
        j.ajuste = guardado.jugador.ajuste;
        j.derrotasSeguidas = guardado.jugador.derrotasSeguidas;
        j.jugadas = guardado.jugador.jugadas;
        Thread hilo = new Thread("generador-fases") {
            @Override
            public void run() {
                final Fase f = GeneradorFases.generar(numero, j);
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        if (esta == peticion) {
                            faseLista = f;
                        }
                    }
                });
            }
        };
        hilo.setDaemon(true);
        hilo.start();
    }

    private void empezarFase() {
        fase = faseLista;
        progreso = new Progreso(fase);
        quedan = fase.movimientos;
        pistas = PISTAS_POR_FASE;
        puntosVistos = 0;
        nivelAntes = guardado.jugador.nivel();
        tablero.empezar(fase, progreso);
        ir(Pantalla.PARTIDA);
    }

    @Override
    public void jugada(float calidad) {
        quedan--;
        if (calidad >= 0) {
            guardado.jugador.anotarJugada(calidad);
        }
        if (quedan <= 0) {
            tablero.activar(false);
        }
    }

    @Override
    public void quieto() {
        if (progreso.completado()) {
            terminar(true);
        } else if (quedan <= 0) {
            terminar(false);
        }
    }

    private void terminar(boolean ganada) {
        tablero.activar(false);
        guardado.jugador.anotarFase(ganada, fase.probabilidad);
        if (ganada) {
            bono = quedan * PUNTOS_POR_MOVIMIENTO;
            float sobra = quedan / (float) fase.movimientos;
            estrellas = sobra >= .3f ? 3 : sobra >= .1f ? 2 : 1;
            guardado.puntosTotales += progreso.puntos + bono;
            guardado.fase++;
        }
        guardado.guardar();
        prepararFase();
        r.sonar(ganada ? r.ganar : r.perder, .9f, 1);
        ir(ganada ? Pantalla.GANADA : Pantalla.PERDIDA);
    }

    private void ir(Pantalla nueva) {
        pantalla = nueva;
        enPantalla = 0;
        pulsado = null;
    }

    @Override
    public void pause() {
        if (guardado != null) {
            guardado.guardar();
        }
        if (pantalla == Pantalla.PARTIDA && tablero.estaQuieto()) {
            ir(Pantalla.PAUSA);
        }
    }

    // ---------------------------------------------------------------- entrada

    private final class Entrada extends InputAdapter {
        @Override
        public boolean touchDown(int x, int y, int dedo, int boton) {
            if (dedo > 0) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            for (Boton b : botones) {
                if (b.contiene(toque)) {
                    pulsado = b.accion;
                    return true;
                }
            }
            return pantalla == Pantalla.PARTIDA && tablero.tocar(toque.x, toque.y);
        }

        @Override
        public boolean touchDragged(int x, int y, int dedo) {
            if (dedo > 0 || pantalla != Pantalla.PARTIDA) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            tablero.arrastrar(toque.x, toque.y);
            return true;
        }

        @Override
        public boolean touchUp(int x, int y, int dedo, int boton) {
            if (dedo > 0) {
                return false;
            }
            tablero.levantar();
            vista.unproject(toque.set(x, y));
            Accion a = pulsado;
            pulsado = null;
            for (Boton b : botones) {
                if (b.accion == a && b.contiene(toque)) {
                    r.sonar(r.boton, .8f, 1);
                    hacer(a);
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean keyDown(int tecla) {
            if (tecla != Input.Keys.BACK && tecla != Input.Keys.ESCAPE) {
                return false;
            }
            if (pantalla == Pantalla.PARTIDA) {
                hacer(Accion.PAUSA);
            } else if (pantalla == Pantalla.PAUSA) {
                hacer(Accion.CONTINUAR);
            } else if (pantalla == Pantalla.INICIO) {
                anfitrion.volverAlMenu();
            } else {
                hacer(Accion.INICIO);
            }
            return true;
        }
    }

    private void hacer(Accion a) {
        switch (a) {
            case JUGAR:
            case SIGUIENTE:
                ir(Pantalla.PRESENTACION);
                break;
            case EMPEZAR:
                if (faseLista != null) {
                    empezarFase();
                }
                break;
            case PAUSA:
                ir(Pantalla.PAUSA);
                break;
            case CONTINUAR:
                ir(Pantalla.PARTIDA);
                break;
            case SONIDO:
                guardado.sonido = !guardado.sonido;
                r.conSonido = guardado.sonido;
                guardado.guardar();
                break;
            case MENU:
                anfitrion.volverAlMenu();
                break;
            case INICIO:
                ir(Pantalla.INICIO);
                break;
            case PISTA:
                if (pistas > 0 && tablero.darPista()) {
                    pistas--;
                }
                break;
            default:
                break;
        }
    }

    // ----------------------------------------------------------------- dibujo

    @Override
    public void resize(int ancho, int alto) {
        vista.update(ancho, alto, true);
    }

    @Override
    public void render() {
        float dt = Math.min(1 / 30f, Gdx.graphics.getDeltaTime());
        reloj += dt;
        enPantalla += dt;
        if (pantalla == Pantalla.PARTIDA) {
            tablero.avanzar(dt);
        }
        ScreenUtils.clear(ABAJO);
        vista.apply();
        p.batch.setProjectionMatrix(vista.getCamera().combined);
        botones.clear();
        p.batch.begin();
        dibujarFondo();
        switch (pantalla) {
            case INICIO:
                dibujarInicio();
                break;
            case PRESENTACION:
                dibujarPresentacion();
                break;
            default:
                dibujarPartida();
                if (pantalla != Pantalla.PARTIDA) {
                    // Los botones de la partida no se pueden tocar con un aviso encima.
                    botones.clear();
                    dibujarAviso();
                }
                break;
        }
        p.batch.end();
    }

    private float ancho() {
        return vista.getWorldWidth();
    }

    private float alto() {
        return vista.getWorldHeight();
    }

    private float cx() {
        return ancho() / 2;
    }

    /** Parte de arriba libre de cámara y barra de estado. */
    private float techo() {
        return alto() - Gdx.graphics.getSafeInsetTop() * alto() / Math.max(1, Gdx.graphics.getHeight());
    }

    private void dibujarFondo() {
        float a = ABAJO.toFloatBits();
        float b = ARRIBA.toFloatBits();
        float w = ancho();
        float h = alto();
        float u = (r.blanco.getU() + r.blanco.getU2()) / 2;
        float v = (r.blanco.getV() + r.blanco.getV2()) / 2;
        p.batch.draw(r.blanco.getTexture(), new float[] {
            0, 0, a, u, v, 0, h, b, u, v, w, h, b, u, v, w, 0, a, u, v}, 0, 20);
        p.luz(true);
        for (int i = 0; i < 14; i++) {
            float x = (i * 377 % 1000) / 1000f * w + 40 * MathUtils.sin(reloj * .3f + i);
            float y = (i * 619 % 1000 / 1000f * h + reloj * (8 + i % 4 * 5)) % (h + 200) - 100;
            p.color(Recursos.COLORES[i % 6], .08f + .05f * MathUtils.sin(reloj + i));
            p.centrado(r.resplandor, x, y, 160 + i % 5 * 70);
        }
        p.luz(false);
        p.normal();
    }

    private void boton(Accion a, String s, float x, float y, float w, float h, Color c) {
        botones.add(new Boton(a, x, y, w, h));
        float k = pulsado == a ? .95f : 1;
        p.panel(x - w / 2 * k, y - h / 2 * k - 8, w * k, h * k, Color.BLACK, .35f);
        p.panel(x - w / 2 * k, y - h / 2 * k, w * k, h * k, c, 1);
        p.texto(s, x, y, h * .42f * k, Color.WHITE, 1, w - 50);
    }

    private void dibujarInicio() {
        float y = alto() * .80f;
        boton(Accion.MENU, "Menú", 160, techo() - 85, 230, 96, MORADO);
        p.texto("DIAMANTES", cx(), y, 150, Color.WHITE, 1, 960);
        p.texto("Fases infinitas", cx(), y - 120, 58, SUAVE);

        float yc = alto() * .535f;
        p.luz(true);
        p.color(MORADO, .7f);
        p.centrado(r.resplandor, cx(), yc, 900);
        p.luz(false);
        p.normal();
        for (int i = 0; i < 5; i++) {
            float ang = reloj * .35f + i * MathUtils.PI2 / 5;
            p.centrado(r.gemas[i], cx() + 285 * MathUtils.cos(ang), yc + 285 * MathUtils.sin(ang), 170);
        }
        p.centrado(r.gemas[5], cx(), yc + 10 * MathUtils.sin(reloj * 2), 330);

        boton(Accion.JUGAR, "Jugar fase " + guardado.fase, cx(), alto() * .25f, 640, 160, VERDE);
        p.texto("Tu nivel de juego: " + guardado.jugador.nivel() + " de 100", cx(), alto() * .25f - 160, 46, SUAVE);
        boton(Accion.SONIDO, guardado.sonido ? "Sonido: sí" : "Sonido: no", cx(), alto() * .085f, 380, 96, MORADO);
    }

    private void dibujarPresentacion() {
        Fase f = faseLista;
        float y = alto() / 2;
        float alto = 1020;
        p.panel(cx() - 460, y - alto / 2, 920, alto, PANEL, .97f);
        p.texto("Fase " + guardado.fase, cx(), y + 400, 110, Color.WHITE);
        if (f == null) {
            for (int i = 0; i < 3; i++) {
                float late = .5f + .5f * MathUtils.sin(reloj * 6 - i);
                p.centrado(r.gemas[i * 2], cx() + (i - 1) * 150, y + 60, 90 + 40 * late);
            }
            p.texto("La IA está preparando la fase…", cx(), y - 110, 50, SUAVE, 1, 820);
            return;
        }
        if (f.dificil) {
            p.panel(cx() - 160, y + 268, 320, 70, ROJO, 1);
            p.texto("Fase difícil", cx(), y + 303, 40, Color.WHITE);
        }
        p.texto("Consigue", cx(), y + 215, 48, SUAVE);
        dibujarObjetivos(new Progreso(f), f, cx(), y + 85, 820, 140);
        p.texto("en " + f.movimientos + " movimientos", cx(), y - 60, 64, Color.WHITE);
        String lineas = f.grosor == 1 ? "1 fila o columna" : f.grosor + " filas o columnas";
        p.texto("Las gemas potenciadoras rompen " + lineas, cx(), y - 155, 40, SUAVE, 1, 840);
        int de10 = Math.max(1, Math.min(10, Math.round(f.probabilidad * 10)));
        p.texto("La IA calcula que la ganas " + de10 + " de cada 10 veces", cx(), y - 215, 40, SUAVE, 1, 840);
        boton(Accion.EMPEZAR, "¡A jugar!", cx(), y - 370, 560, 150, VERDE);
    }

    /** Objetivos en fila: icono y lo que falta, o una marca si ya está conseguido. */
    private void dibujarObjetivos(Progreso g, Fase f, float x, float y, float maximo, float tam) {
        List<TextureRegion> iconos = new ArrayList<TextureRegion>();
        List<Integer> faltan = new ArrayList<Integer>();
        for (int i = 0; i < f.colores; i++) {
            if (f.recoger[i] > 0) {
                iconos.add(r.gemas[i]);
                faltan.add(g.recoger[i]);
            }
        }
        if (f.capasHielo() > 0) {
            iconos.add(r.hielo[2]);
            faltan.add(g.hielo);
        }
        if (f.puntos > 0) {
            iconos.add(r.estrella);
            faltan.add(Math.max(0, g.puntosObjetivo - g.puntos));
        }
        int n = iconos.size();
        float paso = Math.min(maximo / n, tam * 1.9f);
        tam = Math.min(tam, paso * .85f);
        for (int i = 0; i < n; i++) {
            float ix = x + (i - (n - 1) / 2f) * paso;
            TextureRegion icono = iconos.get(i);
            p.color(icono == r.estrella ? ORO : Color.WHITE, 1);
            p.centrado(icono, ix, y + tam * .22f, tam * .9f);
            p.normal();
            if (faltan.get(i) == 0) {
                p.color(VERDE, 1);
                p.centrado(r.bien, ix, y - tam * .5f, tam * .6f);
                p.normal();
            } else {
                p.texto(String.valueOf(faltan.get(i)), ix, y - tam * .5f, tam * .4f, Color.WHITE, 1, paso - 10);
            }
        }
    }

    private void dibujarPartida() {
        float techo = techo();
        float altoCabecera = 330;
        float lado = Math.min((ancho() - 44) / 8f, (techo - altoCabecera - 230) / 9f);
        float base = 190 + Math.max(0, (techo - altoCabecera - 200 - lado * 9) / 2);
        tablero.colocar(cx(), base, lado);

        float izq = cx() - 520;
        float y = techo - 75;
        p.texto("Fase " + fase.numero, cx(), y, 62, Color.WHITE);
        puntosVistos += (progreso.puntos - puntosVistos) * .15f;
        if (progreso.puntos - puntosVistos < 1) {
            puntosVistos = progreso.puntos;
        }

        float yp = techo - 320;
        p.panel(izq, yp, 240, 190, PANEL_OSCURO, .85f);
        p.texto("Movimientos", izq + 120, yp + 155, 32, SUAVE, 1, 215);
        p.texto(String.valueOf(quedan), izq + 120, yp + 75, 104, quedan <= 5 ? ROJO : Color.WHITE);
        p.panel(izq + 256, yp, 528, 190, PANEL_OSCURO, .85f);
        dibujarObjetivos(progreso, fase, izq + 520, yp + 95, 500, 125);
        p.panel(izq + 800, yp, 240, 190, PANEL_OSCURO, .85f);
        p.texto("Puntos", izq + 920, yp + 155, 32, SUAVE, 1, 215);
        p.texto(String.valueOf(Math.round(puntosVistos)), izq + 920, yp + 75, 66, ORO, 1, 210);

        tablero.dibujar();

        botonIcono(Accion.PAUSA, r.pausa, izq + 70, 95, MORADO, 1);
        String poder = fase.grosor == 1 ? "Potenciadoras de 1 línea" : "Potenciadoras de " + fase.grosor + " líneas";
        p.texto(poder, cx(), 95, 42, SUAVE, 1, 640);
        botonIcono(Accion.PISTA, r.pista, izq + 970, 95, VERDE, pistas > 0 ? 1 : .35f);
        p.panel(izq + 998, 118, 60, 60, ORO, 1);
        p.texto(String.valueOf(pistas), izq + 1028, 148, 42, PANEL_OSCURO);
    }

    private void botonIcono(Accion a, TextureRegion icono, float x, float y, Color c, float alfa) {
        botones.add(new Boton(a, x, y, 150, 150));
        float k = pulsado == a ? .92f : 1;
        p.panel(x - 65 * k, y - 65 * k, 130 * k, 130 * k, c, alfa);
        p.color(Color.WHITE, alfa);
        p.centrado(icono, x, y, 92 * k);
        p.normal();
    }

    private void dibujarAviso() {
        float k = Math.min(1, enPantalla * 5);
        p.color(Color.BLACK, .62f * k);
        p.batch.draw(r.blanco, 0, 0, ancho(), alto());
        p.normal();
        float y = alto() / 2 - 60 * (1 - k) * (1 - k);
        if (pantalla == Pantalla.PAUSA) {
            p.panel(cx() - 430, y - 400, 860, 800, PANEL, 1);
            p.texto("Pausa", cx(), y + 290, 100, Color.WHITE);
            boton(Accion.CONTINUAR, "Continuar", cx(), y + 110, 600, 150, VERDE);
            boton(Accion.SONIDO, guardado.sonido ? "Sonido: sí" : "Sonido: no", cx(), y - 80, 600, 130, MORADO);
            boton(Accion.INICIO, "Salir al inicio", cx(), y - 250, 600, 130, MORADO);
            return;
        }
        boolean ganada = pantalla == Pantalla.GANADA;
        p.panel(cx() - 460, y - 500, 920, 1000, PANEL, 1);
        p.texto(ganada ? "¡Fase superada!" : "Sin movimientos", cx(), y + 395, 92, Color.WHITE, 1, 840);
        if (ganada) {
            for (int i = 0; i < 3; i++) {
                float sale = MathUtils.clamp((enPantalla - .25f - i * .2f) * 5, 0, 1);
                p.color(i < estrellas ? ORO : PANEL_OSCURO, 1);
                p.centrado(r.estrella, cx() + (i - 1) * 210, y + 215 + (i == 1 ? 25 : 0),
                    (i == 1 ? 220 : 180) * (i < estrellas ? sale : 1));
            }
            p.normal();
            p.texto((progreso.puntos + bono) + " puntos", cx(), y + 40, 76, ORO, 1, 840);
            if (bono > 0) {
                p.texto(bono + " por los movimientos que te sobran", cx(), y - 35, 40, SUAVE, 1, 840);
            }
        } else {
            p.texto("Te ha faltado", cx(), y + 280, 48, SUAVE);
            dibujarObjetivos(progreso, fase, cx(), y + 135, 820, 150);
            p.texto("La IA la ajustará para el próximo intento", cx(), y - 20, 42, SUAVE, 1, 840);
        }
        int nivel = guardado.jugador.nivel();
        int cambio = nivel - nivelAntes;
        String detalle = cambio == 0 ? "" : cambio > 0 ? "  (+" + cambio + ")" : "  (" + cambio + ")";
        p.texto("Tu nivel de juego: " + nivel + detalle, cx(), y - 125, 50, Color.WHITE, 1, 840);
        boton(Accion.SIGUIENTE, ganada ? "Siguiente fase" : "Reintentar", cx(), y - 270, 620, 150, VERDE);
        boton(Accion.INICIO, "Inicio", cx(), y - 420, 380, 100, MORADO);
    }

    @Override
    public void dispose() {
        peticion++;
        if (guardado != null) {
            guardado.guardar();
        }
        if (p != null) {
            p.batch.dispose();
            r.dispose();
        }
    }

    // Accesos para las pruebas automáticas en escritorio.

    public Pantalla pantalla() {
        return pantalla;
    }

    public VistaTablero vistaTablero() {
        return tablero;
    }

    public Progreso progreso() {
        return progreso;
    }

    public boolean faseCalculada() {
        return faseLista != null;
    }

    public ExtendViewport vista() {
        return vista;
    }
}
