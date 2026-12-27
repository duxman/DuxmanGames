package com.duxman.diamantes.motor;

import java.util.ArrayList;
import java.util.List;

/** Todo lo que ocurre en una reacción: qué se rompe, qué nace y qué cae. La vista lo anima. */
public final class Paso {
    public static final class Rotura {
        public final Gema gema;
        public final int f, c;

        Rotura(Gema gema, int f, int c) {
            this.gema = gema;
            this.f = f;
            this.c = c;
        }
    }

    /** Disparo de una gema potenciadora. */
    public static final class Disparo {
        public final Poder poder;
        public final int f, c, grosor, color;

        Disparo(Poder poder, int f, int c, int grosor, int color) {
            this.poder = poder;
            this.f = f;
            this.c = c;
            this.grosor = grosor;
            this.color = color;
        }
    }

    public static final class Creacion {
        public final Gema gema;
        public final int f, c;

        Creacion(Gema gema, int f, int c) {
            this.gema = gema;
            this.f = f;
            this.c = c;
        }
    }

    public static final class Caida {
        public final Gema gema;
        /** Fila de salida; negativa si la gema es nueva y entra por arriba. */
        public final int desde, hasta, c;

        Caida(Gema gema, int desde, int hasta, int c) {
            this.gema = gema;
            this.desde = desde;
            this.hasta = hasta;
            this.c = c;
        }
    }

    public final List<Rotura> roturas = new ArrayList<Rotura>();
    public final List<Disparo> disparos = new ArrayList<Disparo>();
    public final List<Creacion> creaciones = new ArrayList<Creacion>();
    public final List<Caida> caidas = new ArrayList<Caida>();
    /** Casillas {fila, columna} cuyo hielo ha perdido una capa. */
    public final List<int[]> hielos = new ArrayList<int[]>();
    public int puntos;
    public int cascada;
}
