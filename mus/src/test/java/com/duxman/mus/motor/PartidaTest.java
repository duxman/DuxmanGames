package com.duxman.mus.motor;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PartidaTest {
    private static final Reglas OCHO = Reglas.habituales();
    private static final Reglas CUATRO = new Reglas(false, false, 40, 3, Reglas.SIN_REAL, true);

    /** Cartas por su número; el palo cambia para que no se repitan. */
    private static int[] c(int... n) {
        int[] r = new int[4];
        for (int i = 0; i < 4; i++) {
            r[i] = Carta.de(n[i], i);
        }
        return r;
    }

    private static Jugada j(Reglas r, int... n) {
        return new Jugada(c(n), r);
    }

    /** Partida con la mano en el asiento 0 y estas cartas, con el mus ya cortado. */
    private static Partida con(Reglas r, int[] a, int[] b, int[] cc, int[] d) {
        Partida p = new Partida(r, new Random(1), 0, new int[2], new int[2]);
        p.ponerCartas(new int[][] {a, b, cc, d});
        assertTrue(p.hacer(0, Accion.CORTAR, 0));
        return p;
    }

    private static void paso(Partida p, int veces) {
        for (int i = 0; i < veces; i++) {
            assertTrue(p.hacer(p.turno, Accion.PASO, 0));
        }
    }

    @Test
    public void treses_y_doses_segun_lo_pactado() {
        assertEquals(12, OCHO.rango(Carta.de(3, 0)));
        assertEquals(1, OCHO.rango(Carta.de(2, 0)));
        assertEquals(10, OCHO.valor(Carta.de(3, 0)));
        assertEquals(3, CUATRO.valor(Carta.de(3, 0)));
        assertEquals(2, CUATRO.valor(Carta.de(2, 0)));
        assertEquals(Jugada.DUPLES, j(OCHO, 12, 3, 1, 2).pares);
        assertEquals(Jugada.NADA, j(CUATRO, 12, 3, 1, 2).pares);
        Reglas soloReyes = new Reglas(true, false, 30, 1, 0, false);
        assertEquals(Jugada.PAR, j(soloReyes, 12, 3, 1, 2).pares);
    }

    @Test
    public void orden_de_los_lances() {
        assertTrue(j(OCHO, 12, 3, 4, 1).clave(Lance.GRANDE) > j(OCHO, 12, 11, 11, 11).clave(Lance.GRANDE));
        assertTrue(j(OCHO, 1, 2, 12, 12).clave(Lance.CHICA) > j(OCHO, 1, 4, 4, 4).clave(Lance.CHICA));
        assertTrue(j(OCHO, 4, 4, 5, 5).clave(Lance.PARES) > j(OCHO, 12, 12, 12, 1).clave(Lance.PARES));
        assertTrue(j(OCHO, 4, 4, 4, 1).clave(Lance.PARES) > j(OCHO, 12, 12, 7, 1).clave(Lance.PARES));
        assertTrue(j(OCHO, 12, 12, 1, 1).clave(Lance.PARES) > j(OCHO, 11, 11, 10, 10).clave(Lance.PARES));
        assertEquals(Jugada.DUPLES, j(OCHO, 5, 5, 5, 5).pares);
        // 31, 32, 40, 37, 36, 35, 34 y 33.
        int[][] orden = {{12, 12, 12, 1}, {12, 12, 7, 5}, {12, 12, 11, 10}, {12, 11, 10, 7}, {12, 11, 10, 6}, {12, 11, 10, 5}, {12, 11, 10, 4}, {12, 11, 7, 6}};
        for (int i = 1; i < orden.length; i++) {
            assertTrue("orden " + i, j(OCHO, orden[i - 1]).clave(Lance.JUEGO) > j(OCHO, orden[i]).clave(Lance.JUEGO));
        }
        assertEquals(3, j(OCHO, 12, 12, 12, 1).tantos(Lance.JUEGO));
        assertEquals(2, j(OCHO, 12, 12, 7, 5).tantos(Lance.JUEGO));
    }

    @Test
    public void la_real_segun_lo_pactado() {
        int[] conSota = {Carta.de(7, 1), Carta.de(7, 2), Carta.de(7, 3), Carta.de(10, Carta.OROS)};
        int[] conRey = {Carta.de(7, 1), Carta.de(7, 2), Carta.de(7, 3), Carta.de(12, Carta.OROS)};
        int normal = j(OCHO, 12, 12, 12, 1).clave(Lance.JUEGO);
        for (int real = 0; real < 3; real++) {
            Reglas r = new Reglas(true, true, 40, 3, real, true);
            assertEquals(real > 0, new Jugada(conSota, r).clave(Lance.JUEGO) > normal);
            assertEquals(real == Reglas.REAL_FIGURA, new Jugada(conRey, r).clave(Lance.JUEGO) > normal);
        }
    }

    @Test
    public void todo_en_paso_cobra_lo_justo() {
        // 0: duples y 40. 1: nada (28). 2: 31 con medias. 3: par y 33.
        Partida p = con(OCHO, c(12, 12, 11, 11), c(10, 7, 6, 5), c(12, 12, 12, 1), c(7, 7, 10, 4));
        paso(p, 8);
        assertEquals(Lance.PARES, p.lance);
        assertArrayEquals(new int[] {1, 0, 1, 1}, p.hayPares);
        paso(p, 3);
        assertEquals(Lance.JUEGO, p.lance);
        assertArrayEquals(new int[] {1, 0, 1, 0}, p.hayJuego);
        // Grande 1, chica 1 (el as del 2), pares 3 + 2 y juego 2 + 3.
        assertEquals(Fase.RECUENTO, p.fase);
        assertArrayEquals(new int[] {12, 0}, p.tantos);
    }

    @Test
    public void el_deje_y_los_envites() {
        Partida p = con(OCHO, c(12, 11, 5, 4), c(12, 10, 6, 4), c(7, 6, 5, 4), c(11, 7, 5, 4));
        assertTrue(p.hacer(0, Accion.ENVIDAR, 2));
        assertFalse(p.hacer(2, Accion.QUIERO, 0));
        assertTrue(p.hacer(1, Accion.NO_QUIERO, 0));
        assertEquals("contesta también el compañero", 3, p.turno);
        assertTrue(p.hacer(3, Accion.ENVIDAR, 5));
        assertEquals(0, p.turno);
        assertTrue(p.hacer(0, Accion.NO_QUIERO, 0));
        assertTrue(p.hacer(2, Accion.NO_QUIERO, 0));
        assertArrayEquals("cobran los 2 ya queridos", new int[] {0, 2}, p.tantos);
        assertEquals(Lance.CHICA, p.lance);
        paso(p, 3);
        assertTrue(p.hacer(3, Accion.ENVIDAR, 2));
        assertTrue(p.hacer(0, Accion.NO_QUIERO, 0));
        assertTrue(p.hacer(2, Accion.QUIERO, 0));
        // Nadie tiene pares; nadie tiene juego: se va al punto.
        assertEquals(Resultado.Estado.NO_HAY, p.resultados.get(Lance.PARES).estado);
        assertEquals(Lance.PUNTO, p.lance);
        assertTrue(p.hacer(0, Accion.ENVIDAR, 2));
        assertTrue(p.hacer(1, Accion.QUIERO, 0));
        assertEquals(Fase.RECUENTO, p.fase);
        // Chica: 7-6-5-4 gana, 2. Punto: 12-10-6-4 suma 30, 2 + 1.
        assertArrayEquals(new int[] {2, 5}, p.tantos);
    }

    @Test
    public void en_empate_gana_la_mano() {
        Partida p = con(OCHO, c(12, 11, 5, 4), c(12, 11, 5, 4), c(7, 6, 5, 4), c(7, 6, 5, 4));
        assertEquals(0, p.mejor(Lance.GRANDE));
        p.mano = 1;
        assertEquals(1, p.mejor(Lance.GRANDE));
        assertEquals("la chica, el más cercano a la mano", 2, p.mejor(Lance.CHICA));
    }

    @Test
    public void el_ordago_querido_decide_el_juego() {
        Partida p = con(OCHO, c(12, 11, 5, 4), c(12, 12, 6, 4), c(7, 6, 5, 4), c(11, 7, 5, 4));
        assertTrue(p.hacer(0, Accion.ORDAGO, 0));
        assertFalse(p.hacer(1, Accion.ENVIDAR, 2));
        assertTrue(p.hacer(1, Accion.QUIERO, 0));
        assertEquals(1, p.ganador);
        assertArrayEquals(new int[] {0, 1}, p.juegos);
        p.seguir();
        assertArrayEquals(new int[] {0, 0}, p.tantos);
        assertEquals(1, p.mano);
    }

    @Test
    public void gana_quien_llega_antes_al_contar() {
        Partida p = new Partida(OCHO, new Random(1), 0, new int[] {39, 39}, new int[] {2, 0});
        p.ponerCartas(new int[][] {c(12, 11, 5, 4), c(1, 1, 6, 4), c(7, 6, 5, 4), c(11, 7, 5, 4)});
        p.hacer(0, Accion.CORTAR, 0);
        while (p.fase == Fase.LANCE) {
            paso(p, 1);
        }
        assertEquals("la grande se cuenta primero", 0, p.ganador);
        assertTrue(p.terminado());
        assertArrayEquals(new int[] {40, 39}, p.tantos);
    }

    @Test
    public void cualquier_partida_termina_y_no_repite_cartas() {
        Random azar = new Random(7);
        for (int v = 0; v < 300; v++) {
            Reglas r = new Reglas(azar.nextBoolean(), azar.nextBoolean(), 20 + azar.nextInt(31), 1 + azar.nextInt(3), azar.nextInt(3), true);
            Partida p = new Partida(r, azar);
            int pasos = 0;
            while (!p.terminado()) {
                assertTrue("no acaba", pasos++ < 100000);
                Set<Integer> vistas = new HashSet<Integer>();
                for (int[] mano : p.cartas) {
                    for (int k : mano) {
                        assertTrue("carta repetida", vistas.add(k));
                    }
                }
                assertTrue(p.tantos[0] <= r.tantos && p.tantos[1] <= r.tantos);
                if (p.fase == Fase.RECUENTO) {
                    p.seguir();
                    continue;
                }
                Accion a = Accion.values()[azar.nextInt(Accion.values().length)];
                if (a == Accion.ORDAGO && azar.nextInt(20) > 0 || a == Accion.CORTAR && azar.nextInt(5) > 0) {
                    continue;
                }
                p.hacer(p.turno < 0 ? azar.nextInt(4) : p.turno, a, a == Accion.DESCARTAR ? 1 + azar.nextInt(15) : 2 + azar.nextInt(4));
                p.sacarSucesos();
            }
        }
    }

    @Test
    public void las_senas_dicen_la_verdad() {
        assertEquals(Sena.TREINTA_Y_UNA, Sena.de(j(OCHO, 12, 12, 12, 1)));
        assertEquals(Sena.DUPLES, Sena.de(j(OCHO, 12, 3, 4, 4)));
        assertEquals(Sena.TRES_REYES, Sena.de(j(OCHO, 12, 3, 3, 4)));
        assertEquals(Sena.DOS_REYES, Sena.de(j(OCHO, 12, 3, 5, 4)));
        assertEquals(Sena.TRES_ASES, Sena.de(j(OCHO, 1, 2, 2, 4)).cumple(j(OCHO, 1, 2, 2, 4)) ? Sena.TRES_ASES : null);
        assertEquals(Sena.CIEGO, Sena.de(j(OCHO, 4, 5, 6, 7)));
        assertEquals(Sena.NINGUNA, Sena.de(j(OCHO, 12, 5, 6, 7)));
    }
}
