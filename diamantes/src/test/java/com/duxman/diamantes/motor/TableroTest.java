package com.duxman.diamantes.motor;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.List;
import java.util.Random;

public class TableroTest {
    private static final int F = Tablero.FILAS;
    private static final int C = Tablero.COLUMNAS;

    /** Tablero sin combinaciones ni colores 0 y 1, para colocar encima lo que haga falta. */
    private static Tablero neutro(int grosor) {
        Tablero t = new Tablero(new boolean[F][C], new int[F][C], 6, grosor, new Random(1));
        for (int f = 0; f < F; f++) {
            for (int c = 0; c < C; c++) {
                t.gemas[f][c] = new Gema(2 + (f * 2 + c) % 4);
            }
        }
        return t;
    }

    private static void pon(Tablero t, int color, int... fc) {
        for (int i = 0; i < fc.length; i += 2) {
            t.gemas[fc[i]][fc[i + 1]] = new Gema(color);
        }
    }

    private static Paso mover(Tablero t, int f1, int c1, int f2, int c2) {
        assertTrue(t.esValido(f1, c1, f2, c2));
        t.intercambiar(new Movimiento(f1, c1, f2, c2));
        return t.resolver();
    }

    @Test
    public void tresEnLineaRompeSinCrearPotenciadora() {
        Tablero t = neutro(1);
        pon(t, 0, 4, 1, 4, 2, 3, 3);
        Paso p = mover(t, 3, 3, 4, 3);
        assertEquals(3, p.roturas.size());
        assertTrue(p.creaciones.isEmpty());
        assertEquals(30, p.puntos);
    }

    @Test
    public void cuatroEnFilaCreaRompeFilasDondeSeSuelta() {
        for (int grosor = 1; grosor <= 3; grosor++) {
            Tablero t = neutro(grosor);
            pon(t, 0, 4, 1, 4, 2, 3, 3, 4, 4);
            Paso p = mover(t, 3, 3, 4, 3);
            assertEquals(1, p.creaciones.size());
            Paso.Creacion cr = p.creaciones.get(0);
            assertEquals(Poder.FILA, cr.gema.poder);
            assertEquals(grosor, cr.gema.grosor);
            assertEquals(4, cr.f);
            assertEquals(3, cr.c);
        }
    }

    @Test
    public void cuatroEnColumnaCreaRompeColumnas() {
        Tablero t = neutro(1);
        pon(t, 0, 2, 3, 3, 3, 4, 2, 5, 3);
        assertEquals(Poder.COLUMNA, mover(t, 4, 2, 4, 3).creaciones.get(0).gema.poder);
    }

    @Test
    public void enLCreaCruzYCincoCreaArcoiris() {
        Tablero t = neutro(1);
        pon(t, 0, 4, 1, 4, 2, 3, 3, 5, 3, 6, 3);
        t.gemas[4][3] = new Gema(2);
        Paso p = mover(t, 3, 3, 4, 3);
        assertEquals(5, p.roturas.size());
        assertEquals(Poder.CRUZ, p.creaciones.get(0).gema.poder);

        t = neutro(1);
        pon(t, 0, 4, 1, 4, 2, 3, 3, 4, 4, 4, 5);
        assertEquals(Poder.ARCOIRIS, mover(t, 3, 3, 4, 3).creaciones.get(0).gema.poder);
    }

    @Test
    public void laPotenciadoraRompeUnaDosOTresLineas() {
        for (int grosor = 1; grosor <= 3; grosor++) {
            Tablero t = neutro(1);
            pon(t, 0, 4, 1, 4, 2, 3, 3);
            t.gemas[4][1] = new Gema(0, Poder.FILA, grosor);
            assertEquals(C * grosor, mover(t, 3, 3, 4, 3).roturas.size());

            t = neutro(1);
            pon(t, 0, 4, 1, 4, 2, 3, 3);
            t.gemas[4][2] = new Gema(0, Poder.COLUMNA, grosor);
            // Las columnas más las gemas de la combinación que quedan fuera de ellas.
            int fuera = grosor == 1 ? 2 : grosor == 2 ? 1 : 0;
            assertEquals(F * grosor + fuera, mover(t, 3, 3, 4, 3).roturas.size());
        }
    }

    @Test
    public void laFranjaNoSeSaleDelTablero() {
        assertEquals(0, Tablero.inicioFranja(0, 3, 9));
        assertEquals(3, Tablero.inicioFranja(4, 3, 9));
        assertEquals(6, Tablero.inicioFranja(8, 3, 9));
        assertEquals(7, Tablero.inicioFranja(8, 2, 9));
    }

    @Test
    public void arcoirisRompeUnColorYDosRompenTodo() {
        Tablero t = neutro(1);
        int color = t.gemas[4][4].color;
        int cuantas = 0;
        for (int f = 0; f < F; f++) {
            for (int c = 0; c < C; c++) {
                cuantas += t.gemas[f][c].color == color ? 1 : 0;
            }
        }
        t.gemas[4][3] = new Gema(Gema.SIN_COLOR, Poder.ARCOIRIS, 0);
        assertEquals(cuantas + 1, mover(t, 4, 3, 4, 4).roturas.size());

        t = neutro(1);
        t.gemas[4][3] = new Gema(Gema.SIN_COLOR, Poder.ARCOIRIS, 0);
        t.gemas[4][4] = new Gema(Gema.SIN_COLOR, Poder.ARCOIRIS, 0);
        assertEquals(F * C, mover(t, 4, 3, 4, 4).roturas.size());
    }

    @Test
    public void juntarDosPotenciadorasAbreEnCruz() {
        Tablero t = neutro(1);
        t.gemas[4][3] = new Gema(0, Poder.FILA, 1);
        t.gemas[4][4] = new Gema(1, Poder.FILA, 1);
        assertEquals(F + C - 1, mover(t, 4, 3, 4, 4).roturas.size());
    }

    @Test
    public void elHieloPierdeUnaCapaPorRotura() {
        Tablero t = neutro(1);
        t.hielo[4][1] = 2;
        t.hielo[4][2] = 1;
        pon(t, 0, 4, 1, 4, 2, 3, 3);
        assertEquals(2, mover(t, 3, 3, 4, 3).hielos.size());
        assertEquals(1, t.hielo[4][1]);
        assertEquals(0, t.hielo[4][2]);
    }

    @Test
    public void noSeAceptaUnMovimientoQueNoCombina() {
        Tablero t = neutro(1);
        assertFalse(t.esValido(0, 0, 0, 1));
        assertFalse(t.esValido(0, 0, 1, 1));
        assertFalse(t.esValido(0, 0, -1, 0));
    }

    /** Miles de jugadas al azar: el tablero queda siempre lleno, sin combinaciones y con salida. */
    @Test
    public void partidasLargasMantienenElTableroSano() {
        for (int semilla = 0; semilla < 60; semilla++) {
            Random r = new Random(semilla);
            boolean[][] hueco = new boolean[F][C];
            for (int i = 0; i < semilla % 6; i++) {
                hueco[r.nextInt(F)][r.nextInt(C)] = true;
            }
            Tablero t = new Tablero(hueco, new int[F][C], 5 + semilla % 2, 1 + semilla % 3, r);
            for (int n = 0; n < 100; n++) {
                List<Movimiento> ms = t.movimientos();
                if (ms.isEmpty()) {
                    t.barajar();
                    ms = t.movimientos();
                    assertFalse(ms.isEmpty());
                }
                t.intercambiar(ms.get(r.nextInt(ms.size())));
                int pasos = 0;
                Paso p;
                while ((p = t.resolver()) != null) {
                    pasos++;
                    int nuevas = 0;
                    for (Paso.Caida c : p.caidas) {
                        nuevas += c.desde < 0 ? 1 : 0;
                    }
                    assertEquals(p.roturas.size(), nuevas + p.creaciones.size());
                }
                assertTrue("todo movimiento válido rompe algo", pasos > 0);
                for (int f = 0; f < F; f++) {
                    for (int c = 0; c < C; c++) {
                        assertEquals(hueco[f][c], t.gemas[f][c] == null);
                    }
                }
            }
        }
    }
}
