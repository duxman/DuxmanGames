package com.duxman.celulas.vista;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.duxman.celulas.ia.Estratega;
import com.duxman.celulas.motor.Camino;
import com.duxman.celulas.motor.Geometria;
import com.duxman.celulas.motor.Gota;
import com.duxman.celulas.motor.Mapa;
import com.duxman.celulas.motor.Partida;
import com.duxman.celulas.motor.Potenciador;
import com.duxman.celulas.motor.Suceso;

/** Dibuja la partida y convierte los toques en células y cortes. */
public final class VistaPartida {
    /** Los mismos colores que en generar_celulas.py. */
    public static final Color[] COLORES = {Color.valueOf("8a96ac"), Color.valueOf("26d0be"), Color.valueOf("f04e68"),
        Color.valueOf("f7a62c"), Color.valueOf("a66ef6")};
    public static final Color[] COLOR_POTENCIADOR = {Color.valueOf("5fb4ff"), Color.valueOf("ffd04a"), Color.valueOf("9be8ff"),
        Color.valueOf("ff8a4c")};
    private static final Color TINTA = Color.valueOf("14122c"), HUECO_USADO = Color.valueOf("178f86");
    private static final Color BIEN = Color.valueOf("7dffb0"), MAL = Color.valueOf("ff5f74"), SUAVE = Color.valueOf("c9c6ea"), ORO = Color.valueOf("ffd04a");
    /** Radio del cuerpo dentro de su imagen. */
    private static final float RADIO_IMAGEN = .335f;
    private static final float GROSOR = .2f;

    private final Pincel p;
    private final Efectos efectos = new Efectos();
    private Partida partida;
    private Mapa mapa;
    private float x0, y0, u = 1;
    private float reloj;
    /** Tamaño de cada célula en pantalla, que sigue a su energía poco a poco, y golpe de las conquistas. */
    private float[] tamano, golpe;
    /** Huecos que tenía cada célula propia en el fotograma anterior, para celebrar los nuevos. */
    private int[] huecos;

    /** Célula de la que sale el camino que se está trazando, o -1, y el punto al que apunta el dedo. */
    public int desde = -1;
    public final Vector2 dedo = new Vector2();
    /** Célula sobre la que está el dedo, o -1. */
    public int hacia = -1;
    /** Potenciador que espera a que se toque una célula propia, o null. */
    public Potenciador eligiendo;
    /** Jugada que aconseja la IA, o null. */
    public Estratega.Jugada consejo;
    /** Enseña con una mano cómo se traza el primer camino. */
    public int guiaDe = -1, guiaA = -1;
    /** Camino que se invita a cortar, o null. */
    public Camino guiaCorte;

    public VistaPartida(Pincel p) {
        this.p = p;
    }

    public void empezar(Partida nueva) {
        partida = nueva;
        mapa = nueva.mapa;
        tamano = new float[mapa.n];
        golpe = new float[mapa.n];
        huecos = new int[mapa.n];
        eligiendo = null;
        efectos.limpiar();
        desde = hacia = guiaDe = guiaA = -1;
        consejo = null;
        guiaCorte = null;
    }

    public void situar(float x, float y, float unidad) {
        x0 = x;
        y0 = y;
        u = unidad;
    }

    public float px(float x) {
        return x0 + x * u;
    }

    public float py(float y) {
        return y0 + y * u;
    }

    /** Radio de una célula en unidades del mapa. */
    private float radio(int i) {
        float base = mapa.tope[i] <= Partida.PEQUENA ? .5f : mapa.tope[i] <= Partida.MEDIANA ? .62f : .75f;
        return base * tamano[i];
    }

    // ----------------------------------------------------------------- toques

    /** La célula que se toca en un punto de la pantalla, o -1. El margen es justo, para poder cortar cerca de ella. */
    public int celulaTocada(float x, float y) {
        int c = celulaEn(x, y);
        return c >= 0 && Math.hypot(x - px(mapa.x[c]), y - py(mapa.y[c])) <= Math.max(.62f, radio(c) + .06f) * u ? c : -1;
    }

    /** La célula a la que apunta el dedo al trazar un camino, con más margen, o -1. */
    public int celulaEn(float x, float y) {
        int cual = -1;
        float mejor = .95f;
        for (int i = 0; i < mapa.n; i++) {
            float d = (float) Math.hypot(x - px(mapa.x[i]), y - py(mapa.y[i])) / u;
            if (d < mejor) {
                mejor = d;
                cual = i;
            }
        }
        return cual;
    }

    /** Dónde empieza y acaba el dibujo de un camino, contando desde el centro de su célula. */
    private float inicio(Camino c) {
        return radio(c.de) * .85f;
    }

    private float recorrido(Camino c) {
        return c.largo - inicio(c) - radio(c.a) * .85f;
    }

    /** Punto de un camino, de 0 a su largo. */
    private Vector2 punto(Camino c, float s, Vector2 v) {
        float t = (inicio(c) + recorrido(c) * s / c.largo) / c.largo;
        return v.set(px(MathUtils.lerp(mapa.x[c.de], mapa.x[c.a], t)), py(MathUtils.lerp(mapa.y[c.de], mapa.y[c.a], t)));
    }

    /** Por dónde corta un trazo del dedo a un camino, de 0 a 1, o -1 si no lo toca. */
    public float corte(Camino c, float x1, float y1, float x2, float y2) {
        if (c.avance <= 0) {
            return -1;
        }
        punto(c, 0, a);
        punto(c, c.avance, b);
        return Geometria.cruce(a.x, a.y, b.x, b.y, x1, y1, x2, y2);
    }

    public Vector2 mitad(Camino c, Vector2 v) {
        return punto(c, c.avance / 2, v);
    }

    private final Vector2 a = new Vector2(), b = new Vector2();

    public void tajo(float x1, float y1, float x2, float y2) {
        efectos.tajo(x1, y1, x2, y2);
    }

    // ----------------------------------------------------------------- tiempo

    /** Enseña y hace sonar lo que ha pasado desde el fotograma anterior. */
    public void avanzar(float dt) {
        reloj += dt;
        efectos.avanzar(dt);
        for (Suceso s : partida.sucesos) {
            mostrar(s);
        }
        partida.sucesos.clear();
        for (int i = 0; i < mapa.n; i++) {
            float meta = .86f + .24f * partida.energia[i] / mapa.tope[i];
            tamano[i] += (meta - tamano[i]) * Math.min(1, 6 * dt);
            golpe[i] = Math.max(0, golpe[i] - 2.2f * dt);
            int h = partida.dueno[i] == Partida.PERSONA ? partida.huecos(i) : 0;
            if (h > huecos[i] && huecos[i] > 0) {
                efectos.texto("+1 camino", px(mapa.x[i]), py(mapa.y[i]) + u * .85f, 36, ORO);
                p.r.sonar("hueco", .6f, 1);
            }
            huecos[i] = h;
        }
        for (Camino c : partida.caminos) {
            if (c.choca && MathUtils.randomBoolean(12 * dt)) {
                punto(c, c.avance, a);
                efectos.salpicar(a.x, a.y, COLORES[partida.dueno[c.de]], 1, 160);
            } else if (c.conectado && partida.dueno[c.a] != partida.dueno[c.de] && MathUtils.randomBoolean(5 * dt)) {
                punto(c, c.largo, a);
                efectos.salpicar(a.x, a.y, COLORES[partida.dueno[c.de]], 1, 110);
            }
        }
    }

    private void mostrar(Suceso s) {
        float x = px(mapa.x[s.celula]), y = py(mapa.y[s.celula]);
        boolean mio = s.dueno == Partida.PERSONA;
        Color c = COLORES[s.dueno];
        switch (s.tipo) {
            case ABRE:
                if (mio) {
                    p.r.sonar("abrir", .6f, 1);
                }
                break;
            case CONECTA:
                golpe[s.celula] = Math.max(golpe[s.celula], .35f);
                if (mio) {
                    p.r.sonar("conectar", .6f, 1);
                }
                break;
            case CORTA:
                if (mio) {
                    p.r.sonar("cortar", .7f, 1);
                }
                break;
            case LLEGA:
                boolean refuerzo = s.antes == s.dueno;
                golpe[s.celula] = Math.max(golpe[s.celula], .5f);
                efectos.salpicar(x, y, c, refuerzo ? 5 : 12, refuerzo ? 180 : 330);
                if (mio || s.antes == Partida.PERSONA) {
                    p.r.sonar(refuerzo ? "llegar" : "impacto", .6f, 1);
                    if (mio && s.energia >= 1) {
                        efectos.texto((refuerzo ? "+" : "-") + Math.round(s.energia * (refuerzo ? 1 : partida.dano())), x, y + u * .8f, 40, refuerzo ? BIEN : Color.WHITE);
                    }
                }
                break;
            case CONQUISTA:
                golpe[s.celula] = 1;
                efectos.onda(x, y, u * 3.2f, c, .6f);
                efectos.salpicar(x, y, COLORES[s.antes], 16, 420);
                efectos.salpicar(x, y, c, 14, 340);
                if (mio) {
                    p.r.sonar("conquistar", .7f, 1);
                } else if (s.antes == Partida.PERSONA) {
                    p.r.sonar("perdida", .7f, 1);
                }
                break;
            case CAPSULA:
                Potenciador q = Potenciador.values()[s.antes];
                if (mio) {
                    efectos.texto("+1 " + q.nombre, x, y + u, 46, COLOR_POTENCIADOR[s.antes]);
                    efectos.onda(x, y, u * 4, COLOR_POTENCIADOR[s.antes], .8f);
                    p.r.sonar("potenciador", .8f, 1);
                }
                break;
            case SIN_ENERGIA:
                if (mio) {
                    efectos.texto("Sin energía", x, y + u * .8f, 34, MAL);
                    p.r.sonar("error", .6f, 1);
                }
                break;
            default:
                break;
        }
    }

    // ----------------------------------------------------------------- dibujo

    public void dibujar() {
        for (float[] m : mapa.barreras) {
            barrera(m);
        }
        for (int i = 0; i < partida.caminos.size(); i++) {
            camino(partida.caminos.get(i));
        }
        if (desde >= 0) {
            trazo();
        }
        for (Gota g : partida.gotas) {
            float tam = u * (.26f + .05f * (float) Math.sqrt(g.energia));
            p.luz(true);
            p.color(COLORES[g.dueno], .8f);
            p.centrado(p.r.resplandor, px(g.x), py(g.y), tam * 2.6f);
            p.luz(false);
            p.color(COLORES[g.dueno], 1);
            p.centrado(p.r.bola, px(g.x), py(g.y), tam * (1 + .08f * MathUtils.sin(reloj * 20)));
        }
        p.normal();
        for (int i = 0; i < mapa.n; i++) {
            celula(i);
        }
        for (int i = 0; i < mapa.n; i++) {
            avisos(i);
        }
        if (consejo != null) {
            aconsejar();
        }
        efectos.dibujar(p);
        efectos.dibujarTextos(p);
        guia();
    }

    private void barrera(float[] m) {
        float l = (float) Math.hypot(m[2] - m[0], m[3] - m[1]);
        int n = Math.max(2, Math.round(l / .34f));
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n, tam = u * (.5f + .1f * MathUtils.sin(i * 2.3f));
            p.girado(p.r.muro, px(MathUtils.lerp(m[0], m[2], t)), py(MathUtils.lerp(m[1], m[3], t)), tam, tam, i * 67);
        }
    }

    private void linea(float x1, float y1, float x2, float y2, float grueso) {
        p.girado(p.r.tubo, (x1 + x2) / 2, (y1 + y2) / 2, (float) Math.hypot(x2 - x1, y2 - y1), grueso,
            MathUtils.atan2(y2 - y1, x2 - x1) * MathUtils.radiansToDegrees);
    }

    private final Color tinte = new Color();

    private void camino(Camino c) {
        boolean furia = partida.furia() > 0 && partida.dueno[c.de] == Partida.PERSONA, helado = partida.congelada(c.de);
        Color color = furia ? COLOR_POTENCIADOR[Potenciador.FURIA.ordinal()] : helado ? COLOR_POTENCIADOR[Potenciador.HIELO.ordinal()]
            : COLORES[partida.dueno[c.de]];
        boolean parado = partida.parado(c);
        float grueso = u * GROSOR * (parado ? .7f : 1 + .06f * MathUtils.sin(reloj * 6 + c.de));
        punto(c, 0, a);
        punto(c, c.avance, b);
        p.color(Color.BLACK, .35f);
        linea(a.x, a.y - 5, b.x, b.y - 5, grueso * 1.25f);
        p.color(tinte.set(color).lerp(Color.BLACK, .3f), parado ? .6f : 1);
        linea(a.x, a.y, b.x, b.y, grueso);
        if (!parado && !helado) {
            // Bolitas de energía que corren hacia el destino.
            p.color(tinte.set(color).lerp(Color.WHITE, .55f), 1);
            Vector2 v = c.choca || !c.conectado ? b : null;
            for (float s = reloj * (furia ? 4 : 1.9f) % .62f; s < c.avance; s += .62f) {
                Vector2 q = punto(c, s, a);
                p.centrado(p.r.bola, q.x, q.y, grueso * .82f);
            }
            if (v != null) {
                p.color(color, 1);
                p.centrado(p.r.bola, v.x, v.y, grueso * 1.9f);
            }
        }
        p.normal();
    }

    private void celula(int i) {
        int d = partida.dueno[i];
        float x = px(mapa.x[i]), y = py(mapa.y[i]), r = radio(i) * u;
        float g = golpe[i], late = 1 + .16f * g * MathUtils.sin(g * 14) + .015f * MathUtils.sin(reloj * 2.2f + i * 1.7f);
        float tam = r / RADIO_IMAGEN * late;
        if (d != Partida.NADIE) {
            p.luz(true);
            p.color(COLORES[d], .32f + .4f * g);
            p.centrado(p.r.resplandor, x, y, r * 4.6f);
            p.luz(false);
        }
        p.color(Color.BLACK, .3f);
        p.centrado(p.r.bola, x, y - r * .18f, r * 2.1f);
        p.normal();
        // La membrana se estira un poco, como si fuera blanda.
        float blando = .03f * MathUtils.sin(reloj * 1.8f + i * 2.1f);
        p.girado(p.r.bordes[d], x, y, tam, tam, reloj * (d == 2 ? 26 : 12) + i * 40);
        p.girado(p.r.cuerpos[d], x, y, tam * (1 + blando), tam * (1 - blando), 0);
        if (partida.atacada[i] > 0 && d == Partida.PERSONA) {
            p.color(MAL, .5f + .5f * MathUtils.sin(reloj * 12));
            p.centrado(p.r.aro, x, y, r * 2.35f);
        }
        if (i == desde || i == hacia && desde >= 0) {
            p.color(i == desde ? Color.WHITE : partida.pega(Partida.PERSONA, desde, i) == Partida.Pega.NINGUNA ? BIEN : MAL, 1);
            p.centrado(p.r.aro, x, y, r * (2.5f + .12f * MathUtils.sin(reloj * 9)));
        }
        p.normal();
        p.texto(String.valueOf(Math.max(1, Math.round(partida.energia[i]))), x, y, r * .76f, Color.WHITE, 1, r * 1.15f);
        if (partida.congelada(i)) {
            p.color(COLOR_POTENCIADOR[Potenciador.HIELO.ordinal()], .75f);
            p.centrado(p.r.burbuja, x, y, r * 2.5f);
            p.normal();
        }
        if (partida.escudo[i] > 0) {
            // Parpadea cuando se acaba.
            p.color(COLOR_POTENCIADOR[0], partida.escudo[i] < 2.5f ? .5f + .5f * MathUtils.sin(reloj * 14) : 1);
            p.centrado(p.r.burbuja, x, y, r * 3);
            p.centrado(p.r.aro, x, y, r * 3);
            p.normal();
        }
    }

    /** Lo que se dibuja encima de todas las células: huecos, avisos de ataque y cápsulas. */
    private void avisos(int i) {
        float x = px(mapa.x[i]), y = py(mapa.y[i]), r = radio(i) * u;
        Potenciador q = partida.capsulas[i];
        if (q != null) {
            ficha(p.r.potenciadores[q.ordinal()], COLOR_POTENCIADOR[q.ordinal()], x + r * .85f, y + r * .85f, u * (.52f + .03f * MathUtils.sin(reloj * 4)));
        }
        if (partida.dueno[i] != Partida.PERSONA) {
            return;
        }
        huecos(i, x, y - r * 1.02f - u * .1f);
        if (sinRespuesta(i)) {
            ficha(p.r.contra, MAL, x + r * .95f, y + r * .95f, u * (.62f + .08f * MathUtils.sin(reloj * 11)));
        }
        if (eligiendo != null) {
            p.color(COLOR_POTENCIADOR[eligiendo.ordinal()], .7f + .3f * MathUtils.sin(reloj * 8));
            p.centrado(p.r.aro, x, y, r * 2.8f);
            p.normal();
        }
        if (i == desde) {
            int libres = partida.huecos(i) - partida.usados(i);
            String s = libres > 1 ? libres + " caminos libres" : libres == 1 ? "1 camino libre"
                : partida.huecos(i) >= partida.maxHuecos(i) ? "Corta uno para abrir otro"
                : "Otro camino con " + Math.round(partida.huecos(i) == 1 ? Partida.PARA_DOS : Partida.PARA_TRES);
            float an = p.ancho(s, 32) + 40, sx = MathUtils.clamp(x, px(0) + an / 2 + 6, px(Mapa.ANCHO) - an / 2 - 6);
            p.panel(sx - an / 2, y + r * 1.45f, an, 50, TINTA, .9f);
            p.texto(s, sx, y + r * 1.45f + 25, 32, libres > 0 ? ORO : Color.WHITE);
        }
    }

    /** Si a una célula propia la atacan por un camino que aún no ha devuelto. */
    public boolean sinRespuesta(int i) {
        for (int k = 0; k < partida.caminos.size(); k++) {
            Camino c = partida.caminos.get(k);
            if (c.a == i && partida.dueno[i] == Partida.PERSONA && partida.sinRespuesta(c)) {
                return true;
            }
        }
        return false;
    }

    /** Disco de color con un icono dentro. */
    private void ficha(com.badlogic.gdx.graphics.g2d.TextureRegion icono, Color c, float x, float y, float tam) {
        p.color(TINTA, .95f);
        p.centrado(p.r.bola, x, y, tam * 1.16f);
        p.color(c, 1);
        p.centrado(p.r.bola, x, y, tam);
        p.color(TINTA, 1);
        p.centrado(icono, x, y, tam * .74f);
        p.normal();
    }

    /** Un hueco por camino: dorado si está libre, relleno de su color si se usa y en gris si aún no lo ha ganado. */
    private void huecos(int i, float x, float y) {
        int max = partida.maxHuecos(i), hay = partida.huecos(i), usa = partida.usados(i);
        float paso = u * .37f, alto = u * .44f, an = paso * max + u * .12f;
        p.panel(x - an / 2, y - alto / 2, an, alto, TINTA, .95f);
        for (int k = 0; k < max; k++) {
            float cx = x + (k - (max - 1) / 2f) * paso;
            if (k < hay) {
                boolean libre = k >= usa;
                p.color(libre ? ORO : HUECO_USADO, 1);
                p.centrado(p.r.bola, cx, y, u * (libre ? .33f + .025f * MathUtils.sin(reloj * 5) : .24f));
            } else {
                p.color(SUAVE, .5f);
                p.centrado(p.r.bola, cx, y, u * .24f);
                p.color(TINTA, 1);
                p.centrado(p.r.bola, cx, y, u * .17f);
            }
        }
        p.normal();
    }

    /** El camino que se está trazando con el dedo. Se pone rojo a partir de donde no llega la energía. */
    private void trazo() {
        float ax = px(mapa.x[desde]), ay = py(mapa.y[desde]), bx = dedo.x, by = dedo.y;
        boolean bien = true;
        if (hacia >= 0 && hacia != desde) {
            bx = px(mapa.x[hacia]);
            by = py(mapa.y[hacia]);
            Partida.Pega pega = partida.pega(Partida.PERSONA, desde, hacia);
            bien = pega == Partida.Pega.NINGUNA || pega == Partida.Pega.SIN_ENERGIA;
        }
        float l = (float) Math.hypot(bx - ax, by - ay);
        if (l < 1) {
            return;
        }
        float llega = MathUtils.clamp((partida.energia[desde] - 2) / Partida.COSTE * u / l, 0, 1);
        int n = Math.max(1, (int) (l / 26));
        for (int i = 0; i <= n; i++) {
            float t = (i + reloj * 3 % 1) / n;
            if (t > 1) {
                break;
            }
            p.color(bien && t <= llega ? BIEN : MAL, .95f);
            p.centrado(p.r.bola, ax + (bx - ax) * t, ay + (by - ay) * t, 15);
        }
        p.normal();
    }

    private void aconsejar() {
        float ax = px(mapa.x[consejo.de]), ay = py(mapa.y[consejo.de]), bx = px(mapa.x[consejo.a]), by = py(mapa.y[consejo.a]);
        float late = .65f + .35f * MathUtils.sin(reloj * 7);
        if (consejo.abre()) {
            for (int i = 0; i < 9; i++) {
                float t = (i + reloj * 1.6f % 1) / 9;
                p.color(ORO, late);
                p.centrado(p.r.bola, MathUtils.lerp(ax, bx, t), MathUtils.lerp(ay, by, t), 24);
            }
        } else {
            Camino c = partida.camino(consejo.de, consejo.a);
            if (c != null) {
                marcaCorte(c, consejo.corte, late);
            }
        }
        p.color(ORO, late);
        p.centrado(p.r.aro, ax, ay, radio(consejo.de) * u * 2.6f);
        p.centrado(p.r.aro, bx, by, radio(consejo.a) * u * 2.6f);
        p.normal();
    }

    private void marcaCorte(Camino c, float donde, float alfa) {
        float grados = MathUtils.atan2(mapa.y[c.a] - mapa.y[c.de], mapa.x[c.a] - mapa.x[c.de]) * MathUtils.radiansToDegrees;
        punto(c, c.avance * MathUtils.clamp(donde, .12f, .88f), a);
        p.color(ORO, alfa);
        p.girado(p.r.blanco, a.x, a.y, 12, u * .95f, grados);
        p.normal();
    }

    /** Una mano que repite el gesto que hay que hacer. */
    private void guia() {
        float t = reloj % 2.2f / 1.5f;
        if (t > 1 || desde >= 0) {
            return;
        }
        float s = t * t * (3 - 2 * t), x, y;
        if (guiaDe >= 0) {
            x = MathUtils.lerp(px(mapa.x[guiaDe]), px(mapa.x[guiaA]), s);
            y = MathUtils.lerp(py(mapa.y[guiaDe]), py(mapa.y[guiaA]), s);
        } else if (guiaCorte != null && partida.caminos.contains(guiaCorte)) {
            marcaCorte(guiaCorte, .15f, 1);
            punto(guiaCorte, guiaCorte.avance * .15f, a);
            float dx = -(mapa.y[guiaCorte.a] - mapa.y[guiaCorte.de]) / guiaCorte.largo, dy = (mapa.x[guiaCorte.a] - mapa.x[guiaCorte.de]) / guiaCorte.largo;
            x = a.x + dx * u * (s * 2 - 1);
            y = a.y + dy * u * (s * 2 - 1);
        } else {
            return;
        }
        p.color(Color.WHITE, Math.min(1, (1 - t) * 6));
        // La punta del dedo está arriba a la izquierda de la imagen.
        p.batch.draw(p.r.dedo, x - 47, y - 112, 128, 128);
        p.normal();
    }
}
