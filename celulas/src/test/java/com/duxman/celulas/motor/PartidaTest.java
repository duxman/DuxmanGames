package com.duxman.celulas.motor;

import org.junit.Test;

import static org.junit.Assert.*;

public class PartidaTest {
    private static final float[][] SIN = {};

    /** Tres células en vertical separadas 4: persona, y las demás de quien se diga. La última queda detrás de la segunda. */
    private static Partida fila(float mia, int d1, float e1, int d2, float e2) {
        return new Partida(new Mapa(new float[] {4, 4, 4}, new float[] {1, 5, 9}, new float[] {100, 100, 100},
            new int[] {1, d1, d2}, new float[] {mia, e1, e2}, SIN), 1);
    }

    private static void pasar(Partida p, float segundos) {
        for (float t = 0; t < segundos; t += Partida.PASO) {
            p.paso(Partida.PASO);
        }
    }

    @Test
    public void elCaminoConquista() {
        Partida p = fila(40, 0, 10, 2, 90);
        assertTrue(p.abrir(1, 0, 1));
        pasar(p, 12);
        assertEquals(1, p.dueno[1]);
        assertNotNull("sigue abierto y ahora refuerza", p.camino(0, 1));
    }

    @Test
    public void abrirCuestaYRecogerLoDevuelve() {
        Partida p = fila(60, 0, 40, 2, 10);
        p.abrir(1, 0, 1);
        pasar(p, 1);
        Camino c = p.camino(0, 1);
        assertTrue(c.conectado);
        assertEquals(12, c.carga(), .01f);
        float antes = p.energia[0];
        p.cortar(1, c, 1);
        pasar(p, 1);
        assertTrue(p.energia[0] > antes + 12);
        assertEquals(0, p.gotas.size());
    }

    @Test
    public void cortarJuntoALaCelulaLanzaTodo() {
        Partida p = fila(60, 2, 60, 2, 10);
        p.abrir(1, 0, 1);
        pasar(p, 1);
        float antes = p.energia[1], mia = p.energia[0];
        p.cortar(1, p.camino(0, 1), 0);
        assertEquals(mia, p.energia[0], .01f);
        pasar(p, .8f);
        assertTrue("el golpe quita más de lo que ha crecido: " + antes + " -> " + p.energia[1], p.energia[1] < antes - 10);
    }

    @Test
    public void losHuecosCrecenYNoBajan() {
        Mapa m = new Mapa(new float[] {4, 1, 7}, new float[] {1, 4, 4}, new float[] {100, 100, 100}, new int[] {1, 0, 2},
            new float[] {25, 20, 20}, SIN);
        Partida p = new Partida(m, 1);
        assertEquals(1, p.huecos(0));
        assertTrue(p.abrir(1, 0, 1));
        assertEquals(Partida.Pega.LLENA, p.pega(1, 0, 2));
        p.usar(Potenciador.ENERGIA, 0);
        assertEquals(2, p.huecos(0));
        p.energia[0] = 20;
        pasar(p, .1f);
        assertEquals("gastar energía no quita huecos", 2, p.huecos(0));
        assertTrue(p.abrir(1, 0, 2));
    }

    @Test
    public void contraatacarEsGratisYParaElAtaque() {
        Partida p = fila(6, 2, 60, 2, 1);
        p.abrir(2, 1, 0);
        pasar(p, 1.2f);
        assertTrue(p.camino(1, 0).conectado);
        assertTrue(p.sinRespuesta(p.camino(1, 0)));
        // Sin energía para pagar un camino normal.
        assertTrue(p.energia[0] < p.precio(0, 1));
        float antes = p.energia[0];
        assertEquals(1, p.contraatacar(1));
        assertEquals(0, p.contraatacar(1));
        assertEquals("no ocupa hueco", 0, p.usados(0));
        pasar(p, .5f);
        assertTrue("aparta al otro casi hasta la mitad: " + p.camino(0, 1).avance, p.camino(0, 1).avance > 1.4f);
        pasar(p, 1.5f);
        assertTrue("deja de perder energía", p.energia[0] > antes);
    }

    @Test
    public void unDebilAguantaMasSiContraataca() {
        float[] cuanto = new float[2];
        for (int k = 0; k < 2; k++) {
            Partida p = fila(25, 2, 70, 2, 1);
            p.abrir(2, 1, 0);
            while (p.dueno[0] == 1 && p.segundos() < 60) {
                p.paso(Partida.PASO);
                if (k == 1) {
                    p.contraatacar(1);
                }
            }
            cuanto[k] = p.segundos();
        }
        assertTrue(cuanto[0] + " y " + cuanto[1], cuanto[1] > cuanto[0] * 1.8f);
    }

    @Test
    public void escudoHieloYFuria() {
        Partida p = fila(30, 2, 60, 2, 1);
        assertFalse("solo en las propias", p.usar(Potenciador.ESCUDO, 1));
        p.abrir(2, 1, 0);
        pasar(p, 1);
        assertTrue(p.usar(Potenciador.ESCUDO, 0));
        float e = p.energia[0];
        pasar(p, 3);
        assertTrue(p.energia[0] > e);
        Partida q = fila(30, 2, 60, 2, 1);
        q.abrir(2, 1, 0);
        pasar(q, 1.5f);
        q.usar(Potenciador.HIELO, -1);
        e = q.energia[1];
        float mia = q.energia[0];
        pasar(q, 3);
        assertEquals(e, q.energia[1], .001f);
        assertTrue(q.energia[0] > mia);
        float[] queda = new float[2];
        for (int k = 0; k < 2; k++) {
            Partida f = fila(80, 0, 90, 2, 1);
            f.abrir(1, 0, 1);
            pasar(f, 1);
            if (k == 1) {
                f.usar(Potenciador.FURIA, -1);
            }
            pasar(f, 4);
            queda[k] = f.energia[1];
        }
        assertTrue(90 - queda[1] > (90 - queda[0]) * 1.6f);
    }

    @Test
    public void lasCapsulasSeGananAlConquistar() {
        Mapa m = new Mapa(new float[] {4, 4, 1}, new float[] {1, 4, 11}, new float[] {100, 100, 100}, new int[] {1, 0, 2},
            new float[] {40, 5, 40}, SIN, new Potenciador[] {null, Potenciador.HIELO, null});
        Partida p = new Partida(m, 1);
        p.abrir(1, 0, 1);
        pasar(p, 4);
        assertNull(p.capsulas[1]);
        boolean visto = false;
        for (Suceso s : p.sucesos) {
            visto |= s.tipo == Suceso.Tipo.CAPSULA && s.dueno == 1 && s.antes == Potenciador.HIELO.ordinal();
        }
        assertTrue(visto);
    }

    @Test
    public void noCruzaCelulasNiPiedras() {
        Partida p = fila(90, 0, 10, 2, 10);
        assertEquals(Partida.Pega.TAPADO, p.pega(1, 0, 2));
        Mapa m = new Mapa(new float[] {1, 7}, new float[] {5, 5}, new float[] {100, 100}, new int[] {1, 2}, new float[] {50, 50},
            new float[][] {{4, 4, 4, 6}});
        assertFalse(m.libre(0, 1));
        assertFalse(m.conectado());
    }

    @Test
    public void sinEnergiaNoSeAbreYSiSeAgotaSeRecoge() {
        Partida p = fila(13, 0, 10, 2, 10);
        assertEquals(Partida.Pega.SIN_ENERGIA, p.pega(1, 0, 1));
        p.energia[0] = 15;
        assertTrue(p.abrir(1, 0, 1));
        p.energia[0] = 4;
        pasar(p, 1);
        assertNull(p.camino(0, 1));
        assertTrue(p.energia[0] > 4);
    }

    @Test
    public void dosCaminosDeFrenteSeEmpujan() {
        Partida p = fila(100, 2, 20, 2, 1);
        p.abrir(1, 0, 1);
        p.abrir(2, 1, 0);
        pasar(p, .6f);
        assertTrue(p.camino(0, 1).choca && p.camino(1, 0).choca);
        assertEquals(p.camino(0, 1).largo, p.camino(0, 1).avance + p.camino(1, 0).avance, .01f);
        pasar(p, 5);
        assertNull("gana el que tiene más energía", p.camino(1, 0));
        assertTrue(p.camino(0, 1).conectado);
    }

    @Test
    public void laVueltaRecogeElCaminoPropio() {
        Partida p = fila(60, 1, 60, 2, 10);
        p.abrir(1, 0, 1);
        pasar(p, 1);
        assertTrue(p.abrir(1, 1, 0));
        assertNull(p.camino(0, 1));
        assertNotNull(p.camino(1, 0));
    }

    @Test
    public void alConquistarSeSueltanSusCaminos() {
        Partida p = fila(100, 2, 14, 2, 50);
        p.abrir(2, 1, 2);
        p.energia[1] = 3;
        p.camino(1, 2).conectado = true;
        p.camino(1, 2).avance = 4;
        p.abrir(1, 0, 1);
        pasar(p, 4);
        assertEquals(1, p.dueno[1]);
        assertNull(p.camino(1, 2));
    }

    @Test
    public void ganarPerderYTopes() {
        Partida p = fila(100, 0, 50, 2, 5);
        assertFalse(p.terminada());
        p.dueno[2] = 0;
        assertTrue("no hace falta conquistar las que no son de nadie", p.ganada());
        p.dueno[0] = 2;
        assertTrue(p.perdida());
        Partida q = fila(99, 0, 50, 2, 5);
        pasar(q, 10);
        assertEquals(100, q.energia[0], .001f);
    }

    @Test
    public void laCopiaNoTocaLaOriginal() {
        Partida p = fila(60, 0, 10, 2, 20);
        p.abrir(1, 0, 1);
        pasar(p, .3f);
        float e = p.energia[0], av = p.camino(0, 1).avance;
        Partida c = p.copiar();
        pasar(c, 10);
        assertEquals(e, p.energia[0], 0);
        assertEquals(av, p.camino(0, 1).avance, 0);
        assertEquals(0, p.dueno[1]);
    }
}
