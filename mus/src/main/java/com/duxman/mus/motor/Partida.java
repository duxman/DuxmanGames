package com.duxman.mus.motor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Las reglas del mus a cuatro, sin tiempos ni dibujos. Los asientos van de 0 a 3 en el sentido del juego;
 * 0 y 2 son una pareja y 1 y 3, la otra.
 */
public final class Partida {
    public static final int JUGADORES = 4, ENVITE_MINIMO = 2;

    public final Reglas reglas;
    private final Random azar;
    private final List<Integer> mazo = new ArrayList<Integer>();
    private final List<Integer> descartes = new ArrayList<Integer>();

    public final int[][] cartas = new int[JUGADORES][4];
    private final Jugada[] jugadas = new Jugada[JUGADORES];
    /** Cartas que tiró cada uno en el último descarte. */
    public final int[] tiradas = new int[JUGADORES];
    public final boolean[] descartado = new boolean[JUGADORES];
    private final int[] elegidas = new int[JUGADORES];

    public final int[] tantos = new int[2];
    public final int[] juegos = new int[2];
    /** El que habla primero. */
    public int mano;
    public Fase fase;
    public Lance lance;
    /** A quien le toca, o -1 si pueden varios (descarte) o ninguno (recuento). */
    public int turno;
    /** Veces que se ha dado mus en esta mano. */
    public int muses;
    /** Cambia en cada reparto. */
    public int numero;

    /** Lo ya querido en el lance y lo que se propone en total. Un órdago vale {@link #ORDAGO}. */
    public int querido, propuesto;
    public static final int ORDAGO = 1000;
    /** Quién hizo la última propuesta, o -1. */
    public int envida;
    private int pasos;

    public final Map<Lance, Resultado> resultados = new EnumMap<Lance, Resultado>(Lance.class);
    /** Qué contestó cada uno cuando se preguntó: -1 sin preguntar, 0 no, 1 sí. */
    public final int[] hayPares = new int[JUGADORES], hayJuego = new int[JUGADORES];
    /** Pareja que acaba de ganar el juego, o -1. */
    public int ganador;

    private final List<Suceso> sucesos = new ArrayList<Suceso>();

    public Partida(Reglas reglas, Random azar) {
        this(reglas, azar, azar.nextInt(JUGADORES), new int[2], new int[2]);
    }

    /** Sigue un coto empezado. */
    public Partida(Reglas reglas, Random azar, int mano, int[] tantos, int[] juegos) {
        this.reglas = reglas;
        this.azar = azar;
        this.mano = mano & 3;
        for (int i = 0; i < 2; i++) {
            this.tantos[i] = Math.max(0, Math.min(reglas.tantos - 1, tantos[i]));
            this.juegos[i] = Math.max(0, Math.min(reglas.juegos - 1, juegos[i]));
        }
        repartir();
    }

    public static int pareja(int asiento) {
        return asiento & 1;
    }

    public static int companero(int asiento) {
        return asiento + 2 & 3;
    }

    public boolean terminado() {
        return juegos[0] >= reglas.juegos || juegos[1] >= reglas.juegos;
    }

    public Jugada jugada(int asiento) {
        return jugadas[asiento];
    }

    /** Lo dicho desde la última vez que se preguntó. */
    public List<Suceso> sacarSucesos() {
        List<Suceso> l = new ArrayList<Suceso>(sucesos);
        sucesos.clear();
        return l;
    }

    // ---------------------------------------------------------------- reparto

    private void repartir() {
        mazo.clear();
        descartes.clear();
        for (int i = 0; i < Carta.CUANTAS; i++) {
            mazo.add(i);
        }
        barajar(mazo);
        for (int c = 0; c < 4; c++) {
            for (int j = 0; j < JUGADORES; j++) {
                cartas[mano + j & 3][c] = robar();
            }
        }
        numero++;
        muses = 0;
        ganador = -1;
        envida = -1;
        querido = propuesto = pasos = 0;
        lance = null;
        resultados.clear();
        for (Lance l : Lance.values()) {
            resultados.put(l, new Resultado());
        }
        for (int i = 0; i < JUGADORES; i++) {
            hayPares[i] = hayJuego[i] = -1;
            tiradas[i] = 0;
            descartado[i] = false;
            valorar(i);
        }
        fase = Fase.MUS;
        turno = mano;
        sucesos.add(new Suceso(-1, "reparto", ""));
    }

    private void barajar(List<Integer> l) {
        java.util.Collections.shuffle(l, azar);
    }

    private int robar() {
        if (mazo.isEmpty()) {
            // Se acabó la baraja: se vuelve a barajar lo tirado.
            mazo.addAll(descartes);
            descartes.clear();
            barajar(mazo);
        }
        return mazo.remove(mazo.size() - 1);
    }

    private void valorar(int j) {
        jugadas[j] = new Jugada(cartas[j], reglas);
    }

    /** Para las pruebas y ensayos: cambia las cartas de todos. */
    public void ponerCartas(int[][] nuevas) {
        for (int j = 0; j < JUGADORES; j++) {
            System.arraycopy(nuevas[j], 0, cartas[j], 0, 4);
            valorar(j);
        }
    }

    // ---------------------------------------------------------------- jugar

    public boolean puede(int j, Accion a, int valor) {
        if (j < 0 || j >= JUGADORES) {
            return false;
        }
        if (fase == Fase.DESCARTE) {
            return a == Accion.DESCARTAR && !descartado[j] && valor > 0 && valor < 16;
        }
        if (turno != j) {
            return false;
        }
        if (fase == Fase.MUS) {
            return a == Accion.MUS || a == Accion.CORTAR;
        }
        if (fase != Fase.LANCE) {
            return false;
        }
        switch (a) {
            case PASO:
                return envida < 0;
            case QUIERO:
            case NO_QUIERO:
                return envida >= 0;
            case ENVIDAR:
                return propuesto < ORDAGO && valor >= ENVITE_MINIMO && propuesto + valor <= Math.max(reglas.tantos, propuesto + ENVITE_MINIMO);
            case ORDAGO:
                return propuesto < ORDAGO;
            default:
                return false;
        }
    }

    public boolean hacer(int j, Accion a, int valor) {
        if (!puede(j, a, valor)) {
            return false;
        }
        switch (a) {
            case MUS:
                decir(j, "si", "Mus");
                turno = j + 1 & 3;
                if (turno == mano) {
                    fase = Fase.DESCARTE;
                    turno = -1;
                    muses++;
                }
                break;
            case CORTAR:
                decir(j, "no", "No hay mus");
                abrir(Lance.GRANDE);
                break;
            case DESCARTAR:
                elegidas[j] = valor;
                descartado[j] = true;
                tiradas[j] = Integer.bitCount(valor);
                decir(j, "carta", tiradas[j] == 1 ? "Una" : tiradas[j] == 2 ? "Dos" : tiradas[j] == 3 ? "Tres" : "Las cuatro");
                if (descartado[0] && descartado[1] && descartado[2] && descartado[3]) {
                    cambiar();
                }
                break;
            case PASO:
                decir(j, "paso", "Paso");
                pasos |= 1 << j;
                siguienteEnHablar(j);
                break;
            case ENVIDAR:
                proponer(j, propuesto + valor, envida < 0 ? valor == ENVITE_MINIMO ? "Envido" : "Envido " + valor : valor + " más");
                break;
            case ORDAGO:
                proponer(j, ORDAGO, "¡Órdago!");
                break;
            case QUIERO:
                decir(j, "si", propuesto >= ORDAGO ? "¡Quiero!" : "Quiero");
                aceptar();
                break;
            default:
                decir(j, "no", "No quiero");
                int c = companero(j);
                if ((pasos & 1 << c) == 0 && entra(c)) {
                    pasos |= 1 << j;
                    turno = c;
                } else {
                    rechazar();
                }
                break;
        }
        return true;
    }

    private void decir(int j, String clase, String texto) {
        sucesos.add(new Suceso(j, clase, texto));
    }

    private void cambiar() {
        for (int k = 0; k < JUGADORES; k++) {
            int j = mano + k & 3;
            for (int i = 0; i < 4; i++) {
                if ((elegidas[j] & 1 << i) != 0) {
                    // Primero se roba: si se acaba la baraja, no puede volver la carta que se está tirando.
                    int nueva = robar();
                    descartes.add(cartas[j][i]);
                    cartas[j][i] = nueva;
                }
            }
            descartado[j] = false;
            valorar(j);
        }
        fase = Fase.MUS;
        turno = mano;
        sucesos.add(new Suceso(-1, "reparto", ""));
    }

    private boolean entra(int j) {
        return jugadas[j].entra(lance);
    }

    // ---------------------------------------------------------------- lances

    private void abrir(Lance l) {
        fase = Fase.LANCE;
        lance = l;
        querido = propuesto = pasos = 0;
        envida = -1;
        if (l == Lance.PARES || l == Lance.JUEGO) {
            boolean[] hay = new boolean[2];
            for (int k = 0; k < JUGADORES; k++) {
                int j = mano + k & 3;
                boolean si = entra(j);
                (l == Lance.PARES ? hayPares : hayJuego)[j] = si ? 1 : 0;
                decir(j, si ? "si" : "no", l.nombre + (si ? " sí" : " no"));
                hay[pareja(j)] |= si;
            }
            if (!hay[0] || !hay[1]) {
                cerrar(hay[0] || hay[1] ? Resultado.Estado.SIN_RIVAL : Resultado.Estado.NO_HAY, 0);
                return;
            }
        }
        siguienteEnHablar(mano + 3 & 3);
    }

    /** Pasa el turno, o cierra el lance si ya han pasado todos los que pueden hablar. */
    private void siguienteEnHablar(int desde) {
        for (int k = 1; k <= JUGADORES; k++) {
            int j = desde + k & 3;
            if (entra(j) && (pasos & 1 << j) == 0) {
                turno = j;
                return;
            }
        }
        cerrar(Resultado.Estado.EN_PASO, 0);
    }

    private void proponer(int j, int total, String texto) {
        decir(j, total >= ORDAGO ? "ordago" : "envite", texto);
        querido = propuesto;
        propuesto = total;
        envida = j;
        pasos = 0;
        // Contesta la otra pareja: primero el que va detrás.
        turno = entra(j + 1 & 3) ? j + 1 & 3 : j + 3 & 3;
    }

    private void aceptar() {
        if (propuesto >= ORDAGO) {
            Resultado r = resultados.get(lance);
            r.estado = Resultado.Estado.ORDAGO;
            r.envida = envida;
            r.pareja = ganadora(lance);
            fase = Fase.RECUENTO;
            turno = -1;
            ganarJuego(r.pareja);
            return;
        }
        cerrar(Resultado.Estado.QUERIDO, propuesto);
    }

    private void rechazar() {
        int deje = Math.max(1, querido);
        int p = pareja(envida);
        Resultado r = resultados.get(lance);
        r.pareja = p;
        tantos[p] += deje;
        if (tantos[p] >= reglas.tantos) {
            r.estado = Resultado.Estado.NO_QUERIDO;
            r.tantos = deje;
            r.envida = envida;
            fase = Fase.RECUENTO;
            turno = -1;
            ganarJuego(p);
            return;
        }
        cerrar(Resultado.Estado.NO_QUERIDO, deje);
    }

    private void cerrar(Resultado.Estado estado, int cuantos) {
        Resultado r = resultados.get(lance);
        r.estado = estado;
        r.tantos = cuantos;
        r.envida = envida;
        turno = -1;
        switch (lance) {
            case GRANDE:
                abrir(Lance.CHICA);
                break;
            case CHICA:
                abrir(Lance.PARES);
                break;
            case PARES:
                abrir(Lance.JUEGO);
                break;
            case JUEGO:
                if (estado == Resultado.Estado.NO_HAY) {
                    abrir(Lance.PUNTO);
                } else {
                    contar();
                }
                break;
            default:
                contar();
                break;
        }
    }

    /** Quién gana el lance. En los empates, el que está más cerca de la mano. */
    public int mejor(Lance l) {
        int mejor = -1;
        for (int k = 0; k < JUGADORES; k++) {
            int j = mano + k & 3;
            if (jugadas[j].entra(l) && (mejor < 0 || jugadas[j].clave(l) > jugadas[mejor].clave(l))) {
                mejor = j;
            }
        }
        return mejor;
    }

    private int ganadora(Lance l) {
        return pareja(mejor(l));
    }

    private void contar() {
        fase = Fase.RECUENTO;
        turno = -1;
        for (Lance l : Lance.values()) {
            Resultado r = resultados.get(l);
            if (r.estado == Resultado.Estado.PENDIENTE || r.estado == Resultado.Estado.NO_HAY) {
                continue;
            }
            boolean deje = r.estado == Resultado.Estado.NO_QUERIDO;
            int p = deje ? r.pareja : ganadora(l);
            int suma = deje ? 0 : r.tantos;
            if (l == Lance.PARES || l == Lance.JUEGO) {
                suma += jugadas[p].tantos(l) + jugadas[p + 2].tantos(l);
            } else if (l == Lance.PUNTO) {
                suma += deje ? 0 : 1;
            } else if (r.estado == Resultado.Estado.EN_PASO) {
                suma = 1;
            }
            r.pareja = p;
            r.cobrado = suma;
            tantos[p] += suma;
            if (tantos[p] >= reglas.tantos) {
                // Gana quien llega antes al contar: lo que falte ya no cuenta.
                ganarJuego(p);
                return;
            }
        }
    }

    private void ganarJuego(int p) {
        tantos[p] = reglas.tantos;
        juegos[p]++;
        ganador = p;
    }

    /** Después de ver las cuentas, se reparte otra mano. */
    public void seguir() {
        if (fase != Fase.RECUENTO || terminado()) {
            return;
        }
        if (ganador >= 0) {
            tantos[0] = tantos[1] = 0;
        }
        mano = mano + 1 & 3;
        repartir();
    }
}
