package com.duxman.mus.ia;

import com.duxman.mus.mesa.Foto;
import com.duxman.mus.mesa.Mesa;
import com.duxman.mus.mesa.Personaje;
import com.duxman.mus.mesa.Puesto;
import com.duxman.mus.motor.Accion;
import com.duxman.mus.motor.Fase;
import com.duxman.mus.motor.Lance;
import com.duxman.mus.motor.Partida;
import com.duxman.mus.motor.Reglas;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class InteligenciaTest {
    private static Mesa mesa(long semilla, Temperamento a, Temperamento b) {
        Puesto[] p = new Puesto[4];
        for (int i = 0; i < 4; i++) {
            p[i] = new Puesto(Personaje.values()[i], i % 2 == 0 ? a : b);
        }
        return new Mesa(p, semilla);
    }

    /** Cuenta lo que pasa en una partida de la máquina contra sí misma. */
    static final class Cuentas {
        int manos, muses, juegos, envites, ordagos, turnos;
        final int[] ganados = new int[2];
        double segundos;
    }

    private static void jugar(Mesa m, Reglas r, Cuentas c) {
        m.empezar(r);
        int numero = 0, muses = 0, juegos = 0;
        for (int i = 0; !m.partida().terminado(); i++) {
            assertTrue("se atasca", i < 2000000);
            m.avanzar(.1f);
            c.segundos += .1;
            Partida p = m.partida();
            if (p.fase == Fase.RECUENTO && m.foto(0).descubiertas) {
                if (numero != p.numero) {
                    numero = p.numero;
                    c.manos++;
                    c.muses += p.muses;
                    for (Lance l : Lance.values()) {
                        c.envites += p.resultados.get(l).envida >= 0 ? 1 : 0;
                        c.ordagos += p.resultados.get(l).estado == com.duxman.mus.motor.Resultado.Estado.ORDAGO ? 1 : 0;
                    }
                }
                if (!p.terminado()) {
                    // Sin personas, la mesa espera: se reparte a mano.
                    m.avanzar(.1f);
                    m.puestos[0].persona = true;
                    m.listo(0);
                    m.avanzar(.1f);
                    m.puestos[0].persona = false;
                }
            }
        }
        c.juegos += m.partida().juegos[0] + m.partida().juegos[1];
        c.ganados[0] += m.partida().juegos[0];
        c.ganados[1] += m.partida().juegos[1];
    }

    @Test
    public void todos_los_temperamentos_acaban_la_partida() {
        for (Temperamento a : Temperamento.values()) {
            for (Temperamento b : Temperamento.values()) {
                Cuentas c = new Cuentas();
                int cotos = Integer.getInteger("cotos", 2);
                for (int i = 0; i < cotos; i++) {
                    jugar(mesa(i * 31 + 5, a, b), new Reglas(true, true, 40, 3, 0, true), c);
                }
                System.out.printf("%-10s %-10s juegos %d-%d  manos/juego %.1f  mus/mano %.2f  envites/mano %.2f  ordagos/juego %.2f  min/juego %.1f%n", a, b,
                    c.ganados[0], c.ganados[1], c.manos / (float) c.juegos, c.muses / (float) c.manos, c.envites / (float) c.manos,
                    c.ordagos / (float) c.juegos, c.segundos / 60 / c.juegos);
            }
        }
    }

    @Test
    public void no_ve_las_cartas_ajenas_hasta_el_final() {
        Mesa m = mesa(3, Temperamento.SEGURO, Temperamento.LOCO);
        m.empezar(Reglas.habituales());
        for (int i = 0; i < 6000 && m.partida().fase != Fase.RECUENTO; i++) {
            m.avanzar(.1f);
            for (int a = 0; a < 4; a++) {
                Foto f = m.foto(a);
                for (int b = 0; b < 4 && !f.descubiertas; b++) {
                    if (a == b) {
                        assertNotNull(f.cartas[b]);
                    } else {
                        assertNull(f.cartas[b]);
                    }
                }
            }
        }
        assertEquals(Fase.RECUENTO, m.partida().fase);
    }

    private static Foto mano(int[] cartas, Lance l) {
        Foto f = new Foto();
        f.fase = Fase.LANCE;
        f.lance = l;
        f.turno = 0;
        f.cartas[0] = cartas;
        return f;
    }

    @Test
    public void el_seguro_envida_con_reyes_y_calla_sin_nada() {
        Inteligencia ia = new Inteligencia(Reglas.habituales(), 1);
        int envida = 0, calla = 0;
        for (int i = 0; i < 100; i++) {
            envida += ia.decidir(mano(new int[] {9, 19, 29, 8}, Lance.GRANDE), Temperamento.SEGURO, null).accion == Accion.ENVIDAR ? 1 : 0;
            calla += ia.decidir(mano(new int[] {3, 14, 25, 6}, Lance.GRANDE), Temperamento.SEGURO, null).accion == Accion.PASO ? 1 : 0;
        }
        assertTrue("envida " + envida, envida > 70);
        assertTrue("calla " + calla, calla > 90);
    }

    @Test
    public void tira_lo_que_estorba() {
        Inteligencia ia = new Inteligencia(Reglas.habituales(), 1);
        Foto f = mano(new int[] {9, 19, 29, 4}, null);
        f.fase = Fase.DESCARTE;
        assertEquals("con tres reyes y un cinco, tira el cinco", 8, ia.decidir(f, Temperamento.SEGURO, null).valor);
    }

    @Test
    public void la_foto_viaja_entera() {
        Mesa m = mesa(9, Temperamento.LOCO, Temperamento.FAROLERO);
        m.puestos[2].sentar("x", "Añ\"a\\", Personaje.CURA);
        m.empezar(Reglas.habituales());
        Random azar = new Random(1);
        for (int i = 0; i < 3000; i++) {
            m.avanzar(.1f);
            m.puestos[2].conectado = azar.nextBoolean();
            String s = m.foto(azar.nextInt(4)).aJson();
            assertTrue(s.length() < 3000);
            assertEquals(s, Foto.deJson(new com.badlogic.gdx.utils.JsonReader().parse(s)).aJson());
        }
    }
}
