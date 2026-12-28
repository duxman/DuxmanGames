package com.duxman.celulas;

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
import com.duxman.celulas.ia.Estratega;
import com.duxman.celulas.ia.GeneradorFases;
import com.duxman.celulas.ia.ModeloJugador;
import com.duxman.celulas.motor.Camino;
import com.duxman.celulas.motor.Fase;
import com.duxman.celulas.motor.Mapa;
import com.duxman.celulas.motor.Partida;
import com.duxman.celulas.motor.Potenciador;
import com.duxman.celulas.motor.Suceso;
import com.duxman.celulas.vista.Ambiente;
import com.duxman.celulas.vista.Guardado;
import com.duxman.celulas.vista.Pincel;
import com.duxman.celulas.vista.Recursos;
import com.duxman.celulas.vista.VistaPartida;
import com.duxman.multijuego.base.Anfitrion;

import java.util.ArrayList;
import java.util.List;

/** Pantallas, botones y gestos. */
public class JuegoCelulas extends ApplicationAdapter {
    public enum Pantalla { INICIO, PREPARANDO, PARTIDA, PAUSA, GANADA, PERDIDA }

    private static final int CONSEJOS_POR_FASE = 3;
    /** Derrotas seguidas en el mismo mapa antes de cambiarlo por otro. */
    private static final int CAMBIO_DE_MAPA = 3;

    private static final Color PANEL = Color.valueOf("2c2850");
    private static final Color PANEL_CLARO = Color.valueOf("453f78");
    private static final Color FONDO_PANEL = Color.valueOf("14122c");
    private static final Color VERDE = Color.valueOf("27b56c");
    private static final Color AZUL = Color.valueOf("4f7cf0");
    private static final Color NARANJA = Color.valueOf("f08a3c");
    private static final Color GRIS = Color.valueOf("5a5878");
    private static final Color SUAVE = Color.valueOf("c9c6ea");
    private static final Color ORO = Color.valueOf("ffd04a");
    private static final Color ROJO = Color.valueOf("ff5f74");

    protected enum Accion { JUGAR, SIGUIENTE, REPETIR, OTRA_VEZ, PAUSA, CONTINUAR, SONIDO, INICIO, MENU, CONSEJO, VELOCIDAD, CONTRAATAQUE,
        ESCUDO, ENERGIA, HIELO, FURIA }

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
    private VistaPartida placa;
    private ExtendViewport vista;

    private Pantalla pantalla = Pantalla.INICIO;
    private final List<Boton> botones = new ArrayList<Boton>();
    private Boton pulsado;
    private final Vector2 toque = new Vector2(), antes = new Vector2();
    private float reloj;
    private float margenArriba, margenAbajo;

    private Fase fase;
    private Partida partida;
    private final List<Estratega> rivales = new ArrayList<Estratega>();
    private Estratega consejero;
    /** Cambia en cada partida nueva, para tirar lo que la IA calculó para otra. */
    private int peticion;
    private boolean rapido;
    private int consejos;
    private float consejoVida;
    private float finEn = -1;
    private boolean avisadaFiebre;
    /** Si había algún ataque sin responder en el fotograma anterior. */
    private boolean atacado;
    private boolean sabeContraatacar;
    /** Potenciadores con los que se empezó: si no se gana la fase, los de las cápsulas no se quedan. */
    private final int[] alEmpezar = new int[Potenciador.values().length];
    /** El que se gana al terminar, o null. */
    private Potenciador premio;

    /** El dedo empezó fuera de las células propias: corta los caminos que cruce. */
    private boolean cortando;
    /** Célula tocada sin arrastrar: el siguiente toque dice hasta dónde va el camino. */
    private int elegida = -1;
    /** Si la persona ya ha hecho cada gesto en esta fase, para dejar de enseñárselo. */
    private boolean sabeAbrir, sabeCortar;

    private String mensaje = "";
    private float mensajeVida;
    private int estrellas, habilidadAntes;

    public JuegoCelulas(Anfitrion anfitrion) {
        this.anfitrion = anfitrion;
    }

    @Override
    public void create() {
        r = new Recursos();
        p = new Pincel(r);
        guardado = new Guardado();
        r.conSonido = guardado.sonido;
        vista = new ExtendViewport(900, 1600);
        placa = new VistaPartida(p);
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        Gdx.input.setInputProcessor(new Entrada());
    }

    // -------------------------------------------------------------- partida

    /** La IA crea y prueba la fase en segundo plano. */
    private void prepararFase() {
        final int esta = ++peticion;
        partida = null;
        final Fase misma = guardado.mapa();
        if (misma != null) {
            empezar(misma);
            return;
        }
        pantalla = Pantalla.PREPARANDO;
        final int numero = guardado.fase;
        final long semilla = MathUtils.random(1, 1000000);
        final ModeloJugador j = new ModeloJugador();
        j.ajuste = guardado.jugador.ajuste;
        j.habilidad = guardado.jugador.habilidad;
        Thread hilo = new Thread(new Runnable() {
            @Override
            public void run() {
                final Fase lista = GeneradorFases.crear(numero, j, semilla);
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        if (esta == peticion) {
                            guardado.recordar(lista);
                            empezar(lista);
                        }
                    }
                });
            }
        }, "ia");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void empezar(Fase nueva) {
        fase = nueva;
        partida = nueva.nuevaPartida();
        rivales.clear();
        for (int i = 0; i < nueva.rivales; i++) {
            rivales.add(new Estratega(Partida.PERSONA + 1 + i, nueva.nivelRival, MathUtils.random(1, 1000000)));
        }
        consejero = new Estratega(Partida.PERSONA, 1, 1);
        placa.empezar(partida);
        consejos = CONSEJOS_POR_FASE;
        consejoVida = 0;
        finEn = -1;
        avisadaFiebre = atacado = false;
        sabeAbrir = sabeCortar = sabeContraatacar = false;
        premio = null;
        System.arraycopy(guardado.potenciadores, 0, alEmpezar, 0, alEmpezar.length);
        soltar();
        pantalla = Pantalla.PARTIDA;
        pulsado = null;
        switch (nueva.numero) {
            case 1:
                decir("Arrastra de tu célula a otra para conquistarla", 12);
                break;
            case 2:
                decir("Corta tu camino con el dedo y lanza su energía", 12);
                break;
            case 3:
                decir("Cada bola dorada es un camino que puedes abrir", 12);
                break;
            case 4:
                decir("Conquista la célula con ficha y ganas un potenciador", 12);
                break;
            case 6:
                decir("Los caminos no pueden cruzar las piedras", 8);
                break;
            default:
                decir(nueva.rivales == 1 ? "Conquista las células rivales" : "Hay " + nueva.rivales + " colonias y luchan entre sí", 6);
                break;
        }
    }

    private void avanzarPartida(float dt) {
        mensajeVida -= dt;
        consejoVida -= dt;
        if (consejoVida <= 0) {
            placa.consejo = null;
        }
        if (finEn >= 0) {
            placa.avanzar(dt);
            finEn -= dt;
            if (finEn < 0) {
                terminar();
            }
            return;
        }
        for (int i = 0; i < (rapido ? 2 : 1); i++) {
            for (Estratega e : rivales) {
                e.avanzar(partida, dt);
            }
            partida.avanzar(dt);
        }
        for (Suceso s : partida.sucesos) {
            if (s.tipo == Suceso.Tipo.CAPSULA && s.dueno == Partida.PERSONA) {
                guardado.ganar(Potenciador.values()[s.antes]);
            }
        }
        placa.avanzar(dt);
        boolean ahora = porResponder() > 0;
        if (ahora && !atacado) {
            r.sonar("alarma", .7f, 1);
            if (!sabeContraatacar && fase.numero <= 8) {
                decir("¡Te atacan! Devuélvelo: es gratis", 6);
            }
        }
        atacado = ahora;
        if (placa.desde >= 0 && partida.dueno[placa.desde] != Partida.PERSONA) {
            // La han conquistado mientras se trazaba el camino.
            soltar();
        }
        ensenar();
        if (!avisadaFiebre && partida.hayFiebre()) {
            avisadaFiebre = true;
            r.sonar("fiebre", .6f, 1);
            decir("¡Fiebre! Los ataques hacen cada vez más daño", 6);
        }
        if (partida.terminada()) {
            finEn = 1.3f;
            soltar();
        }
    }

    /** En las dos primeras fases una mano enseña los gestos hasta que se hacen. */
    private void ensenar() {
        placa.guiaDe = placa.guiaA = -1;
        placa.guiaCorte = null;
        if (fase.numero == 1 && !sabeAbrir) {
            float mejor = Float.MAX_VALUE;
            for (int i = 0; i < fase.mapa.n; i++) {
                for (int k = 0; k < fase.mapa.n; k++) {
                    if (partida.dueno[k] == Partida.NADIE && partida.pega(Partida.PERSONA, i, k) == Partida.Pega.NINGUNA
                        && fase.mapa.distancia(i, k) < mejor) {
                        mejor = fase.mapa.distancia(i, k);
                        placa.guiaDe = i;
                        placa.guiaA = k;
                    }
                }
            }
        } else if (fase.numero == 2 && !sabeCortar) {
            for (Camino c : partida.caminos) {
                if (partida.dueno[c.de] == Partida.PERSONA && c.conectado) {
                    placa.guiaCorte = c;
                    break;
                }
            }
        }
    }

    private void terminar() {
        ModeloJugador j = guardado.jugador;
        habilidadAntes = Math.round(j.habilidad);
        boolean bien = partida.ganada();
        if (bien) {
            estrellas = fase.estrellas(partida.segundos());
            j.ganar(fase.numero, partida.segundos(), fase.marca);
            guardado.estrellas += estrellas;
            guardado.fase++;
            guardado.olvidarMapa();
            if (estrellas == 3) {
                premiar();
            }
        } else {
            perderCapsulas();
            j.perder(fase.numero, partida.segundos(), fase.marca);
            if (j.derrotasSeguidas % CAMBIO_DE_MAPA == 0) {
                guardado.olvidarMapa();
            } else {
                guardado.ablandar(.08f);
            }
            if (j.derrotasSeguidas % 2 == 0) {
                premiar();
            }
        }
        guardado.guardar();
        r.sonar(bien ? "ganar" : "perder", .9f, 1);
        pulsado = null;
        pantalla = bien ? Pantalla.GANADA : Pantalla.PERDIDA;
    }

    private void premiar() {
        premio = Potenciador.values()[MathUtils.random(Potenciador.values().length - 1)];
        guardado.ganar(premio);
    }

    private void perderCapsulas() {
        for (int i = 0; i < alEmpezar.length; i++) {
            guardado.potenciadores[i] = Math.min(guardado.potenciadores[i], alEmpezar[i]);
        }
    }

    /** Ataques que se están recibiendo y aún no se han devuelto. */
    private int porResponder() {
        int n = 0;
        for (Camino c : partida.caminos) {
            if (partida.dueno[c.a] == Partida.PERSONA && partida.sinRespuesta(c)) {
                n++;
            }
        }
        return n;
    }

    private void contraatacar() {
        if (partida.contraatacar(Partida.PERSONA) > 0) {
            sabeContraatacar = true;
            soltar();
        }
    }

    /** Toca un potenciador: los que valen para toda la placa se usan ya; los demás esperan a que se toque una célula. */
    private void tocarPotenciador(Potenciador q) {
        boolean era = placa.eligiendo == q;
        soltar();
        if (guardado.potenciadores[q.ordinal()] <= 0) {
            decir(q.nombre + ": gánalo en las células con ficha o con tres estrellas", 4);
            r.sonar("error", .6f, 1);
        } else if (q.conCelula) {
            placa.eligiendo = era ? null : q;
            if (!era) {
                decir(q.nombre + ": toca una célula tuya", 6);
            }
        } else {
            gastar(q, -1);
        }
    }

    private void gastar(Potenciador q, int celula) {
        if (partida.usar(q, celula)) {
            guardado.potenciadores[q.ordinal()]--;
            r.sonar("potenciador", .8f, 1);
            decir(q.nombre + ": " + q.efecto, 4);
        }
    }

    private void decir(String s, float dura) {
        mensaje = s;
        mensajeVida = dura;
    }

    @Override
    public void pause() {
        if (guardado != null) {
            if (partida != null && (pantalla == Pantalla.PARTIDA || pantalla == Pantalla.PAUSA)) {
                // Si Android cierra la app a media partida, las cápsulas de esta fase no cuentan.
                int[] ahora = guardado.potenciadores.clone();
                perderCapsulas();
                guardado.guardar();
                System.arraycopy(ahora, 0, guardado.potenciadores, 0, ahora.length);
            } else {
                guardado.guardar();
            }
            if (pantalla == Pantalla.PARTIDA && finEn < 0) {
                soltar();
                pantalla = Pantalla.PAUSA;
            }
        }
    }

    private void aconsejar() {
        if (consejos <= 0) {
            decir("Ya no te quedan consejos en esta fase", 3);
            return;
        }
        Estratega.Jugada j = consejero.mejor(partida);
        soltar();
        if (j == null) {
            decir("Consejo: espera un poco a tener más energía", 4);
            return;
        }
        consejos--;
        placa.consejo = j;
        consejoVida = 5;
        decir(j.abre() ? "Consejo: abre este camino"
            : j.corte < .5f ? "Consejo: corta junto a tu célula y lanza la energía" : "Consejo: corta en la punta y recoge la energía", 5);
    }

    // --------------------------------------------------------------- entrada

    private void soltar() {
        cortando = false;
        elegida = -1;
        placa.desde = placa.hacia = -1;
        placa.eligiendo = null;
    }

    private void abrir(int de, int a) {
        switch (partida.pega(Partida.PERSONA, de, a)) {
            case NINGUNA:
                partida.abrir(Partida.PERSONA, de, a);
                sabeAbrir = true;
                placa.consejo = null;
                return;
            case TAPADO:
                decir("Hay algo en medio: el camino tiene que ir recto", 4);
                break;
            case LLENA:
                decir(partida.huecos(de) >= partida.maxHuecos(de) ? "No le quedan caminos: corta alguno"
                    : "Para otro camino tiene que llegar a " + Math.round(partida.huecos(de) == 1 ? Partida.PARA_DOS : Partida.PARA_TRES), 4);
                break;
            case SIN_ENERGIA:
                decir("No llega: hacen falta " + MathUtils.ceil(partida.precio(de, a) + 2) + " de energía", 4);
                break;
            case YA_ESTA:
                decir("Ese camino ya está abierto", 3);
                break;
            default:
                return;
        }
        r.sonar("error", .6f, 1);
    }

    private void cortarHasta(float x, float y) {
        if (Math.hypot(x - antes.x, y - antes.y) < 4) {
            return;
        }
        for (Camino c : new ArrayList<Camino>(partida.caminos)) {
            if (partida.dueno[c.de] == Partida.PERSONA) {
                float t = placa.corte(c, antes.x, antes.y, x, y);
                if (t >= 0) {
                    partida.cortar(Partida.PERSONA, c, t);
                    sabeCortar = true;
                    placa.consejo = null;
                }
            }
        }
        placa.tajo(antes.x, antes.y, x, y);
        antes.set(x, y);
    }

    private final class Entrada extends InputAdapter {
        @Override
        public boolean touchDown(int x, int y, int dedo, int boton) {
            if (dedo > 0) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            for (Boton b : botones) {
                if (b.contiene(toque)) {
                    pulsado = b;
                    return true;
                }
            }
            if (!jugable()) {
                return true;
            }
            int c = elegida >= 0 ? placa.celulaEn(toque.x, toque.y) : placa.celulaTocada(toque.x, toque.y);
            placa.dedo.set(toque);
            if (placa.eligiendo != null) {
                Potenciador q = placa.eligiendo;
                int cual = placa.celulaEn(toque.x, toque.y);
                soltar();
                if (cual >= 0) {
                    gastar(q, cual);
                }
            } else if (elegida >= 0 && c >= 0 && c != elegida) {
                // Segundo toque: el camino va de la célula elegida a esta.
                int de = elegida;
                soltar();
                abrir(de, c);
            } else if (c >= 0 && partida.dueno[c] == Partida.PERSONA) {
                placa.desde = placa.hacia = c;
            } else {
                soltar();
                cortando = true;
                antes.set(toque);
            }
            return true;
        }

        @Override
        public boolean touchDragged(int x, int y, int dedo) {
            if (dedo > 0 || pulsado != null || !jugable()) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            if (cortando) {
                cortarHasta(toque.x, toque.y);
            } else if (placa.desde >= 0) {
                placa.dedo.set(toque);
                placa.hacia = placa.celulaEn(toque.x, toque.y);
            }
            return true;
        }

        @Override
        public boolean touchUp(int x, int y, int dedo, int boton) {
            if (dedo > 0) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            Boton b0 = pulsado;
            pulsado = null;
            if (b0 != null) {
                for (Boton b : botones) {
                    if (b.accion == b0.accion && b.contiene(toque)) {
                        hacer(b.accion);
                        break;
                    }
                }
                return true;
            }
            if (!jugable()) {
                return true;
            }
            if (cortando) {
                cortarHasta(toque.x, toque.y);
                cortando = false;
            } else if (placa.desde >= 0) {
                int de = placa.desde, a = placa.celulaEn(toque.x, toque.y);
                boolean otraVez = elegida == de;
                soltar();
                if (a == de && !otraVez && placa.sinRespuesta(de)) {
                    // Tocar una célula atacada devuelve sus ataques.
                    for (Camino c : new ArrayList<Camino>(partida.caminos)) {
                        if (c.a == de && partida.sinRespuesta(c)) {
                            partida.abrir(Partida.PERSONA, de, c.de);
                            sabeContraatacar = true;
                        }
                    }
                } else if (a == de && !otraVez) {
                    elegida = placa.desde = placa.hacia = de;
                    placa.dedo.set(toque);
                } else if (a >= 0 && a != de) {
                    abrir(de, a);
                }
            }
            return true;
        }

        @Override
        public boolean touchCancelled(int x, int y, int dedo, int boton) {
            if (dedo == 0) {
                pulsado = null;
                soltar();
            }
            return true;
        }

        @Override
        public boolean keyDown(int tecla) {
            if (tecla != Input.Keys.BACK && tecla != Input.Keys.ESCAPE) {
                return false;
            }
            switch (pantalla) {
                case PARTIDA:
                    if (finEn < 0) {
                        hacer(Accion.PAUSA);
                    }
                    break;
                case PAUSA:
                    hacer(Accion.CONTINUAR);
                    break;
                case INICIO:
                    anfitrion.volverAlMenu();
                    break;
                default:
                    hacer(Accion.INICIO);
                    break;
            }
            return true;
        }
    }

    private boolean jugable() {
        return pantalla == Pantalla.PARTIDA && finEn < 0;
    }

    private void hacer(Accion a) {
        if (a != Accion.CONTRAATAQUE) {
            r.sonar("boton", .8f, 1);
        }
        switch (a) {
            case JUGAR:
            case SIGUIENTE:
            case REPETIR:
            case OTRA_VEZ:
                if (a == Accion.REPETIR) {
                    perderCapsulas();
                    guardado.guardar();
                }
                prepararFase();
                break;
            case PAUSA:
                soltar();
                pantalla = Pantalla.PAUSA;
                break;
            case CONTINUAR:
                pantalla = Pantalla.PARTIDA;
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
                if (pantalla == Pantalla.PAUSA) {
                    perderCapsulas();
                    guardado.guardar();
                }
                peticion++;
                partida = null;
                pantalla = Pantalla.INICIO;
                break;
            case CONSEJO:
                if (jugable()) {
                    aconsejar();
                }
                break;
            case VELOCIDAD:
                rapido = !rapido;
                break;
            case CONTRAATAQUE:
                if (jugable()) {
                    contraatacar();
                }
                break;
            case ESCUDO:
            case ENERGIA:
            case HIELO:
            case FURIA:
                if (jugable()) {
                    tocarPotenciador(Potenciador.valueOf(a.name()));
                }
                break;
            default:
                break;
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
        Ambiente.de(partida == null ? guardado.fase : fase.numero).dibujar(p, ancho(), alto(), reloj);
        if (partida == null) {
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

    private void boton(Accion a, String s, float x, float y, float an, float al, Color c, float letra) {
        botones.add(new Boton(a, x, y, an, al));
        float baja = pulsado != null && pulsado.accion == a ? 5 : 0;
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

    private void izquierda(String s, float x, float y, float tam, Color c) {
        p.texto(s, x + p.ancho(s, tam) / 2, y, tam, c);
    }

    private static String minutos(float segundos) {
        int s = (int) segundos;
        return s / 60 + (s % 60 < 10 ? ":0" : ":") + s % 60;
    }

    // ---- inicio

    private void dibujarInicio() {
        float w = ancho(), h = alto(), cx = w / 2;
        float yc = h * .585f;
        // La célula de la persona, unida a las demás por caminos.
        float[][] sitios = {{-265, 200, 2, 170}, {255, 225, 3, 180}, {290, -130, 4, 160}, {-270, -165, 0, 150}};
        for (float[] s : sitios) {
            Color c = VistaPartida.COLORES[(int) s[2]];
            float l = (float) Math.hypot(s[0], s[1]), g = MathUtils.atan2(s[1], s[0]) * MathUtils.radiansToDegrees;
            p.color(VistaPartida.COLORES[1], .85f);
            p.girado(r.tubo, cx + s[0] / 2, yc + s[1] / 2, l, 26, g);
            p.color(Color.WHITE, .85f);
            for (float d = reloj * 130 % 60; d < l; d += 60) {
                p.centrado(r.bola, cx + s[0] * d / l, yc + s[1] * d / l, 20);
            }
            celula((int) s[2], cx + s[0], yc + s[1], s[3], c);
        }
        celula(1, cx, yc, 310, VistaPartida.COLORES[1]);
        titulo("Células", cx, h * .885f, 150);
        titulo("Conquista toda la placa", cx, h * .81f, 50);

        if (pantalla == Pantalla.PREPARANDO) {
            p.panel(cx - 330, h * .27f - 70, 660, 140, PANEL, .96f);
            p.texto("Preparando la fase " + guardado.fase, cx, h * .27f + 24, 44, Color.WHITE, 1, 600);
            p.texto("La IA está jugando varios mapas para elegir uno", cx, h * .27f - 28, 29, SUAVE, .7f + .3f * MathUtils.sin(reloj * 5), 600);
        } else {
            boton(Accion.JUGAR, "Jugar fase " + guardado.fase, cx, h * .27f, 560, 128, VERDE, 56);
        }
        boton(Accion.MENU, "Menú", 130, h - margenArriba - 66, 190, 80, AZUL, 36);
        p.panel(60, 40 + margenAbajo, w - 120, 96, FONDO_PANEL, .72f);
        float y = 88 + margenAbajo;
        imagen(r.estrella, 125, y, 44, ORO);
        izquierda(String.valueOf(guardado.estrellas), 155, y, 40, Color.WHITE);
        p.texto("Nivel de juego: " + Math.round(guardado.jugador.habilidad), cx, y, 34, Color.WHITE, 1, 400);
        boton(Accion.SONIDO, guardado.sonido ? "Sonido sí" : "Sonido no", w - 165, y, 180, 68, guardado.sonido ? AZUL : GRIS, 28);
    }

    private void celula(int tipo, float x, float y, float tam, Color c) {
        float blando = .025f * MathUtils.sin(reloj * 1.8f + tipo);
        p.luz(true);
        p.color(c, .4f);
        p.centrado(r.resplandor, x, y, tam * 1.9f);
        p.luz(false);
        p.normal();
        p.girado(r.bordes[tipo], x, y, tam, tam, reloj * 14 + tipo * 40);
        p.girado(r.cuerpos[tipo], x, y, tam * (1 + blando), tam * (1 - blando), 0);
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
        float arriba = 146 + margenArriba, abajo = 224 + margenAbajo;
        float u = Math.min(w / Mapa.ANCHO, (h - arriba - abajo) / Mapa.ALTO);
        placa.situar((w - u * Mapa.ANCHO) / 2, abajo + (h - arriba - abajo - u * Mapa.ALTO) / 2, u);
        placa.dibujar();
        dibujarMarcador(w, h, arriba);
        dibujarMandos(w, abajo);
    }

    private void dibujarMarcador(float w, float h, float arriba) {
        p.color(FONDO_PANEL, .86f);
        p.batch.draw(r.blanco, 0, h - arriba, w, arriba);
        p.normal();
        float y = h - margenArriba - 56;
        p.texto("Fase " + fase.numero, 110, y, 42, Color.WHITE, 1, 180);
        imagen(r.tiempo, 262, y, 46, partida.hayFiebre() ? ROJO : SUAVE);
        izquierda(minutos(partida.segundos()), 294, y, 42, partida.hayFiebre() ? ROJO : Color.WHITE);
        // Estrellas que aún se pueden ganar y hasta cuándo.
        int e = fase.estrellas(partida.segundos());
        for (int i = 0; i < 3; i++) {
            imagen(r.estrella, 458 + i * 46, y, 44, i < e ? ORO : GRIS);
        }
        if (e > 1) {
            izquierda("hasta " + minutos(fase.segundosPara(e)), 588, y, 30, SUAVE);
        }
        boton(Accion.PAUSA, null, w - 66, y, 84, 84, AZUL, 0);
        imagen(r.pausa, w - 66, y, 62, Color.WHITE);

        // Reparto de la energía entre las colonias.
        float[] suma = new float[VistaPartida.COLORES.length];
        float toda = 0;
        for (int i = 0; i < fase.mapa.n; i++) {
            if (partida.dueno[i] != Partida.NADIE) {
                suma[partida.dueno[i]] += partida.energia[i];
                toda += partida.energia[i];
            }
        }
        float x = 0, yb = h - arriba;
        for (int i = 1; i < suma.length && toda > 0; i++) {
            float an = w * suma[i] / toda;
            p.color(VistaPartida.COLORES[i], 1);
            p.batch.draw(r.blanco, x, yb, an, 16);
            x += an;
        }
        p.normal();
    }

    private void dibujarMandos(float w, float abajo) {
        p.color(FONDO_PANEL, .86f);
        p.batch.draw(r.blanco, 0, 0, w, abajo);
        p.normal();
        float y = abajo - 164;
        boton(Accion.CONSEJO, null, 60, y, 92, 92, consejos > 0 ? NARANJA : GRIS, 0);
        imagen(r.pista, 60, y, 62, Color.WHITE);
        cuantos(consejos, 98, y + 36);
        boton(Accion.VELOCIDAD, rapido ? "×2" : "×1", w - 60, y, 92, 92, rapido ? AZUL : PANEL_CLARO, 40);
        Potenciador[] todos = Potenciador.values();
        float x0 = 124, paso = (w - 2 * x0) / todos.length;
        for (Potenciador q : todos) {
            potenciador(q, x0 + paso * (q.ordinal() + .5f), y, paso - 14);
        }

        // Encima, el mensaje y, si hay ataques sin devolver, el botón para hacerlo.
        y = abajo - 58;
        int ataques = finEn < 0 ? porResponder() : 0;
        float x1 = w - 14;
        if (ataques > 0) {
            float an = mensajeVida > 0 ? 350 : w - 28, bx = x1 - an / 2;
            boton(Accion.CONTRAATAQUE, null, bx, y, an, 88, ROJO, 0);
            String s = "¡Contraataca!";
            float tam = 38, l = p.ancho(s, tam);
            imagen(r.contra, bx - l / 2 - 2, y, 44 + 4 * MathUtils.sin(reloj * 10), Color.WHITE);
            p.texto(s, bx + 26, y, tam, Color.WHITE);
            x1 -= an + 14;
        }
        if (mensajeVida > 0 && finEn < 0) {
            float alfa = Math.min(1, mensajeVida * 2);
            p.panel(14, y - 42, x1 - 14, 84, PANEL, alfa);
            p.texto(mensaje, (14 + x1) / 2, y, 35, Color.WHITE, alfa, x1 - 50);
        }
    }

    private void cuantos(int n, float x, float y) {
        imagen(r.bola, x, y, 38, ORO);
        p.texto(String.valueOf(n), x, y, 28, FONDO_PANEL);
    }

    private void potenciador(Potenciador q, float x, float y, float an) {
        int i = q.ordinal(), n = guardado.potenciadores[i];
        Color c = VistaPartida.COLOR_POTENCIADOR[i];
        float queda = q == Potenciador.HIELO ? partida.hielo() : q == Potenciador.FURIA ? partida.furia() : 0;
        boolean activo = placa.eligiendo == q || queda > 0;
        if (activo) {
            p.panel(x - an / 2 - 5, y - 51, an + 10, 102, c, .6f + .4f * MathUtils.sin(reloj * 8));
        }
        boton(Accion.valueOf(q.name()), null, x, y, an, 92, n > 0 ? PANEL_CLARO : PANEL, 0);
        p.color(n > 0 || activo ? c : GRIS, 1);
        p.centrado(r.potenciadores[i], x, y + 13, 56);
        p.normal();
        p.texto(queda > 0 ? MathUtils.ceil(queda) + " s" : q.nombre, x, y - 30, 25, n > 0 || activo ? Color.WHITE : GRIS, 1, an - 12);
        if (n > 0) {
            cuantos(n, x + an / 2 - 14, y + 36);
        }
    }

    // ---- avisos

    private void dibujarAviso() {
        float w = ancho(), h = alto(), cx = w / 2, cy = h / 2;
        p.color(FONDO_PANEL, .7f);
        p.batch.draw(r.blanco, 0, 0, w, h);
        p.normal();
        p.panel(cx - 340, cy - 380, 680, 760, PANEL, 1);
        if (pantalla == Pantalla.PAUSA) {
            p.texto("Pausa", cx, cy + 290, 84, Color.WHITE);
            boton(Accion.CONTINUAR, "Continuar", cx, cy + 150, 520, 116, VERDE, 50);
            boton(Accion.REPETIR, "Empezar de nuevo", cx, cy + 5, 520, 104, AZUL, 44);
            boton(Accion.SONIDO, guardado.sonido ? "Sonido: sí" : "Sonido: no", cx, cy - 130, 520, 104, guardado.sonido ? AZUL : GRIS, 44);
            boton(Accion.INICIO, "Salir", cx, cy - 265, 520, 104, NARANJA, 44);
            return;
        }
        boolean bien = pantalla == Pantalla.GANADA;
        p.texto(bien ? "¡Placa conquistada!" : "Te han conquistado", cx, cy + 300, 64, Color.WHITE, 1, 620);
        if (bien) {
            for (int i = 0; i < 3; i++) {
                imagen(r.estrella, cx + (i - 1) * 150, cy + 165 + (i == 1 ? 18 : 0), 136, i < estrellas ? ORO : GRIS);
            }
        } else {
            celula(2, cx, cy + 165, 210, ROJO);
        }
        p.texto("Tiempo: " + minutos(partida.segundos()), cx, cy + 45, 42, Color.WHITE);
        int ahora = Math.round(guardado.jugador.habilidad), cambio = ahora - habilidadAntes;
        p.texto("Nivel de juego: " + ahora + (cambio == 0 ? "" : " (" + (cambio > 0 ? "+" : "") + cambio + ")"), cx, cy - 15, 38, SUAVE);
        String nota = bien ? estrellas < 3 ? "Tres estrellas: menos de " + minutos(fase.segundosPara(3)) : "La siguiente será más difícil"
            : guardado.hayMapa() ? "Los rivales irán un poco más despacio" : "Probamos con otro mapa";
        if (premio != null) {
            float an = p.ancho("Ganas: " + premio.nombre, 38);
            imagen(r.potenciadores[premio.ordinal()], cx - an / 2 - 10, cy - 70, 52, VistaPartida.COLOR_POTENCIADOR[premio.ordinal()]);
            p.texto("Ganas: " + premio.nombre, cx + 28, cy - 70, 38, Color.WHITE);
        } else {
            p.texto(nota, cx, cy - 70, 32, SUAVE, 1, 600);
        }
        boton(bien ? Accion.SIGUIENTE : Accion.OTRA_VEZ, bien ? "Fase " + guardado.fase : "Otra vez", cx, cy - 170, 520, 116, VERDE, 50);
        boton(Accion.INICIO, "Salir", cx, cy - 302, 520, 96, AZUL, 42);
    }

    @Override
    public void dispose() {
        if (r != null) {
            peticion++;
            p.batch.dispose();
            r.dispose();
        }
    }

    // ---- para la prueba visual

    protected Pantalla pantalla() {
        return pantalla;
    }

    protected Partida partida() {
        return partida;
    }

    protected Fase fase() {
        return fase;
    }

    protected VistaPartida placa() {
        return placa;
    }

    protected ExtendViewport vista() {
        return vista;
    }

    /** Centro de un botón que se ve ahora, o null. */
    protected Vector2 centro(Accion a) {
        for (Boton b : botones) {
            if (b.accion == a) {
                return new Vector2(b.x, b.y);
            }
        }
        return null;
    }
}
