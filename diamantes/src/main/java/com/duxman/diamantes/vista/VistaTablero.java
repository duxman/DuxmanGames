package com.duxman.diamantes.vista;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.duxman.diamantes.ia.Estratega;
import com.duxman.diamantes.motor.Fase;
import com.duxman.diamantes.motor.Gema;
import com.duxman.diamantes.motor.Movimiento;
import com.duxman.diamantes.motor.Paso;
import com.duxman.diamantes.motor.Poder;
import com.duxman.diamantes.motor.Progreso;
import com.duxman.diamantes.motor.Tablero;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Dibuja y anima el tablero, y convierte los gestos en jugadas. */
public final class VistaTablero {
    /** Avisos a la pantalla de juego. */
    public interface Oyente {
        /** Jugada aceptada; {@code calidad} es negativa si se había enseñado una pista. */
        void jugada(float calidad);

        /** El tablero ha terminado de reaccionar. */
        void quieto();
    }

    private enum Estado { QUIETO, INTERCAMBIO, VUELTA, ROMPIENDO, CAYENDO, BARAJANDO }

    private static final int F = Tablero.FILAS;
    private static final int C = Tablero.COLUMNAS;
    private static final float T_CAMBIO = .15f;
    private static final float T_BARAJAR = .7f;
    private static final float ESPERA_AYUDA = 9f;
    private static final Color FONDO = Color.valueOf("140a3c");
    private static final Color CASILLA_A = Color.valueOf("3a2a82");
    private static final Color CASILLA_B = Color.valueOf("33246f");

    private static final class Pieza {
        final Gema gema;
        /** Posición en casillas; fila hacia abajo. */
        float f, c;
        float destino;
        float velocidad;
        float escala = 1;
        /** Aplastamiento al aterrizar, de 1 a 0. */
        float bote;

        Pieza(Gema gema, float f, float c) {
            this.gema = gema;
            this.f = f;
            this.c = c;
            this.destino = f;
        }
    }

    private final Pincel p;
    private final Efectos efectos = new Efectos();
    private final Oyente oyente;
    private Tablero tablero;
    private Progreso progreso;
    private Pieza[][] piezas = new Pieza[F][C];
    private final List<Pieza> rotas = new ArrayList<Pieza>();
    private final int[][] hielo = new int[F][C];
    private Estado estado = Estado.QUIETO;
    private float t, duracion;
    private float reloj, sinTocar;
    private Movimiento mov;
    private Paso paso;
    private boolean activo;
    private Movimiento pista;
    private boolean conAyuda;

    private float x0, y0, lado;
    private int tocadaF = -1, tocadaC = -1;
    private int elegidaF = -1, elegidaC = -1;
    private float toqueX, toqueY;

    public VistaTablero(Pincel p, Oyente oyente) {
        this.p = p;
        this.oyente = oyente;
    }

    public void empezar(Fase fase, Progreso progreso) {
        this.progreso = progreso;
        tablero = fase.nuevoTablero(new Random());
        for (int f = 0; f < F; f++) {
            for (int c = 0; c < C; c++) {
                hielo[f][c] = tablero.hielo[f][c];
                piezas[f][c] = null;
                if (tablero.gemas[f][c] != null) {
                    Pieza z = new Pieza(tablero.gemas[f][c], f - F - 1 - (F - f) * .35f - c * .12f, c);
                    z.destino = f;
                    piezas[f][c] = z;
                }
            }
        }
        rotas.clear();
        efectos.limpiar();
        soltar();
        quitarPista();
        paso = null;
        mov = null;
        estado = Estado.CAYENDO;
        activo = true;
    }

    /** Coloca el tablero centrado en {@code cx} y con la base en {@code base}. */
    public void colocar(float cx, float base, float lado) {
        this.lado = lado;
        x0 = cx - lado * C / 2;
        y0 = base;
    }

    /** Si es false no acepta gestos, por ejemplo cuando no quedan movimientos. */
    public void activar(boolean si) {
        activo = si;
        if (!si) {
            soltar();
        }
    }

    public boolean estaQuieto() {
        return estado == Estado.QUIETO;
    }

    public Tablero tablero() {
        return tablero;
    }

    public float xDe(float c) {
        return x0 + (c + .5f) * lado;
    }

    public float yDe(float f) {
        return y0 + (F - .5f - f) * lado;
    }

    // ----------------------------------------------------------------- gestos

    public boolean tocar(float x, float y) {
        int c = MathUtils.floor((x - x0) / lado);
        int f = F - 1 - MathUtils.floor((y - y0) / lado);
        if (!activo || estado != Estado.QUIETO || !tablero.jugable(f, c)) {
            return false;
        }
        sinTocar = 0;
        if (elegidaF >= 0 && Math.abs(elegidaF - f) + Math.abs(elegidaC - c) == 1) {
            int ef = elegidaF;
            int ec = elegidaC;
            soltar();
            intentar(ef, ec, f, c);
            return true;
        }
        tocadaF = f;
        tocadaC = c;
        toqueX = x;
        toqueY = y;
        elegidaF = f;
        elegidaC = c;
        return true;
    }

    public void arrastrar(float x, float y) {
        if (tocadaF < 0 || estado != Estado.QUIETO) {
            return;
        }
        float dx = x - toqueX;
        float dy = y - toqueY;
        if (Math.max(Math.abs(dx), Math.abs(dy)) < lado * .38f) {
            return;
        }
        int f = tocadaF;
        int c = tocadaC;
        soltar();
        if (Math.abs(dx) > Math.abs(dy)) {
            intentar(f, c, f, c + (dx > 0 ? 1 : -1));
        } else {
            intentar(f, c, f + (dy > 0 ? -1 : 1), c);
        }
    }

    public void levantar() {
        tocadaF = -1;
        tocadaC = -1;
    }

    private void soltar() {
        levantar();
        elegidaF = -1;
        elegidaC = -1;
    }

    private void intentar(int f1, int c1, int f2, int c2) {
        if (!tablero.jugable(f2, c2)) {
            return;
        }
        mov = new Movimiento(f1, c1, f2, c2);
        estado = Estado.INTERCAMBIO;
        t = 0;
        duracion = T_CAMBIO;
        p.r.sonar(p.r.mover, .5f, 1);
    }

    /** Enseña la mejor jugada. */
    public boolean darPista() {
        if (!activo || estado != Estado.QUIETO || pista != null) {
            return false;
        }
        pista = Estratega.mejor(tablero, progreso);
        conAyuda = true;
        return pista != null;
    }

    private void quitarPista() {
        pista = null;
        conAyuda = false;
        sinTocar = 0;
    }

    // -------------------------------------------------------------- animación

    public void avanzar(float dt) {
        reloj += dt;
        efectos.avanzar(dt);
        for (Pieza[] fila : piezas) {
            for (Pieza z : fila) {
                if (z != null) {
                    z.bote = Math.max(0, z.bote - dt * 5);
                    z.escala = Math.min(1, z.escala + dt * 5);
                }
            }
        }
        t += dt;
        switch (estado) {
            case QUIETO:
                if (activo) {
                    sinTocar += dt;
                    if (sinTocar > ESPERA_AYUDA && pista == null) {
                        darPista();
                    }
                }
                break;
            case INTERCAMBIO:
                moverPareja(Math.min(1, t / duracion));
                if (t >= duracion) {
                    terminarIntercambio();
                }
                break;
            case VUELTA:
                moverPareja(1 - Math.min(1, t / duracion));
                if (t >= duracion) {
                    estado = Estado.QUIETO;
                }
                break;
            case ROMPIENDO:
                for (Pieza z : rotas) {
                    z.escala = Math.max(0, 1 - t / duracion);
                }
                if (t >= duracion) {
                    empezarCaida();
                }
                break;
            case CAYENDO:
                if (!caer(dt)) {
                    siguiente();
                }
                break;
            case BARAJANDO:
                animarBaraja();
                break;
            default:
                break;
        }
    }

    private void moverPareja(float k) {
        k = k * k * (3 - 2 * k);
        Pieza a = piezas[mov.f1][mov.c1];
        Pieza b = piezas[mov.f2][mov.c2];
        a.f = MathUtils.lerp(mov.f1, mov.f2, k);
        a.c = MathUtils.lerp(mov.c1, mov.c2, k);
        b.f = MathUtils.lerp(mov.f2, mov.f1, k);
        b.c = MathUtils.lerp(mov.c2, mov.c1, k);
    }

    private void terminarIntercambio() {
        if (!tablero.esValido(mov.f1, mov.c1, mov.f2, mov.c2)) {
            estado = Estado.VUELTA;
            t = 0;
            p.r.sonar(p.r.error, .5f, 1);
            return;
        }
        float calidad = conAyuda ? -1 : Estratega.calidad(tablero, mov, progreso);
        quitarPista();
        tablero.intercambiar(mov);
        Pieza a = piezas[mov.f1][mov.c1];
        Pieza b = piezas[mov.f2][mov.c2];
        piezas[mov.f1][mov.c1] = b;
        piezas[mov.f2][mov.c2] = a;
        a.destino = mov.f2;
        b.destino = mov.f1;
        oyente.jugada(calidad);
        siguiente();
    }

    private void siguiente() {
        paso = tablero.resolver();
        if (paso == null) {
            if (tablero.movimientos().isEmpty()) {
                estado = Estado.BARAJANDO;
                t = 0;
                duracion = T_BARAJAR;
                efectos.texto("¡Sin jugadas! Mezclando…", xDe(3.5f), yDe(4), 64, Color.WHITE, 1.3f);
                tablero.barajar();
                recolocarTrasBarajar();
                return;
            }
            estado = Estado.QUIETO;
            sinTocar = 0;
            oyente.quieto();
            return;
        }
        progreso.sumar(paso);
        lanzarEfectos();
        rotas.clear();
        for (Paso.Rotura r : paso.roturas) {
            rotas.add(piezas[r.f][r.c]);
            piezas[r.f][r.c] = null;
        }
        for (int[] h : paso.hielos) {
            hielo[h[0]][h[1]]--;
        }
        estado = Estado.ROMPIENDO;
        t = 0;
        duracion = paso.disparos.isEmpty() ? .2f : .34f;
    }

    private void lanzarEfectos() {
        float sx = 0;
        float sy = 0;
        int porGema = paso.roturas.size() > 20 ? 3 : 7;
        for (Paso.Rotura r : paso.roturas) {
            Color color = r.gema.color == Gema.SIN_COLOR ? Color.WHITE : Recursos.COLORES[r.gema.color];
            efectos.romper(xDe(r.c), yDe(r.f), color, porGema);
            sx += xDe(r.c);
            sy += yDe(r.f);
        }
        for (int[] h : paso.hielos) {
            efectos.romper(xDe(h[1]), yDe(h[0]), Color.WHITE, 2);
        }
        for (Paso.Disparo d : paso.disparos) {
            dibujarDisparo(d);
        }
        int n = paso.roturas.size();
        efectos.texto("+" + paso.puntos, sx / n, sy / n, Math.min(110, 50 + n * 2), Color.WHITE, .9f);
        String animo = paso.cascada >= 5 ? "¡Increíble!" : paso.cascada == 4 ? "¡Fantástico!"
            : paso.cascada == 3 ? "¡Genial!" : null;
        if (animo != null) {
            efectos.texto(animo, xDe(3.5f), yDe(2.5f), 120, Recursos.COLORES[3], 1.1f);
        }
        p.r.sonar(p.r.romper, .6f, Math.min(2f, 1 + (paso.cascada - 1) * .12f));
        if (!paso.disparos.isEmpty()) {
            p.r.sonar(p.r.rayoSonido, .8f, 1);
            efectos.temblar(Math.min(22, 7 + paso.disparos.size() * 3));
        }
        if (!paso.creaciones.isEmpty()) {
            p.r.sonar(p.r.crear, .8f, 1);
        }
    }

    private void dibujarDisparo(Paso.Disparo d) {
        Color color = d.color == Gema.SIN_COLOR ? Color.WHITE : Recursos.COLORES[d.color];
        if (d.poder == Poder.FILA || d.poder == Poder.CRUZ) {
            int ini = Tablero.inicioFranja(d.f, d.grosor, F);
            for (int i = 0; i < d.grosor; i++) {
                efectos.haz(xDe(3.5f), yDe(ini + i), lado * (C + 1), lado * 1.1f, 0, color);
            }
        }
        if (d.poder == Poder.COLUMNA || d.poder == Poder.CRUZ) {
            int ini = Tablero.inicioFranja(d.c, d.grosor, C);
            for (int i = 0; i < d.grosor; i++) {
                efectos.haz(xDe(ini + i), yDe(4), lado * (F + 1), lado * 1.1f, 90, color);
            }
        }
        if (d.poder == Poder.ARCOIRIS) {
            efectos.destello(xDe(d.c), yDe(d.f), lado * 5, color, .5f);
            for (Paso.Rotura r : paso.roturas) {
                if (r.gema.color == d.color && d.color != Gema.SIN_COLOR) {
                    efectos.unir(xDe(d.c), yDe(d.f), xDe(r.c), yDe(r.f), color);
                }
            }
        }
    }

    private void empezarCaida() {
        rotas.clear();
        for (Paso.Creacion cr : paso.creaciones) {
            Pieza z = new Pieza(cr.gema, cr.f, cr.c);
            z.escala = .2f;
            piezas[cr.f][cr.c] = z;
            Color color = cr.gema.color == Gema.SIN_COLOR ? Color.WHITE : Recursos.COLORES[cr.gema.color];
            efectos.destello(xDe(cr.c), yDe(cr.f), lado * 3, color, .5f);
        }
        // Las caídas llegan ordenadas de abajo arriba, así que ninguna pisa a otra.
        for (Paso.Caida ca : paso.caidas) {
            Pieza z;
            if (ca.desde >= 0) {
                z = piezas[ca.desde][ca.c];
                piezas[ca.desde][ca.c] = null;
            } else {
                z = new Pieza(ca.gema, ca.desde, ca.c);
            }
            z.destino = ca.hasta;
            z.velocidad = 0;
            piezas[ca.hasta][ca.c] = z;
        }
        estado = Estado.CAYENDO;
    }

    private boolean caer(float dt) {
        boolean alguna = false;
        for (Pieza[] fila : piezas) {
            for (Pieza z : fila) {
                if (z == null || z.f >= z.destino) {
                    continue;
                }
                z.velocidad = Math.min(26, z.velocidad + 62 * dt);
                z.f += z.velocidad * dt;
                if (z.f >= z.destino) {
                    z.f = z.destino;
                    z.velocidad = 0;
                    z.bote = 1;
                } else {
                    alguna = true;
                }
            }
        }
        return alguna;
    }

    private void recolocarTrasBarajar() {
        List<Pieza> todas = new ArrayList<Pieza>();
        for (Pieza[] fila : piezas) {
            for (Pieza z : fila) {
                if (z != null) {
                    todas.add(z);
                }
            }
        }
        piezas = new Pieza[F][C];
        for (int f = 0; f < F; f++) {
            for (int c = 0; c < C; c++) {
                for (Pieza z : todas) {
                    if (z.gema == tablero.gemas[f][c]) {
                        piezas[f][c] = z;
                        z.destino = f;
                    }
                }
            }
        }
    }

    private void animarBaraja() {
        float k = Math.min(1, t / duracion);
        for (int f = 0; f < F; f++) {
            for (int c = 0; c < C; c++) {
                Pieza z = piezas[f][c];
                if (z != null) {
                    z.f = MathUtils.lerp(z.f, f, k * k);
                    z.c = MathUtils.lerp(z.c, c, k * k);
                }
            }
        }
        if (k >= 1) {
            siguiente();
        }
    }

    // ---------------------------------------------------------------- dibujo

    public void dibujar() {
        float dx = efectos.desvio();
        float dy = efectos.desvio();
        x0 += dx;
        y0 += dy;
        dibujarFondo();
        for (Pieza[] fila : piezas) {
            for (Pieza z : fila) {
                if (z != null) {
                    dibujarPieza(z);
                }
            }
        }
        for (Pieza z : rotas) {
            dibujarPieza(z);
        }
        p.normal();
        efectos.dibujar(p);
        efectos.dibujarTextos(p);
        x0 -= dx;
        y0 -= dy;
    }

    private void dibujarFondo() {
        for (int f = 0; f < F; f++) {
            for (int c = 0; c < C; c++) {
                if (!tablero.hueco[f][c]) {
                    p.color(FONDO, 1);
                    p.batch.draw(p.r.casilla, xDe(c) - lado * .5f - 9, yDe(f) - lado * .5f - 9, lado + 18, lado + 18);
                }
            }
        }
        for (int f = 0; f < F; f++) {
            for (int c = 0; c < C; c++) {
                if (tablero.hueco[f][c]) {
                    continue;
                }
                p.color((f + c) % 2 == 0 ? CASILLA_A : CASILLA_B, 1);
                p.centrado(p.r.casilla, xDe(c), yDe(f), lado - 4);
                if (hielo[f][c] > 0) {
                    p.normal();
                    p.centrado(p.r.hielo[Math.min(2, hielo[f][c])], xDe(c), yDe(f), lado - 2);
                }
                if (f == elegidaF && c == elegidaC) {
                    p.color(Color.WHITE, .3f + .12f * MathUtils.sin(reloj * 7));
                    p.centrado(p.r.casilla, xDe(c), yDe(f), lado - 4);
                }
            }
        }
        p.normal();
    }

    private boolean enPista(Pieza z) {
        return pista != null && estado == Estado.QUIETO
            && (piezas[pista.f1][pista.c1] == z || piezas[pista.f2][pista.c2] == z);
    }

    private void dibujarPieza(Pieza z) {
        // Las gemas nuevas aparecen poco a poco al entrar por el borde de arriba.
        float alfa = MathUtils.clamp((z.f + 1f) / .7f, 0, 1);
        if (alfa <= 0 || z.escala <= 0) {
            return;
        }
        float x = xDe(z.c);
        float y = yDe(z.f);
        float tam = lado * .97f * z.escala;
        float aplasta = MathUtils.sin(z.bote * MathUtils.PI) * .10f;
        float ancho = tam * (1 + aplasta);
        float alto = tam * (1 - aplasta);
        float giro = 0;
        if (enPista(z)) {
            float late = .5f + .5f * MathUtils.sin(reloj * 6);
            ancho *= 1 + .08f * late;
            alto *= 1 + .08f * late;
            giro = 6 * MathUtils.sin(reloj * 9);
            p.luz(true);
            p.color(Color.WHITE, .55f * late + .2f);
            p.centrado(p.r.resplandor, x, y, lado * 1.7f);
            p.luz(false);
        }
        Gema g = z.gema;
        if (g.esPotenciadora()) {
            p.luz(true);
            p.color(g.color == Gema.SIN_COLOR ? Color.WHITE : Recursos.COLORES[g.color],
                alfa * (.55f + .25f * MathUtils.sin(reloj * 4 + z.c)));
            p.centrado(p.r.resplandor, x, y, lado * 1.75f * z.escala);
            p.luz(false);
        }
        p.color(Color.WHITE, alfa);
        if (g.poder == Poder.ARCOIRIS) {
            p.girado(p.r.arcoiris, x, y, ancho, alto, reloj * 40);
            return;
        }
        p.girado(p.r.gemas[g.color], x, y, ancho, alto, giro);
        if (g.poder == Poder.FILA) {
            p.girado(p.r.filas[g.grosor], x, y, ancho, alto, giro);
        } else if (g.poder == Poder.COLUMNA) {
            p.girado(p.r.columnas[g.grosor], x, y, ancho, alto, giro);
        } else if (g.poder == Poder.CRUZ) {
            p.girado(p.r.cruces[g.grosor], x, y, ancho, alto, giro);
        }
    }
}
