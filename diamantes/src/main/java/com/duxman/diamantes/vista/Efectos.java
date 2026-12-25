package com.duxman.diamantes.vista;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Fragmentos, rayos, destellos y textos que flotan sobre el tablero. */
final class Efectos {
    private static final int MAX_FRAGMENTOS = 260;

    private static final class Fragmento {
        float x, y, vx, vy, giro, vgiro, vida, total, tam;
        Color color;
    }

    /** Línea de luz entre dos puntos. */
    private static final class Rayo {
        float x, y, largo, ancho, grados, vida, total;
        boolean crece;
        Color color;
    }

    private static final class Destello {
        float x, y, tam, vida, total;
        Color color;
    }

    private static final class Texto {
        String s;
        float x, y, tam, vida, total;
        Color color;
    }

    private final List<Fragmento> fragmentos = new ArrayList<Fragmento>();
    private final List<Rayo> rayos = new ArrayList<Rayo>();
    private final List<Destello> destellos = new ArrayList<Destello>();
    private final List<Texto> textos = new ArrayList<Texto>();
    private float temblor;

    void limpiar() {
        fragmentos.clear();
        rayos.clear();
        destellos.clear();
        textos.clear();
        temblor = 0;
    }

    void romper(float x, float y, Color color, int cuantos) {
        for (int i = 0; i < cuantos && fragmentos.size() < MAX_FRAGMENTOS; i++) {
            Fragmento f = new Fragmento();
            float ang = MathUtils.random(MathUtils.PI2);
            float v = MathUtils.random(120f, 520f);
            f.x = x;
            f.y = y;
            f.vx = MathUtils.cos(ang) * v;
            f.vy = MathUtils.sin(ang) * v + 160;
            f.giro = MathUtils.random(360f);
            f.vgiro = MathUtils.random(-500f, 500f);
            f.tam = MathUtils.random(14f, 32f);
            f.total = MathUtils.random(.4f, .8f);
            f.color = color;
            fragmentos.add(f);
        }
        destello(x, y, 190, color, .3f);
    }

    void destello(float x, float y, float tam, Color color, float dura) {
        Destello d = new Destello();
        d.x = x;
        d.y = y;
        d.tam = tam;
        d.total = dura;
        d.color = color;
        destellos.add(d);
    }

    /** Haz centrado en (x, y) que se abre hasta {@code largo}. */
    void haz(float x, float y, float largo, float ancho, float grados, Color color) {
        Rayo r = new Rayo();
        r.x = x;
        r.y = y;
        r.largo = largo;
        r.ancho = ancho;
        r.grados = grados;
        r.total = .45f;
        r.crece = true;
        r.color = color;
        rayos.add(r);
    }

    void unir(float x1, float y1, float x2, float y2, Color color) {
        Rayo r = new Rayo();
        r.x = (x1 + x2) / 2;
        r.y = (y1 + y2) / 2;
        r.largo = (float) Math.hypot(x2 - x1, y2 - y1);
        r.ancho = 34;
        r.grados = MathUtils.atan2(y2 - y1, x2 - x1) * MathUtils.radiansToDegrees;
        r.total = .4f;
        r.color = color;
        rayos.add(r);
    }

    void texto(String s, float x, float y, float tam, Color color, float dura) {
        Texto t = new Texto();
        t.s = s;
        t.x = x;
        t.y = y;
        t.tam = tam;
        t.total = dura;
        t.color = color;
        textos.add(t);
    }

    void temblar(float fuerza) {
        temblor = Math.max(temblor, fuerza);
    }

    float desvio() {
        return temblor < .5f ? 0 : MathUtils.random(-temblor, temblor);
    }

    void avanzar(float dt) {
        temblor *= Math.max(0, 1 - 9 * dt);
        for (Iterator<Fragmento> it = fragmentos.iterator(); it.hasNext(); ) {
            Fragmento f = it.next();
            f.vida += dt;
            f.vy -= 1500 * dt;
            f.x += f.vx * dt;
            f.y += f.vy * dt;
            f.giro += f.vgiro * dt;
            if (f.vida >= f.total) {
                it.remove();
            }
        }
        for (Iterator<Rayo> it = rayos.iterator(); it.hasNext(); ) {
            Rayo r = it.next();
            r.vida += dt;
            if (r.vida >= r.total) {
                it.remove();
            }
        }
        for (Iterator<Destello> it = destellos.iterator(); it.hasNext(); ) {
            Destello d = it.next();
            d.vida += dt;
            if (d.vida >= d.total) {
                it.remove();
            }
        }
        for (Iterator<Texto> it = textos.iterator(); it.hasNext(); ) {
            Texto t = it.next();
            t.vida += dt;
            if (t.vida >= t.total) {
                it.remove();
            }
        }
    }

    void dibujar(Pincel p) {
        p.luz(true);
        for (Destello d : destellos) {
            float k = d.vida / d.total;
            p.color(d.color, (1 - k) * .8f);
            p.centrado(p.r.resplandor, d.x, d.y, d.tam * (.6f + .8f * k));
        }
        for (Rayo r : rayos) {
            float k = r.vida / r.total;
            float abre = r.crece ? Math.min(1, k * 3.2f) : 1;
            float alfa = 1 - k * k;
            p.color(r.color, alfa);
            p.girado(p.r.rayo, r.x, r.y, r.largo * abre, r.ancho * (1.25f - .6f * k), r.grados);
            p.color(Color.WHITE, alfa);
            p.girado(p.r.rayo, r.x, r.y, r.largo * abre, r.ancho * .4f * (1 - .5f * k), r.grados);
        }
        p.luz(false);
        for (Fragmento f : fragmentos) {
            p.color(f.color, Math.min(1, (1 - f.vida / f.total) * 2));
            p.girado(p.r.fragmento, f.x, f.y, f.tam, f.tam, f.giro);
        }
        p.normal();
    }

    void dibujarTextos(Pincel p) {
        for (Texto t : textos) {
            float k = t.vida / t.total;
            float entra = Math.min(1, t.vida * 9);
            float alfa = Math.min(1, (1 - k) * 2.5f);
            float tam = t.tam * (.5f + .5f * entra);
            float y = t.y + 70 * k;
            p.texto(t.s, t.x + 3, y - 4, tam, Color.BLACK, alfa * .6f, 1000);
            p.texto(t.s, t.x, y, tam, t.color, alfa, 1000);
        }
    }
}
