package com.duxman.mus.ia;

import com.duxman.mus.mesa.Foto;
import com.duxman.mus.motor.Accion;
import com.duxman.mus.motor.Carta;
import com.duxman.mus.motor.Fase;
import com.duxman.mus.motor.Jugada;
import com.duxman.mus.motor.Lance;
import com.duxman.mus.motor.Partida;
import com.duxman.mus.motor.Reglas;
import com.duxman.mus.motor.Sena;

import java.util.Random;

/**
 * Decide mirando solo lo que se ve desde su asiento. Imagina muchos repartos posibles de las cartas que faltan,
 * que cuadren con lo que se ha dicho y con las señas vistas, y cuenta cuántas veces ganaría.
 */
public final class Inteligencia {
    public static final class Decision {
        public final Accion accion;
        public final int valor;
        /** Probabilidad de que su pareja gane el lance, o -1 si no viene al caso. */
        public final float gana;

        Decision(Accion accion, int valor, float gana) {
            this.accion = accion;
            this.valor = valor;
            this.gana = gana;
        }
    }

    private static final int REPARTOS = 320, INTENTOS = 70, MUESTRA = 90, ROBOS = 36;

    private final Reglas reglas;
    private final Random azar;
    /** Manos cualquiera, para saber cómo de buena es una. */
    private final Jugada[] muestra = new Jugada[MUESTRA];

    public Inteligencia(Reglas reglas, long semilla) {
        this.reglas = reglas;
        azar = new Random(semilla);
        int[] todas = new int[Carta.CUANTAS];
        for (int i = 0; i < todas.length; i++) {
            todas[i] = i;
        }
        for (int i = 0; i < MUESTRA; i++) {
            sacar(todas, todas.length, 4);
            muestra[i] = new Jugada(new int[] {todas[36], todas[37], todas[38], todas[39]}, reglas);
        }
    }

    /** Parte de las manos que esta jugada gana en un lance, entre las que podrían hablar. */
    public float fuerza(Jugada j, Lance l) {
        int gana = 0, hay = 0;
        for (Jugada m : muestra) {
            if (m.entra(l)) {
                hay++;
                gana += j.clave(l) > m.clave(l) ? 2 : j.clave(l) == m.clave(l) ? 1 : 0;
            }
        }
        return hay == 0 ? 1 : gana / 2f / hay;
    }

    public Decision decidir(Foto f, Temperamento t, Memoria memoria) {
        switch (f.fase) {
            case MUS:
                return mus(f, t);
            case DESCARTE:
                return new Decision(Accion.DESCARTAR, tirar(f), -1);
            default:
                return f.ultimoEnvite < 0 ? hablar(f, t) : contestar(f, t, memoria);
        }
    }

    // ---------------------------------------------------------------- imaginar repartos

    /** Pone al final de la lista {cuantas} cartas al azar de las {n} primeras. */
    private void sacar(int[] cartas, int n, int cuantas) {
        for (int i = 0; i < cuantas; i++) {
            int k = azar.nextInt(n - i), c = cartas[k];
            cartas[k] = cartas[n - 1 - i];
            cartas[n - 1 - i] = c;
        }
    }

    private boolean cuadra(Jugada j, Foto f, int asiento) {
        return (f.hayPares[asiento] < 0 || j.tienePares() == (f.hayPares[asiento] == 1))
            && (f.hayJuego[asiento] < 0 || j.tieneJuego() == (f.hayJuego[asiento] == 1))
            && Sena.values()[f.senas[asiento]].cumple(j);
    }

    private static final class Cuenta {
        /** Veces que gana mi pareja cada lance, de 0 a 1. */
        final float[] gana = new float[Lance.values().length];
        /** Tantos de ventaja si todo queda en paso. */
        float ventaja;
        /** Media de lo que valen nuestros pares o juego y los suyos en el lance que se juega. */
        float premioNuestro, premioSuyo;
    }

    private Cuenta imaginar(Foto f) {
        Cuenta c = new Cuenta();
        int[] resto = new int[Carta.CUANTAS - 4];
        int n = 0;
        for (int i = 0; i < Carta.CUANTAS; i++) {
            boolean mia = false;
            for (int m : f.cartas[f.yo]) {
                mia |= m == i;
            }
            if (!mia) {
                resto[n++] = i;
            }
        }
        Jugada[] j = new Jugada[4];
        j[f.yo] = new Jugada(f.cartas[f.yo], reglas);
        int[] veces = new int[c.gana.length];
        for (int v = 0; v < REPARTOS; v++) {
            int quedan = resto.length;
            // Se empieza cada vez por uno distinto, para no dar siempre lo mejor al mismo.
            for (int k = 0; k < 3; k++) {
                int a = f.yo + 1 + (k + v) % 3 & 3;
                Jugada buena = null;
                for (int i = 0; i < INTENTOS; i++) {
                    sacar(resto, quedan, 4);
                    buena = new Jugada(new int[] {resto[quedan - 1], resto[quedan - 2], resto[quedan - 3], resto[quedan - 4]}, reglas);
                    // Quien ha pedido mus no llevaba gran cosa, y quien se ha descartado habrá mejorado.
                    if (cuadra(buena, f, a) && (f.muses == 0 || i > INTENTOS / 2 || buena.reyes + buena.pares > 0 || azar.nextInt(3) > 0)) {
                        break;
                    }
                }
                j[a] = buena;
                quedan -= 4;
            }
            boolean juego = false;
            for (int l = 0; l < c.gana.length; l++) {
                Lance lance = Lance.values()[l];
                if (lance == Lance.PUNTO && juego) {
                    break;
                }
                int mejor = -1;
                for (int k = 0; k < 4; k++) {
                    int a = f.mano + k & 3;
                    if (j[a].entra(lance) && (mejor < 0 || j[a].clave(lance) > j[mejor].clave(lance))) {
                        mejor = a;
                    }
                }
                if (mejor < 0) {
                    continue;
                }
                juego |= lance == Lance.JUEGO;
                boolean nuestro = Partida.pareja(mejor) == Partida.pareja(f.yo);
                veces[l]++;
                c.gana[l] += nuestro ? 1 : 0;
                int tantos = lance == Lance.PARES || lance == Lance.JUEGO ? j[mejor].tantos(lance) + j[Partida.companero(mejor)].tantos(lance) : 1;
                c.ventaja += nuestro ? tantos : -tantos;
                if (lance == f.lance && lance != Lance.PUNTO) {
                    c.premioNuestro += j[f.yo].tantos(lance) + j[f.yo + 2 & 3].tantos(lance);
                    c.premioSuyo += j[f.yo + 1 & 3].tantos(lance) + j[f.yo + 3 & 3].tantos(lance);
                }
            }
        }
        for (int l = 0; l < c.gana.length; l++) {
            c.gana[l] = veces[l] == 0 ? .5f : c.gana[l] / veces[l];
        }
        c.ventaja /= REPARTOS;
        c.premioNuestro /= REPARTOS;
        c.premioSuyo /= REPARTOS;
        return c;
    }

    // ---------------------------------------------------------------- mus y descarte

    private Decision mus(Foto f, Temperamento t) {
        float v = imaginar(f).ventaja + (float) azar.nextGaussian() * (.1f + t.capricho * 4);
        if (azar.nextFloat() < t.farol * .15f) {
            v += 3;
        }
        return new Decision(v > t.corte ? Accion.CORTAR : Accion.MUS, 0, -1);
    }

    /** Lo buena que es una mano en conjunto, contra una cualquiera. */
    private float valor(Jugada j) {
        float v = 0;
        for (Jugada m : muestra) {
            v += Integer.signum(j.clave(Lance.GRANDE) - m.clave(Lance.GRANDE)) + .9f * Integer.signum(j.clave(Lance.CHICA) - m.clave(Lance.CHICA));
            if (j.tienePares() || m.tienePares()) {
                v += 1.2f * (j.clave(Lance.PARES) > m.clave(Lance.PARES) ? j.pares : -m.pares);
            }
            if (j.tieneJuego() || m.tieneJuego()) {
                v += 1.2f * (j.clave(Lance.JUEGO) > m.clave(Lance.JUEGO) ? j.tantos(Lance.JUEGO) : -m.tantos(Lance.JUEGO));
            } else {
                v += Integer.signum(j.suma - m.suma);
            }
        }
        return v / muestra.length;
    }

    /** Prueba las quince formas de descartarse robando varias veces con cada una. */
    private int tirar(Foto f) {
        int[] mias = f.cartas[f.yo], resto = new int[Carta.CUANTAS - 4];
        int n = 0;
        for (int i = 0; i < Carta.CUANTAS; i++) {
            if (i != mias[0] && i != mias[1] && i != mias[2] && i != mias[3]) {
                resto[n++] = i;
            }
        }
        int mejor = 15;
        float mejorValor = -Float.MAX_VALUE;
        int[] c = new int[4];
        for (int cuales = 1; cuales < 16; cuales++) {
            float v = 0;
            for (int k = 0; k < ROBOS; k++) {
                sacar(resto, n, 4);
                for (int i = 0; i < 4; i++) {
                    c[i] = (cuales & 1 << i) != 0 ? resto[n - 1 - i] : mias[i];
                }
                v += valor(new Jugada(c, reglas));
            }
            if (v > mejorValor) {
                mejorValor = v;
                mejor = cuales;
            }
        }
        return mejor;
    }

    // ---------------------------------------------------------------- envites

    /** Probabilidad aproximada de acabar ganando el juego con esos tantos. */
    private float llegar(int nuestros, int suyos) {
        if (nuestros >= reglas.tantos) {
            return 1;
        }
        if (suyos >= reglas.tantos) {
            return 0;
        }
        float falta = reglas.tantos - Math.max(nuestros, suyos);
        return (float) (1 / (1 + Math.exp(-(nuestros - suyos) / (4 + falta * .35))));
    }

    private int cuanto(Foto f, Temperamento t, float p) {
        int n = Partida.ENVITE_MINIMO;
        if (azar.nextFloat() < t.brio) {
            n += azar.nextInt(4);
        }
        if (p > .8f && azar.nextFloat() < t.brio) {
            n += 1 + azar.nextInt(5);
        }
        return Math.min(n, f.maximoEnvite());
    }

    private Decision hablar(Foto f, Temperamento t) {
        float p = imaginar(f).gana[f.lance.ordinal()];
        float siente = p + (float) azar.nextGaussian() * t.capricho;
        int nuestra = Partida.pareja(f.yo);
        int nuestros = f.tantos[nuestra], suyos = f.tantos[1 - nuestra];
        boolean apurados = suyos >= reglas.tantos - 6 && nuestros < suyos - 8;
        if (apurados && p > .5f || azar.nextFloat() < t.ordago * (p > .75f || p < .3f ? 1 : .3f)) {
            return new Decision(Accion.ORDAGO, 0, p);
        }
        if (siente > t.envida) {
            // A veces se calla una buena jugada para que envide otro.
            return azar.nextFloat() < .18f ? new Decision(Accion.PASO, 0, p) : new Decision(Accion.ENVIDAR, cuanto(f, t, siente), p);
        }
        if (azar.nextFloat() < t.farol * (p < .45f ? 1 : .5f)) {
            return new Decision(Accion.ENVIDAR, cuanto(f, t, .6f), p);
        }
        return new Decision(Accion.PASO, 0, p);
    }

    private Decision contestar(Foto f, Temperamento t, Memoria memoria) {
        Cuenta c = imaginar(f);
        float p = c.gana[f.lance.ordinal()];
        float credito = memoria == null ? Memoria.AL_EMPEZAR : memoria.credito[f.ultimoEnvite];
        boolean ordago = f.propuesto >= Partida.ORDAGO;
        // Quien envida suele llevar algo, y más cuanto más envida. Se le cree según lo visto otras veces.
        float cree = p - credito * p * (1 - p) * (ordago ? 1.1f : Math.min(1, .35f + .05f * f.propuesto));
        float siente = cree + (float) azar.nextGaussian() * t.capricho * .5f;
        int nuestra = Partida.pareja(f.yo);
        int nuestros = f.tantos[nuestra], suyos = f.tantos[1 - nuestra], deje = Math.max(1, f.querido);
        float siNo = llegar(nuestros, suyos + deje);
        if (ordago) {
            return new Decision(siente > siNo + t.quiere || siNo == 0 ? Accion.QUIERO : Accion.NO_QUIERO, 0, p);
        }
        float exige = (f.propuesto - deje) / (2f * f.propuesto + c.premioNuestro + c.premioSuyo) + .06f + t.quiere;
        if (siente > Math.max(.62f, t.envida) && azar.nextFloat() < .2f + t.brio * .5f || azar.nextFloat() < t.farol * .12f) {
            boolean todo = siente > .9f && azar.nextFloat() < t.brio * .2f || azar.nextFloat() < t.ordago;
            return todo ? new Decision(Accion.ORDAGO, 0, p) : new Decision(Accion.ENVIDAR, cuanto(f, t, siente), p);
        }
        return new Decision(siente > exige || siNo == 0 ? Accion.QUIERO : Accion.NO_QUIERO, 0, p);
    }

    // ---------------------------------------------------------------- consejos

    /** Cuenta con palabras lo que haría en este asiento. */
    public static String explicar(Foto f, Decision d) {
        if (f.fase == Fase.DESCARTE) {
            int tira = Integer.bitCount(d.valor);
            return tira == 4 ? "Yo las tiraría todas" : tira == 1 ? "Yo tiraría solo la marcada" : "Yo tiraría las " + tira + " marcadas";
        }
        String s;
        switch (d.accion) {
            case MUS:
                return "Yo pediría mus: esto se puede mejorar";
            case CORTAR:
                return "Yo cortaría: es buena mano";
            case PASO:
                s = "Yo pasaría";
                break;
            case ENVIDAR:
                s = f.ultimoEnvite < 0 ? "Yo envidaría " + d.valor : "Yo subiría " + d.valor;
                break;
            case ORDAGO:
                s = "¡Yo echaría un órdago!";
                break;
            case QUIERO:
                s = "Yo querría";
                break;
            default:
                s = "Yo no querría";
                break;
        }
        return s + ". Ganáis " + Math.round(d.gana * 10) + " de cada 10";
    }
}
