package com.duxman.torres.motor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Reglas del juego, sin gráficos. Avanza a pasos fijos, así que la IA puede jugar copias
 * de la partida a toda velocidad y obtener lo mismo que vería la persona.
 */
public final class Partida {
    public static final float PASO = 1 / 30f;
    /** Radio y fuerza con los que cura un sanador (parte de la vida máxima por segundo). */
    private static final float RADIO_CURA = 1.3f, CURA = .05f;

    public final Fase fase;
    public final List<Torre> torres = new ArrayList<Torre>();
    public final List<Enemigo> enemigos = new ArrayList<Enemigo>();
    public final List<Proyectil> proyectiles = new ArrayList<Proyectil>();
    /** Solo se rellena si {@link #conSucesos}; quien los lee debe vaciar la lista. */
    public final List<Suceso> sucesos = new ArrayList<Suceso>();
    public boolean conSucesos;

    private final Torre[][] plano = new Torre[Mapa.COLUMNAS][Mapa.FILAS];
    private final Random azar;
    private int oro, vidas = Fase.VIDAS;
    /** Oleadas terminadas. */
    private int superadas;
    private Oleada actual;
    private float tiempo;
    private int[] salidos;
    private int porSalir;
    /** Suma, sobre los enemigos ya resueltos, de la parte de ruta que recorrieron (pesada por puntos). */
    private float avance, avancePosible;

    public Partida(Fase fase) {
        this.fase = fase;
        oro = fase.oroInicial;
        azar = new Random(fase.semilla);
    }

    /** Copia para que la IA simule. Solo entre oleadas, con el mapa vacío. */
    public Partida copiar() {
        if (enOleada()) {
            throw new IllegalStateException("No se copia una partida a media oleada");
        }
        Partida p = new Partida(fase);
        p.oro = oro;
        p.vidas = vidas;
        p.superadas = superadas;
        for (Torre t : torres) {
            Torre c = t.copiar();
            p.torres.add(c);
            p.plano[c.columna][c.fila] = c;
        }
        return p;
    }

    /** Lo necesario para seguir otro día. Si hay oleada en marcha, no se puede guardar. */
    public String aTexto() {
        if (enOleada()) {
            throw new IllegalStateException("No se guarda una partida a media oleada");
        }
        StringBuilder s = new StringBuilder();
        s.append(fase.numero).append(' ').append(fase.fuerza).append(' ').append(oro).append(' ')
            .append(vidas).append(' ').append(superadas);
        for (Torre t : torres) {
            s.append(' ').append(t.tipo.name()).append(' ').append(t.columna).append(' ').append(t.fila)
                .append(' ').append(t.nivel).append(' ').append(t.gastado);
        }
        return s.toString();
    }

    /** Número de fase de una partida guardada. */
    public static int faseDe(String texto) {
        return Integer.parseInt(texto.split(" ")[0]);
    }

    public static float fuerzaDe(String texto) {
        return Float.parseFloat(texto.split(" ")[1]);
    }

    /** Rehace la partida guardada con {@link #aTexto()} sobre su misma fase. */
    public static Partida deTexto(Fase fase, String texto) {
        String[] v = texto.split(" ");
        Partida p = new Partida(fase);
        p.oro = Integer.parseInt(v[2]);
        p.vidas = Integer.parseInt(v[3]);
        p.superadas = Integer.parseInt(v[4]);
        for (int i = 5; i + 4 < v.length; i += 5) {
            int c = Integer.parseInt(v[i + 1]), f = Integer.parseInt(v[i + 2]);
            if (!p.sePuedeConstruir(c, f)) {
                throw new IllegalArgumentException("Torre fuera de sitio");
            }
            Torre t = new Torre(TipoTorre.valueOf(v[i]), c, f);
            t.nivel = Math.max(1, Math.min(fase.nivelMaximo, Integer.parseInt(v[i + 3])));
            t.gastado = Integer.parseInt(v[i + 4]);
            t.sinEstrenar = false;
            p.torres.add(t);
            p.plano[c][f] = t;
        }
        return p;
    }

    // ------------------------------------------------------------ construir

    public boolean sePuedeConstruir(int c, int f) {
        return fase.mapa.libre(c, f) && plano[c][f] == null;
    }

    public Torre torreEn(int c, int f) {
        return fase.mapa.dentro(c, f) ? plano[c][f] : null;
    }

    /** Devuelve la torre, o null si no hay sitio, oro o aún no está disponible. */
    public Torre construir(TipoTorre tipo, int c, int f) {
        if (perdida() || !fase.disponible(tipo) || oro < tipo.coste || !sePuedeConstruir(c, f)) {
            return null;
        }
        oro -= tipo.coste;
        Torre t = new Torre(tipo, c, f);
        t.sinEstrenar = !enOleada();
        torres.add(t);
        plano[c][f] = t;
        return t;
    }

    public boolean alMaximo(Torre t) {
        return t.nivel >= fase.nivelMaximo;
    }

    public boolean mejorar(Torre t) {
        if (perdida() || alMaximo(t) || plano[t.columna][t.fila] != t) {
            return false;
        }
        int coste = t.tipo.costeMejora(t.nivel);
        if (oro < coste) {
            return false;
        }
        oro -= coste;
        t.gastado += coste;
        t.nivel++;
        return true;
    }

    public void vender(Torre t) {
        if (torres.remove(t)) {
            plano[t.columna][t.fila] = null;
            oro += t.valorVenta();
        }
    }

    // ------------------------------------------------------------ oleadas

    public void empezarOleada(Oleada o, int oroExtra) {
        if (enOleada() || terminada()) {
            return;
        }
        oro += oroExtra;
        actual = o;
        tiempo = 0;
        avance = avancePosible = 0;
        salidos = new int[o.grupos.size()];
        porSalir = o.total();
        for (Torre t : torres) {
            t.sinEstrenar = false;
            t.recarga = 0;
        }
    }

    /** Avanza {@link #PASO} segundos. */
    public void avanzar() {
        if (actual == null || perdida()) {
            return;
        }
        tiempo += PASO;
        salir();
        moverEnemigos();
        for (int i = 0; i < torres.size(); i++) {
            disparar(torres.get(i));
        }
        moverProyectiles();
        for (int i = enemigos.size() - 1; i >= 0; i--) {
            if (enemigos.get(i).fuera) {
                enemigos.remove(i);
            }
        }
        if (porSalir == 0 && enemigos.isEmpty() && !perdida()) {
            superadas++;
            actual = null;
            proyectiles.clear();
            int premio = premioOleada(superadas);
            oro += premio;
            suceso(Suceso.Tipo.OLEADA_SUPERADA, 0, 0, 0, 0, null, null, premio);
        }
    }

    /** Oro por aguantar la oleada número {@code n}. */
    public static int premioOleada(int n) {
        return 30 + 6 * n;
    }

    private void salir() {
        for (int i = 0; i < salidos.length; i++) {
            Grupo g = actual.grupos.get(i);
            while (salidos[i] < g.cantidad && tiempo >= g.espera + salidos[i] * g.cada) {
                salidos[i]++;
                porSalir--;
                float desvio = g.tipo == TipoEnemigo.JEFE ? 0 : (azar.nextFloat() - .5f) * .34f;
                Enemigo e = new Enemigo(g.tipo, actual.dureza, desvio);
                avancePosible += g.tipo.puntos;
                situar(e);
                e.antesX = e.x;
                e.antesY = e.y;
                enemigos.add(e);
            }
        }
    }

    private void situar(Enemigo e) {
        Mapa m = fase.mapa;
        boolean v = e.tipo.vuela;
        float x = m.x(e.recorrido, v), y = m.y(e.recorrido, v);
        float ux = m.x(e.recorrido + .1f, v) - m.x(e.recorrido - .1f, v);
        float uy = m.y(e.recorrido + .1f, v) - m.y(e.recorrido - .1f, v);
        float n = (float) Math.sqrt(ux * ux + uy * uy);
        if (n > 1e-4f) {
            x -= uy / n * e.desvio;
            y += ux / n * e.desvio;
        }
        e.x = x;
        e.y = y;
    }

    private void moverEnemigos() {
        for (int i = 0; i < enemigos.size(); i++) {
            Enemigo e = enemigos.get(i);
            e.antesX = e.x;
            e.antesY = e.y;
            e.recorrido += e.velocidad() * PASO;
            e.frio -= PASO;
            e.golpe += PASO;
            float largo = fase.mapa.largo(e.tipo.vuela);
            if (e.recorrido >= largo) {
                e.fuera = true;
                avance += e.tipo.puntos;
                vidas = Math.max(0, vidas - e.tipo.vidas);
                suceso(Suceso.Tipo.ESCAPE, e.x, e.y, 0, 0, null, e.tipo, e.tipo.vidas);
                continue;
            }
            situar(e);
            if (e.tipo == TipoEnemigo.SANADOR) {
                curarAlrededor(e);
            }
        }
    }

    private void curarAlrededor(Enemigo s) {
        for (int i = 0; i < enemigos.size(); i++) {
            Enemigo e = enemigos.get(i);
            if (e != s && !e.fuera && e.tipo != TipoEnemigo.SANADOR && e.vida < e.vidaMaxima
                && cerca(e, s.x, s.y, RADIO_CURA)) {
                e.vida = Math.min(e.vidaMaxima, e.vida + e.vidaMaxima * CURA * PASO);
            }
        }
    }

    private static boolean cerca(Enemigo e, float x, float y, float radio) {
        float dx = e.x - x, dy = e.y - y;
        return dx * dx + dy * dy <= radio * radio;
    }

    // ------------------------------------------------------------ disparos

    /** El enemigo a tiro al que menos le falta para llegar a la base. */
    private Enemigo blanco(Torre t) {
        Enemigo mejor = null;
        float menos = Float.MAX_VALUE, radio = t.alcance();
        for (int i = 0; i < enemigos.size(); i++) {
            Enemigo e = enemigos.get(i);
            if (e.fuera || e.tipo.vuela && !t.tipo.aire || !cerca(e, t.x, t.y, radio)) {
                continue;
            }
            float falta = (fase.mapa.largo(e.tipo.vuela) - e.recorrido) / e.tipo.velocidad;
            // El hielo reparte: prefiere a quien todavía no está frenado.
            if (t.tipo == TipoTorre.HIELO && e.frio > .4f) {
                falta += 1000;
            }
            if (falta < menos) {
                menos = falta;
                mejor = e;
            }
        }
        return mejor;
    }

    private void disparar(Torre t) {
        t.recarga -= PASO;
        if (t.recarga > 0) {
            return;
        }
        Enemigo e = blanco(t);
        if (e == null) {
            t.recarga = 0;
            return;
        }
        t.recarga += 1 / t.tipo.cadencia;
        t.angulo = (float) Math.atan2(e.y - t.y, e.x - t.x);
        float dano = t.tipo.dano(t.nivel);
        switch (t.tipo) {
            case LASER:
                suceso(Suceso.Tipo.LASER, t.x, t.y, e.x, e.y, t.tipo, null, t.nivel);
                herir(e, dano, t.tipo);
                break;
            case RAYO:
                encadenar(t, e, dano);
                break;
            default:
                proyectiles.add(new Proyectil(t, e));
                suceso(Suceso.Tipo.DISPARO, t.x, t.y, e.x, e.y, t.tipo, null, t.nivel);
                break;
        }
    }

    private void encadenar(Torre t, Enemigo primero, float dano) {
        float x = t.x, y = t.y;
        Enemigo e = primero;
        List<Enemigo> dados = new ArrayList<Enemigo>(TipoTorre.SALTOS + 1);
        while (e != null) {
            suceso(Suceso.Tipo.RAYO, x, y, e.x, e.y, t.tipo, null, dados.size());
            dados.add(e);
            herir(e, dano, t.tipo);
            x = e.x;
            y = e.y;
            e = null;
            if (dados.size() <= TipoTorre.SALTOS) {
                float menos = TipoTorre.DISTANCIA_SALTO * TipoTorre.DISTANCIA_SALTO;
                for (int i = 0; i < enemigos.size(); i++) {
                    Enemigo o = enemigos.get(i);
                    float d = (o.x - x) * (o.x - x) + (o.y - y) * (o.y - y);
                    if (!o.fuera && d < menos && !dados.contains(o)) {
                        menos = d;
                        e = o;
                    }
                }
            }
        }
    }

    private void moverProyectiles() {
        for (int i = proyectiles.size() - 1; i >= 0; i--) {
            Proyectil p = proyectiles.get(i);
            if (!p.blanco.fuera) {
                p.dx = p.blanco.x;
                p.dy = p.blanco.y;
            }
            p.antesX = p.x;
            p.antesY = p.y;
            float vx = p.dx - p.x, vy = p.dy - p.y;
            float d = (float) Math.sqrt(vx * vx + vy * vy), paso = Proyectil.VELOCIDAD * PASO;
            if (d > paso) {
                p.x += vx / d * paso;
                p.y += vy / d * paso;
                p.angulo = (float) Math.atan2(vy, vx);
                continue;
            }
            proyectiles.remove(i);
            impactar(p);
        }
    }

    private void impactar(Proyectil p) {
        float dano = p.tipo.dano(p.nivel);
        if (p.tipo.zona == 0) {
            if (!p.blanco.fuera) {
                suceso(Suceso.Tipo.IMPACTO, p.dx, p.dy, 0, 0, p.tipo, null, p.nivel);
                herir(p.blanco, dano, p.tipo);
            }
            return;
        }
        suceso(p.tipo == TipoTorre.HIELO ? Suceso.Tipo.HIELO : Suceso.Tipo.EXPLOSION,
            p.dx, p.dy, 0, 0, p.tipo, null, p.nivel);
        for (int i = 0; i < enemigos.size(); i++) {
            Enemigo e = enemigos.get(i);
            if (e.fuera || e.tipo.vuela && !p.tipo.aire || !cerca(e, p.dx, p.dy, p.tipo.zona)) {
                continue;
            }
            float freno = p.tipo.freno(p.nivel) * (e.tipo == TipoEnemigo.JEFE ? .5f : 1);
            if (freno > 0 && (e.frio <= 0 || freno >= e.freno)) {
                e.freno = freno;
                e.frio = TipoTorre.DURA_FRIO;
            }
            herir(e, e == p.blanco ? dano : dano * .7f, p.tipo);
        }
    }

    private void herir(Enemigo e, float dano, TipoTorre con) {
        if (e.fuera) {
            return;
        }
        e.vida -= dano * con.eficacia(e.tipo);
        e.golpe = 0;
        if (e.vida <= 0) {
            e.fuera = true;
            oro += e.tipo.oro();
            avance += e.tipo.puntos * e.recorrido / fase.mapa.largo(e.tipo.vuela);
            suceso(Suceso.Tipo.MUERTE, e.x, e.y, 0, 0, con, e.tipo, e.tipo.oro());
        }
    }

    private void suceso(Suceso.Tipo tipo, float x, float y, float x2, float y2, TipoTorre t, TipoEnemigo e, int n) {
        if (conSucesos) {
            sucesos.add(new Suceso(tipo, x, y, x2, y2, t, e, n));
        }
    }

    // ------------------------------------------------------------ estado

    public int oro() {
        return oro;
    }

    public int vidas() {
        return vidas;
    }

    public int superadas() {
        return superadas;
    }

    /** Enemigos de esta oleada que aún no han caído ni pasado. */
    public int quedan() {
        return enOleada() ? porSalir + enemigos.size() : 0;
    }

    public Oleada actual() {
        return actual;
    }

    public boolean enOleada() {
        return actual != null;
    }

    public boolean perdida() {
        return vidas <= 0;
    }

    public boolean ganada() {
        return !perdida() && superadas >= fase.oleadas;
    }

    public boolean terminada() {
        return perdida() || ganada();
    }

    /** De 0 a 1: hasta dónde llegaron de media los enemigos de la última oleada. */
    public float avanceMedio() {
        return avancePosible == 0 ? 0 : avance / avancePosible;
    }

    /** Juega de golpe lo que queda de la oleada. */
    public void terminarOleada() {
        while (actual != null && !perdida()) {
            avanzar();
        }
    }
}
