package com.duxman.diamantes.ia;

import static org.junit.Assert.*;

import com.duxman.diamantes.motor.Fase;
import com.duxman.diamantes.motor.Movimiento;
import com.duxman.diamantes.motor.Progreso;
import com.duxman.diamantes.motor.Tablero;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

public class GeneradorFasesTest {
    @Test
    public void milesDeFasesTienenFormaValidaYObjetivo() {
        for (int n = 1; n <= 5000; n++) {
            Fase f = GeneradorFases.construir(n, 1);
            assertTrue("forma " + n, GeneradorFases.formaValida(f.hueco));
            assertFalse("sin objetivo " + n, new Progreso(f).completado());
            f.nuevoTablero(new Random(n));
        }
    }

    @Test
    public void laMismaFaseSeRepiteIgual() {
        Fase a = GeneradorFases.construir(37, 1.3f);
        Fase b = GeneradorFases.construir(37, 1.3f);
        assertTrue(Arrays.deepEquals(a.hueco, b.hueco));
        assertTrue(Arrays.deepEquals(a.hielo, b.hielo));
        assertArrayEquals(a.recoger, b.recoger);
    }

    @Test
    public void quienJuegaMejorRecibeFasesMasExigentes() {
        ModeloJugador novato = new ModeloJugador();
        novato.precision = 0.35f;
        ModeloJugador experto = new ModeloJugador();
        experto.precision = 0.95f;
        float exigenciaNovato = 0;
        float exigenciaExperto = 0;
        Random r = new Random(5);
        for (int n = 6; n <= 20; n += 2) {
            // La misma persona de nivel medio juega las dos versiones de la fase.
            exigenciaNovato += gana(GeneradorFases.generar(n, novato), 0.5f, 30, r);
            exigenciaExperto += gana(GeneradorFases.generar(n, experto), 0.5f, 30, r);
        }
        assertTrue(exigenciaNovato + " > " + exigenciaExperto, exigenciaNovato > exigenciaExperto + 0.8f);
    }

    static float gana(Fase f, float acierto, int partidas, Random r) {
        int g = 0;
        for (int i = 0; i < partidas; i++) {
            g += GeneradorFases.jugar(f, acierto, f.movimientos, r) <= f.movimientos ? 1 : 0;
        }
        return g / (float) partidas;
    }

    @Test
    public void perderSeguidoBajaLaDificultad() {
        ModeloJugador j = new ModeloJugador();
        float antes = GeneradorFases.objetivo(30, j);
        float acierto = j.acierto();
        j.anotarFase(false, 0.7f);
        j.anotarFase(false, 0.7f);
        assertTrue(GeneradorFases.objetivo(30, j) > antes);
        assertTrue(j.acierto() < acierto);
    }

    @Test
    public void laMejorJugadaTieneCalidadUno() {
        Fase f = GeneradorFases.construir(4, 1);
        Tablero t = f.nuevoTablero(new Random(3));
        Progreso p = new Progreso(f);
        Movimiento m = Estratega.mejor(t, p);
        assertEquals(1f, Estratega.calidad(t, m, p), 0.001f);
    }
}
