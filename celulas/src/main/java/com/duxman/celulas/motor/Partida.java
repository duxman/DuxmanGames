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
    /** Energía con la que se pueden tener dos y tres caminos a la vez. */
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
    private static final float EMPUJE = 2;

    public final Mapa mapa;
    public final float[] energia;
    public final int[] dueno;
    /** Segundos que faltan para que una célula deje de contar como atacada. */
    public final float[] atacada;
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
        this(mapa, vigor, mapa.energia.clone(), mapa.dueno.clone(), new float[mapa.n], new float[mapa.n], new ArrayList<Suceso>());
    }

    private Partida(Mapa mapa, float vigor, float[] energia, int[] dueno, float[] atacada, float[] rebose, List<Suceso> sucesos) {
        this.mapa = mapa;
        this.vigor = vigor;
        this.energia = energia;
        this.dueno = dueno;
        this.atacada = atacada;
        this.rebose = rebose;
        this.sucesos = sucesos;
    }

    public Partida copiar() {
        Partida p = new Partida(mapa, vigor, energia.clone(), dueno.clone(), atacada.clone(), rebose.clone(), null);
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

    /** Cuántos caminos puede tener a la vez una célula con esta energía. */
    public static int maxCaminos(float energia) {
        return energia >= PARA_TRES ? 3 : energia >= PARA_DOS ? 2 : 1;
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
        if (salen(de) >= maxCaminos(energia[de])) {
            return Pega.LLENA;
        }
        return energia[de] < precio(de, a) + RESERVA ? Pega.SIN_ENERGIA : Pega.NINGUNA;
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
        caminos.add(new Camino(de, a, mapa.distancia(de, a)));
        apuntar(Suceso.Tipo.ABRE, de, quien, 0, 0);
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
        int n = mapa.n;
        // Lo que lleva cada camino en este paso, según su célula.
        float[] caudal = new float[n];
        for (int i = 0; i < n; i++) {
            if (dueno[i] == NADIE) {
                continue;
            }
            float produce = ritmo(energia[i]) * (dueno[i] > PERSONA ? vigor : 1) * dt, crece = produce;
            int salidas = salenActivos(i);
            if (salidas > 0) {
                float cada = energia[i] < AGOTADA ? Math.min(POR_CAMINO, 1f / salidas) * produce : POR_CAMINO * produce;
                crece -= cada * salidas;
                caudal[i] = cada + rebose[i] / salidas;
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

    private void mover(Camino c, float[] caudal, float dt) {
        if (c.conectado) {
            if (parado(c)) {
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
                    empujar(c, enfrente, (caudal[c.de] - caudal[c.a]) * EMPUJE / COSTE);
                }
                return;
            }
        } else {
            c.choca = false;
        }
        // Mientras crece, su parte de la producción se queda en la célula y ayuda a pagarlo.
        sumar(c.de, caudal[c.de]);
        float d = Math.min(VEL_CAMINO * dt, c.largo - c.avance);
        if (energia[c.de] - d * COSTE < 1) {
            // No le queda energía para llegar: lo recoge.
            apuntar(Suceso.Tipo.SIN_ENERGIA, c.de, dueno[c.de], 0, 0);
            quitar(c, 1);
            return;
        }
        energia[c.de] -= d * COSTE;
        c.avance += d;
        if (c.avance >= c.largo - 1e-4f) {
            c.avance = c.largo;
            c.conectado = true;
            apuntar(Suceso.Tipo.CONECTA, c.a, dueno[c.de], 0, 0);
        }
    }

    private void empujar(Camino c, Camino enfrente, float d) {
        c.avance += d;
        if (c.avance >= c.largo || c.avance <= 0) {
            Camino gana = d > 0 ? c : enfrente, pierde = d > 0 ? enfrente : c;
            caminos.remove(pierde);
            gana.avance = gana.largo;
            gana.choca = false;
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
    }

    private void entregar(int i, int quien, float cuanta) {
        if (dueno[i] == quien) {
            sumar(i, cuanta);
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
        rebose[i] = 0;
        atacada[i] = 0;
        apuntar(Suceso.Tipo.CONQUISTA, i, quien, antes, 0);
    }
}
