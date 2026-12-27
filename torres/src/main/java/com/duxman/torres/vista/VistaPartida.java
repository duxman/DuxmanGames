package com.duxman.torres.vista;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.duxman.torres.motor.Enemigo;
import com.duxman.torres.motor.Mapa;
import com.duxman.torres.motor.Partida;
import com.duxman.torres.motor.Proyectil;
import com.duxman.torres.motor.Suceso;
import com.duxman.torres.motor.TipoEnemigo;
import com.duxman.torres.motor.TipoTorre;
import com.duxman.torres.motor.Torre;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Dibuja el mapa y lo que pasa en él. No decide nada del juego. */
public final class VistaPartida {
    private static final Color ORO = Color.valueOf("ffd84a");
    private static final Color FRIO = Color.valueOf("8fd4ff");
    /** Tinte de los enemigos frenados. Es claro para que se siga viendo quién es. */
    private static final Color HELADO = Color.valueOf("a8dcff");
    private static final Color ROJO = Color.valueOf("ff5a6a");
    private static final Color FUEGO = Color.valueOf("ffab4a");
    private static final Color VERDE = Color.valueOf("7dffb8");
    private static final Color MORADO = Color.valueOf("c79bff");
    private static final Color VIDA_BIEN = Color.valueOf("5fe07a");
    private static final Color OSCURO = Color.valueOf("1c1830");
    private static final Color[] MUERTE = {
        Color.valueOf("9be06a"), Color.valueOf("ffc065"), Color.valueOf("a9b4d6"), Color.valueOf("bb84ff"),
        Color.valueOf("ff7186"), Color.valueOf("7fe6c4"), Color.valueOf("ff6d84")
    };

    private final Pincel p;
    private final Recursos r;
    private final Efectos efectos = new Efectos();
    private final List<Enemigo> orden = new ArrayList<Enemigo>();
    private Partida partida;
    private Ambiente ambiente = Ambiente.PRADERA;
    private TextureRegion[] obstaculos;
    private float acumulado, reloj;
    private float golpeBase;
    /** Tamaño de una casilla y esquina inferior izquierda del mapa, en unidades de pantalla. */
    private float celda = 100, ox, oy;

    // Lo que está señalado, lo pone la pantalla.
    public Torre elegida;
    public TipoTorre fantasma;
    public int fantasmaC = -1, fantasmaF = -1;
    public boolean marcarLibres;
    /** Casilla que recomienda la IA o que se ha tocado para construir. */
    public int marcaC = -1, marcaF = -1;

    public VistaPartida(Pincel p) {
        this.p = p;
        r = p.r;
    }

    public void empezar(Partida nueva) {
        partida = nueva;
        partida.conSucesos = true;
        ambiente = Ambiente.de(partida.fase.numero);
        obstaculos = new TextureRegion[ambiente.obstaculos.length];
        for (int i = 0; i < obstaculos.length; i++) {
            obstaculos[i] = r.region(ambiente.obstaculos[i]);
        }
        efectos.limpiar();
        acumulado = 0;
        elegida = null;
        fantasma = null;
        marcarLibres = false;
        marcaC = marcaF = -1;
    }

    public void situar(float x, float y, float celda) {
        ox = x;
        oy = y;
        this.celda = celda;
    }

    public float px(float c) {
        return ox + c * celda;
    }

    public float py(float f) {
        return oy + f * celda;
    }

    public int columna(float x) {
        return MathUtils.floor((x - ox) / celda);
    }

    public int fila(float y) {
        return MathUtils.floor((y - oy) / celda);
    }

    public Ambiente ambiente() {
        return ambiente;
    }

    // --------------------------------------------------------------- tiempo

    /** @param velocidad cuántas veces más deprisa de lo normal va el juego */
    public void avanzar(float dt, int velocidad) {
        reloj += dt;
        golpeBase = Math.max(0, golpeBase - dt * 3);
        acumulado += dt * velocidad;
        while (acumulado >= Partida.PASO) {
            acumulado -= Partida.PASO;
            partida.avanzar();
        }
        for (int i = 0; i < partida.sucesos.size(); i++) {
            mostrar(partida.sucesos.get(i));
        }
        partida.sucesos.clear();
        efectos.avanzar(dt * (1 + (velocidad - 1) * .5f));
    }

    private void mostrar(Suceso s) {
        float x = px(s.x), y = py(s.y);
        float tono = MathUtils.random(.93f, 1.07f);
        switch (s.tipo) {
            case DISPARO:
                if (s.torre == TipoTorre.CANON) {
                    float g = MathUtils.atan2(s.y2 - s.y, s.x2 - s.x);
                    efectos.destello(x + MathUtils.cos(g) * celda * .5f, y + MathUtils.sin(g) * celda * .5f, celda * .7f, FUEGO, .16f);
                    r.sonar("canon", .45f, tono);
                } else if (s.torre == TipoTorre.BALLESTA) {
                    r.sonar("ballesta", .4f, tono);
                }
                break;
            case IMPACTO:
                efectos.destello(x, y, celda * .45f, Color.WHITE, .12f);
                break;
            case EXPLOSION:
                efectos.destello(x, y, celda * 2.1f, FUEGO, .3f);
                efectos.romper(x, y, FUEGO, 7);
                r.sonar("explosion", .4f, tono);
                break;
            case HIELO:
                efectos.destello(x, y, celda * 1.7f, FRIO, .35f);
                efectos.romper(x, y, FRIO, 4);
                r.sonar("hielo", .35f, tono);
                break;
            case RAYO:
                efectos.unir(x, y, px(s.x2), py(s.y2), MORADO);
                efectos.destello(px(s.x2), py(s.y2), celda * .8f, MORADO, .2f);
                r.sonar("rayo", .35f, tono);
                break;
            case LASER:
                efectos.unir(x, y, px(s.x2), py(s.y2), VERDE);
                efectos.destello(px(s.x2), py(s.y2), celda, VERDE, .25f);
                r.sonar("laser", .4f, tono);
                break;
            case MUERTE:
                boolean jefe = s.enemigo == TipoEnemigo.JEFE;
                efectos.romper(x, y, MUERTE[s.enemigo.ordinal()], jefe ? 45 : 9);
                efectos.texto("+" + s.cantidad, x, y + celda * .3f, jefe ? 56 : 27, ORO, .8f);
                r.sonar(jefe ? "explosion" : "muerte", jefe ? 1 : .4f, tono);
                if (jefe) {
                    efectos.temblar(16);
                }
                break;
            case ESCAPE:
                golpeBase = 1;
                efectos.temblar(9);
                efectos.romper(x, y, ROJO, 12);
                efectos.texto("-" + s.cantidad, x, y + celda * .9f, 50, ROJO, 1.1f);
                r.sonar("golpe", .9f, 1);
                break;
            default:
                break;
        }
    }

    public void chispas(int c, int f, boolean mejora) {
        efectos.destello(px(c + .5f), py(f + .5f), celda * 1.8f, mejora ? ORO : Color.WHITE, .4f);
        efectos.romper(px(c + .5f), py(f + .5f), mejora ? ORO : ambiente.camino, 12);
    }

    // --------------------------------------------------------------- dibujo

    /** Suelo de toda la pantalla. */
    public void dibujarSuelo(float ancho, float alto) {
        p.color(ambiente.suelo, 1);
        p.batch.draw(r.blanco, 0, 0, ancho, alto);
        p.color(ambiente.suelo2, 1);
        int c0 = MathUtils.floor(-ox / celda), c1 = MathUtils.ceil((ancho - ox) / celda);
        int f0 = MathUtils.floor(-oy / celda), f1 = MathUtils.ceil((alto - oy) / celda);
        for (int c = c0; c < c1; c++) {
            for (int f = f0; f < f1; f++) {
                if ((c + f & 1) == 0) {
                    p.batch.draw(r.blanco, px(c), py(f), celda, celda);
                }
            }
        }
        p.normal();
    }

    public void dibujar() {
        float tx = efectos.desvio(), ty = efectos.desvio();
        ox += tx;
        oy += ty;
        dibujarCamino();
        dibujarMatas();
        if (marcarLibres) {
            dibujarLibres();
        }
        dibujarMarca();
        dibujarAlcances();
        for (int f = Mapa.FILAS - 1; f >= 0; f--) {
            for (int c = 0; c < Mapa.COLUMNAS; c++) {
                if (partida.fase.mapa.casillas[c][f] == Mapa.OBSTACULO) {
                    TextureRegion t = obstaculos[(c * 7 + f * 5) % 4 == 0 ? 1 : 0];
                    p.centrado(r.sombra, px(c + .5f), py(f + .13f), celda * .8f);
                    p.batch.draw(t, px(c + .02f), py(f + .04f), celda * .96f, celda * .96f);
                }
                Torre t = partida.torreEn(c, f);
                if (t != null) {
                    dibujarTorre(t);
                }
            }
        }
        dibujarEnemigos(false);
        dibujarBase();
        dibujarEnemigos(true);
        for (int i = 0; i < partida.proyectiles.size(); i++) {
            dibujarProyectil(partida.proyectiles.get(i));
        }
        dibujarFantasma();
        efectos.dibujar(p);
        efectos.dibujarTextos(p);
        p.normal();
        ox -= tx;
        oy -= ty;
    }

    private void dibujarCamino() {
        int[][] k = partida.fase.mapa.camino;
        p.color(ambiente.camino, 1);
        // La entrada llega desde el borde de la pantalla, por debajo del marcador.
        for (int i = 1; i <= 8; i++) {
            p.batch.draw(r.recto, px(k[0][0]), py(k[0][1] + i), celda, celda);
        }
        for (int i = 0; i < k.length; i++) {
            int ax = i == 0 ? 0 : k[i - 1][0] - k[i][0], ay = i == 0 ? 1 : k[i - 1][1] - k[i][1];
            int bx = i == k.length - 1 ? -ax : k[i + 1][0] - k[i][0], by = i == k.length - 1 ? -ay : k[i + 1][1] - k[i][1];
            float x = px(k[i][0] + .5f), y = py(k[i][1] + .5f);
            if (ax == -bx && ay == -by) {
                p.girado(r.recto, x, y, celda, celda, ax == 0 ? 0 : 90);
            } else {
                // El dibujo une arriba con la izquierda.
                int dx = ax + bx, dy = ay + by;
                float giro = dx < 0 ? (dy > 0 ? 0 : 90) : (dy < 0 ? 180 : 270);
                p.girado(r.curva, x, y, celda, celda, giro);
            }
        }
        p.normal();
    }

    private void dibujarMatas() {
        p.color(ambiente.mata, .8f);
        Mapa m = partida.fase.mapa;
        for (int c = 0; c < Mapa.COLUMNAS; c++) {
            for (int f = 0; f < Mapa.FILAS; f++) {
                int azar = (int) ((c * 73856093L ^ f * 19349663L ^ partida.fase.semilla) & 1023);
                if (azar % 3 == 0 && partida.sePuedeConstruir(c, f) && m.libre(c, f)) {
                    p.batch.draw(r.mata, px(c + .15f + (azar % 40) / 100f), py(f + .15f + (azar / 7 % 40) / 100f), celda * .26f, celda * .17f);
                }
            }
        }
        p.normal();
    }

    private void dibujarLibres() {
        p.color(Color.WHITE, .30f + .08f * MathUtils.sin(reloj * 5));
        for (int c = 0; c < Mapa.COLUMNAS; c++) {
            for (int f = 0; f < Mapa.FILAS; f++) {
                if (partida.sePuedeConstruir(c, f)) {
                    p.batch.draw(r.casilla, px(c + .05f), py(f + .05f), celda * .9f, celda * .9f);
                }
            }
        }
        p.normal();
    }

    private void dibujarMarca() {
        if (marcaC < 0) {
            return;
        }
        float t = celda * (1 + .06f * MathUtils.sin(reloj * 7));
        p.color(ORO, .85f);
        p.centrado(r.casilla, px(marcaC + .5f), py(marcaF + .5f), t);
        p.normal();
    }

    private void dibujarAlcances() {
        if (elegida != null) {
            circulo(elegida.x, elegida.y, elegida.alcance(), Color.WHITE);
        }
        if (fantasma != null && fantasmaC >= 0) {
            boolean bien = partida.sePuedeConstruir(fantasmaC, fantasmaF) && partida.oro() >= fantasma.coste;
            circulo(fantasmaC + .5f, fantasmaF + .5f, fantasma.alcance(1), bien ? Color.WHITE : ROJO);
        }
    }

    private void circulo(float x, float y, float radio, Color c) {
        p.color(c, .9f);
        p.centrado(r.alcance, px(x), py(y), radio * 2 * celda * 250f / 245f);
        p.normal();
    }

    private void dibujarTorre(Torre t) {
        float x = px(t.x), y = py(t.y);
        p.color(Color.WHITE, 1);
        p.girado(r.sombra, x, y - celda * .36f, celda * 1.05f, celda * .5f, 0);
        p.centrado(r.pies[t.tipo.ordinal()], x, y, celda);
        float giro = t.tipo == TipoTorre.HIELO || t.tipo == TipoTorre.RAYO ? reloj * 50 : t.angulo * MathUtils.radiansToDegrees;
        float k = celda / 128f * (.82f + .05f * t.nivel());
        float w = 152 * k, h = 128 * k;
        p.batch.draw(r.cabezas[t.tipo.ordinal()], x - w / 2, y - h / 2 + celda * .03f, w / 2, h / 2, w, h, 1, 1, giro);
        for (int i = 0; i < t.nivel(); i++) {
            float ix = x + (i - (t.nivel() - 1) / 2f) * celda * .17f, iy = y - celda * .42f;
            p.color(OSCURO, 1);
            p.centrado(r.estrella, ix, iy, celda * .25f);
            p.color(ORO, 1);
            p.centrado(r.estrella, ix, iy, celda * .18f);
        }
        p.normal();
    }

    private void dibujarFantasma() {
        if (fantasma != null && fantasmaC >= 0) {
            boolean bien = partida.sePuedeConstruir(fantasmaC, fantasmaF);
            p.color(bien ? Color.WHITE : ROJO, .75f);
            float a = celda * 1.18f;
            p.girado(r.torres[fantasma.ordinal()], px(fantasmaC + .5f), py(fantasmaF + .5f), a, a * 140 / 152f, 0);
            p.normal();
        }
    }

    private void dibujarEnemigos(final boolean vuelan) {
        orden.clear();
        for (int i = 0; i < partida.enemigos.size(); i++) {
            Enemigo e = partida.enemigos.get(i);
            if (e.tipo.vuela == vuelan) {
                orden.add(e);
            }
        }
        Collections.sort(orden, new Comparator<Enemigo>() {
            @Override
            public int compare(Enemigo a, Enemigo b) {
                return Float.compare(b.y, a.y);
            }
        });
        float k = acumulado / Partida.PASO;
        for (int i = 0; i < orden.size(); i++) {
            Enemigo e = orden.get(i);
            float x = px(e.antesX + (e.x - e.antesX) * k), y = py(e.antesY + (e.y - e.antesY) * k);
            float t = e.tipo.tamano * celda * 1.15f;
            float paso = e.recorrido * 9 + e.desvio * 40;
            float salto = vuelan ? .42f + .05f * MathUtils.sin(reloj * 5 + e.desvio * 20) : .22f + .06f * Math.abs(MathUtils.sin(paso));
            p.normal();
            p.girado(r.sombra, x, y - t * .22f, t * (vuelan ? .8f : 1), t * .4f, 0);
            float ys = y + t * salto;
            float giro = MathUtils.sin(paso) * (vuelan ? 3 : 6);
            float ancho = vuelan ? t * (1 + .10f * MathUtils.sin(reloj * 16 + e.desvio * 20)) : t;
            TextureRegion g = r.enemigos[e.tipo.ordinal()];
            if (e.frio > 0) {
                p.color(HELADO, 1);
            }
            p.girado(g, x, ys, ancho, t, giro);
            if (e.golpe < .09f) {
                p.luz(true);
                p.color(Color.WHITE, .55f);
                p.girado(g, x, ys, ancho, t, giro);
                p.luz(false);
            }
            if (e.vida < e.vidaMaxima) {
                float largo = Math.max(celda * .42f, t * .8f), yb = ys + t * .6f, parte = Math.max(0, e.vida / e.vidaMaxima);
                p.color(OSCURO, .85f);
                p.batch.draw(r.blanco, x - largo / 2 - 2, yb - 2, largo + 4, celda * .07f + 4);
                p.color(parte > .5f ? VIDA_BIEN : parte > .25f ? ORO : ROJO, 1);
                p.batch.draw(r.blanco, x - largo / 2, yb, largo * parte, celda * .07f);
            }
        }
        p.normal();
    }

    private void dibujarBase() {
        Mapa m = partida.fase.mapa;
        float x = px(m.columnaBase() + .5f), y = py(m.filaBase() + .5f);
        float t = celda * (1.7f + .12f * golpeBase);
        p.girado(r.sombra, x, y - celda * .42f, t * 1.1f, celda * .6f, 0);
        p.batch.setColor(1, 1 - .6f * golpeBase, 1 - .6f * golpeBase, 1);
        p.batch.draw(r.castillo, x - t / 2, y - celda * .55f, t, t);
        p.normal();
    }

    private void dibujarProyectil(Proyectil q) {
        float k = acumulado / Partida.PASO;
        float x = px(q.antesX + (q.x - q.antesX) * k), y = py(q.antesY + (q.y - q.antesY) * k);
        float g = q.angulo * MathUtils.radiansToDegrees;
        switch (q.tipo) {
            case BALLESTA:
                p.girado(r.flecha, x, y, celda * .5f, celda * .25f, g);
                break;
            case HIELO:
                p.luz(true);
                p.color(FRIO, .8f);
                p.centrado(r.resplandor, x, y, celda * .7f);
                p.luz(false);
                p.normal();
                p.girado(r.copo, x, y, celda * .36f, celda * .36f, reloj * 400);
                break;
            default:
                p.centrado(r.bala, x, y, celda * (.27f + .03f * q.nivel));
                break;
        }
    }
}
