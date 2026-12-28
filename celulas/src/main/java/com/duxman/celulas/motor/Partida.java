package com.duxman.celulas.motor;

import java.util.ArrayList;
import java.util.List;

/**
 * Las reglas. No sabe nada de dibujar ni de quién decide: la persona y la IA usan las mismas órdenes,
 * {@link #abrir} y {@link #cortar}. Se puede copiar para que la IA pruebe qué pasaría.
 */
public final class Partida {
    public static final int NADIE = 0, PERSONA = 1;
    public static final float PEQUENA = 50, MEDIANA = 100, GRANDE = 160;
    /** Energía con la que una célula gana su segundo y su tercer hueco para caminos. */
    public static final float PARA_DOS = 30, PARA_TRES = 80;
    public static final int MAX_CAMINOS = 3;
    /** Lo que cuesta cada unidad de camino. Queda dentro de él y se recupera o se lanza al cortarlo. */
    public static final float COSTE = 3;
    /** Duración de un paso de la partida, en segundos. */
    public static final float PASO = .05f;

    /** Lo mínimo con lo que se queda una célula al abrir un camino. */
    private static final float RESERVA = 2;
    private static final float VEL_CAMINO = 5, VEL_GOTA = 8;
    /**
     * Lo que se lleva cada camino, respecto a lo que produce su célula. Con uno la célula sigue creciendo;
     * con dos o tres sale más de lo que entra y se gastan las reservas.
     */
    private static final float POR_CAMINO = .7f;
    /** Con menos energía que esta, los caminos se reparten solo lo que se produce. */
    private static final float AGOTADA = 6;
    /** Lo que quita cada unidad de energía al atacar. */
    private static final float DANO = 1.3f;
    /** Segundo en que empieza la fiebre: desde ahí los ataques hacen cada vez más daño, para que nada se eternice. */
    public static final float FIEBRE = 90;
    private static final float EMPUJE = 1.6f;
    /** Lo que empuja de más un camino pegado a su célula. Baja a cero al llegar al otro lado. */
    private static final float EN_CASA = .6f;

    public final Mapa mapa;
    public final float[] energia;
    public final int[] dueno;
    /** Segundos que faltan para que una célula deje de contar como atacada. */
    public final float[] atacada;
    /** Huecos para caminos que ha ganado cada célula. No bajan aunque gaste energía; se pierden si la conquistan. */
    private final int[] huecos;
    /** Lo que lleva dentro cada célula hasta que alguien la conquista, o null. */
    public final Potenciador[] capsulas;
    /** Segundos de escudo que le quedan a cada célula. */
    public final float[] escudo;
    private float hielo, furia;
    /** Energía que sobra a una célula llena: se la llevan sus caminos en el paso siguiente. */
    private final float[] rebose;
    public final List<Camino> caminos = new ArrayList<Camino>();
    public final List<Gota> gotas = new ArrayList<Gota>();
    /** Lo que producen las colonias rivales respecto a la persona: en las primeras fases van más despacio. */
    private final float vigor;
    private float segundos;
    private float sobra;

    /** Lo ocurrido desde la última vez que se vació. En las copias es null y no se apunta nada. */
    public final List<Suceso> sucesos;

    public Partida(Mapa mapa, float vigor) {
        this(mapa, vigor, mapa.energia.clone(), mapa.dueno.clone(), new float[mapa.n], new float[mapa.n], new int[mapa.n],
            mapa.capsulas.clone(), new float[mapa.n], new ArrayList<Suceso>());
        for (int i = 0; i < mapa.n; i++) {
            huecos[i] = huecosCon(energia[i]);
        }
    }

    private Partida(Mapa mapa, float vigor, float[] energia, int[] dueno, float[] atacada, float[] rebose, int[] huecos,
                    Potenciador[] capsulas, float[] escudo, List<Suceso> sucesos) {
        this.mapa = mapa;
        this.vigor = vigor;
        this.energia = energia;
        this.dueno = dueno;
        this.atacada = atacada;
        this.rebose = rebose;
        this.huecos = huecos;
        this.capsulas = capsulas;
        this.escudo = escudo;
        this.sucesos = sucesos;
    }

    public Partida copiar() {
        Partida p = new Partida(mapa, vigor, energia.clone(), dueno.clone(), atacada.clone(), rebose.clone(), huecos.clone(),
            capsulas.clone(), escudo.clone(), null);
        p.hielo = hielo;
        p.furia = furia;
        for (Camino c : caminos) {
            p.caminos.add(c.copiar());
        }
        for (Gota g : gotas) {
            p.gotas.add(g.copiar());
        }
        p.segundos = segundos;
        return p;
    }

    // ---------------------------------------------------------------- consultas

    public float segundos() {
        return segundos;
    }

    /** Lo que quita ahora cada unidad de energía que ataca. */
    public float dano() {
        return DANO + Math.max(0, segundos - FIEBRE) / 45;
    }

    public boolean hayFiebre() {
        return segundos >= FIEBRE;
    }

    /** Energía por segundo que produce una célula. */
    public static float ritmo(float energia) {
        return 1.5f + energia / 40;
    }

    /** Huecos para caminos que da llegar a esta energía. */
    private static int huecosCon(float energia) {
        return energia >= PARA_TRES ? 3 : energia >= PARA_DOS ? 2 : 1;
    }

    /** Cuántos caminos puede tener a la vez una célula. Los contraataques van aparte. */
    public int huecos(int celula) {
        return huecos[celula];
    }

    /** Huecos que puede llegar a tener una célula por su tamaño. */
    public int maxHuecos(int celula) {
        return huecosCon(mapa.tope[celula]);
    }

    /** Huecos que ya están usando sus caminos. */
    public int usados(int celula) {
        int n = 0;
        for (int i = 0; i < caminos.size(); i++) {
            if (caminos.get(i).de == celula && !caminos.get(i).defensa) {
                n++;
            }
        }
        return n;
    }

    /** Si un camino va contra una célula y esta aún no le ha respondido. */
    public boolean sinRespuesta(Camino c) {
        return dueno[c.a] != NADIE && dueno[c.a] != dueno[c.de] && camino(c.a, c.de) == null;
    }

    public float hielo() {
        return hielo;
    }

    public float furia() {
        return furia;
    }

    public int salen(int celula) {
        int n = 0;
        for (int i = 0; i < caminos.size(); i++) {
            if (caminos.get(i).de == celula) {
                n++;
            }
        }
        return n;
    }

    /** Los caminos que llevan algo. Hacia una célula propia que está llena y no tiene por dónde soltarlo no sale nada. */
    private int salenActivos(int celula) {
        int n = 0;
        for (int i = 0; i < caminos.size(); i++) {
            Camino c = caminos.get(i);
            if (c.de == celula && !parado(c)) {
                n++;
            }
        }
        return n;
    }

    /** Si un camino refuerza a una célula que ya no puede aprovecharlo. */
    public boolean parado(Camino c) {
        return c.conectado && dueno[c.a] == dueno[c.de] && energia[c.a] >= mapa.tope[c.a] && salen(c.a) == 0;
    }

    public Camino camino(int de, int a) {
        for (int i = 0; i < caminos.size(); i++) {
            Camino c = caminos.get(i);
            if (c.de == de && c.a == a) {
                return c;
            }
        }
        return null;
    }

    public int celulasDe(int quien) {
        int n = 0;
        for (int d : dueno) {
            if (d == quien) {
                n++;
            }
        }
        return n;
    }

    /** Si una colonia sigue viva: le queda alguna célula, o energía en camino que podría conquistar otra. */
    private boolean viva(int quien) {
        if (celulasDe(quien) > 0) {
            return true;
        }
        for (Gota g : gotas) {
            if (g.dueno == quien) {
                return true;
            }
        }
        return false;
    }

    public boolean ganada() {
        for (int d : dueno) {
            if (d > PERSONA) {
                return false;
            }
        }
        for (Gota g : gotas) {
            if (g.dueno > PERSONA) {
                return false;
            }
        }
        return viva(PERSONA);
    }

    public boolean perdida() {
        return !viva(PERSONA);
    }

    public boolean terminada() {
        return ganada() || perdida();
    }

    public float precio(int de, int a) {
        return mapa.distancia(de, a) * COSTE;
    }

    /** Por qué no se puede abrir un camino. */
    public enum Pega { NINGUNA, AJENA, YA_ESTA, TAPADO, LLENA, SIN_ENERGIA }

    public Pega pega(int quien, int de, int a) {
        if (dueno[de] != quien || de == a) {
            return Pega.AJENA;
        }
        if (!mapa.libre(de, a)) {
            return Pega.TAPADO;
        }
        if (camino(de, a) != null) {
            return Pega.YA_ESTA;
        }
        if (atacaDesde(a, de)) {
            // Devolver un ataque siempre se puede.
            return Pega.NINGUNA;
        }
        if (usados(de) >= huecos[de]) {
            return Pega.LLENA;
        }
        return energia[de] < precio(de, a) + RESERVA ? Pega.SIN_ENERGIA : Pega.NINGUNA;
    }

    private boolean atacaDesde(int a, int de) {
        Camino c = camino(a, de);
        return c != null && dueno[a] != dueno[de];
    }

    // ----------------------------------------------------------------- órdenes

    /** Empieza un camino. Si había uno propio en sentido contrario, lo recoge y le da la vuelta. */
    public boolean abrir(int quien, int de, int a) {
        if (pega(quien, de, a) != Pega.NINGUNA) {
            return false;
        }
        Camino contrario = camino(a, de);
        if (contrario != null && dueno[a] == quien) {
            quitar(contrario, 1);
        }
        Camino c = new Camino(de, a, mapa.distancia(de, a));
        if (contrario != null && dueno[a] != quien) {
            c.defensa = true;
            c.rebote = c.largo / 2;
        }
        caminos.add(c);
        apuntar(Suceso.Tipo.ABRE, de, quien, 0, 0);
        return true;
    }

    /** Devuelve todos los ataques que recibe una colonia y que aún no tienen respuesta. */
    public int contraatacar(int quien) {
        int n = 0;
        for (Camino c : new ArrayList<Camino>(caminos)) {
            if (dueno[c.a] == quien && sinRespuesta(c) && abrir(quien, c.a, c.de)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Gasta un potenciador de la persona.
     *
     * @param celula la célula propia que lo recibe, si {@link Potenciador#conCelula}
     */
    public boolean usar(Potenciador que, int celula) {
        if (que.conCelula && (celula < 0 || dueno[celula] != PERSONA)) {
            return false;
        }
        switch (que) {
            case ESCUDO:
                escudo[celula] = Potenciador.DURA_ESCUDO;
                atacada[celula] = 0;
                break;
            case ENERGIA:
                sumar(celula, Potenciador.CUANTA_ENERGIA);
                break;
            case HIELO:
                hielo = Potenciador.DURA_HIELO;
                break;
            default:
                furia = Potenciador.DURA_FURIA;
                break;
        }
        return true;
    }

    /**
     * Corta un camino propio.
     *
     * @param punto por dónde, de 0 (junto a su célula) a 1 (en la punta). Lo que queda del lado de la célula vuelve
     *              a ella; el resto sale lanzado hacia el destino.
     */
    public boolean cortar(int quien, Camino c, float punto) {
        if (dueno[c.de] != quien || !caminos.contains(c)) {
            return false;
        }
        quitar(c, Math.max(0, Math.min(1, punto)));
        apuntar(Suceso.Tipo.CORTA, c.de, quien, 0, 0);
        return true;
    }

    private void quitar(Camino c, float punto) {
        caminos.remove(c);
        Camino enfrente = c.choca ? camino(c.a, c.de) : null;
        if (enfrente != null) {
            enfrente.choca = false;
        }
        float vuelve = c.carga() * punto, va = c.carga() - vuelve;
        if (vuelve > .01f) {
            soltar(c, c.de, vuelve, c.avance * punto / 2);
        }
        if (va > .01f) {
            soltar(c, c.a, va, c.avance * (1 + punto) / 2);
        }
    }

    private void soltar(Camino c, int hacia, float cuanta, float donde) {
        float t = donde / c.largo;
        gotas.add(new Gota(dueno[c.de], hacia, cuanta, mapa.x[c.de] + (mapa.x[c.a] - mapa.x[c.de]) * t,
            mapa.y[c.de] + (mapa.y[c.a] - mapa.y[c.de]) * t));
    }

    private void apuntar(Suceso.Tipo tipo, int celula, int quien, int antes, float cuanta) {
        if (sucesos != null) {
            sucesos.add(new Suceso(tipo, celula, quien, antes, cuanta));
        }
    }

    // ------------------------------------------------------------------ tiempo

    /** Avanza en pasos fijos, para que vaya igual en todos los móviles. */
    public void avanzar(float dt) {
        sobra += dt;
        while (sobra >= PASO && !terminada()) {
            sobra -= PASO;
            paso(PASO);
        }
    }

    public void paso(float dt) {
        segundos += dt;
        hielo = Math.max(0, hielo - dt);
        furia = Math.max(0, furia - dt);
        int n = mapa.n;
        // Lo que lleva cada camino en este paso, según su célula.
        float[] caudal = new float[n];
        for (int i = 0; i < n; i++) {
            escudo[i] = Math.max(0, escudo[i] - dt);
            if (dueno[i] == NADIE || congelada(i)) {
                continue;
            }
            float produce = ritmo(energia[i]) * (dueno[i] > PERSONA ? vigor : 1) * dt, crece = produce;
            int salidas = salenActivos(i);
            if (salidas > 0) {
                float cada = energia[i] < AGOTADA ? Math.min(POR_CAMINO, 1f / salidas) * produce : POR_CAMINO * produce;
                crece -= cada * salidas;
                caudal[i] = (cada + rebose[i] / salidas) * (furia > 0 && dueno[i] == PERSONA ? 2 : 1);
            }
            if (atacada[i] > 0) {
                // Mientras la atacan no crece.
                crece = Math.min(0, crece);
                atacada[i] -= dt;
            }
            rebose[i] = 0;
            sumar(i, crece);
        }
        for (int i = caminos.size() - 1; i >= 0; i--) {
            // Al conquistar o quedarse sin energía desaparecen caminos a mitad del recorrido.
            if (i < caminos.size()) {
                mover(caminos.get(i), caudal, dt);
            }
        }
        for (int i = gotas.size() - 1; i >= 0; i--) {
            Gota g = gotas.get(i);
            float dx = mapa.x[g.hacia] - g.x, dy = mapa.y[g.hacia] - g.y;
            float d = (float) Math.sqrt(dx * dx + dy * dy), v = VEL_GOTA * dt;
            if (d > v) {
                g.x += dx / d * v;
                g.y += dy / d * v;
            } else {
                gotas.remove(i);
                apuntar(Suceso.Tipo.LLEGA, g.hacia, g.dueno, dueno[g.hacia], g.energia);
                entregar(g.hacia, g.dueno, g.energia);
            }
        }
    }

    /** Si una célula es de un rival y los rivales están congelados. */
    public boolean congelada(int celula) {
        return hielo > 0 && dueno[celula] > PERSONA;
    }

    private void mover(Camino c, float[] caudal, float dt) {
        if (c.conectado) {
            if (parado(c) || caudal[c.de] <= 0) {
                return;
            }
            entregar(c.a, dueno[c.de], caudal[c.de]);
            return;
        }
        Camino enfrente = camino(c.a, c.de);
        if (enfrente != null && dueno[c.a] != dueno[c.de]) {
            if (!c.choca && c.avance + enfrente.avance >= c.largo - .01f) {
                c.choca = enfrente.choca = true;
                enfrente.conectado = false;
                enfrente.avance = c.largo - c.avance;
            }
            if (c.choca) {
                // Cada pareja se resuelve una sola vez, desde el camino de la célula con número menor.
                if (c.de < c.a) {
                    float d = (caudal[c.de] * enCasa(c) - caudal[c.a] * enCasa(enfrente)) * EMPUJE / COSTE;
                    empujar(c, enfrente, d + rebotar(c, dt) - rebotar(enfrente, dt));
                }
                return;
            }
        } else {
            c.choca = false;
        }
        // Mientras crece, su parte de la producción se queda en la célula y ayuda a pagarlo.
        sumar(c.de, caudal[c.de]);
        if (congelada(c.de)) {
            return;
        }
        float d = Math.min(VEL_CAMINO * dt, c.largo - c.avance);
        float cuesta = c.defensa && enfrente != null ? 0 : d * COSTE;
        if (energia[c.de] - cuesta < 1) {
            // No le queda energía para llegar: lo recoge.
            apuntar(Suceso.Tipo.SIN_ENERGIA, c.de, dueno[c.de], 0, 0);
            quitar(c, 1);
            return;
        }
        energia[c.de] -= cuesta;
        c.avance += d;
        if (c.avance >= c.largo - 1e-4f) {
            c.avance = c.largo;
            c.conectado = true;
            apuntar(Suceso.Tipo.CONECTA, c.a, dueno[c.de], 0, 0);
        }
    }

    /** Cerca de su célula un camino empuja más, y así cuesta rematar a quien se defiende. La fiebre lo va quitando. */
    private float enCasa(Camino c) {
        float queda = Math.max(0, 1 - Math.max(0, segundos - FIEBRE) / 60);
        return 1 + EN_CASA * queda * (1 - c.avance / c.largo);
    }

    /** El primer golpe de un contraataque aparta al camino enemigo hasta la mitad. */
    private static float rebotar(Camino c, float dt) {
        float d = Math.max(0, Math.min(c.rebote, VEL_CAMINO * dt));
        c.rebote -= d;
        return d;
    }

    private void empujar(Camino c, Camino enfrente, float d) {
        c.avance += d;
        if (c.avance >= c.largo || c.avance <= 0) {
            Camino gana = d > 0 ? c : enfrente, pierde = d > 0 ? enfrente : c;
            caminos.remove(pierde);
            gana.avance = gana.largo;
            gana.choca = false;
            gana.rebote = 0;
            gana.conectado = true;
            apuntar(Suceso.Tipo.CONECTA, gana.a, dueno[gana.de], 0, 0);
        } else {
            enfrente.avance = c.largo - c.avance;
        }
    }

    private void sumar(int i, float cuanta) {
        energia[i] += cuanta;
        if (energia[i] > mapa.tope[i]) {
            rebose[i] += energia[i] - mapa.tope[i];
            energia[i] = mapa.tope[i];
        }
        huecos[i] = Math.max(huecos[i], huecosCon(energia[i]));
    }

    private void entregar(int i, int quien, float cuanta) {
        if (dueno[i] == quien) {
            sumar(i, cuanta);
            return;
        }
        if (escudo[i] > 0) {
            return;
        }
        energia[i] -= cuanta * dano();
        atacada[i] = .4f;
        if (energia[i] > 0) {
            return;
        }
        int antes = dueno[i];
        // Los caminos de la célula perdida se sueltan: su energía sigue hacia donde iba.
        for (int k = caminos.size() - 1; k >= 0; k--) {
            if (caminos.get(k).de == i) {
                quitar(caminos.get(k), 0);
            }
        }
        dueno[i] = quien;
        energia[i] = Math.min(mapa.tope[i], 10 - energia[i]);
        huecos[i] = huecosCon(energia[i]);
        rebose[i] = 0;
        atacada[i] = 0;
        apuntar(Suceso.Tipo.CONQUISTA, i, quien, antes, 0);
        if (capsulas[i] != null) {
            apuntar(Suceso.Tipo.CAPSULA, i, quien, capsulas[i].ordinal(), 0);
            capsulas[i] = null;
            if (quien != PERSONA) {
                // Los rivales no guardan potenciadores: se les convierte en energía.
                sumar(i, Potenciador.CUANTA_ENERGIA / 2);
            }
        }
    }
}
