package com.duxman.torres.ia;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.duxman.torres.motor.Fase;
import com.duxman.torres.motor.Mapa;
import com.duxman.torres.motor.Oleada;
import com.duxman.torres.motor.Partida;

import org.junit.Test;

import java.util.Random;

public class InteligenciaTest {
    @Test
    public void losCaminosNoSeTocanYLaBaseCabe() {
        for (int s = 0; s < 400; s++) {
            Mapa m = GeneradorMapas.crear(1 + s % 40, new Random(s));
            assertTrue(m.camino.length >= 20);
            assertEquals(1, m.filaBase());
            assertTrue(m.columnaBase() > 0 && m.columnaBase() < Mapa.COLUMNAS - 1);
            for (int i = 0; i < m.camino.length; i++) {
                for (int j = i + 1; j < m.camino.length; j++) {
                    int d = Math.abs(m.camino[i][0] - m.camino[j][0]) + Math.abs(m.camino[i][1] - m.camino[j][1]);
                    assertTrue("mapa " + s, j == i + 1 ? d == 1 : d > 1);
                }
            }
        }
    }

    /** Con el director eligiendo las oleadas, un buen jugador puede pasar todas las fases. */
    @Test
    public void lasFasesSePuedenGanar() {
        ModeloJugador j = new ModeloJugador();
        int ganadas = 0;
        for (int n = 1; n <= 60; n++) {
            Fase f = GeneradorFases.crear(n, j);
            if (jugar(f)) {
                ganadas++;
            } else {
                // Tras dos derrotas la fase se ablanda lo bastante.
                j.perder(n, .5f);
                j.perder(n, .5f);
                assertTrue("fase " + n, jugar(GeneradorFases.crear(n, j)));
                j = new ModeloJugador();
            }
        }
        assertTrue("ganadas " + ganadas, ganadas >= 54);
    }

    private static boolean jugar(Fase f) {
        Partida p = new Partida(f);
        Estratega e = new Estratega(f);
        Director d = new Director(f, 50);
        while (!p.terminada()) {
            Oleada o = d.planear(p).oleada;
            e.gastar(p, o);
            p.empezarOleada(o, 0);
            p.terminarOleada();
        }
        return p.ganada();
    }

    @Test
    public void sinConstruirSePierde() {
        Fase f = GeneradorFases.crear(3, new ModeloJugador());
        Partida p = new Partida(f);
        Director d = new Director(f, 50);
        while (!p.terminada()) {
            p.empezarOleada(d.planear(p).oleada, 0);
            p.terminarOleada();
        }
        assertTrue(p.perdida());
    }

    @Test
    public void laFaseGuardadaSeRehaceIgual() {
        Fase a = GeneradorFases.crear(9, new ModeloJugador());
        Fase b = GeneradorFases.rehacer(9, a.fuerza);
        assertEquals(a.mapa.camino.length, b.mapa.camino.length);
        assertEquals(a.fuerza, b.fuerza, 0);
        for (int c = 0; c < Mapa.COLUMNAS; c++) {
            org.junit.Assert.assertArrayEquals(a.mapa.casillas[c], b.mapa.casillas[c]);
        }
    }

    @Test
    public void elJuegoSeAdapta() {
        ModeloJugador j = new ModeloJugador();
        float antes = j.exigencia(5);
        j.perder(5, .5f);
        assertTrue(j.exigencia(5) < antes);
        ModeloJugador k = new ModeloJugador();
        k.ganar(5, Fase.VIDAS);
        assertTrue(k.exigencia(5) > antes && k.habilidad > 40);
    }
}
