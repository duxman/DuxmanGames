package com.duxman.multijuego;

import com.badlogic.gdx.ApplicationListener;
import com.duxman.celulas.JuegoCelulas;
import com.duxman.diamantes.JuegoDiamantes;
import com.duxman.multijuego.base.Anfitrion;
import com.duxman.multijuego.base.Ficha;
import com.duxman.multijuego.base.FichaExterna;
import com.duxman.torres.JuegoTorres;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Los juegos que salen en el menú. */
public final class Catalogo {
    private Catalogo() {
    }

    /**
     * Todos los juegos, en orden. Las dos pantallas del bingo son de Android, así que las abre quien arranca la app.
     */
    public static List<Ficha> juegos(Runnable abrirBombo, Runnable abrirCartones) {
        return Collections.unmodifiableList(Arrays.asList(diamantes(), torres(), celulas(), bingo(abrirBombo, abrirCartones)));
    }

    private static Ficha bingo(final Runnable abrirBombo, final Runnable abrirCartones) {
        return new FichaExterna("bingo", "Bingo", "En grupo, cada uno con su móvil", "Bombo", "Cartones") {
            @Override
            public String progreso() {
                return "Lleva el bombo o juega";
            }

            @Override
            public void abrir(int accion) {
                (accion == 0 ? abrirBombo : abrirCartones).run();
            }
        };
    }

    private static Ficha diamantes() {
        return new Ficha("diamantes", "Diamantes", "Junta gemas y rómpelo todo") {
            @Override
            public String progreso() {
                com.duxman.diamantes.vista.Guardado g = new com.duxman.diamantes.vista.Guardado();
                return "Fase " + g.fase + " · Nivel " + g.jugador.nivel();
            }

            @Override
            public ApplicationListener crear(Anfitrion a) {
                return new JuegoDiamantes(a);
            }
        };
    }

    private static Ficha torres() {
        return new Ficha("torres", "Torres", "Defiende tu castillo") {
            @Override
            public String progreso() {
                com.duxman.torres.vista.Guardado g = new com.duxman.torres.vista.Guardado();
                return "Fase " + g.fase + " · Nivel " + Math.round(g.jugador.habilidad);
            }

            @Override
            public ApplicationListener crear(Anfitrion a) {
                return new JuegoTorres(a);
            }
        };
    }

    private static Ficha celulas() {
        return new Ficha("celulas", "Células", "Conquista toda la placa") {
            @Override
            public String progreso() {
                com.duxman.celulas.vista.Guardado g = new com.duxman.celulas.vista.Guardado();
                return "Fase " + g.fase + " · Nivel " + Math.round(g.jugador.habilidad);
            }

            @Override
            public ApplicationListener crear(Anfitrion a) {
                return new JuegoCelulas(a);
            }
        };
    }
}
