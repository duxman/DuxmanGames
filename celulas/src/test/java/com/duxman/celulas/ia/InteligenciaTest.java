package com.duxman.celulas.ia;

import com.duxman.celulas.motor.Fase;
import com.duxman.celulas.motor.Mapa;
import com.duxman.celulas.motor.Partida;

import org.junit.Test;

import static org.junit.Assert.*;

public class InteligenciaTest {
    @Test
    public void losMapasEstanUnidosYSeRepiten() {
        for (int fase = 1; fase <= 60; fase++) {
            for (long s = 0; s < 5; s++) {
                Mapa m = GeneradorMapas.crear(fase, s), otro = GeneradorMapas.crear(fase, s);
                assertTrue(m.conectado());
                assertArrayEquals(m.x, otro.x, 0);
                assertArrayEquals(m.dueno, otro.dueno);
                int[] casas = new int[6];
                for (int i = 0; i < m.n; i++) {
                    casas[m.dueno[i]]++;
                    assertTrue(m.x[i] > .9f && m.x[i] < Mapa.ANCHO - .9f && m.y[i] > .9f && m.y[i] < Mapa.ALTO - .9f);
                }
                for (int k = 1; k <= 1 + GeneradorMapas.rivales(fase); k++) {
                    assertEquals("fase " + fase, 1, casas[k]);
                }
            }
        }
    }

    @Test
    public void lasFasesSePuedenGanar() {
        for (int fase : new int[] {1, 2, 4, 7, 11, 18, 30}) {
            Fase f = GeneradorFases.crear(fase, new ModeloJugador(), 500);
            Ensayo e = Ensayo.jugar(f.mapa, new ModeloJugador().imitacion(), f.nivelRival, f.semilla);
            assertTrue("fase " + fase, e.ganada);
            assertTrue(f.segundosPara(3) < f.segundosPara(2));
            Fase g = GeneradorFases.rehacer(fase, f.semilla, f.nivelRival, f.marca);
            assertArrayEquals(f.mapa.x, g.mapa.x, 0);
        }
    }

    @Test
    public void masNivelGanaMas() {
        int listo = 0, torpe = 0;
        for (int s = 0; s < 60; s++) {
            Mapa m = GeneradorMapas.crear(10, s);
            listo += Ensayo.jugar(m, .9f, .5f, s).ganada ? 1 : 0;
            torpe += Ensayo.jugar(m, .1f, .5f, s).ganada ? 1 : 0;
        }
        assertTrue(listo + " contra " + torpe, listo > torpe + 12);
    }

    @Test
    public void rematarConElCorte() {
        // Un camino abierto y al rival le queda menos de lo que lleva dentro: la IA lo lanza o al menos no lo recoge.
        Mapa m = new Mapa(new float[] {4, 4}, new float[] {1, 8}, new float[] {100, 100}, new int[] {1, 2}, new float[] {60, 60}, new float[0][]);
        Partida p = new Partida(m, 1);
        p.abrir(1, 0, 1);
        for (int i = 0; i < 40; i++) {
            p.paso(Partida.PASO);
        }
        p.energia[1] = 20;
        Estratega.Jugada j = new Estratega(1, 1, 1).mejor(p);
        assertNotNull(j);
        assertFalse(j.abre());
        assertTrue(j.corte < .5f);
    }

    @Test
    public void elModeloAprende() {
        ModeloJugador j = new ModeloJugador();
        assertTrue(j.exigencia(30) > j.exigencia(5) && j.exigencia(5) > j.exigencia(1));
        float antes = j.exigencia(10);
        j.perder(10, 40, 60);
        assertTrue(j.exigencia(10) < antes);
        float h = j.habilidad;
        j.ganar(10, 50, 60);
        j.ganar(11, 50, 60);
        assertTrue(j.habilidad > h);
    }
}
