package com.duxman.torres;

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
import com.duxman.multijuego.base.Anfitrion;
import com.duxman.torres.ia.Director;
import com.duxman.torres.ia.Estratega;
import com.duxman.torres.ia.GeneradorFases;
import com.duxman.torres.ia.ModeloJugador;
import com.duxman.torres.motor.Fase;
import com.duxman.torres.motor.Mapa;
import com.duxman.torres.motor.Partida;
import com.duxman.torres.motor.TipoEnemigo;
import com.duxman.torres.motor.TipoTorre;
import com.duxman.torres.motor.Torre;
import com.duxman.torres.vista.Ambiente;
import com.duxman.torres.vista.Guardado;
import com.duxman.torres.vista.Pincel;
import com.duxman.torres.vista.Recursos;
import com.duxman.torres.vista.VistaPartida;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pantallas, botones y ritmo de la partida. */
public class JuegoTorres extends ApplicationAdapter {
    public enum Pantalla { INICIO, PREPARANDO, PARTIDA, PAUSA, GANADA, PERDIDA }

    private static final int CONSEJOS_POR_FASE = 5;
    /** Segundos para construir entre oleadas. Los que sobran se cobran en oro. */
    private static final float ENTRE_OLEADAS = 20;

    private static final Color PANEL = Color.valueOf("2c2850");
    private static final Color PANEL_CLARO = Color.valueOf("453f78");
    private static final Color FONDO_PANEL = Color.valueOf("1b1836");
    private static final Color VERDE = Color.valueOf("27b56c");
    private static final Color AZUL = Color.valueOf("4f7cf0");
    private static final Color NARANJA = Color.valueOf("f08a3c");
    private static final Color GRIS = Color.valueOf("5a5878");
    private static final Color SUAVE = Color.valueOf("c9c6ea");
    private static final Color ORO = Color.valueOf("ffd04a");
    private static final Color ROJO = Color.valueOf("ff5f74");

    private enum Accion {
        JUGAR, SIGUIENTE, REPETIR, PAUSA, CONTINUAR, SONIDO, INICIO, MENU,
        OLEADA, CONSEJO, VELOCIDAD, CARTA, MEJORAR, VENDER, CERRAR
    }

    private static final class Boton {
        final Accion accion;
        final TipoTorre torre;
        final float x, y, ancho, alto;

        Boton(Accion accion, TipoTorre torre, float x, float y, float ancho, float alto) {
            this.accion = accion;
            this.torre = torre;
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
    private VistaPartida mapa;
    private ExtendViewport vista;

    private Pantalla pantalla = Pantalla.INICIO;
    private final List<Boton> botones = new ArrayList<Boton>();
    private Boton pulsado;
    private final Vector2 toque = new Vector2();
    private float reloj, enPantalla;
    private float margenArriba, margenAbajo;

    private Partida partida;
    private Director director;
    private Estratega estratega;
    private Director.Plan plan;
    /** Cambia en cada partida nueva, para tirar lo que la IA calculó para otra. */
    private int peticion;
    private float cuenta;
    private int velocidad = 1;
    private int consejos;
    private boolean oleadaEnMarcha;
    private float finEn = -1;

    private TipoTorre carta;
    /** El dedo salió de una carta: la torre se enseña un poco por encima para que se vea. */
    private boolean desdeCarta, enMapa;
    private String mensaje = "";
    private float mensajeVida;
    private int estrellas, habilidadAntes;

    public JuegoTorres(Anfitrion anfitrion) {
        this.anfitrion = anfitrion;
    }

    @Override
    public void create() {
        r = new Recursos();
        p = new Pincel(r);
        guardado = new Guardado();
        r.conSonido = guardado.sonido;
        vista = new ExtendViewport(900, 1600);
        mapa = new VistaPartida(p);
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        Gdx.input.setInputProcessor(new Entrada());
    }

    // -------------------------------------------------------------- partida

    /** La IA crea y prueba la fase en segundo plano. */
    private void prepararFase() {
        final int esta = ++peticion;
        partida = null;
        ir(Pantalla.PREPARANDO);
        final int numero = guardado.fase;
        final String texto = guardado.partida;
        final ModeloJugador j = new ModeloJugador();
        j.ajuste = guardado.jugador.ajuste;
        enSegundoPlano(new Runnable() {
            @Override
            public void run() {
                Partida lista = null;
                if (!texto.isEmpty()) {
                    try {
                        if (Partida.faseDe(texto) == numero) {
                            lista = Partida.deTexto(GeneradorFases.rehacer(numero, Partida.fuerzaDe(texto)), texto);
                        }
                    } catch (RuntimeException e) {
                        // Una partida guardada que no se entiende no debe impedir jugar.
                        Gdx.app.error("torres", "Partida guardada ilegible", e);
                    }
                }
                if (lista == null) {
                    lista = new Partida(GeneradorFases.crear(numero, j));
                }
                final Partida nueva = lista;
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        if (esta == peticion) {
                            empezar(nueva);
                        }
                    }
                });
            }
        });
    }

    private static void enSegundoPlano(Runnable tarea) {
        Thread hilo = new Thread(tarea, "ia");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void empezar(Partida nueva) {
        partida = nueva;
        director = new Director(nueva.fase, guardado.jugador.habilidad);
        estratega = new Estratega(nueva.fase);
        mapa.empezar(nueva);
        consejos = CONSEJOS_POR_FASE;
        cuenta = -1;
        finEn = -1;
        oleadaEnMarcha = false;
        carta = null;
        plan = null;
        mensajeVida = 0;
        planear();
        ir(Pantalla.PARTIDA);
        if (nueva.superadas() > 0) {
            decir("Seguimos donde lo dejaste");
        } else if (nueva.fase.numero == 1) {
            decir("Elige una torre y toca una casilla junto al camino");
        } else {
            decir("Fase " + nueva.fase.numero + ": aguanta " + nueva.fase.oleadas + " oleadas");
        }
    }

    /** El director prueba oleadas contra una copia de la defensa mientras se sigue jugando. */
    private void planear() {
        final int esta = peticion;
        final Partida copia = partida.copiar();
        final Director d = director;
        plan = null;
        enSegundoPlano(new Runnable() {
            @Override
            public void run() {
                final Director.Plan listo = d.planear(copia);
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        if (esta == peticion) {
                            plan = listo;
                            anunciar();
                        }
                    }
                });
            }
        });
    }

    /** Avisa de enemigos nuevos en esta fase o de que la IA ha visto un hueco en la defensa. */
    private void anunciar() {
        if (partida.superadas() == 0) {
            return;
        }
        boolean jefe = plan.oleada.recuento().containsKey(TipoEnemigo.JEFE);
        if (jefe) {
            decir(TipoEnemigo.JEFE.aviso);
        } else if (plan.puntoDebil) {
            decir("La IA ve un punto débil en tu defensa y manda " + plan.principal.nombre.toLowerCase());
        } else if (plan.principal != TipoEnemigo.SOLDADO) {
            decir(plan.principal.aviso);
        }
    }

    private void lanzarOleada() {
        if (plan == null || partida.enOleada() || partida.terminada()) {
            return;
        }
        guardarPartida();
        partida.empezarOleada(plan.oleada, cuenta > 0 ? MathUtils.ceil(cuenta) : 0);
        cuenta = -1;
        oleadaEnMarcha = true;
        r.sonar("oleada", .6f, 1);
    }

    private void guardarPartida() {
        if (partida != null && !partida.enOleada() && !partida.terminada()) {
            guardado.partida = partida.aTexto();
        }
        guardado.guardar();
    }

    private void avanzarPartida(float dt) {
        mapa.avanzar(dt, velocidad);
        mensajeVida -= dt;
        if (mapa.elegida != null && partida.torreEn(mapa.elegida.columna, mapa.elegida.fila) != mapa.elegida) {
            mapa.elegida = null;
        }
        if (finEn >= 0) {
            finEn -= dt;
            if (finEn < 0) {
                terminar();
            }
            return;
        }
        if (partida.terminada()) {
            finEn = 1.1f;
            soltar();
            return;
        }
        if (oleadaEnMarcha && !partida.enOleada()) {
            oleadaEnMarcha = false;
            r.sonar("superada", .7f, 1);
            decir("Oleada superada: +" + Partida.premioOleada(partida.superadas()) + " de oro");
            cuenta = ENTRE_OLEADAS;
            guardarPartida();
            planear();
        }
        if (cuenta > 0 && plan != null) {
            cuenta -= dt;
            if (cuenta <= 0) {
                lanzarOleada();
            }
        }
    }

    private void terminar() {
        ModeloJugador j = guardado.jugador;
        habilidadAntes = Math.round(j.habilidad);
        int fase = partida.fase.numero;
        if (partida.ganada()) {
            int v = partida.vidas();
            estrellas = v >= 18 ? 3 : v >= 10 ? 2 : 1;
            j.ganar(fase, v);
            guardado.estrellas += estrellas;
            guardado.fase++;
        } else {
            j.perder(fase, partida.superadas() / (float) partida.fase.oleadas);
        }
        guardado.partida = "";
        guardado.guardar();
        r.sonar(partida.ganada() ? "ganar" : "perder", .9f, 1);
        ir(partida.ganada() ? Pantalla.GANADA : Pantalla.PERDIDA);
    }

    private void decir(String s) {
        mensaje = s;
        mensajeVida = 5;
    }

    private void ir(Pantalla nueva) {
        pantalla = nueva;
        enPantalla = 0;
        pulsado = null;
    }

    @Override
    public void pause() {
        if (guardado != null) {
            if (pantalla == Pantalla.PARTIDA && finEn < 0) {
                guardarPartida();
                ir(Pantalla.PAUSA);
            } else {
                guardado.guardar();
            }
        }
    }

    // ------------------------------------------------------------ construir

    private void soltar() {
        carta = null;
        mapa.fantasma = null;
        mapa.fantasmaC = mapa.fantasmaF = -1;
        mapa.marcarLibres = false;
        mapa.marcaC = mapa.marcaF = -1;
        mapa.elegida = null;
        desdeCarta = enMapa = false;
    }

    private void elegirCarta(TipoTorre t) {
        carta = t;
        mapa.elegida = null;
        mapa.fantasma = t;
        mapa.fantasmaC = mapa.marcaC;
        mapa.fantasmaF = mapa.marcaF;
        mapa.marcarLibres = true;
        decir(t.nombre + ": " + minuscula(t.resumen));
    }

    private static String minuscula(String s) {
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    private void construir(TipoTorre t, int c, int f) {
        if (!partida.sePuedeConstruir(c, f)) {
            decir("Ahí no se puede construir");
            r.sonar("error", .7f, 1);
        } else if (partida.oro() < t.coste) {
            decir("Te faltan " + (t.coste - partida.oro()) + " de oro para " + t.nombre.toLowerCase());
            r.sonar("error", .7f, 1);
        } else {
            partida.construir(t, c, f);
            mapa.chispas(c, f, false);
            r.sonar("construir", .8f, 1);
        }
        soltar();
    }

    private void tocarCasilla(int c, int f) {
        Torre t = partida.torreEn(c, f);
        if (t != null) {
            boolean misma = mapa.elegida == t;
            soltar();
            mapa.elegida = misma ? null : t;
            r.sonar("boton", .6f, 1);
        } else if (carta != null) {
            construir(carta, c, f);
        } else {
            soltar();
            if (partida.sePuedeConstruir(c, f)) {
                mapa.marcaC = c;
                mapa.marcaF = f;
                decir("Elige qué torre poner aquí");
            }
        }
    }

    private void aconsejar() {
        if (consejos <= 0 || plan == null) {
            return;
        }
        Estratega.Consejo c = estratega.mejor(partida, plan.oleada, true);
        soltar();
        if (c == null) {
            c = estratega.mejor(partida, plan.oleada, false);
            decir(c == null ? "Tu defensa está completa"
                : "Ahorra " + c.coste + " de oro para " + (c.torre == null ? "poner " : "mejorar ") + c.tipo.nombre.toLowerCase());
            return;
        }
        consejos--;
        if (c.torre != null) {
            mapa.elegida = c.torre;
            decir("Consejo: mejora esta torre");
        } else {
            mapa.marcaC = c.columna;
            mapa.marcaF = c.fila;
            elegirCarta(c.tipo);
            decir("Consejo: " + c.tipo.nombre.toLowerCase() + " aquí. Toca la casilla para construir");
        }
    }

    // --------------------------------------------------------------- entrada

    private final class Entrada extends InputAdapter {
        @Override
        public boolean touchDown(int x, int y, int dedo, int boton) {
            if (dedo > 0) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            enMapa = desdeCarta = false;
            for (Boton b : botones) {
                if (b.contiene(toque)) {
                    pulsado = b;
                    return true;
                }
            }
            if (jugable() && sobreMapa()) {
                enMapa = true;
                if (carta != null) {
                    apuntar();
                }
            }
            return true;
        }

        @Override
        public boolean touchDragged(int x, int y, int dedo) {
            if (dedo > 0 || !jugable()) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            if (pulsado != null && pulsado.accion == Accion.CARTA && !pulsado.contiene(toque)) {
                // Arrastrar una carta hasta el mapa.
                TipoTorre t = pulsado.torre;
                if (partida.fase.disponible(t)) {
                    mapa.marcaC = mapa.marcaF = -1;
                    elegirCarta(t);
                    desdeCarta = true;
                }
                pulsado = null;
            }
            if (desdeCarta || enMapa && carta != null) {
                apuntar();
            }
            return true;
        }

        @Override
        public boolean touchUp(int x, int y, int dedo, int boton) {
            if (dedo > 0) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            Boton antes = pulsado;
            pulsado = null;
            if (antes != null) {
                for (Boton b : botones) {
                    if (b.accion == antes.accion && b.torre == antes.torre && b.contiene(toque)) {
                        hacer(b.accion, b.torre);
                        break;
                    }
                }
                return true;
            }
            if (!jugable()) {
                return true;
            }
            if (desdeCarta) {
                apuntar();
                if (mapa.fantasmaC >= 0) {
                    construir(carta, mapa.fantasmaC, mapa.fantasmaF);
                } else {
                    soltar();
                }
            } else if (enMapa && sobreMapa()) {
                tocarCasilla(mapa.columna(toque.x), mapa.fila(toque.y));
            }
            desdeCarta = enMapa = false;
            return true;
        }

        @Override
        public boolean keyDown(int tecla) {
            if (tecla != Input.Keys.BACK && tecla != Input.Keys.ESCAPE) {
                return false;
            }
            if (pantalla == Pantalla.PARTIDA) {
                if (carta != null || mapa.elegida != null) {
                    soltar();
                } else {
                    hacer(Accion.PAUSA, null);
                }
            } else if (pantalla == Pantalla.PAUSA) {
                hacer(Accion.CONTINUAR, null);
            } else if (pantalla == Pantalla.INICIO) {
                anfitrion.volverAlMenu();
            } else {
                hacer(Accion.INICIO, null);
            }
            return true;
        }
    }

    private boolean jugable() {
        return pantalla == Pantalla.PARTIDA && finEn < 0;
    }

    private boolean sobreMapa() {
        return partida.fase.mapa.dentro(mapa.columna(toque.x), mapa.fila(toque.y));
    }

    private void apuntar() {
        int c = mapa.columna(toque.x), f = mapa.fila(toque.y) + (desdeCarta ? 1 : 0);
        boolean dentro = partida.fase.mapa.dentro(c, f);
        mapa.fantasmaC = dentro ? c : -1;
        mapa.fantasmaF = dentro ? f : -1;
    }

    private void hacer(Accion a, TipoTorre t) {
        if (a != Accion.MEJORAR && a != Accion.VENDER && a != Accion.OLEADA) {
            r.sonar("boton", .8f, 1);
        }
        switch (a) {
            case JUGAR:
            case SIGUIENTE:
            case REPETIR:
                prepararFase();
                break;
            case PAUSA:
                guardarPartida();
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
                peticion++;
                partida = null;
                ir(Pantalla.INICIO);
                break;
            case OLEADA:
                lanzarOleada();
                break;
            case CONSEJO:
                aconsejar();
                break;
            case VELOCIDAD:
                velocidad = velocidad % 3 + 1;
                break;
            case CARTA:
                tocarCarta(t);
                break;
            case MEJORAR:
                mejorar();
                break;
            case VENDER:
                if (mapa.elegida != null) {
                    decir("Vendes por " + mapa.elegida.valorVenta() + " de oro");
                    mapa.chispas(mapa.elegida.columna, mapa.elegida.fila, false);
                    partida.vender(mapa.elegida);
                    r.sonar("vender", .8f, 1);
                    soltar();
                }
                break;
            case CERRAR:
                soltar();
                break;
            default:
                break;
        }
    }

    private void tocarCarta(TipoTorre t) {
        if (!partida.fase.disponible(t)) {
            decir(t.nombre + ": la consigues en la fase " + t.fase);
        } else if (carta == t) {
            soltar();
        } else if (mapa.marcaC >= 0 && carta == null) {
            construir(t, mapa.marcaC, mapa.marcaF);
        } else {
            mapa.marcaC = mapa.marcaF = -1;
            elegirCarta(t);
        }
    }

    private void mejorar() {
        Torre t = mapa.elegida;
        if (t == null || partida.alMaximo(t)) {
            return;
        }
        int coste = t.tipo.costeMejora(t.nivel());
        if (partida.mejorar(t)) {
            mapa.chispas(t.columna, t.fila, true);
            r.sonar("mejorar", .8f, 1);
        } else {
            decir("Te faltan " + (coste - partida.oro()) + " de oro para mejorarla");
            r.sonar("error", .7f, 1);
        }
    }

    // ---------------------------------------------------------------- dibujo

    @Override
    public void resize(int ancho, int alto) {
        if (ancho > 0 && alto > 0) {
            vista.update(ancho, alto, true);
        }
    }

    @Override
    public void render() {
        float dt = Math.min(1 / 20f, Gdx.graphics.getDeltaTime());
        reloj += dt;
        enPantalla += dt;
        float escala = vista.getWorldHeight() / Math.max(1, Gdx.graphics.getHeight());
        margenArriba = Gdx.graphics.getSafeInsetTop() * escala;
        margenAbajo = Gdx.graphics.getSafeInsetBottom() * escala;
        if (pantalla == Pantalla.PARTIDA) {
            avanzarPartida(dt);
        }
        ScreenUtils.clear(FONDO_PANEL);
        vista.apply();
        p.batch.setProjectionMatrix(vista.getCamera().combined);
        botones.clear();
        p.batch.begin();
        if (pantalla == Pantalla.INICIO || pantalla == Pantalla.PREPARANDO || partida == null) {
            dibujarInicio();
        } else {
            dibujarPartida();
            if (pantalla != Pantalla.PARTIDA) {
                // Los botones de la partida no se pueden tocar con un aviso encima.
                botones.clear();
                dibujarAviso();
            }
        }
        p.batch.end();
    }

    private float ancho() {
        return vista.getWorldWidth();
    }

    private float alto() {
        return vista.getWorldHeight();
    }

    private boolean hundido(Accion a, TipoTorre t) {
        return pulsado != null && pulsado.accion == a && pulsado.torre == t;
    }

    private void boton(Accion a, String s, float x, float y, float an, float al, Color c, float letra) {
        botones.add(new Boton(a, null, x, y, an, al));
        float baja = hundido(a, null) ? 5 : 0;
        p.panel(x - an / 2, y - al / 2 - 7, an, al, FONDO_PANEL, .75f);
        p.panel(x - an / 2, y - al / 2 - baja, an, al, c, 1);
        if (s != null) {
            p.texto(s, x, y - baja, letra, Color.WHITE, 1, an - 24);
        }
    }

    private void imagen(TextureRegion t, float x, float y, float tam, Color c) {
        p.color(c, 1);
        p.centrado(t, x, y, tam);
        p.normal();
    }

    /** Icono y texto juntos, centrados en (x, y). */
    private void conIcono(TextureRegion t, Color tinte, String s, float x, float y, float letra, Color c) {
        float w = p.ancho(s, letra), i = letra * 1.05f;
        float x0 = x - (i + 6 + w) / 2;
        imagen(t, x0 + i / 2, y, i, tinte);
        p.texto(s, x0 + i + 6 + w / 2, y, letra, c, 1, 1000);
    }

    // ---- inicio

    private void dibujarInicio() {
        float w = ancho(), h = alto(), cx = w / 2;
        Ambiente a = Ambiente.de(guardado.fase);
        p.color(a.suelo, 1);
        p.batch.draw(r.blanco, 0, 0, w, h);
        p.color(a.suelo2, 1);
        for (int i = 0; i * 100 < w; i++) {
            for (int j = 0; j * 100 < h; j++) {
                if ((i + j & 1) == 0) {
                    p.batch.draw(r.blanco, i * 100, j * 100, 100, 100);
                }
            }
        }
        // Desfile de enemigos por un camino.
        float yc = h * .17f;
        p.color(a.camino, 1);
        for (float x = 75; x < w + 150; x += 150) {
            p.girado(r.recto, x, yc, 150, 150, 90);
        }
        p.normal();
        TipoEnemigo[] tipos = TipoEnemigo.values();
        float vuelta = w + 300;
        for (int i = 0; i < 6; i++) {
            float x = (reloj * 90 + i * vuelta / 6) % vuelta - 150;
            float t = 118 * tipos[i].tamano / .62f * .85f;
            p.girado(r.sombra, x, yc - t * .38f, t, t * .4f, 0);
            p.girado(r.enemigos[i], x, yc + 18 + 8 * Math.abs(MathUtils.sin(reloj * 7 + i)), t, t, 5 * MathUtils.sin(reloj * 7 + i));
        }
        p.girado(r.sombra, cx, h * .47f, 480, 140, 0);
        p.batch.draw(r.castillo, cx - 215, h * .455f, 430, 430);
        for (int i = 0; i < 5; i++) {
            float x = cx + (i - 2) * 158;
            p.girado(r.torres[i], x, h * .425f - (i % 2) * 24, 150, 138, 0);
        }
        titulo("Torres", cx, h * .87f, 150);
        titulo("Defiende tu castillo", cx, h * .795f, 50);

        if (pantalla == Pantalla.PREPARANDO) {
            p.panel(cx - 330, h * .285f - 70, 660, 140, PANEL, .96f);
            p.texto("Preparando la fase " + guardado.fase, cx, h * .285f + 24, 44, Color.WHITE, 1, 600);
            p.texto("La IA está jugando el mapa para medirlo", cx, h * .285f - 28, 29, SUAVE, .7f + .3f * MathUtils.sin(reloj * 5), 600);
            return;
        }
        boton(Accion.JUGAR, guardado.partida.isEmpty() ? "Jugar fase " + guardado.fase : "Continuar fase " + guardado.fase,
            cx, h * .30f, 560, 128, VERDE, 56);
        boton(Accion.MENU, "Menú", 130, h - margenArriba - 66, 190, 80, AZUL, 36);
        p.panel(60, 40 + margenAbajo, w - 120, 96, FONDO_PANEL, .72f);
        float y = 88 + margenAbajo;
        conIcono(r.estrella, ORO, String.valueOf(guardado.estrellas), 150, y, 40, Color.WHITE);
        p.texto("Nivel de juego: " + Math.round(guardado.jugador.habilidad), cx, y, 34, Color.WHITE, 1, 400);
        boton(Accion.SONIDO, guardado.sonido ? "Sonido sí" : "Sonido no", w - 165, y, 180, 68, guardado.sonido ? AZUL : GRIS, 28);
    }

    private void titulo(String s, float x, float y, float tam) {
        for (int i = 0; i < 8; i++) {
            float g = i * MathUtils.PI / 4, d = tam * .045f;
            p.texto(s, x + MathUtils.cos(g) * d, y + MathUtils.sin(g) * d - d * .6f, tam, FONDO_PANEL, 1, ancho() - 40);
        }
        p.texto(s, x, y, tam, Color.WHITE, 1, ancho() - 40);
    }

    // ---- partida

    private void dibujarPartida() {
        float w = ancho(), h = alto();
        float arriba = 116 + margenArriba, abajo = 276 + margenAbajo;
        float celda = Math.min(w / Mapa.COLUMNAS, (h - arriba - abajo) / Mapa.FILAS);
        mapa.situar((w - celda * Mapa.COLUMNAS) / 2, abajo + (h - arriba - abajo - celda * Mapa.FILAS) / 2, celda);
        mapa.dibujarSuelo(w, h);
        mapa.dibujar();
        dibujarMarcador(w, h, arriba);
        dibujarMensaje(w, h - arriba);
        p.color(FONDO_PANEL, .94f);
        p.batch.draw(r.blanco, 0, 0, w, abajo);
        p.normal();
        dibujarMandos(w, abajo - 55);
        if (mapa.elegida != null) {
            dibujarFicha(w, margenAbajo + 88);
        } else {
            dibujarCartas(w, margenAbajo + 88);
        }
    }

    private void dibujarMarcador(float w, float h, float arriba) {
        p.color(FONDO_PANEL, .86f);
        p.batch.draw(r.blanco, 0, h - arriba, w, arriba);
        p.normal();
        float y = h - margenArriba - 58;
        float late = partida.vidas() <= 5 ? 1 + .1f * MathUtils.sin(reloj * 9) : 1;
        imagen(r.corazon, 58, y, 54 * late, ROJO);
        izquierda(String.valueOf(partida.vidas()), 94, y, 46);
        imagen(r.moneda, 212, y, 54, Color.WHITE);
        izquierda(String.valueOf(partida.oro()), 248, y, 46);
        int n = Math.min(partida.fase.oleadas, partida.superadas() + 1);
        p.texto("Fase " + partida.fase.numero, w - 285, y + 22, 30, SUAVE);
        p.texto("Oleada " + n + "/" + partida.fase.oleadas, w - 285, y - 17, 36, Color.WHITE);
        boton(Accion.PAUSA, null, w - 66, y, 84, 84, AZUL, 0);
        imagen(r.pausa, w - 66, y, 62, Color.WHITE);
    }

    private void izquierda(String s, float x, float y, float tam) {
        p.texto(s, x + p.ancho(s, tam) / 2, y, tam, Color.WHITE);
    }

    private void dibujarMensaje(float w, float y) {
        if (mensajeVida <= 0 || finEn >= 0) {
            return;
        }
        float alfa = Math.min(1, mensajeVida * 2);
        float an = Math.min(w - 40, p.ancho(mensaje, 32) + 60);
        p.panel(w / 2 - an / 2, y - 74, an, 62, FONDO_PANEL, .88f * alfa);
        p.texto(mensaje, w / 2, y - 43, 32, Color.WHITE, alfa, an - 44);
    }

    private void dibujarMandos(float w, float y) {
        boton(Accion.CONSEJO, null, 62, y, 92, 84, consejos > 0 ? NARANJA : GRIS, 0);
        imagen(r.pista, 62, y, 62, Color.WHITE);
        imagen(r.casilla, 101, y + 33, 34, ORO);
        p.texto(String.valueOf(consejos), 101, y + 33, 26, FONDO_PANEL);
        boton(Accion.VELOCIDAD, "×" + velocidad, 166, y, 92, 84, velocidad > 1 ? AZUL : PANEL_CLARO, 40);

        float x0 = 226, x1 = w - 262;
        p.panel(x0, y - 42, x1 - x0, 84, PANEL, 1);
        if (partida.enOleada()) {
            p.texto("Enemigos: " + partida.quedan(), (x0 + x1) / 2, y, 36, Color.WHITE, 1, x1 - x0 - 30);
        } else if (plan != null) {
            Map<TipoEnemigo, Integer> m = plan.oleada.recuento();
            float paso = (x1 - x0) / m.size(), x = x0 + paso / 2;
            for (Map.Entry<TipoEnemigo, Integer> e : m.entrySet()) {
                imagen(r.enemigos[e.getKey().ordinal()], x - 32, y, 68, Color.WHITE);
                p.texto("×" + e.getValue(), x + 32, y, 34, Color.WHITE, 1, 62);
                x += paso;
            }
        } else {
            p.texto("La IA prepara la oleada", (x0 + x1) / 2, y, 28, SUAVE, 1, x1 - x0 - 30);
        }

        float bx = w - 132;
        if (partida.enOleada()) {
            p.panel(bx - 118, y - 42, 236, 84, PANEL, 1);
            float hecho = 1 - partida.quedan() / (float) Math.max(1, partida.actual().total());
            p.color(FONDO_PANEL, 1);
            p.batch.draw(r.blanco, bx - 92, y - 10, 184, 20);
            p.color(VERDE, 1);
            p.batch.draw(r.blanco, bx - 92, y - 10, 184 * hecho, 20);
            p.normal();
        } else {
            boton(Accion.OLEADA, null, bx, y, 236, 84, plan == null ? GRIS : VERDE, 0);
            if (cuenta > 0) {
                p.texto("¡Ya!  " + MathUtils.ceil(cuenta) + " s", bx, y + 15, 34, Color.WHITE, 1, 210);
                p.texto("+" + MathUtils.ceil(cuenta) + " de oro", bx, y - 20, 24, ORO, 1, 210);
            } else {
                p.texto("¡Oleada!", bx, y, 40, Color.WHITE, 1, 210);
            }
        }
    }

    private void dibujarCartas(float w, float y) {
        TipoTorre[] t = TipoTorre.values();
        float an = (w - 20) / t.length;
        for (int i = 0; i < t.length; i++) {
            float x = 10 + an * (i + .5f);
            boolean hay = partida.fase.disponible(t[i]), pagable = partida.oro() >= t[i].coste;
            botones.add(new Boton(Accion.CARTA, t[i], x, y, an - 8, 160));
            float sube = carta == t[i] ? 8 : 0;
            if (carta == t[i]) {
                p.panel(x - an / 2 + 1, y - 83 + sube, an - 2, 166, ORO, 1);
            }
            p.panel(x - an / 2 + 5, y - 79 + sube, an - 10, 158, hay ? PANEL_CLARO : PANEL, 1);
            p.color(Color.WHITE, hay ? pagable ? 1 : .45f : .22f);
            p.girado(r.torres[i], x, y + 26 + sube, 116, 107, 0);
            p.normal();
            p.texto(t[i].nombre, x, y - 33 + sube, 25, hay ? Color.WHITE : SUAVE, 1, an - 26);
            if (hay) {
                conIcono(r.moneda, Color.WHITE, String.valueOf(t[i].coste), x, y - 60 + sube, 28, pagable ? ORO : ROJO);
            } else {
                imagen(r.candado, x, y + 26, 60, SUAVE);
                p.texto("Fase " + t[i].fase, x, y - 60, 24, SUAVE);
            }
        }
    }

    /** Ficha de la torre tocada, con mejorar y vender. */
    private void dibujarFicha(float w, float y) {
        Torre t = mapa.elegida;
        p.panel(10, y - 79, w - 20, 158, PANEL_CLARO, 1);
        p.girado(r.torres[t.tipo.ordinal()], 88, y + 6, 128, 118, 0);
        izquierda(t.tipo.nombre, 166, y + 46, 36);
        String nivel = "Nivel " + t.nivel() + " de " + partida.fase.nivelMaximo;
        p.texto(nivel, 166 + p.ancho(nivel, 26) / 2, y + 9, 26, SUAVE);
        boolean tope = partida.alMaximo(t);
        String dano = "Daño " + Math.round(t.tipo.dano(t.nivel()));
        if (!tope) {
            dano += " (+" + Math.round(t.tipo.dano(t.nivel() + 1) - t.tipo.dano(t.nivel())) + ")";
        }
        p.texto(dano, 166 + p.ancho(dano, 26) / 2, y - 25, 26, Color.WHITE);
        String extra = t.tipo == TipoTorre.HIELO ? "Frena un " + Math.round(t.tipo.freno(t.nivel()) * 100) + "%"
            : !t.tipo.aire ? "No alcanza el aire" : t.tipo == TipoTorre.LASER ? "Atraviesa corazas" : "Tierra y aire";
        p.texto(extra, 166 + p.ancho(extra, 24) / 2, y - 57, 24, SUAVE);

        float x = w - 400;
        if (tope) {
            p.panel(x - 90, y - 60, 180, 120, PANEL, 1);
            p.texto("Al máximo", x, y, 28, SUAVE, 1, 160);
        } else {
            int coste = t.tipo.costeMejora(t.nivel());
            boolean puede = partida.oro() >= coste;
            boton(Accion.MEJORAR, null, x, y, 190, 124, puede ? VERDE : GRIS, 0);
            p.texto("Mejorar", x, y + 25, 34, Color.WHITE);
            conIcono(r.moneda, Color.WHITE, String.valueOf(coste), x, y - 24, 34, puede ? ORO : ROJO);
        }
        boton(Accion.VENDER, null, w - 206, y, 168, 124, NARANJA, 0);
        p.texto("Vender", w - 206, y + 25, 32, Color.WHITE);
        conIcono(r.moneda, Color.WHITE, String.valueOf(t.valorVenta()), w - 206, y - 24, 32, Color.WHITE);
        boton(Accion.CERRAR, null, w - 64, y, 84, 124, GRIS, 0);
        imagen(r.cerrar, w - 64, y, 54, Color.WHITE);
    }

    // ---- avisos

    private void dibujarAviso() {
        float w = ancho(), h = alto(), cx = w / 2, cy = h / 2;
        float k = Math.min(1, enPantalla * 5);
        p.color(FONDO_PANEL, .72f * k);
        p.batch.draw(r.blanco, 0, 0, w, h);
        p.normal();
        float y = cy + (1 - k) * 60;
        p.panel(cx - 380, y - 380, 760, 760, PANEL, 1);
        switch (pantalla) {
            case PAUSA:
                p.texto("Pausa", cx, y + 270, 80, Color.WHITE);
                p.texto("Fase " + partida.fase.numero + " · " + mapa.ambiente().nombre, cx, y + 185, 36, SUAVE);
                boton(Accion.CONTINUAR, "Continuar", cx, y + 60, 480, 120, VERDE, 50);
                boton(Accion.SONIDO, guardado.sonido ? "Sonido sí" : "Sonido no", cx, y - 90, 480, 100, guardado.sonido ? AZUL : GRIS, 42);
                boton(Accion.INICIO, "Salir al inicio", cx, y - 220, 480, 100, PANEL_CLARO, 42);
                p.texto(partida.enOleada() ? "Si sales, repetirás esta oleada desde el principio" : "La partida queda guardada",
                    cx, y - 320, 28, SUAVE, 1, 700);
                break;
            case GANADA:
                p.texto("¡Fase superada!", cx, y + 300, 72, Color.WHITE, 1, 700);
                for (int i = 0; i < 3; i++) {
                    float pop = MathUtils.clamp(enPantalla * 4 - i * 1.1f, 0, 1);
                    imagen(r.estrella, cx + (i - 1) * 170, y + 175 + (i == 1 ? 22 : 0), 150, FONDO_PANEL);
                    if (i < estrellas) {
                        imagen(r.estrella, cx + (i - 1) * 170, y + 175 + (i == 1 ? 22 : 0), 140 * pop, ORO);
                    }
                }
                conIcono(r.corazon, ROJO, partida.vidas() + " de " + Fase.VIDAS + " vidas", cx, y + 55, 40, Color.WHITE);
                nivelDeJuego(cx, y - 5);
                p.texto(novedad(), cx, y - 65, 32, ORO, 1, 700);
                boton(Accion.SIGUIENTE, "Siguiente fase", cx, y - 170, 520, 120, VERDE, 50);
                boton(Accion.INICIO, "Inicio", cx, y - 300, 300, 84, PANEL_CLARO, 36);
                break;
            default:
                p.texto("Han tomado el castillo", cx, y + 280, 62, Color.WHITE, 1, 700);
                p.girado(r.enemigos[plan == null ? 0 : plan.principal.ordinal()], cx, y + 160, 160, 160, 6 * MathUtils.sin(reloj * 6));
                p.texto("Aguantaste " + partida.superadas() + " de " + partida.fase.oleadas + " oleadas", cx, y + 45, 40, Color.WHITE, 1, 700);
                nivelDeJuego(cx, y - 15);
                p.texto("La IA hará esta fase un poco más fácil", cx, y - 70, 30, SUAVE, 1, 700);
                boton(Accion.REPETIR, "Otra vez", cx, y - 170, 520, 120, VERDE, 50);
                boton(Accion.INICIO, "Inicio", cx, y - 300, 300, 84, PANEL_CLARO, 36);
                break;
        }
    }

    private void nivelDeJuego(float x, float y) {
        int ahora = Math.round(guardado.jugador.habilidad), dif = ahora - habilidadAntes;
        p.texto("Tu nivel de juego: " + ahora + (dif == 0 ? "" : " (" + (dif > 0 ? "+" : "") + dif + ")"), x, y, 36, Color.WHITE);
    }

    /** Lo que se estrena en la fase siguiente. */
    private String novedad() {
        for (TipoTorre t : TipoTorre.values()) {
            if (t.fase == guardado.fase) {
                return "Torre nueva: " + t.nombre.toLowerCase() + ". " + t.resumen;
            }
        }
        for (TipoEnemigo e : TipoEnemigo.values()) {
            if (e.fase == guardado.fase) {
                return "Enemigos nuevos: " + e.nombre.toLowerCase();
            }
        }
        Ambiente a = Ambiente.de(guardado.fase);
        return a != Ambiente.de(guardado.fase - 1) ? "Paisaje nuevo: " + a.nombre.toLowerCase() : "";
    }

    @Override
    public void dispose() {
        // Lo que la IA siga calculando ya no vale.
        peticion++;
        guardado.guardar();
        p.batch.dispose();
        r.dispose();
    }

    // ---- para la prueba visual

    protected Pantalla pantalla() {
        return pantalla;
    }

    protected Partida partida() {
        return partida;
    }

    protected Director.Plan plan() {
        return plan;
    }

    protected VistaPartida mapa() {
        return mapa;
    }

    protected ExtendViewport vista() {
        return vista;
    }

    /** Centro del botón de una acción, o null si no está en pantalla. */
    protected Vector2 centro(String accion, TipoTorre t) {
        for (Boton b : botones) {
            if (b.accion.name().equals(accion) && b.torre == t) {
                return new Vector2(b.x, b.y);
            }
        }
        return null;
    }
}
