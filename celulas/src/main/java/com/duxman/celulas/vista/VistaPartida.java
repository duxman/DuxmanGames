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
import com.duxman.celulas.motor.Suceso;

/** Dibuja la partida y convierte los toques en células y cortes. */
public final class VistaPartida {
    /** Los mismos colores que en generar_celulas.py. */
    public static final Color[] COLORES = {Color.valueOf("8a96ac"), Color.valueOf("26d0be"), Color.valueOf("f04e68"),
        Color.valueOf("f7a62c"), Color.valueOf("a66ef6")};
    private static final Color BIEN = Color.valueOf("7dffb0"), MAL = Color.valueOf("ff5f74"), ORO = Color.valueOf("ffd04a");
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

    /** Célula de la que sale el camino que se está trazando, o -1, y el punto al que apunta el dedo. */
    public int desde = -1;
    public final Vector2 dedo = new Vector2();
    /** Célula sobre la que está el dedo, o -1. */
    public int hacia = -1;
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
        Color color = COLORES[partida.dueno[c.de]];
        boolean parado = partida.parado(c);
        float grueso = u * GROSOR * (parado ? .7f : 1 + .06f * MathUtils.sin(reloj * 6 + c.de));
        punto(c, 0, a);
        punto(c, c.avance, b);
        p.color(Color.BLACK, .35f);
        linea(a.x, a.y - 5, b.x, b.y - 5, grueso * 1.25f);
        p.color(tinte.set(color).lerp(Color.BLACK, .3f), parado ? .6f : 1);
        linea(a.x, a.y, b.x, b.y, grueso);
        if (!parado) {
            // Bolitas de energía que corren hacia el destino.
            p.color(tinte.set(color).lerp(Color.WHITE, .55f), 1);
            Vector2 v = c.choca || !c.conectado ? b : null;
            for (float s = reloj * 1.9f % .62f; s < c.avance; s += .62f) {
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
        p.texto(String.valueOf(Math.max(1, Math.round(partida.energia[i]))), x, y, r * .72f, Color.WHITE, 1, r * 1.15f);
        if (d == Partida.PERSONA) {
            // Un punto por cada camino que puede tener: lleno si está libre, hueco si ya se usa.
            int hay = Math.max(Partida.maxCaminos(partida.energia[i]), partida.salen(i)), usa = partida.salen(i);
            for (int k = 0; k < hay; k++) {
                float cx = x + (k - (hay - 1) / 2f) * r * .32f, cy = y - r * .42f;
                p.color(k < hay - usa ? ORO : Color.WHITE, k < hay - usa ? 1 : .3f);
                p.centrado(p.r.bola, cx, cy, r * .26f);
            }
            p.normal();
        }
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
