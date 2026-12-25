package com.duxman.torres.motor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class PartidaTest {
    /** Camino recto por la columna 4, sin obstáculos. */
    private static Fase recta(int numero) {
        List<int[]> camino = new ArrayList<int[]>();
        for (int f = 11; f >= 1; f--) {
            camino.add(new int[] {4, f});
        }
        return new Fase(numero, 1, new Mapa(camino, Collections.<int[]>emptyList()), 1);
    }

    private static Oleada de(TipoEnemigo t, int n, float dureza) {
        return new Oleada(Arrays.asList(new Grupo(t, n, .5f, 0)), dureza);
    }

    @Test
    public void laRutaEsContinuaYAcabaEnLaBase() {
        Mapa m = com.duxman.torres.ia.GeneradorMapas.crear(5, new java.util.Random(3));
        for (float d = 0; d + .1f < m.largo; d += .1f) {
            double paso = Math.hypot(m.x(d + .1f, false) - m.x(d, false), m.y(d + .1f, false) - m.y(d, false));
            assertTrue("salto de " + paso + " en " + d, paso > .08 && paso < .12);
        }
        assertEquals(m.columnaBase() + .5f, m.x(m.largo, false), .15f);
        assertEquals(m.filaBase() + .5f, m.y(m.largo, false), .15f);
    }

    @Test
    public void sinTorresLosEnemigosQuitanVidas() {
        Partida p = new Partida(recta(1));
        p.empezarOleada(de(TipoEnemigo.SOLDADO, 3, 1), 0);
        p.terminarOleada();
        assertEquals(Fase.VIDAS - 3, p.vidas());
        assertEquals(1, p.superadas());
        assertEquals(1, p.avanceMedio(), .001f);
    }

    @Test
    public void lasTorresMatanYDanOro() {
        Partida p = new Partida(recta(1));
        assertNotNull(p.construir(TipoTorre.BALLESTA, 3, 6));
        assertEquals(p.fase.oroInicial - 60, p.oro());
        p.empezarOleada(de(TipoEnemigo.SOLDADO, 2, .5f), 0);
        p.terminarOleada();
        assertEquals(Fase.VIDAS, p.vidas());
        assertEquals(p.fase.oroInicial - 60 + 2 * TipoEnemigo.SOLDADO.oro() + Partida.premioOleada(1), p.oro());
    }

    @Test
    public void elCanonNoAlcanzaALosVoladores() {
        Partida p = new Partida(recta(2));
        p.construir(TipoTorre.CANON, 3, 6);
        p.empezarOleada(de(TipoEnemigo.VOLADOR, 1, .01f), 0);
        p.terminarOleada();
        assertEquals(Fase.VIDAS - 1, p.vidas());
    }

    @Test
    public void elHieloRetrasaALosEnemigos() {
        assertTrue(pasosCon(TipoTorre.HIELO) > pasosCon(null) + 15);
    }

    private static int pasosCon(TipoTorre t) {
        Partida p = new Partida(recta(2));
        if (t != null) {
            assertNotNull(p.construir(t, 3, 6));
        }
        p.empezarOleada(de(TipoEnemigo.SOLDADO, 1, 100), 0);
        int n = 0;
        while (p.enOleada()) {
            p.avanzar();
            n++;
        }
        return n;
    }

    @Test
    public void laCorazaFrenaFlechasPeroNoElLaser() {
        assertTrue(TipoTorre.BALLESTA.eficacia(TipoEnemigo.BLINDADO) < .4f);
        assertEquals(1, TipoTorre.LASER.eficacia(TipoEnemigo.BLINDADO), .001f);
    }

    @Test
    public void noSeConstruyeDondeNoSePuede() {
        Partida p = new Partida(recta(1));
        assertNull("en el camino", p.construir(TipoTorre.BALLESTA, 4, 5));
        assertNull("fuera", p.construir(TipoTorre.BALLESTA, -1, 5));
        assertNull("aún sin conseguir", p.construir(TipoTorre.LASER, 3, 5));
        assertNotNull(p.construir(TipoTorre.CANON, 3, 5));
        assertNull("ocupada", p.construir(TipoTorre.BALLESTA, 3, 5));
        assertNotNull(p.construir(TipoTorre.BALLESTA, 5, 5));
        assertNull("sin oro", p.construir(TipoTorre.BALLESTA, 5, 6));
    }

    @Test
    public void venderDevuelveTodoAntesDeEstrenarYMenosDespues() {
        Partida p = new Partida(recta(1));
        Torre t = p.construir(TipoTorre.BALLESTA, 3, 6);
        assertEquals(60, t.valorVenta());
        p.empezarOleada(de(TipoEnemigo.SOLDADO, 1, .1f), 0);
        assertEquals(42, t.valorVenta());
        int oro = p.oro();
        p.vender(t);
        assertEquals(oro + 42, p.oro());
        assertTrue(p.sePuedeConstruir(3, 6));
    }

    @Test
    public void sePierdeSinVidasYYaNoAvanza() {
        Partida p = new Partida(recta(1));
        p.empezarOleada(de(TipoEnemigo.SOLDADO, 25, 1), 0);
        p.terminarOleada();
        assertTrue(p.perdida());
        assertFalse(p.ganada());
        assertEquals(0, p.vidas());
    }

    @Test
    public void laCopiaNoTocaElOriginalYJuegaIgual() {
        Partida p = new Partida(recta(1));
        p.construir(TipoTorre.BALLESTA, 3, 6);
        Partida c = p.copiar();
        c.empezarOleada(de(TipoEnemigo.CORREDOR, 12, 3), 0);
        c.terminarOleada();
        assertEquals(0, p.superadas());
        assertEquals(Fase.VIDAS, p.vidas());
        assertTrue(c.vidas() < Fase.VIDAS);
    }

    @Test
    public void guardarYRecuperar() {
        Partida p = new Partida(recta(1));
        Torre t = p.construir(TipoTorre.BALLESTA, 3, 6);
        p.mejorar(t);
        String s = p.aTexto();
        Partida q = Partida.deTexto(p.fase, s);
        assertEquals(p.oro(), q.oro());
        assertEquals(2, q.torreEn(3, 6).nivel());
        assertEquals(1, Partida.faseDe(s));
        assertEquals(1f, Partida.fuerzaDe(s), 0);
    }
}
