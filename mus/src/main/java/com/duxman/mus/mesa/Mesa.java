package com.duxman.mus.mesa;

import com.duxman.mus.ia.Inteligencia;
import com.duxman.mus.ia.Memoria;
import com.duxman.mus.ia.Temperamento;
import com.duxman.mus.motor.Accion;
import com.duxman.mus.motor.Fase;
import com.duxman.mus.motor.Lance;
import com.duxman.mus.motor.Partida;
import com.duxman.mus.motor.Reglas;
import com.duxman.mus.motor.Resultado;
import com.duxman.mus.motor.Sena;
import com.duxman.mus.motor.Suceso;

import java.util.LinkedList;
import java.util.Random;

/**
 * Lleva la partida: quién se sienta dónde, el ritmo de lo que se dice, las señas y los turnos de la máquina.
 * Vive en un solo móvil; los demás reciben su {@link Foto}. No es segura entre hilos.
 */
public final class Mesa {
    /** Lo que se espera a una persona en una partida con más gente antes de jugar por ella. */
    static final float PACIENCIA = 60, PACIENCIA_CUENTAS = 25;
    /** Con qué probabilidad un rival pilla una seña. */
    private static final float PILLAR = .12f;

    public final Puesto[] puestos = new Puesto[4];
    public final Memoria memoria = new Memoria();
    private final Random azar;
    private Partida partida;
    private Inteligencia ia;

    private final LinkedList<Suceso> cola = new LinkedList<Suceso>();
    private float espera;
    /** Tiempo desde que le toca al de ahora, y lo que tardará la máquina. */
    private float llevaTurno, tardanza;
    private int turnoVisto = -2;
    private final float[] descarteEn = new float[4];
    private final boolean[] listos = new boolean[4];
    private boolean aprendido;

    private final String[] dichos = {"", "", "", ""}, clases = {"", "", "", ""};
    private final int[] dichoN = new int[4];
    /** Seña hecha con las cartas de ahora y a quién le ha llegado (un bit por asiento). */
    private final Sena[] senas = {Sena.NINGUNA, Sena.NINGUNA, Sena.NINGUNA, Sena.NINGUNA};
    private final int[] senasVistas = new int[4];
    /** Cuándo hará su seña cada jugador de la máquina, o -1. */
    private final float[] senaEn = new float[4];

    private boolean pausada;
    private int version;

    public Mesa(Puesto[] puestos, long semilla) {
        System.arraycopy(puestos, 0, this.puestos, 0, 4);
        azar = new Random(semilla);
    }

    public static String limpiar(String s, int maximo) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; s != null && i < s.length() && b.length() < maximo; i++) {
            char c = s.charAt(i);
            if (c >= ' ' && !Character.isSurrogate(c) && c != 127) {
                b.append(c);
            }
        }
        return b.toString().trim();
    }

    /** Cambia cada vez que hay algo nuevo que enseñar. */
    public int version() {
        return version;
    }

    public void cambio() {
        version++;
    }

    public boolean empezada() {
        return partida != null;
    }

    public Partida partida() {
        return partida;
    }

    public void empezar(Reglas reglas) {
        empezar(new Partida(reglas, azar));
    }

    /** Empieza con el marcador de un coto que se dejó a medias. */
    public void empezar(Partida nueva) {
        partida = nueva;
        ia = new Inteligencia(nueva.reglas, azar.nextLong());
        cola.clear();
        for (int i = 0; i < 4; i++) {
            dichos[i] = "";
        }
        espera = .6f;
        cartasNuevas();
        recoger();
    }

    public void pausar(boolean si) {
        if (pausada != si) {
            pausada = si;
            cambio();
        }
    }

    public int personas() {
        int n = 0;
        for (Puesto p : puestos) {
            n += p.persona && p.conectado ? 1 : 0;
        }
        return n;
    }

    // ---------------------------------------------------------------- acciones

    public boolean hacer(int asiento, Accion a, int valor) {
        // Descartarse se puede mientras hablan los demás: cada uno va a lo suyo.
        if (partida == null || pausada || partida.fase != Fase.DESCARTE && (espera > 0 || !cola.isEmpty())) {
            return false;
        }
        int numero = partida.numero, muses = partida.muses;
        tantosAntes[0] = partida.tantos[0];
        tantosAntes[1] = partida.tantos[1];
        boolean descartaba = partida.fase == Fase.DESCARTE;
        if (!partida.hacer(asiento, a, valor)) {
            return false;
        }
        if (partida.numero != numero || descartaba && partida.fase != Fase.DESCARTE) {
            cartasNuevas();
        }
        if (partida.muses != muses) {
            for (int i = 0; i < 4; i++) {
                descarteEn[i] = .5f + azar.nextFloat() * 1.6f;
            }
        }
        recoger();
        return true;
    }

    /** Hace la seña que toca con las cartas que lleva. Devuelve cuál, o NINGUNA si no puede. */
    public Sena senalar(int asiento) {
        if (partida == null || !partida.reglas.senas || partida.fase == Fase.RECUENTO || senas[asiento] != Sena.NINGUNA) {
            return Sena.NINGUNA;
        }
        Sena s = Sena.de(partida.jugada(asiento));
        if (s != Sena.NINGUNA) {
            senas[asiento] = s;
            senasVistas[asiento] = 1 << asiento | 1 << Partida.companero(asiento);
            for (int k = 1; k < 4; k += 2) {
                if (azar.nextFloat() < PILLAR) {
                    senasVistas[asiento] |= 1 << (asiento + k & 3);
                }
            }
            cambio();
        }
        return s;
    }

    /** Ya ha visto las cuentas. Se reparte cuando están todos. */
    public void listo(int asiento) {
        if (partida != null && partida.fase == Fase.RECUENTO && !listos[asiento]) {
            listos[asiento] = true;
            cambio();
        }
    }

    private void cartasNuevas() {
        for (int i = 0; i < 4; i++) {
            senas[i] = Sena.NINGUNA;
            senasVistas[i] = 0;
            senaEn[i] = azar.nextFloat() < .85f ? .5f + azar.nextFloat() * 2 : -1;
            listos[i] = false;
        }
        aprendido = false;
        turnoVisto = -2;
    }

    private void recoger() {
        cola.addAll(partida.sacarSucesos());
        cambio();
    }

    // ---------------------------------------------------------------- el tiempo

    public void avanzar(float dt) {
        if (partida == null || pausada) {
            return;
        }
        senasDeLaMaquina(dt);
        if (espera > 0) {
            espera -= dt;
            if (espera <= 0 && cola.isEmpty()) {
                cambio();
            }
            return;
        }
        if (!cola.isEmpty()) {
            hablarSiguientes();
            return;
        }
        if (partida.fase == Fase.RECUENTO) {
            cuentas(dt);
            return;
        }
        if (partida.fase == Fase.DESCARTE) {
            descartes(dt);
            return;
        }
        int j = partida.turno;
        // Con otro turno, aunque sea del mismo jugador, el reloj vuelve a cero.
        if (turnoVisto != version) {
            turnoVisto = version;
            llevaTurno = 0;
            tardanza = .45f + azar.nextFloat() * .8f;
        }
        llevaTurno += dt;
        boolean maquina = puestos[j].juegaMaquina();
        if (maquina ? llevaTurno > tardanza : impaciente() && llevaTurno > PACIENCIA) {
            turnoDeLaMaquina(j);
        }
    }

    private boolean impaciente() {
        return personas() > 1;
    }

    private void senasDeLaMaquina(float dt) {
        if (partida.fase != Fase.MUS && partida.fase != Fase.LANCE) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            if (senaEn[i] > 0 && puestos[i].juegaMaquina()) {
                senaEn[i] -= dt;
                if (senaEn[i] <= 0) {
                    senalar(i);
                }
            }
        }
    }

    /** Suelta de golpe lo que dicen jugadores distintos; si uno repite, espera a que se lea lo anterior. */
    private void hablarSiguientes() {
        int hablan = 0;
        boolean varios = false;
        while (!cola.isEmpty()) {
            Suceso s = cola.getFirst();
            if (s.asiento < 0) {
                cola.removeFirst();
                espera = Math.max(espera, .5f);
                continue;
            }
            // Contestar a si hay pares o juego se hace a la vez; lo demás, de uno en uno.
            boolean pregunta = s.texto.endsWith(" sí") || s.texto.endsWith(" no");
            if (hablan != 0 && ((hablan & 1 << s.asiento) != 0 || !pregunta || !varios)) {
                break;
            }
            cola.removeFirst();
            hablan |= 1 << s.asiento;
            varios = pregunta;
            dichos[s.asiento] = conFrase(s);
            clases[s.asiento] = s.clase;
            dichoN[s.asiento]++;
            espera = Math.max(espera, pregunta ? 1.7f : s.clase.equals("ordago") ? 1.5f : s.clase.equals("carta") ? .35f : .8f);
        }
        cambio();
    }

    private String conFrase(Suceso s) {
        Puesto p = puestos[s.asiento];
        float gana = s.clase.equals("ordago") ? .8f : s.clase.equals("envite") ? .35f : s.clase.equals("si") || s.clase.equals("no") ? .1f : 0;
        if (s.texto.startsWith("Pares") || s.texto.startsWith("Juego")) {
            gana = 0;
        }
        if (p.juegaMaquina() && azar.nextFloat() < gana) {
            espera = Math.max(espera, 1.4f);
            return s.texto + "|" + p.personaje.frases[azar.nextInt(p.personaje.frases.length)];
        }
        return s.texto;
    }

    private void turnoDeLaMaquina(int j) {
        Temperamento t = puestos[j].persona ? Temperamento.SEGURO : puestos[j].temperamento;
        Inteligencia.Decision d = ia.decidir(foto(j), t, memoria);
        if (!hacer(j, d.accion, d.valor)) {
            // No debería pasar, pero la mesa no se puede quedar parada.
            Accion a = partida.fase == Fase.MUS ? Accion.MUS : partida.envida >= 0 ? Accion.NO_QUIERO : Accion.PASO;
            hacer(j, partida.fase == Fase.DESCARTE ? Accion.DESCARTAR : a, 15);
        }
    }

    private void descartes(float dt) {
        llevaTurno = turnoVisto == -3 ? llevaTurno + dt : 0;
        turnoVisto = -3;
        for (int i = 0; i < 4; i++) {
            if (!partida.descartado[i] && (puestos[i].juegaMaquina() ? llevaTurno > descarteEn[i] : impaciente() && llevaTurno > PACIENCIA)) {
                turnoDeLaMaquina(i);
                return;
            }
        }
    }

    private void cuentas(float dt) {
        if (!aprendido) {
            aprendido = true;
            llevaTurno = 0;
            memoria.aprender(foto(0), ia);
            cambio();
        }
        llevaTurno += dt;
        if (partida.terminado()) {
            return;
        }
        boolean todos = true;
        for (int i = 0; i < 4; i++) {
            todos &= listos[i] || puestos[i].juegaMaquina();
        }
        if (todos && personas() > 0 || impaciente() && llevaTurno > PACIENCIA_CUENTAS) {
            partida.seguir();
            for (int i = 0; i < 4; i++) {
                dichos[i] = "";
            }
            cartasNuevas();
            recoger();
        }
    }

    // ---------------------------------------------------------------- lo que ve cada uno

    public Foto foto(int asiento) {
        Foto f = new Foto();
        f.yo = asiento;
        f.pausada = pausada;
        for (int i = 0; i < 4; i++) {
            Puesto p = puestos[i];
            f.nombres[i] = p.comoSeLlama();
            f.personajes[i] = p.personaje.ordinal();
            f.temperamentos[i] = p.persona ? -1 : p.temperamento.ordinal();
            f.conectados[i] = p.conectado;
        }
        if (partida == null) {
            return f;
        }
        Partida m = partida;
        f.reglas = m.reglas;
        f.fase = m.fase;
        f.lance = m.lance;
        f.espera = espera > 0 || !cola.isEmpty();
        f.turno = f.espera ? -1 : m.turno;
        f.mano = m.mano;
        f.muses = m.muses;
        f.numero = m.numero;
        // Las cartas no se enseñan hasta que se oye el último «quiero».
        f.descubiertas = m.fase == Fase.RECUENTO && !f.espera;
        f.querido = m.querido;
        f.propuesto = m.propuesto;
        f.ultimoEnvite = m.envida;
        f.terminado = f.descubiertas && m.terminado();
        f.ganador = f.descubiertas ? m.ganador : -1;
        for (int i = 0; i < 2; i++) {
            f.tantos[i] = m.tantos[i];
            f.juegos[i] = m.juegos[i];
        }
        for (int i = 0; i < 4; i++) {
            f.cartas[i] = i == asiento || f.descubiertas ? m.cartas[i].clone() : null;
            f.tiradas[i] = m.tiradas[i];
            f.descartado[i] = m.descartado[i];
            f.listos[i] = listos[i];
            f.hayPares[i] = m.hayPares[i];
            f.hayJuego[i] = m.hayJuego[i];
            f.dichos[i] = dichos[i];
            f.clases[i] = clases[i];
            f.dichoN[i] = dichoN[i];
            f.senas[i] = (senasVistas[i] & 1 << asiento) != 0 ? senas[i].ordinal() : 0;
        }
        for (Lance l : Lance.values()) {
            Resultado r = m.resultados.get(l);
            int k = l.ordinal();
            f.estados[k] = r.estado.ordinal();
            f.enJuego[k] = r.tantos;
            f.envida[k] = r.envida;
            f.parejas[k] = r.pareja;
            f.cobrados[k] = r.cobrado;
        }
        if (m.fase == Fase.RECUENTO && !f.descubiertas) {
            // Quién gana, tampoco: se queda el marcador sin las cuentas de esta mano.
            for (Lance l : Lance.values()) {
                int k = l.ordinal();
                if (f.estado(l) != Resultado.Estado.NO_QUERIDO) {
                    f.parejas[k] = -1;
                }
                f.cobrados[k] = 0;
            }
            for (int i = 0; i < 2; i++) {
                if (m.ganador == i) {
                    f.juegos[i]--;
                }
                f.tantos[i] = tantosAntes[i];
            }
        }
        return f;
    }

    /** El marcador antes de la última jugada: es el que se ve hasta que se enseñan las cartas. */
    private final int[] tantosAntes = new int[2];
}
