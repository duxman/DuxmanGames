package com.duxman.multijuego;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.duxman.multijuego.base.Ajustes;
import com.duxman.multijuego.base.Ficha;
import com.duxman.multijuego.base.Letra;
import com.duxman.multijuego.base.Pincel;

import java.util.List;

/** Pantalla para elegir juego: una tarjeta por juego, que se desplaza si no caben todas. */
final class Menu extends InputAdapter {
    interface Oyente {
        void elegido(Ficha f, int accion);
    }

    static final float TARJETA_ANCHO = 960, TARJETA_ALTO = 480;
    private static final float BOTON_X = 310, BOTON_ANCHO = 260, BOTON_ALTO = 98;
    private static final float HUECO = 44, CABECERA = 330, PIE = 60;
    /** Lo que se puede mover el dedo sin que deje de ser un toque. */
    private static final float TOLERANCIA = 24;

    private static final Color FONDO = Color.valueOf("14123a");
    private static final Color FONDO2 = Color.valueOf("1c1950");
    private static final Color SUAVE = Color.valueOf("c9c6ea");
    private static final Color VERDE = Color.valueOf("27b56c");
    private static final Color AZUL = Color.valueOf("4f7cf0");
    private static final Color NARANJA = Color.valueOf("f08a3c");
    private static final Color[] COLORES = {VERDE, NARANJA};
    private static final Color GRIS = Color.valueOf("5a5878");

    private final List<Ficha> juegos;
    private final Oyente oyente;
    private final String[] progresos;
    private final TextureAtlas atlas = new TextureAtlas(Gdx.files.internal("menu/menu.atlas"));
    private final TextureRegion[] portadas;
    private final TextureRegion blanco;
    private final Letra letra = new Letra();
    private final Pincel p = new Pincel(letra.fuente, atlas.createPatch("panel"));
    private final Sound clic = Gdx.audio.newSound(Gdx.files.internal("menu/boton.wav"));
    private final ExtendViewport vista = new ExtendViewport(1080, 1920);

    private final Vector2 toque = new Vector2();
    private boolean sonido;
    private float reloj;
    private float desplazado, impulso;
    private float yInicio, yAntes;
    private boolean tocando, arrastrando, pulsadoSonido;
    private int pulsada = -1;
    /** Botón pulsado de la tarjeta, o -1 si se tocó fuera de ellos. */
    private int accion = -1;

    Menu(List<Ficha> juegos, Oyente oyente) {
        this.juegos = juegos;
        this.oyente = oyente;
        progresos = new String[juegos.size()];
        portadas = new TextureRegion[juegos.size()];
        for (int i = 0; i < portadas.length; i++) {
            portadas[i] = atlas.findRegion("portada_" + juegos.get(i).id);
            if (portadas[i] == null) {
                throw new IllegalStateException("Falta la portada de " + juegos.get(i).id);
            }
        }
        blanco = atlas.findRegion("blanco");
    }

    /** Al volver de un juego: el progreso y el sonido pueden haber cambiado. */
    void mostrar() {
        for (int i = 0; i < progresos.length; i++) {
            progresos[i] = juegos.get(i).progreso();
        }
        sonido = Ajustes.sonido();
        soltar();
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        Gdx.input.setInputProcessor(this);
    }

    void medir(int ancho, int alto) {
        vista.update(ancho, alto, true);
    }

    private float techo() {
        return vista.getWorldHeight() - Gdx.graphics.getSafeInsetTop() * vista.getWorldHeight() / Math.max(1, Gdx.graphics.getHeight());
    }

    private float suelo() {
        return Gdx.graphics.getSafeInsetBottom() * vista.getWorldHeight() / Math.max(1, Gdx.graphics.getHeight());
    }

    private float altoLista() {
        return juegos.size() * (TARJETA_ALTO + HUECO) - HUECO;
    }

    private float hueco() {
        return techo() - CABECERA - suelo() - PIE;
    }

    /** Hasta dónde se puede desplazar la lista. Cero si caben todas las tarjetas. */
    float maximo() {
        return Math.max(0, altoLista() - hueco());
    }

    /** Centro de una tarjeta. */
    float yTarjeta(int i) {
        float arriba = techo() - CABECERA - Math.max(0, hueco() - altoLista()) * .35f + desplazado;
        return arriba - TARJETA_ALTO / 2 - i * (TARJETA_ALTO + HUECO);
    }

    ExtendViewport vista() {
        return vista;
    }

    void dibujar(float dt) {
        reloj += dt;
        if (!tocando) {
            desplazado += impulso * dt;
            impulso *= Math.max(0, 1 - 4 * dt);
        }
        desplazado = MathUtils.clamp(desplazado, 0, maximo());

        ScreenUtils.clear(FONDO);
        vista.apply();
        p.batch.setProjectionMatrix(vista.getCamera().combined);
        p.batch.begin();
        float w = vista.getWorldWidth(), h = vista.getWorldHeight(), cx = w / 2;
        fondo(w, h);
        for (int i = 0; i < juegos.size(); i++) {
            tarjeta(i, cx, yTarjeta(i));
        }
        if (maximo() > 0) {
            // La cabecera tapa las tarjetas que suben.
            p.color(FONDO, 1);
            p.batch.draw(blanco, 0, techo() - CABECERA + 8, w, h - techo() + CABECERA);
            p.normal();
        }
        float y = techo() - 160;
        p.texto("Mis juegos", cx, y, 120, Color.WHITE, 1, w - 80);
        p.texto("¿A qué jugamos?", cx - 150, y - 110, 46, SUAVE);
        p.panel(cx + 90, y - 146, 300, 76, sonido ? AZUL : GRIS, pulsadoSonido ? .7f : 1);
        p.texto(sonido ? "Sonido: sí" : "Sonido: no", cx + 240, y - 108, 38, Color.WHITE);
        p.batch.end();
    }

    private void fondo(float w, float h) {
        p.color(FONDO2, 1);
        float lado = 180, corre = reloj * 12 % (lado * 2);
        for (int f = -2; f * lado < h; f++) {
            for (int c = 0; c * lado < w; c++) {
                if ((f + c & 1) == 0) {
                    p.batch.draw(blanco, c * lado, f * lado + corre, lado, lado);
                }
            }
        }
        p.normal();
    }

    private void tarjeta(int i, float cx, float y) {
        if (y - TARJETA_ALTO > vista.getWorldHeight() || y + TARJETA_ALTO < 0) {
            return;
        }
        Ficha f = juegos.get(i);
        float k = pulsada == i && f.acciones.length == 1 ? .97f : 1;
        float w = TARJETA_ANCHO * k, h = TARJETA_ALTO * k, x0 = cx - w / 2, y0 = y - h / 2;
        p.panel(x0, y0 - 12, w, h, Color.BLACK, .35f);
        p.batch.draw(portadas[i], x0, y0, w, h);
        izquierda(f.nombre, x0 + 40 * k, y0 + 168 * k, 84 * k, Color.WHITE);
        izquierda(f.lema, x0 + 40 * k, y0 + 102 * k, 36 * k, SUAVE);
        izquierda(progresos[i], x0 + 40 * k, y0 + 52 * k, 36 * k, Color.WHITE);
        for (int a = 0; a < f.acciones.length; a++) {
            float bx = cx + BOTON_X * k, by = y + yBoton(f, a) * k;
            p.panel(bx - BOTON_ANCHO / 2 * k, by - BOTON_ALTO / 2 * k, BOTON_ANCHO * k, BOTON_ALTO * k,
                COLORES[a % COLORES.length], pulsada == i && accion == a ? .7f : 1);
            p.texto(f.acciones[a], bx, by, 46 * k, Color.WHITE, 1, (BOTON_ANCHO - 30) * k);
        }
    }

    /** Altura de un botón respecto al centro de la tarjeta: el último va abajo del todo. */
    private static float yBoton(Ficha f, int a) {
        return -TARJETA_ALTO / 2 + 90 + (f.acciones.length - 1 - a) * (BOTON_ALTO + 14);
    }

    /** Qué botón hay en un punto de la tarjeta. Si solo tiene uno, vale tocar en cualquier sitio. */
    private int accionEn(int i, Vector2 v) {
        Ficha f = juegos.get(i);
        if (f.acciones.length == 1) {
            return 0;
        }
        for (int a = 0; a < f.acciones.length; a++) {
            if (Math.abs(v.x - vista.getWorldWidth() / 2 - BOTON_X) <= BOTON_ANCHO / 2 + 12
                && Math.abs(v.y - yTarjeta(i) - yBoton(f, a)) <= BOTON_ALTO / 2 + 7) {
                return a;
            }
        }
        return -1;
    }

    Vector2 centroBoton(int i, int a) {
        return new Vector2(vista.getWorldWidth() / 2 + BOTON_X, yTarjeta(i) + yBoton(juegos.get(i), a));
    }

    private void izquierda(String s, float x, float y, float tam, Color c) {
        // El texto deja sitio al botón de jugar.
        float an = Math.min(600, p.ancho(s, tam));
        p.texto(s, x + an / 2, y, tam, c, 1, 600);
    }

    // ---- entrada

    private void soltar() {
        tocando = arrastrando = pulsadoSonido = false;
        pulsada = -1;
        impulso = 0;
    }

    private int tarjetaEn(Vector2 v) {
        if (Math.abs(v.x - vista.getWorldWidth() / 2) > TARJETA_ANCHO / 2 || v.y > techo() - CABECERA + 8) {
            return -1;
        }
        for (int i = 0; i < juegos.size(); i++) {
            if (Math.abs(v.y - yTarjeta(i)) <= TARJETA_ALTO / 2) {
                return i;
            }
        }
        return -1;
    }

    private boolean sobreSonido(Vector2 v) {
        return Math.abs(v.x - vista.getWorldWidth() / 2 - 240) <= 170 && Math.abs(v.y - techo() + 268) <= 60;
    }

    @Override
    public boolean touchDown(int x, int y, int dedo, int boton) {
        if (dedo > 0) {
            return false;
        }
        vista.unproject(toque.set(x, y));
        soltar();
        tocando = true;
        yInicio = yAntes = toque.y;
        pulsadoSonido = sobreSonido(toque);
        pulsada = pulsadoSonido ? -1 : tarjetaEn(toque);
        accion = pulsada < 0 ? -1 : accionEn(pulsada, toque);
        return true;
    }

    @Override
    public boolean touchDragged(int x, int y, int dedo) {
        if (dedo > 0 || !tocando) {
            return false;
        }
        vista.unproject(toque.set(x, y));
        if (!arrastrando && Math.abs(toque.y - yInicio) > TOLERANCIA) {
            arrastrando = true;
            pulsadoSonido = false;
            pulsada = -1;
        }
        if (arrastrando) {
            float d = toque.y - yAntes;
            desplazado = MathUtils.clamp(desplazado + d, 0, maximo());
            impulso = MathUtils.lerp(impulso, d / Math.max(.004f, Gdx.graphics.getDeltaTime()), .4f);
        }
        yAntes = toque.y;
        return true;
    }

    @Override
    public boolean touchUp(int x, int y, int dedo, int boton) {
        if (dedo > 0 || !tocando) {
            return false;
        }
        vista.unproject(toque.set(x, y));
        tocando = false;
        int i = pulsada;
        boolean cambiaSonido = pulsadoSonido && sobreSonido(toque);
        pulsada = -1;
        pulsadoSonido = false;
        if (cambiaSonido) {
            sonido = !sonido;
            Ajustes.ponerSonido(sonido);
            sonar();
        } else if (i >= 0 && accion >= 0 && i == tarjetaEn(toque) && accion == accionEn(i, toque)) {
            sonar();
            oyente.elegido(juegos.get(i), accion);
        }
        return true;
    }

    @Override
    public boolean touchCancelled(int x, int y, int dedo, int boton) {
        if (dedo == 0) {
            soltar();
        }
        return true;
    }

    private void sonar() {
        if (sonido) {
            clic.play(.8f);
        }
    }

    @Override
    public boolean keyDown(int tecla) {
        if (tecla == Input.Keys.BACK || tecla == Input.Keys.ESCAPE) {
            Gdx.app.exit();
            return true;
        }
        return false;
    }

    /** Capa oscura encima de lo que haya, para pasar de una pantalla a otra. */
    void velo(float alfa, String texto) {
        vista.apply();
        p.batch.setProjectionMatrix(vista.getCamera().combined);
        p.batch.begin();
        p.color(FONDO, alfa);
        p.batch.draw(blanco, 0, 0, vista.getWorldWidth(), vista.getWorldHeight());
        p.normal();
        if (texto != null) {
            p.texto(texto, vista.getWorldWidth() / 2, vista.getWorldHeight() / 2, 96, Color.WHITE, alfa, 960);
        }
        p.batch.end();
    }

    void soltarRecursos() {
        p.batch.dispose();
        letra.dispose();
        atlas.dispose();
        clic.dispose();
    }
}
