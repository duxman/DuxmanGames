package com.duxman.celulas.vista;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Salpicaduras, ondas, textos que flotan y la estela del dedo al cortar. */
final class Efectos {
    private static final int MAXIMO = 260;

    private static final class Mota {
        float x, y, vx, vy, vida, total, tam;
        Color color;
    }

    private static final class Onda {
        float x, y, tam, vida, total;
        Color color;
    }

    private static final class Texto {
        String s;
        float x, y, tam, vida;
        Color color;
    }

    private static final class Tajo {
        float x1, y1, x2, y2, vida;
    }

    private static final float DURA_TEXTO = 1.1f, DURA_TAJO = .22f;

    private final List<Mota> motas = new ArrayList<Mota>();
    private final List<Onda> ondas = new ArrayList<Onda>();
    private final List<Texto> textos = new ArrayList<Texto>();
    private final List<Tajo> tajos = new ArrayList<Tajo>();

    void limpiar() {
        motas.clear();
        ondas.clear();
        textos.clear();
        tajos.clear();
    }

    void salpicar(float x, float y, Color color, int cuantas, float fuerza) {
        for (int i = 0; i < cuantas && motas.size() < MAXIMO; i++) {
            Mota m = new Mota();
            float g = MathUtils.random(MathUtils.PI2), v = fuerza * MathUtils.random(.3f, 1f);
            m.x = x;
            m.y = y;
            m.vx = MathUtils.cos(g) * v;
            m.vy = MathUtils.sin(g) * v;
            m.tam = MathUtils.random(7f, 20f);
            m.total = MathUtils.random(.35f, .8f);
            m.color = color;
            motas.add(m);
        }
    }

    void onda(float x, float y, float tam, Color color, float dura) {
        Onda o = new Onda();
        o.x = x;
        o.y = y;
        o.tam = tam;
        o.total = dura;
        o.color = color;
        ondas.add(o);
    }

    void texto(String s, float x, float y, float tam, Color color) {
        Texto t = new Texto();
        t.s = s;
        t.x = x;
        t.y = y;
        t.tam = tam;
        t.color = color;
        textos.add(t);
    }

    void tajo(float x1, float y1, float x2, float y2) {
        Tajo t = new Tajo();
        t.x1 = x1;
        t.y1 = y1;
        t.x2 = x2;
        t.y2 = y2;
        tajos.add(t);
    }

    void avanzar(float dt) {
        float freno = Math.max(0, 1 - 3.5f * dt);
        for (Iterator<Mota> it = motas.iterator(); it.hasNext(); ) {
            Mota m = it.next();
            m.vida += dt;
            m.x += m.vx * dt;
            m.y += m.vy * dt;
            m.vx *= freno;
            m.vy *= freno;
            if (m.vida >= m.total) {
                it.remove();
            }
        }
        for (Iterator<Onda> it = ondas.iterator(); it.hasNext(); ) {
            Onda o = it.next();
            o.vida += dt;
            if (o.vida >= o.total) {
                it.remove();
            }
        }
        for (Iterator<Texto> it = textos.iterator(); it.hasNext(); ) {
            Texto t = it.next();
            t.vida += dt;
            if (t.vida >= DURA_TEXTO) {
                it.remove();
            }
        }
        for (Iterator<Tajo> it = tajos.iterator(); it.hasNext(); ) {
            Tajo t = it.next();
            t.vida += dt;
            if (t.vida >= DURA_TAJO) {
                it.remove();
            }
        }
    }

    void dibujar(Pincel p) {
        for (Onda o : ondas) {
            float k = o.vida / o.total;
            p.color(o.color, (1 - k) * .9f);
            p.centrado(p.r.aro, o.x, o.y, o.tam * (.5f + .7f * k));
        }
        for (Mota m : motas) {
            p.color(m.color, Math.min(1, (1 - m.vida / m.total) * 2));
            p.centrado(p.r.bola, m.x, m.y, m.tam);
        }
        for (Tajo t : tajos) {
            float k = 1 - t.vida / DURA_TAJO;
            float l = (float) Math.hypot(t.x2 - t.x1, t.y2 - t.y1);
            p.color(Color.WHITE, k * .9f);
            p.girado(p.r.blanco, (t.x1 + t.x2) / 2, (t.y1 + t.y2) / 2, l + 6, 9 * k,
                MathUtils.atan2(t.y2 - t.y1, t.x2 - t.x1) * MathUtils.radiansToDegrees);
        }
        p.normal();
    }

    void dibujarTextos(Pincel p) {
        for (Texto t : textos) {
            float k = t.vida / DURA_TEXTO, alfa = Math.min(1, (1 - k) * 2.5f), y = t.y + 60 * k;
            p.texto(t.s, t.x + 2, y - 3, t.tam, Color.BLACK, alfa * .7f, 600);
            p.texto(t.s, t.x, y, t.tam, t.color, alfa, 600);
        }
    }
}
