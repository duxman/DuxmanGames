package com.duxman.mus.mesa;

import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.duxman.mus.motor.Accion;
import com.duxman.mus.motor.Carta;
import com.duxman.mus.motor.Fase;
import com.duxman.mus.motor.Lance;
import com.duxman.mus.motor.Partida;
import com.duxman.mus.motor.Reglas;
import com.duxman.mus.motor.Resultado;

import java.io.IOException;
import java.io.StringWriter;
import java.util.Arrays;

/**
 * Lo que se ve desde un asiento. Es lo único que reciben la pantalla, los otros móviles y la inteligencia:
 * las cartas ajenas no están, así que nadie puede hacer trampas.
 */
public final class Foto {
    private static final int LANCES = Lance.values().length;

    public Reglas reglas = Reglas.habituales();
    public int yo;
    /** Null mientras se espera a que llegue la gente. */
    public Fase fase;
    public Lance lance;
    public int turno = -1, mano, muses, numero;
    /** Se está hablando: hay que esperar a que acaben. */
    public boolean espera;
    public boolean pausada;
    /** Las cartas están boca arriba. */
    public boolean descubiertas;
    public final int[] tantos = new int[2], juegos = new int[2];
    public int querido, propuesto, ultimoEnvite = -1;
    public int ganador = -1;
    public boolean terminado;

    public final String[] nombres = {"", "", "", ""};
    public final int[] personajes = new int[4];
    /** Temperamento de la máquina, o -1 si es una persona. */
    public final int[] temperamentos = {-1, -1, -1, -1};
    /** Falso si es una persona que ha perdido la conexión. */
    public final boolean[] conectados = {true, true, true, true};
    /** Cartas de cada uno, o null si no se pueden ver. */
    public final int[][] cartas = new int[4][];
    public final int[] tiradas = new int[4];
    public final boolean[] descartado = new boolean[4], listos = new boolean[4];
    public final int[] hayPares = {-1, -1, -1, -1}, hayJuego = {-1, -1, -1, -1};
    /** Lo último que dijo cada uno y un número que cambia cada vez. */
    public final String[] dichos = {"", "", "", ""}, clases = {"", "", "", ""};
    public final int[] dichoN = new int[4];
    /** La seña que se le ha visto a cada uno con sus cartas de ahora. */
    public final int[] senas = new int[4];

    /** Un dato por lance. */
    public final int[] estados = new int[LANCES], enJuego = new int[LANCES], parejas = new int[LANCES], envida = new int[LANCES], cobrados = new int[LANCES];

    public Foto() {
        Arrays.fill(parejas, -1);
        Arrays.fill(envida, -1);
    }

    public Resultado.Estado estado(Lance l) {
        return Resultado.Estado.values()[estados[l.ordinal()]];
    }

    public boolean esPersona(int asiento) {
        return temperamentos[asiento] < 0;
    }

    public boolean meToca() {
        if (fase == null || pausada) {
            return false;
        }
        return fase == Fase.DESCARTE ? !descartado[yo] : !espera && turno == yo;
    }

    /** Lo máximo que se puede envidar o subir ahora. */
    public int maximoEnvite() {
        return Math.max(Partida.ENVITE_MINIMO, reglas.tantos - propuesto);
    }

    public boolean puede(Accion a) {
        if (!meToca()) {
            return false;
        }
        switch (a) {
            case MUS:
            case CORTAR:
                return fase == Fase.MUS;
            case DESCARTAR:
                return fase == Fase.DESCARTE;
            case PASO:
                return fase == Fase.LANCE && ultimoEnvite < 0;
            case QUIERO:
            case NO_QUIERO:
                return fase == Fase.LANCE && ultimoEnvite >= 0;
            default:
                return fase == Fase.LANCE && propuesto < Partida.ORDAGO;
        }
    }

    // ---------------------------------------------------------------- por la red

    public String aJson() {
        StringWriter s = new StringWriter();
        JsonWriter w = new JsonWriter(s);
        w.setOutputType(JsonWriter.OutputType.json);
        try {
            w.object().name("t").value("foto").name("yo").value(yo);
            w.name("reglas").array().value(reglas.ochoReyes).value(reglas.ochoPitos).value(reglas.tantos).value(reglas.juegos)
                .value(reglas.real).value(reglas.senas).pop();
            w.name("fase").value(fase == null ? -1 : fase.ordinal()).name("lance").value(lance == null ? -1 : lance.ordinal());
            w.name("turno").value(turno).name("mano").value(mano).name("muses").value(muses).name("numero").value(numero);
            w.name("espera").value(espera).name("pausada").value(pausada).name("descubiertas").value(descubiertas);
            w.name("querido").value(querido).name("propuesto").value(propuesto).name("ultimo").value(ultimoEnvite);
            w.name("ganador").value(ganador).name("terminado").value(terminado);
            w.name("nombres").array();
            for (String n : nombres) {
                w.value(n);
            }
            w.pop().name("dichos").array();
            for (String n : dichos) {
                w.value(n);
            }
            w.pop().name("clases").array();
            for (String n : clases) {
                w.value(n);
            }
            w.pop().name("cartas").array();
            for (int[] c : cartas) {
                w.array();
                if (c != null) {
                    for (int v : c) {
                        w.value(v);
                    }
                }
                w.pop();
            }
            w.pop();
            numeros(w, "tantos", tantos);
            numeros(w, "juegos", juegos);
            numeros(w, "personajes", personajes);
            numeros(w, "temperamentos", temperamentos);
            numeros(w, "tiradas", tiradas);
            numeros(w, "pares", hayPares);
            numeros(w, "juego", hayJuego);
            numeros(w, "dichoN", dichoN);
            numeros(w, "senas", senas);
            numeros(w, "estados", estados);
            numeros(w, "enJuego", enJuego);
            numeros(w, "parejas", parejas);
            numeros(w, "envida", envida);
            numeros(w, "cobrados", cobrados);
            siNo(w, "conectados", conectados);
            siNo(w, "descartado", descartado);
            siNo(w, "listos", listos);
            w.pop();
            w.close();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return s.toString();
    }

    private static void numeros(JsonWriter w, String nombre, int[] v) throws IOException {
        w.name(nombre).array();
        for (int x : v) {
            w.value(x);
        }
        w.pop();
    }

    private static void siNo(JsonWriter w, String nombre, boolean[] v) throws IOException {
        w.name(nombre).array();
        for (boolean x : v) {
            w.value(x);
        }
        w.pop();
    }

    /** Lee una foto que llega por la red. Lanza IllegalArgumentException si no tiene sentido. */
    public static Foto deJson(JsonValue j) {
        Foto f = new Foto();
        try {
            JsonValue r = j.get("reglas");
            f.reglas = new Reglas(r.getBoolean(0), r.getBoolean(1), r.getInt(2), r.getInt(3), r.getInt(4), r.getBoolean(5));
            f.yo = entre(j.getInt("yo"), 0, 3);
            int fase = entre(j.getInt("fase"), -1, Fase.values().length - 1), lance = entre(j.getInt("lance"), -1, LANCES - 1);
            f.fase = fase < 0 ? null : Fase.values()[fase];
            f.lance = lance < 0 ? null : Lance.values()[lance];
            exigir(f.fase != Fase.LANCE || f.lance != null);
            f.turno = entre(j.getInt("turno"), -1, 3);
            f.mano = entre(j.getInt("mano"), 0, 3);
            f.muses = j.getInt("muses");
            f.numero = j.getInt("numero");
            f.espera = j.getBoolean("espera");
            f.pausada = j.getBoolean("pausada");
            f.descubiertas = j.getBoolean("descubiertas");
            f.querido = entre(j.getInt("querido"), 0, Partida.ORDAGO);
            f.propuesto = entre(j.getInt("propuesto"), 0, Partida.ORDAGO);
            f.ultimoEnvite = entre(j.getInt("ultimo"), -1, 3);
            f.ganador = entre(j.getInt("ganador"), -1, 1);
            f.terminado = j.getBoolean("terminado");
            for (int i = 0; i < 4; i++) {
                f.nombres[i] = Mesa.limpiar(j.get("nombres").getString(i), 14);
                f.dichos[i] = Mesa.limpiar(j.get("dichos").getString(i), 80);
                f.clases[i] = j.get("clases").getString(i);
                JsonValue c = j.get("cartas").get(i);
                if (c.size == 4) {
                    f.cartas[i] = new int[4];
                    for (int k = 0; k < 4; k++) {
                        f.cartas[i][k] = entre(c.getInt(k), 0, Carta.CUANTAS - 1);
                    }
                }
            }
            exigir(f.fase == null || f.cartas[f.yo] != null);
            for (int i = 0; f.descubiertas && i < 4; i++) {
                exigir(f.cartas[i] != null);
            }
            leer(j, "tantos", f.tantos, 0, 100);
            leer(j, "juegos", f.juegos, 0, Reglas.MAX_JUEGOS);
            leer(j, "personajes", f.personajes, 0, Personaje.values().length - 1);
            leer(j, "temperamentos", f.temperamentos, -1, com.duxman.mus.ia.Temperamento.values().length - 1);
            leer(j, "tiradas", f.tiradas, 0, 4);
            leer(j, "pares", f.hayPares, -1, 1);
            leer(j, "juego", f.hayJuego, -1, 1);
            leer(j, "dichoN", f.dichoN, 0, Integer.MAX_VALUE);
            leer(j, "senas", f.senas, 0, com.duxman.mus.motor.Sena.values().length - 1);
            leer(j, "estados", f.estados, 0, Resultado.Estado.values().length - 1);
            leer(j, "enJuego", f.enJuego, 0, Partida.ORDAGO);
            leer(j, "parejas", f.parejas, -1, 1);
            leer(j, "envida", f.envida, -1, 3);
            leer(j, "cobrados", f.cobrados, 0, 100);
            leer(j, "conectados", f.conectados);
            leer(j, "descartado", f.descartado);
            leer(j, "listos", f.listos);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            // Falta algo o es de otro tipo.
            throw new IllegalArgumentException(e);
        }
        return f;
    }

    private static void exigir(boolean bien) {
        if (!bien) {
            throw new IllegalArgumentException("Foto sin sentido");
        }
    }

    private static int entre(int v, int min, int max) {
        exigir(v >= min && v <= max);
        return v;
    }

    private static void leer(JsonValue j, String nombre, int[] donde, int min, int max) {
        for (int i = 0; i < donde.length; i++) {
            donde[i] = entre(j.get(nombre).getInt(i), min, max);
        }
    }

    private static void leer(JsonValue j, String nombre, boolean[] donde) {
        for (int i = 0; i < donde.length; i++) {
            donde[i] = j.get(nombre).getBoolean(i);
        }
    }
}
