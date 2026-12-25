package com.duxman.mus;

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
import com.duxman.mus.ia.Inteligencia;
import com.duxman.mus.ia.Temperamento;
import com.duxman.mus.mesa.Foto;
import com.duxman.mus.mesa.Mesa;
import com.duxman.mus.mesa.Personaje;
import com.duxman.mus.mesa.Puesto;
import com.duxman.mus.motor.Accion;
import com.duxman.mus.motor.Fase;
import com.duxman.mus.motor.Partida;
import com.duxman.mus.motor.Reglas;
import com.duxman.mus.motor.Sena;
import com.duxman.mus.red.Buscador;
import com.duxman.mus.red.Enlace;
import com.duxman.mus.red.Invitado;
import com.duxman.mus.red.MesaAbierta;
import com.duxman.mus.vista.Guardado;
import com.duxman.mus.vista.Pincel;
import com.duxman.mus.vista.Recursos;
import com.duxman.mus.vista.Rostro;
import com.duxman.mus.vista.VistaMesa;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pantallas y botones. Se juega siempre a partir de una {@link Foto}: la de la mesa de este móvil o la que manda
 * el móvil que lleva la mesa.
 */
public class JuegoMus extends ApplicationAdapter {
    public enum Pantalla { INICIO, REGLAS, SENAS, BUSCAR, SALA, PARTIDA, MENU }

    protected enum Orden {
        VOLVER, INICIO, JUGAR, SEGUIR_COTO, REGLAS, SENAS, SONIDO, NOMBRE, ABRIR_MESA, BUSCAR, UNIRSE, SENTARSE, EMPEZAR,
        REYES, PITOS, TANTOS, JUEGOS, REAL, CON_SENAS, PERSONAJE, TEMPERAMENTO,
        MENU, CONTINUAR, CONSEJO, HACER_SENA, HACER, MENOS, MAS, ORDAGO, LISTO, OTRO_COTO
    }

    private static final Color VERDE = Color.valueOf("27b56c"), AZUL = Color.valueOf("4f7cf0"), NARANJA = Color.valueOf("f08a3c"), ROJO = Color.valueOf("d8455a");
    private static final Color CLARO = Color.valueOf("453f78"), PANEL = VistaMesa.PANEL, TINTA = VistaMesa.TINTA, SUAVE = VistaMesa.SUAVE, GRIS = VistaMesa.APAGADO, ORO = VistaMesa.ORO;
    private static final String[] SITIOS = {"Tú", "Rival de la derecha", "Tu compañero", "Rival de la izquierda"};
    private static final String[] REALES = {"No", "Con figura", "Con la sota de oros"};

    /** Quién enseña cada seña: a quien lleva bigote no se le ve bien la boca. */
    private static final Personaje[] CON_SENAS = {Personaje.ALCALDE, Personaje.BOTICARIO, Personaje.CURA, Personaje.TABERNERA,
        Personaje.GUARDIA, Personaje.PASTOR, Personaje.ABUELA, Personaje.INVENTOR};

    private static final class Boton {
        final Orden orden;
        final int dato;
        final Accion accion;
        final float x, y, ancho, alto;

        Boton(Orden orden, int dato, Accion accion, float x, float y, float ancho, float alto) {
            this.orden = orden;
            this.dato = dato;
            this.accion = accion;
            this.x = x;
            this.y = y;
            this.ancho = ancho;
            this.alto = alto;
        }

        boolean contiene(Vector2 v) {
            return Math.abs(v.x - x) <= ancho / 2 && Math.abs(v.y - y) <= alto / 2;
        }

        boolean es(Boton b) {
            return b != null && b.orden == orden && b.dato == dato && b.accion == accion;
        }
    }

    private final Anfitrion anfitrion;
    private final Enlace enlace;
    private Recursos r;
    private Pincel p;
    private Guardado guardado;
    private VistaMesa vistaMesa;
    private ExtendViewport vista;

    private Pantalla pantalla = Pantalla.INICIO, volverDeSenas = Pantalla.INICIO;
    private final List<Boton> botones = new ArrayList<Boton>();
    private Boton pulsado;
    private final Vector2 toque = new Vector2();
    private float reloj, margenArriba, margenAbajo;

    /** La mesa de este móvil, o null si se juega en la de otro. */
    private Mesa mesa;
    private MesaAbierta abierta;
    private Buscador buscador;
    private Invitado invitado;
    private boolean enRed;
    private Foto foto;
    private int versionVista;
    /** La última mano cuyo marcador se ha apuntado, y si ya se ha contado. */
    private int manoApuntada;
    private boolean cotoApuntado;

    private int envite = Partida.ENVITE_MINIMO;
    /** Turno al que corresponde el envite que se está eligiendo. */
    private int enviteDe;
    /** Tiempo que queda para confirmar un órdago. */
    private float seguro;
    private Inteligencia consejero;
    private Reglas consejeroDe;

    private String aviso = "";
    private float avisoVida;

    public JuegoMus(Anfitrion anfitrion, Enlace enlace) {
        this.anfitrion = anfitrion;
        this.enlace = enlace;
    }

    @Override
    public void create() {
        r = new Recursos();
        p = new Pincel(r);
        guardado = new Guardado();
        r.conSonido = guardado.sonido;
        vista = new ExtendViewport(900, 1600);
        vistaMesa = new VistaMesa(p);
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        Gdx.input.setInputProcessor(new Entrada());
    }

    // ------------------------------------------------------------ abrir y cerrar mesas

    private Mesa nuevaMesa() {
        Puesto[] s = new Puesto[4];
        for (int i = 0; i < 4; i++) {
            s[i] = new Puesto(guardado.personajes[i], guardado.temperamentos[i]);
        }
        s[0].sentar(guardado.id, guardado.nombre, guardado.personajes[0]);
        Mesa m = new Mesa(s, MathUtils.random(Long.MAX_VALUE - 1));
        m.memoria.credito[0] = guardado.credito;
        return m;
    }

    private void jugar(boolean seguir) {
        dejarMesa();
        mesa = nuevaMesa();
        if (seguir && guardado.aMedias) {
            mesa.empezar(guardado.seguir(new Random()));
        } else {
            mesa.empezar(guardado.reglas);
        }
        entrar();
    }

    private void entrar() {
        foto = null;
        versionVista = -1;
        manoApuntada = 0;
        cotoApuntado = false;
        seguro = 0;
        avisoVida = 0;
        vistaMesa.empezar();
        pantalla = Pantalla.PARTIDA;
    }

    private void abrirMesa() {
        dejarMesa();
        mesa = nuevaMesa();
        try {
            abierta = new MesaAbierta(mesa);
        } catch (IOException e) {
            mesa = null;
            avisar("No se ha podido abrir la mesa. ¿Hay otra abierta?");
            return;
        }
        usarRed();
        foto = null;
        versionVista = -1;
        vistaMesa.empezar();
        pantalla = Pantalla.SALA;
    }

    private void usarRed() {
        if (!enRed) {
            enRed = true;
            enlace.empezar();
        }
    }

    private void buscar() {
        dejarMesa();
        usarRed();
        buscador = new Buscador(enlace);
        pantalla = Pantalla.BUSCAR;
    }

    private void unirse(int cual) {
        List<Buscador.Encontrada> l = buscador.mesas();
        if (cual < l.size()) {
            Buscador.Encontrada e = l.get(cual);
            buscador.parar();
            buscador = null;
            invitado = new Invitado(enlace, e, guardado.id, guardado.nombre, guardado.personajes[0]);
            foto = null;
            vistaMesa.empezar();
            pantalla = Pantalla.SALA;
        }
    }

    /** Se levanta de donde esté y suelta la red. */
    private void dejarMesa() {
        if (mesa != null && abierta == null && mesa.empezada()) {
            guardado.credito = mesa.memoria.credito[0];
            guardado.guardar();
        }
        if (abierta != null) {
            abierta.cerrar();
            abierta = null;
        }
        if (buscador != null) {
            buscador.parar();
            buscador = null;
        }
        if (invitado != null) {
            invitado.salir();
            invitado = null;
        }
        if (enRed) {
            enRed = false;
            enlace.acabar();
        }
        mesa = null;
        foto = null;
    }

    private void avisar(String s) {
        aviso = s;
        avisoVida = 4.5f;
    }

    // ---------------------------------------------------------------- avanzar

    private void avanzar(float dt) {
        avisoVida -= dt;
        seguro -= dt;
        if (abierta != null) {
            abierta.atender();
        }
        if (mesa != null) {
            mesa.avanzar(dt);
            if (abierta != null) {
                abierta.atender();
            }
            if (versionVista != mesa.version() || foto == null) {
                versionVista = mesa.version();
                ver(mesa.foto(0));
                apuntar();
            }
        } else if (invitado != null) {
            Foto nueva = invitado.foto();
            if (nueva != null && nueva != foto) {
                boolean empieza = nueva.fase != null && (foto == null || foto.fase == null);
                if (empieza) {
                    entrar();
                }
                ver(nueva);
            }
            switch (invitado.estado()) {
                case SIN_SITIO:
                    fuera("Esa mesa ya está completa");
                    break;
                case CERRADA:
                    // Si el coto ha acabado, se deja ver cómo quedó.
                    if (foto == null || !foto.terminado) {
                        fuera("Han cerrado la mesa");
                    }
                    break;
                case PERDIDA:
                    fuera("Se ha perdido la conexión con la mesa");
                    break;
                default:
                    break;
            }
        }
        if (foto != null && foto.fase != null) {
            vistaMesa.avanzar(dt);
        }
    }

    private void fuera(String porque) {
        dejarMesa();
        pantalla = Pantalla.INICIO;
        avisar(porque);
    }

    private void ver(Foto nueva) {
        foto = nueva;
        vistaMesa.poner(nueva);
        int turno = nueva.numero * 64 + (nueva.lance == null ? 0 : nueva.lance.ordinal() * 8) + (nueva.ultimoEnvite < 0 ? 0 : 1);
        if (turno != enviteDe || nueva.propuesto + envite > Math.max(nueva.reglas.tantos, nueva.propuesto + Partida.ENVITE_MINIMO)) {
            enviteDe = turno;
            envite = Partida.ENVITE_MINIMO;
        }
        if (!nueva.meToca()) {
            seguro = 0;
        }
    }

    /** Guarda el marcador al empezar y al acabar cada mano. */
    private void apuntar() {
        if (foto.fase == null || cotoApuntado) {
            return;
        }
        int esta = foto.numero * 2 + (foto.descubiertas ? 1 : 0);
        if (esta != manoApuntada) {
            manoApuntada = esta;
            guardado.credito = mesa.memoria.credito[0];
            if (foto.terminado) {
                cotoApuntado = true;
                guardado.cotosJugados++;
                guardado.cotosGanados += foto.ganador == 0 ? 1 : 0;
            }
            if (abierta == null) {
                guardado.apuntar(mesa.partida());
            } else {
                guardado.guardar();
            }
        }
    }

    // ---------------------------------------------------------------- órdenes

    private void hacer(Accion a, int valor) {
        if (foto == null || !foto.puede(a)) {
            return;
        }
        avisoVida = 0;
        if (mesa != null) {
            mesa.hacer(0, a, valor);
        } else if (invitado != null) {
            invitado.hacer(a, valor);
        }
    }

    private void aconsejar() {
        if (foto == null || !foto.meToca()) {
            avisar("Pídeme consejo cuando te toque");
            return;
        }
        if (consejero == null || consejeroDe != foto.reglas) {
            consejeroDe = foto.reglas;
            consejero = new Inteligencia(foto.reglas, MathUtils.random(1, 1000000));
        }
        Inteligencia.Decision d = consejero.decidir(foto, Temperamento.SEGURO, mesa == null ? null : mesa.memoria);
        if (d.accion == Accion.DESCARTAR) {
            vistaMesa.elegidas = d.valor;
        }
        avisar(Inteligencia.explicar(foto, d));
    }

    private void hacerSena() {
        if (foto == null || foto.fase == null) {
            return;
        }
        if (foto.senas[foto.yo] != 0) {
            avisar("Ya le has hecho la seña");
            return;
        }
        Sena s = Sena.de(new com.duxman.mus.motor.Jugada(foto.cartas[foto.yo], foto.reglas));
        if (s == Sena.NINGUNA) {
            avisar("No hay seña para esas cartas");
            return;
        }
        if (mesa != null) {
            mesa.senalar(0);
        } else {
            invitado.senalar();
        }
        avisar("Seña a " + foto.nombres[Partida.companero(foto.yo)] + ": " + s.nombre.toLowerCase(java.util.Locale.ROOT));
    }

    private void cambiarReglas(Orden o, int dato) {
        Reglas x = guardado.reglas;
        boolean reyes = o == Orden.REYES ? dato == 8 : x.ochoReyes, pitos = o == Orden.PITOS ? dato == 8 : x.ochoPitos;
        guardado.ponerReglas(new Reglas(reyes, pitos, o == Orden.TANTOS ? Reglas.otrosTantos(x.tantos, dato) : x.tantos,
            o == Orden.JUEGOS ? x.juegos + dato : x.juegos, o == Orden.REAL ? (x.real + dato + 3) % 3 : x.real, o == Orden.CON_SENAS ? dato == 1 : x.senas));
    }

    private void obedecer(Boton b) {
        r.sonar("boton", .8f);
        if (b.orden != Orden.ORDAGO) {
            seguro = 0;
        }
        switch (b.orden) {
            case VOLVER:
                anfitrion.volverAlMenu();
                break;
            case INICIO:
                dejarMesa();
                pantalla = Pantalla.INICIO;
                break;
            case JUGAR:
                jugar(false);
                break;
            case SEGUIR_COTO:
                jugar(true);
                break;
            case REGLAS:
                pantalla = Pantalla.REGLAS;
                break;
            case SENAS:
                volverDeSenas = pantalla;
                pantalla = Pantalla.SENAS;
                break;
            case SONIDO:
                guardado.sonido = !guardado.sonido;
                r.conSonido = guardado.sonido;
                guardado.guardar();
                break;
            case NOMBRE:
                pedirNombre();
                break;
            case ABRIR_MESA:
                abrirMesa();
                break;
            case BUSCAR:
                buscar();
                break;
            case UNIRSE:
                unirse(b.dato);
                break;
            case SENTARSE:
                if (invitado != null) {
                    invitado.sentarse(b.dato);
                }
                break;
            case EMPEZAR:
                mesa.empezar(guardado.reglas);
                entrar();
                break;
            case PERSONAJE:
                int n = Personaje.values().length, cual = b.dato / 4;
                boolean atras = b.dato % 4 == 0;
                guardado.personajes[cual] = Personaje.values()[(guardado.personajes[cual].ordinal() + (atras ? n - 1 : 1)) % n];
                guardado.temperamentos[cual] = guardado.personajes[cual].temperamento;
                guardado.guardar();
                break;
            case TEMPERAMENTO:
                int m = Temperamento.values().length;
                guardado.temperamentos[b.dato] = Temperamento.values()[(guardado.temperamentos[b.dato].ordinal() + 1) % m];
                guardado.guardar();
                break;
            case MENU:
                pantalla = Pantalla.MENU;
                if (mesa != null) {
                    mesa.pausar(true);
                }
                break;
            case CONTINUAR:
                continuar();
                break;
            case CONSEJO:
                aconsejar();
                break;
            case HACER_SENA:
                hacerSena();
                break;
            case HACER:
                if (b.accion == Accion.DESCARTAR && vistaMesa.elegidas == 0) {
                    avisar("Toca las cartas que quieras tirar");
                } else {
                    hacer(b.accion, b.accion == Accion.DESCARTAR ? vistaMesa.elegidas : b.accion == Accion.ENVIDAR ? envite : 0);
                }
                break;
            case MENOS:
                envite = Math.max(Partida.ENVITE_MINIMO, envite - 1);
                break;
            case MAS:
                envite = Math.min(foto.maximoEnvite(), envite + 1);
                break;
            case ORDAGO:
                // Se juega todo: hay que tocar dos veces.
                if (seguro > 0) {
                    seguro = 0;
                    hacer(Accion.ORDAGO, 0);
                } else {
                    seguro = 3;
                }
                break;
            case LISTO:
                if (mesa != null) {
                    mesa.listo(0);
                } else if (invitado != null) {
                    invitado.listo();
                }
                break;
            case OTRO_COTO:
                mesa.empezar(guardado.reglas);
                entrar();
                break;
            default:
                cambiarReglas(b.orden, b.dato);
                break;
        }
    }

    private void continuar() {
        pantalla = Pantalla.PARTIDA;
        if (mesa != null) {
            mesa.pausar(false);
        }
    }

    private void pedirNombre() {
        Gdx.input.getTextInput(new Input.TextInputListener() {
            @Override
            public void input(String s) {
                guardado.nombre = Mesa.limpiar(s, 12);
                guardado.guardar();
            }

            @Override
            public void canceled() {
            }
        }, "¿Cómo te llamas?", guardado.nombre, "Tu nombre");
    }

    @Override
    public void pause() {
        if (guardado == null) {
            return;
        }
        guardado.guardar();
        if (mesa != null && mesa.empezada() && pantalla == Pantalla.PARTIDA) {
            mesa.pausar(true);
            pantalla = Pantalla.MENU;
            if (abierta != null) {
                // Los demás tienen que saber que la mesa se para.
                abierta.atender();
            }
        }
    }

    private void atras() {
        switch (pantalla) {
            case INICIO:
                anfitrion.volverAlMenu();
                break;
            case SENAS:
                pantalla = volverDeSenas;
                break;
            case PARTIDA:
                obedecer(new Boton(Orden.MENU, 0, null, 0, 0, 0, 0));
                break;
            case MENU:
                continuar();
                break;
            default:
                dejarMesa();
                pantalla = Pantalla.INICIO;
                break;
        }
    }

    private final class Entrada extends InputAdapter {
        @Override
        public boolean touchDown(int x, int y, int dedo, int boton) {
            if (dedo > 0) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            pulsado = null;
            for (Boton b : botones) {
                if (b.contiene(toque)) {
                    pulsado = b;
                    return true;
                }
            }
            if (pantalla == Pantalla.PARTIDA && foto != null && foto.fase == Fase.DESCARTE && foto.meToca()) {
                int c = vistaMesa.cartaEn(toque);
                if (c >= 0) {
                    vistaMesa.elegidas ^= 1 << c;
                    r.sonar("carta", .7f);
                }
            }
            return true;
        }

        @Override
        public boolean touchUp(int x, int y, int dedo, int boton) {
            if (dedo > 0 || pulsado == null) {
                return false;
            }
            vista.unproject(toque.set(x, y));
            Boton b0 = pulsado;
            pulsado = null;
            for (Boton b : new ArrayList<Boton>(botones)) {
                if (b.es(b0) && b.contiene(toque)) {
                    obedecer(b);
                    break;
                }
            }
            return true;
        }

        @Override
        public boolean touchCancelled(int x, int y, int dedo, int boton) {
            pulsado = null;
            return true;
        }

        @Override
        public boolean keyDown(int tecla) {
            if (tecla != Input.Keys.BACK && tecla != Input.Keys.ESCAPE) {
                return false;
            }
            atras();
            return true;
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
        avanzar(dt);
        ScreenUtils.clear(TINTA);
        vista.apply();
        vistaMesa.medir(ancho(), alto(), margenArriba, margenAbajo);
        p.batch.setProjectionMatrix(vista.getCamera().combined);
        botones.clear();
        p.batch.begin();
        boolean enPartida = pantalla == Pantalla.PARTIDA || pantalla == Pantalla.MENU;
        if (enPartida && foto != null && foto.fase != null) {
            dibujarPartida();
            if (pantalla == Pantalla.MENU) {
                botones.clear();
                dibujarMenu();
            }
        } else {
            vistaMesa.fondo();
            switch (pantalla) {
                case REGLAS:
                    dibujarReglas();
                    break;
                case SENAS:
                    dibujarSenas();
                    break;
                case BUSCAR:
                    dibujarBuscar();
                    break;
                case SALA:
                    dibujarSala();
                    break;
                case INICIO:
                    dibujarInicio();
                    break;
                default:
                    break;
            }
        }
        dibujarAviso();
        p.batch.end();
    }

    private float ancho() {
        return vista.getWorldWidth();
    }

    private float alto() {
        return vista.getWorldHeight();
    }

    private void boton(Orden o, int dato, Accion a, String s, float x, float y, float an, float al, Color c, float letra) {
        Boton b = new Boton(o, dato, a, x, y, an, al);
        botones.add(b);
        float baja = b.es(pulsado) ? 5 : 0;
        p.panel(x - an / 2, y - al / 2 - 7, an, al, TINTA, .75f);
        p.panel(x - an / 2, y - al / 2 - baja, an, al, c, 1);
        if (s != null) {
            p.texto(s, x, y - baja, letra, Color.WHITE, 1, an - 24);
        }
    }

    private void boton(Orden o, String s, float x, float y, float an, float al, Color c, float letra) {
        boton(o, 0, null, s, x, y, an, al, c, letra);
    }

    private void imagen(TextureRegion t, float x, float y, float tam, Color c) {
        p.color(c, 1);
        p.centrado(t, x, y, tam);
        p.normal();
    }

    private void izquierda(String s, float x, float y, float tam, Color c) {
        p.texto(s, x + p.ancho(s, tam) / 2, y, tam, c);
    }

    private void titulo(String s, float x, float y, float tam) {
        for (int i = 0; i < 8; i++) {
            float g = i * MathUtils.PI / 4, d = tam * .045f;
            p.texto(s, x + MathUtils.cos(g) * d, y + MathUtils.sin(g) * d - d * .6f, tam, TINTA, 1, ancho() - 40);
        }
        p.texto(s, x, y, tam, Color.WHITE, 1, ancho() - 40);
    }

    private void dibujarAviso() {
        if (avisoVida <= 0) {
            return;
        }
        float cx = ancho() / 2, alfa = Math.min(1, avisoVida * 3);
        float y = pantalla == Pantalla.PARTIDA ? vistaMesa.yAvisos() : 190 + margenAbajo;
        // En la mesa, entre los botones de consejo y seña.
        float maximo = pantalla == Pantalla.PARTIDA ? ancho() - 270 : ancho() - 80;
        float an = Math.min(maximo, p.ancho(aviso, 32) + 50);
        p.panel(cx - an / 2, y - 40, an, 80, TINTA, .92f * alfa);
        p.texto(aviso, cx, y, 32, ORO, alfa, an - 36);
    }

    private void rostro(int personaje, float x, float y, float tam, Sena s) {
        Rostro.dibujar(p, personaje, x, y, tam, s, false, reloj + personaje * 1.7f);
    }

    // ---- inicio

    private void dibujarInicio() {
        float w = ancho(), h = alto(), cx = w / 2, y = h * .5f - 30;
        titulo("Mus", cx, h * .885f, 190);
        titulo("A " + (guardado.reglas.ochoReyes ? "ocho" : "cuatro") + " reyes, " + guardado.reglas.tantos + " tantos", cx, h * .8f, 46);
        // La cuadrilla detrás de unas cartas.
        float yc = h * .665f;
        Sena[] gestos = {Sena.TREINTA_Y_UNA, Sena.DOS_ASES, Sena.DUPLES, Sena.TRES_REYES};
        int cual = (int) (reloj / 1.6f) % 8;
        for (int i = 0; i < 4; i++) {
            int a = new int[] {3, 2, 0, 1}[i];
            rostro(guardado.personajes[a].ordinal(), cx + (i - 1.5f) * 200, yc + (i % 3 == 0 ? -14 : 30), 230, cual == i * 2 ? gestos[i] : Sena.NINGUNA);
        }
        int[] c = {9, 22, 32, 10};
        for (int i = 0; i < 4; i++) {
            p.girado(r.cartas[c[i]], cx + (i - 1.5f) * 92, yc - 150 - Math.abs(i - 1.5f) * 14, 132, 205, (1.5f - i) * 9);
        }
        float an = 620;
        y = h * .43f - 20;
        if (guardado.aMedias) {
            boton(Orden.SEGUIR_COTO, "Seguir el coto", cx, y, an, 118, VERDE, 52);
            y -= 134;
            boton(Orden.JUGAR, "Empezar otro", cx, y, an, 96, AZUL, 42);
        } else {
            boton(Orden.JUGAR, "Jugar", cx, y, an, 118, VERDE, 56);
        }
        y -= 124;
        boton(Orden.ABRIR_MESA, null, cx - 158, y, 304, 100, NARANJA, 0);
        boton(Orden.BUSCAR, null, cx + 158, y, 304, 100, NARANJA, 0);
        imagen(r.wifi, cx - 270, y, 50, Color.WHITE);
        p.texto("Abrir mesa", cx - 132, y, 38, Color.WHITE, 1, 210);
        imagen(r.wifi, cx + 62, y, 50, Color.WHITE);
        p.texto("Unirse", cx + 178, y, 38, Color.WHITE);
        y -= 116;
        boton(Orden.REGLAS, "Reglas y jugadores", cx - 90, y, 440, 100, AZUL, 40);
        boton(Orden.SENAS, "Señas", cx + 228, y, 164, 100, AZUL, 36);
        boton(Orden.VOLVER, "Menú", 130, h - margenArriba - 66, 190, 80, AZUL, 36);
        float ya = 88 + margenAbajo;
        p.panel(60, ya - 48, w - 120, 96, TINTA, .72f);
        imagen(r.estrella, 125, ya, 44, ORO);
        izquierda("Cotos ganados: " + guardado.cotosGanados + " de " + guardado.cotosJugados, 160, ya, 34, Color.WHITE);
        boton(Orden.SONIDO, guardado.sonido ? "Sonido sí" : "Sonido no", w - 165, ya, 180, 68, guardado.sonido ? AZUL : GRIS, 28);
    }

    // ---- reglas y jugadores

    private void dibujarReglas() {
        float w = ancho(), h = alto(), cx = w / 2, y = h - margenArriba - 66;
        // En pantallas altas se reparte el hueco que sobra.
        float aire = Math.min(30, (h - margenArriba - margenAbajo - 1600) / 12);
        titulo("Reglas y jugadores", cx, y, 60);
        y -= 100 + aire;
        Reglas x = guardado.reglas;
        fila("Reyes", y);
        opcion(Orden.REYES, 8, "8", w - 330, y, 190, x.ochoReyes);
        opcion(Orden.REYES, 4, "4", w - 130, y, 190, !x.ochoReyes);
        y -= 84 + aire;
        fila("Pitos", y);
        opcion(Orden.PITOS, 8, "8", w - 330, y, 190, x.ochoPitos);
        opcion(Orden.PITOS, 4, "4", w - 130, y, 190, !x.ochoPitos);
        y -= 84 + aire;
        fila("Tantos por juego", y);
        elegir(Orden.TANTOS, -1, 1, String.valueOf(x.tantos), w - 230, y, 390);
        y -= 84 + aire;
        fila("Juegos del coto", y);
        elegir(Orden.JUEGOS, -1, 1, x.juegos == 1 ? "A uno" : "Gana quien haga " + x.juegos, w - 230, y, 390);
        y -= 84 + aire;
        fila("La real (7-7-7)", y);
        elegir(Orden.REAL, -1, 1, REALES[x.real], w - 230, y, 390);
        y -= 84 + aire;
        fila("Señas", y);
        opcion(Orden.CON_SENAS, 1, "Sí", w - 330, y, 190, x.senas);
        opcion(Orden.CON_SENAS, 0, "No", w - 130, y, 190, !x.senas);
        y -= 134 + aire;
        for (int a : new int[] {0, 2, 1, 3}) {
            p.panel(30, y - 80, w - 60, 162, PANEL, .94f);
            rostro(guardado.personajes[a].ordinal(), 120, y + 2, 156, Sena.NINGUNA);
            izquierda(SITIOS[a], 215, y + 50, 28, a % 2 == 0 ? VistaMesa.NUESTRO : VistaMesa.SUYO);
            elegir(Orden.PERSONAJE, a * 4, a * 4 + 1, guardado.personajes[a].nombre, 375, y - 22, 330);
            if (a == 0) {
                boton(Orden.NOMBRE, guardado.nombre.isEmpty() ? "Poner nombre" : guardado.nombre, w - 190, y - 22, 280, 72, AZUL, 32);
            } else {
                boton(Orden.TEMPERAMENTO, a, null, guardado.temperamentos[a].nombre, w - 190, y - 22, 280, 72, color(guardado.temperamentos[a]), 34);
                String lema = guardado.temperamentos[a].lema;
                p.texto(lema, w - 50 - Math.min(380, p.ancho(lema, 24)) / 2, y + 50, 24, SUAVE, 1, 380);
            }
            y -= 174 + aire;
        }
        boton(Orden.INICIO, "Hecho", cx, 62 + margenAbajo, 460, 92, VERDE, 46);
    }

    private static Color color(Temperamento t) {
        return t == Temperamento.SEGURO ? VERDE : t == Temperamento.ARRIESGADO ? NARANJA : t == Temperamento.FAROLERO ? AZUL : ROJO;
    }

    private void fila(String s, float y) {
        p.panel(30, y - 39, ancho() - 60, 78, PANEL, .94f);
        izquierda(s, 60, y, 36, Color.WHITE);
    }

    private void opcion(Orden o, int dato, String s, float x, float y, float an, boolean puesta) {
        boton(o, dato, null, s, x, y, an, 62, puesta ? VERDE : CLARO, 36);
    }

    private void elegir(Orden o, int menos, int mas, String s, float x, float y, float an) {
        p.panel(x - an / 2, y - 31, an, 62, TINTA, .6f);
        boton(o, menos, null, null, x - an / 2 + 34, y, 68, 62, CLARO, 0);
        boton(o, mas, null, null, x + an / 2 - 34, y, 68, 62, CLARO, 0);
        p.girado(r.flecha, x - an / 2 + 34, y, 48, 48, 180);
        p.girado(r.flecha, x + an / 2 - 34, y, 48, 48, 0);
        p.texto(s, x, y, 34, Color.WHITE, 1, an - 154);
    }

    // ---- señas

    private void dibujarSenas() {
        float w = ancho(), h = alto(), y = h - margenArriba - 66;
        titulo("Las señas", w / 2, y, 64);
        p.texto("Se las haces a tu compañero con el botón de la cara", w / 2, y - 62, 30, SUAVE, 1, w - 60);
        Sena[] s = Sena.values();
        float paso = Math.min(330, (h - margenArriba - margenAbajo - 260) / 4);
        for (int i = 1; i < s.length; i++) {
            float x = w * (i % 2 == 1 ? .26f : .74f), yy = y - 110 - paso / 2 - (i - 1) / 2 * paso;
            p.panel(x - 205, yy - paso / 2 + 8, 410, paso - 16, PANEL, .94f);
            rostro(CON_SENAS[i - 1].ordinal(), x, yy + 44, paso - 130, s[i]);
            p.texto(s[i].nombre, x, yy - paso / 2 + 78, 34, ORO, 1, 380);
            p.texto(s[i].gesto, x, yy - paso / 2 + 40, 27, Color.WHITE, 1, 380);
        }
        Boton volver = new Boton(volverDeSenas == Pantalla.MENU ? Orden.MENU : Orden.INICIO, 0, null, 0, 0, 0, 0);
        boton(volver.orden, "Volver", w / 2, 62 + margenAbajo, 460, 92, VERDE, 46);
    }

    // ---- por wifi

    private void dibujarBuscar() {
        float w = ancho(), h = alto(), cx = w / 2, y = h - margenArriba - 80;
        titulo("Unirse a una mesa", cx, y, 68);
        List<Buscador.Encontrada> l = buscador.mesas();
        p.texto(l.isEmpty() ? "Buscando en la wifi" + "...".substring(0, 1 + (int) (reloj * 2) % 3) : "Toca una mesa para sentarte", cx, y - 90, 38, SUAVE);
        y -= 230;
        for (int i = 0; i < Math.min(6, l.size()); i++) {
            Buscador.Encontrada e = l.get(i);
            boton(Orden.UNIRSE, i, null, null, cx, y, w - 100, 124, e.libres > 0 ? VERDE : GRIS, 0);
            izquierda("Mesa de " + e.nombre, 90, y + 20, 46, Color.WHITE);
            izquierda(e.libres == 0 ? "Completa" : e.libres == 1 ? "Queda un sitio" : "Quedan " + e.libres + " sitios", 90, y - 30, 32, Color.WHITE);
            y -= 146;
        }
        if (l.isEmpty()) {
            imagen(r.wifi, cx, h * .55f, 260 + 14 * MathUtils.sin(reloj * 4), ORO);
            p.texto("Otro móvil tiene que tocar «Abrir mesa»".replace('«', '"').replace('»', '"'), cx, h * .37f, 36, Color.WHITE, 1, w - 80);
            p.texto("Los dos, en la misma wifi. También vale la que comparte un móvil", cx, h * .37f - 56, 32, SUAVE, 1, w - 80);
        }
        boton(Orden.INICIO, "Volver", cx, 62 + margenAbajo, 460, 92, AZUL, 46);
    }

    private void dibujarSala() {
        float w = ancho(), h = alto(), cx = w / 2, y = h - margenArriba - 80;
        if (foto == null) {
            titulo("Llamando a la mesa...", cx, h / 2, 56);
            boton(Orden.INICIO, "Volver", cx, 62 + margenAbajo, 460, 92, AZUL, 46);
            return;
        }
        boolean mia = mesa != null;
        titulo("Mesa de " + foto.nombres[0], cx, y, 68);
        p.texto(mia ? "Los demás la verán en \"Unirse\"" : "Toca un sitio libre para cambiarte", cx, y - 76, 36, SUAVE, 1, w - 80);
        y -= 230;
        for (int a : new int[] {0, 2, 1, 3}) {
            p.panel(40, y - 86, w - 80, 172, PANEL, .94f);
            rostro(foto.personajes[a], 136, y + 2, 164, Sena.NINGUNA);
            izquierda(foto.nombres[a] + (a == foto.yo ? " (tú)" : ""), 240, y + 26, 44, a % 2 == 0 ? VistaMesa.NUESTRO : VistaMesa.SUYO);
            if (foto.esPersona(a)) {
                izquierda("Persona", 240, y - 32, 32, SUAVE);
            } else {
                izquierda("Máquina, " + Temperamento.values()[foto.temperamentos[a]].nombre.toLowerCase(java.util.Locale.ROOT), 240, y - 32, 32, SUAVE);
                if (!mia) {
                    boton(Orden.SENTARSE, a, null, "Sentarme", w - 160, y, 210, 80, AZUL, 34);
                }
            }
            y -= 188;
            if (a == 2) {
                p.texto("contra", cx, y + 74, 32, Color.WHITE);
                y -= 34;
            }
        }
        if (mia) {
            p.texto("La máquina juega en los sitios libres", cx, y + 60, 32, SUAVE);
            boton(Orden.EMPEZAR, "Empezar", cx, 190 + margenAbajo, 560, 120, VERDE, 54);
        } else {
            p.texto("Esperando a que " + foto.nombres[0] + " empiece", cx, 190 + margenAbajo, 40, ORO, .7f + .3f * MathUtils.sin(reloj * 4), w - 60);
        }
        boton(Orden.INICIO, mia ? "Cerrar la mesa" : "Levantarse", cx, 62 + margenAbajo, 460, 92, AZUL, 42);
    }

    // ---- partida

    private void dibujarPartida() {
        float w = ancho(), h = alto(), cx = w / 2;
        vistaMesa.dibujar();
        boton(Orden.MENU, null, w - 58, h - margenArriba - 60, 84, 84, AZUL, 0);
        imagen(r.pausa, w - 58, h - margenArriba - 60, 60, Color.WHITE);
        if (foto.descubiertas) {
            float y = vistaMesa.cuentas();
            if (!foto.terminado) {
                boolean listo = foto.listos[foto.yo];
                if (listo) {
                    p.texto("Esperando a los demás", cx, y, 40, SUAVE);
                } else {
                    boton(Orden.LISTO, "Seguir", cx, y, 520, 104, VERDE, 50);
                }
            } else if (mesa != null) {
                boton(Orden.OTRO_COTO, "Otro coto", cx - 195, y, 370, 104, VERDE, 46);
                boton(Orden.INICIO, "Salir", cx + 195, y, 370, 104, AZUL, 46);
            } else {
                boton(Orden.INICIO, "Levantarse", cx, y, 520, 104, AZUL, 46);
            }
            return;
        }
        float ya = vistaMesa.yAvisos();
        boton(Orden.CONSEJO, null, 86, ya, 92, 92, NARANJA, 0);
        imagen(r.pista, 86, ya, 64, Color.WHITE);
        if (foto.reglas.senas) {
            boton(Orden.HACER_SENA, null, w - 86, ya, 92, 92, foto.senas[foto.yo] != 0 ? GRIS : AZUL, 0);
            imagen(r.sena, w - 86, ya, 68, Color.WHITE);
        }
        mandos(w, cx, margenAbajo);
        if (foto.pausada || invitado != null && invitado.estado() == Invitado.Estado.CONECTANDO) {
            p.panel(cx - 360, h / 2 - 70, 720, 140, TINTA, .92f);
            p.texto(foto.pausada ? foto.nombres[0] + " ha parado la partida" : "Volviendo a conectar...", cx, h / 2, 46, ORO, 1, 660);
        }
    }

    private void mandos(float w, float cx, float abajo) {
        float y1 = abajo + 202, y2 = abajo + 80;
        if (!foto.meToca()) {
            String s = "";
            if (foto.fase == Fase.DESCARTE) {
                s = "Los demás se descartan";
            } else if (foto.turno >= 0 && foto.turno != foto.yo) {
                s = "Le toca a " + foto.nombres[foto.turno];
            }
            if (!s.isEmpty()) {
                p.panel(cx - 290, y1 - 100, 580, 84, TINTA, .6f);
                p.texto(s, cx, y1 - 58, 38, SUAVE, 1, 540);
            }
            return;
        }
        float dos = (w - 60) / 2;
        if (foto.fase == Fase.MUS) {
            boton(Orden.HACER, 0, Accion.MUS, "Mus", 20 + dos / 2, y1 - 40, dos, 136, VERDE, 58);
            boton(Orden.HACER, 0, Accion.CORTAR, "No hay mus", w - 20 - dos / 2, y1 - 40, dos, 136, NARANJA, 52);
            return;
        }
        if (foto.fase == Fase.DESCARTE) {
            int n = Integer.bitCount(vistaMesa.elegidas);
            boton(Orden.HACER, 0, Accion.DESCARTAR, n == 0 ? "Toca las que quieras tirar" : n == 1 ? "Tirar una" : n == 4 ? "Tirar todas" : "Tirar " + n,
                cx, y1 - 40, w - 100, 130, n == 0 ? GRIS : VERDE, 50);
            return;
        }
        boolean contesta = foto.ultimoEnvite >= 0, puedeSubir = foto.puede(Accion.ENVIDAR);
        float ya = puedeSubir ? y1 : y1 - 50;
        if (contesta) {
            boton(Orden.HACER, 0, Accion.QUIERO, "Quiero", 20 + dos / 2, ya, dos, 110, VERDE, 52);
            boton(Orden.HACER, 0, Accion.NO_QUIERO, "No quiero", w - 20 - dos / 2, ya, dos, 110, AZUL, 52);
        } else {
            boton(Orden.HACER, 0, Accion.PASO, "Paso", cx, ya, w - 40, 110, AZUL, 54);
        }
        if (puedeSubir) {
            p.panel(20, y2 - 52, 290, 104, TINTA, .7f);
            boton(Orden.MENOS, "-", 66, y2, 92, 104, CLARO, 64);
            boton(Orden.MAS, "+", 264, y2, 92, 104, CLARO, 56);
            p.texto(String.valueOf(envite), 165, y2, 58, ORO);
            boton(Orden.HACER, 0, Accion.ENVIDAR, contesta ? envite + " más" : "Envidar " + envite, 463, y2, 286, 104, NARANJA, 46);
            boton(Orden.ORDAGO, seguro > 0 ? "¿Seguro?" : "Órdago", w - 20 - (w - 646) / 2, y2, w - 646, 104, ROJO, 48);
        }
    }

    private void dibujarMenu() {
        float w = ancho(), h = alto(), cx = w / 2, cy = h / 2;
        p.color(TINTA, .7f);
        p.batch.draw(r.blanco, 0, 0, w, h);
        p.normal();
        p.panel(cx - 340, cy - 380, 680, 760, PANEL, 1);
        p.texto(mesa != null ? "Pausa" : "La partida sigue", cx, cy + 290, 72, Color.WHITE, 1, 600);
        boton(Orden.CONTINUAR, "Continuar", cx, cy + 150, 520, 116, VERDE, 50);
        boton(Orden.SENAS, "Ver las señas", cx, cy + 5, 520, 104, AZUL, 44);
        boton(Orden.SONIDO, guardado.sonido ? "Sonido: sí" : "Sonido: no", cx, cy - 130, 520, 104, guardado.sonido ? AZUL : GRIS, 44);
        boton(Orden.INICIO, abierta != null ? "Cerrar la mesa" : invitado != null ? "Levantarse" : "Salir", cx, cy - 265, 520, 104, NARANJA, 44);
    }

    @Override
    public void dispose() {
        if (r != null) {
            dejarMesa();
            p.batch.dispose();
            r.dispose();
        }
    }

    // ---- para la prueba visual

    protected Pantalla pantalla() {
        return pantalla;
    }

    protected Foto foto() {
        return foto;
    }

    protected Mesa mesa() {
        return mesa;
    }

    protected ExtendViewport vista() {
        return vista;
    }

    protected VistaMesa vistaMesa() {
        return vistaMesa;
    }

    protected int mesasEncontradas() {
        return buscador == null ? 0 : buscador.mesas().size();
    }

    /** Centro de un botón que se ve ahora, o null. */
    protected Vector2 centro(Orden o, int dato, Accion a) {
        for (Boton b : botones) {
            if (b.orden == o && b.dato == dato && b.accion == a) {
                return new Vector2(b.x, b.y);
            }
        }
        return null;
    }
}
