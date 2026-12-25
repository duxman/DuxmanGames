package com.duxman.mus.vista;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.duxman.mus.ia.Temperamento;
import com.duxman.mus.motor.Carta;
import com.duxman.mus.motor.Fase;
import com.duxman.mus.motor.Lance;
import com.duxman.mus.motor.Partida;
import com.duxman.mus.motor.Resultado;
import com.duxman.mus.motor.Sena;
import com.duxman.mus.mesa.Foto;

import java.util.Arrays;

/** Dibuja la mesa, el marcador, la gente y las cartas a partir de una foto. */
public final class VistaMesa {
    public static final Color TINTA = Color.valueOf("14122c"), PANEL = Color.valueOf("2c2850"), SUAVE = Color.valueOf("c9c6ea");
    public static final Color ORO = Color.valueOf("ffd04a"), NUESTRO = Color.valueOf("4fd18a"), SUYO = Color.valueOf("ff7a80"), APAGADO = Color.valueOf("5a5878");
    private static final Color MADERA = Color.valueOf("7a4a2c"), MADERA2 = Color.valueOf("935c37"), TAPETE = Color.valueOf("1f7a4d");
    private static final Color BOCADILLO = Color.valueOf("fffaf0");

    public static final float ALTO_MARCADOR = 176, CARTA_ANCHO = 192, CARTA_ALTO = 298, Y_CARTAS = 430;
    private static final float SENA_DURA = 3.2f;

    private final Pincel p;
    private final Recursos r;
    public Foto f;
    private float w, h, arriba, abajo, reloj;

    /** Cartas elegidas para tirar, un bit por carta. */
    public int elegidas;
    /** Cuánto lleva cada carta propia en su sitio. */
    private final float[] cartaVida = new float[4];
    private final float[] dichoVida = {99, 99, 99, 99}, senaVida = {99, 99, 99, 99};
    /** Marcador que se enseña: sube de piedra en piedra. */
    private final float[] tantos = new float[2];

    public VistaMesa(Pincel p) {
        this.p = p;
        r = p.r;
    }

    // ---------------------------------------------------------------- novedades

    public void empezar() {
        f = null;
        elegidas = 0;
        Arrays.fill(dichoVida, 99);
        Arrays.fill(senaVida, 99);
    }

    /** Llega una foto nueva: suena y se mueve lo que ha cambiado. */
    public void poner(Foto nueva) {
        Foto antes = f;
        f = nueva;
        if (antes == null || nueva.fase == null) {
            for (int i = 0; i < 2; i++) {
                tantos[i] = nueva.tantos[i];
            }
            for (int i = 0; i < 4; i++) {
                cartaVida[i] = -.12f * i;
            }
            return;
        }
        boolean reparto = false;
        for (int i = 0; i < 4; i++) {
            if (nueva.dichoN[i] != antes.dichoN[i] && !nueva.dichos[i].isEmpty()) {
                dichoVida[i] = 0;
                r.sonar(nueva.clases[i], .8f);
            }
            if (nueva.senas[i] != antes.senas[i] && nueva.senas[i] != 0) {
                senaVida[i] = 0;
                r.sonar("sena", .7f);
            }
            if (antes.cartas[antes.yo] == null || nueva.cartas[nueva.yo][i] != antes.cartas[antes.yo][i] || nueva.numero != antes.numero) {
                cartaVida[i] = -.12f * i;
                reparto = true;
            }
        }
        if (reparto) {
            r.sonar("reparto", .8f);
            elegidas = 0;
        }
        if (nueva.meToca() && !antes.meToca()) {
            r.sonar("turno", .5f);
        }
        if (nueva.numero != antes.numero && antes.ganador >= 0) {
            tantos[0] = tantos[1] = 0;
        }
        if (nueva.descubiertas && !antes.descubiertas && nueva.ganador >= 0) {
            r.sonar(nueva.ganador == Partida.pareja(nueva.yo) ? "ganar" : "perder", .9f);
        }
    }

    public void avanzar(float dt) {
        reloj += dt;
        for (int i = 0; i < 4; i++) {
            cartaVida[i] += dt;
            dichoVida[i] += dt;
            senaVida[i] += dt;
        }
        for (int i = 0; f != null && i < 2; i++) {
            int antes = (int) tantos[i];
            tantos[i] = tantos[i] < f.tantos[i] ? Math.min(f.tantos[i], tantos[i] + dt * Math.max(6, (f.tantos[i] - tantos[i]) * 2)) : f.tantos[i];
            if ((int) tantos[i] > antes) {
                r.sonar("piedra", .5f);
            }
        }
    }

    public void medir(float ancho, float alto, float margenArriba, float margenAbajo) {
        w = ancho;
        h = alto;
        arriba = margenArriba;
        abajo = margenAbajo;
    }

    // ---------------------------------------------------------------- sitios

    private float techoMesa() {
        return h - arriba - ALTO_MARCADOR - 14;
    }

    private float sueloMesa() {
        return abajo + 690;
    }

    /** En pantallas anchas la mesa es baja y hay que apretar. */
    private boolean apretada() {
        return techoMesa() - sueloMesa() < 860;
    }

    /** Centro de la cara de un asiento, visto desde el mío. */
    private Vector2 sitio(int asiento) {
        int d = asiento - f.yo & 3;
        float medio = (techoMesa() + sueloMesa()) / 2;
        return d == 2 ? new Vector2(w / 2, techoMesa() - 112) : new Vector2(d == 1 ? w - 118 : 118, medio + (apretada() ? 35 : 10));
    }

    private float yCarta(int i) {
        return abajo + Y_CARTAS + ((elegidas & 1 << i) != 0 ? 44 : 0);
    }

    private float xCarta(int i) {
        return w / 2 + (i - 1.5f) * (CARTA_ANCHO + 14);
    }

    public int cartaEn(Vector2 v) {
        for (int i = 0; i < 4; i++) {
            if (Math.abs(v.x - xCarta(i)) <= CARTA_ANCHO / 2 + 7 && Math.abs(v.y - abajo - Y_CARTAS - 20) <= CARTA_ALTO / 2 + 24) {
                return i;
            }
        }
        return -1;
    }

    public Vector2 centroCarta(int i) {
        return new Vector2(xCarta(i), abajo + Y_CARTAS);
    }

    public float yAvisos() {
        return sueloMesa() + 74;
    }

    // ---------------------------------------------------------------- mesa

    public void fondo() {
        p.color(MADERA, 1);
        p.batch.draw(r.blanco, 0, 0, w, h);
        p.color(MADERA2, .35f);
        for (float y = 0; y < h; y += 96) {
            p.batch.draw(r.blanco, 0, y, w, 5);
            p.batch.draw(r.blanco, (y * 3.7f) % w, y, 5, 96);
        }
        p.normal();
    }

    private void tapete(float y0, float y1) {
        p.panel(6, y0 - 8, w - 12, y1 - y0 + 8, TINTA, .45f);
        p.panel(10, y0, w - 20, y1 - y0, MADERA2, 1);
        p.panel(24, y0 + 14, w - 48, y1 - y0 - 28, TAPETE, 1);
        p.luz(true);
        p.color(Color.WHITE, .13f);
        p.batch.draw(r.resplandor, 24, y0 + 14, w - 48, y1 - y0 - 28);
        p.luz(false);
        p.normal();
    }

    public void dibujar() {
        fondo();
        tapete(sueloMesa(), techoMesa());
        lances();
        for (int i = 1; i < 4; i++) {
            jugador(f.yo + i & 3);
        }
        misCartas();
        for (int i = 0; i < 4; i++) {
            bocadillo(i);
        }
        marcador();
    }

    private void marcador() {
        p.color(TINTA, .8f);
        p.batch.draw(r.blanco, 0, h - arriba - ALTO_MARCADOR, w, arriba + ALTO_MARCADOR);
        p.normal();
        int mia = Partida.pareja(f.yo);
        pareja(16, "Nosotros", mia, NUESTRO);
        pareja(w / 2 - 44, "Ellos", 1 - mia, SUYO);
    }

    private void pareja(float x, String nombre, int q, Color c) {
        float an = w / 2 - 70, y = h - arriba - ALTO_MARCADOR + 12, al = ALTO_MARCADOR - 24;
        p.panel(x, y, an, al, PANEL, 1);
        izquierda(nombre, x + 24, y + al - 34, 32, c);
        for (int i = 0; i < f.reglas.juegos; i++) {
            p.color(i < f.juegos[q] ? ORO : APAGADO, 1);
            p.centrado(r.estrella, x + an - 28 - i * 34, y + al - 34, 34);
        }
        p.normal();
        int t = (int) tantos[q];
        izquierda(String.valueOf(t), x + 24, y + 50, 66, Color.WHITE);
        izquierda("/" + f.reglas.tantos, x + 30 + p.ancho(String.valueOf(t), 66), y + 40, 28, SUAVE);
        // Un amarraco son cinco piedras.
        int cinco = t / 5, uno = t % 5;
        float x0 = x + 178, paso = Math.min(30, (an - 200) / Math.max(1, Math.max(cinco, 4)));
        for (int i = 0; i < cinco; i++) {
            p.centrado(r.amarraco, x0 + i * paso, y + 66, 40);
        }
        for (int i = 0; i < uno; i++) {
            p.centrado(r.piedra, x0 + i * 30, y + 28, 36);
        }
    }

    private void izquierda(String s, float x, float y, float tam, Color c) {
        p.texto(s, x + p.ancho(s, tam) / 2, y, tam, c);
    }

    private boolean hablando(int a) {
        return dichoVida[a] < .9f;
    }

    /** La cara de alguien con lo que esté haciendo. */
    private void cara(int a, float x, float y, float tam) {
        Sena s = senaVida[a] < SENA_DURA ? Sena.values()[f.senas[a]] : Sena.NINGUNA;
        Rostro.dibujar(p, f.personajes[a], x, y, tam, s, hablando(a), reloj + a * 1.3f);
    }

    private void jugador(int a) {
        Vector2 s = sitio(a);
        boolean companero = a == Partida.companero(f.yo);
        boolean toca = f.turno == a || f.fase == Fase.DESCARTE && !f.descartado[a];
        if (toca) {
            p.luz(true);
            p.color(ORO, .5f + .25f * MathUtils.sin(reloj * 5));
            p.centrado(r.resplandor, s.x, s.y, 330);
            p.luz(false);
            p.normal();
        }
        // Sus cartas, boca abajo.
        float cx = companero ? s.x - 196 : s.x, cy = companero ? s.y - 10 : s.y - (apretada() ? 206 : 218);
        for (int i = 0; i < 4; i++) {
            p.girado(r.dorso, cx + (i - 1.5f) * 34, cy - Math.abs(i - 1.5f) * 4, 62, 96, (1.5f - i) * 6);
        }
        cara(a, s.x, s.y, 196);
        String t = f.esPersona(a) ? f.conectados[a] ? "" : "sin conexión" : Temperamento.values()[f.temperamentos[a]].nombre;
        float an = 204, al = t.isEmpty() ? 46 : 72, y = s.y - 98;
        p.panel(s.x - an / 2, y - al, an, al, TINTA, .85f);
        p.texto(f.nombres[a], s.x, y - 24, 32, companero ? NUESTRO : SUYO, 1, an - 20);
        if (!t.isEmpty()) {
            p.texto(t, s.x, y - 54, 23, SUAVE, 1, an - 20);
        }
        if (f.mano == a) {
            float x = s.x + ((a - f.yo & 3) == 1 ? -70 : 70);
            p.panel(x - 42, s.y + 64, 84, 38, ORO, 1);
            p.texto("mano", x, s.y + 83, 25, TINTA);
        }
        if (senaVida[a] < SENA_DURA && f.senas[a] != 0) {
            String que = Sena.values()[f.senas[a]].nombre;
            float ancho = Math.min(300, p.ancho(que, 28) + 40), sx = MathUtils.clamp(s.x, 20 + ancho / 2, w - 20 - ancho / 2), sy = s.y + 123;
            if (companero) {
                // Encima no cabe: va a su derecha, debajo de donde sale lo que dice.
                sx = s.x + 112 + ancho / 2;
                sy = s.y - 62;
            }
            p.panel(sx - ancho / 2, sy - 23, ancho, 46, companero ? NUESTRO : SUYO, 1);
            p.texto(que, sx, sy, 28, TINTA, 1, ancho - 20);
        }
    }

    private void lances() {
        float an = 380, x = w / 2 - an / 2, al = apretada() ? 50 : 56, medio = (techoMesa() + sueloMesa()) / 2;
        // Sin tapar el nombre del compañero.
        float y = Math.min(medio + 98, sitio(Partida.companero(f.yo)).y - 172 - .95f * al);
        p.panel(x - 12, y - 4.75f * al - 16, an + 24, 5.7f * al + 8, TINTA, .55f);
        Lance[] filas = {Lance.GRANDE, Lance.CHICA, Lance.PARES, f.estado(Lance.PUNTO) != Resultado.Estado.PENDIENTE || f.lance == Lance.PUNTO ? Lance.PUNTO : Lance.JUEGO};
        for (int i = 0; i < filas.length; i++) {
            Lance l = filas[i];
            float yy = y - i * al;
            boolean ahora = f.fase == Fase.LANCE && f.lance == l;
            if (ahora) {
                p.panel(x, yy - al / 2 + 2, an, al - 4, ORO, .95f);
            }
            izquierda(l.nombre, x + 20, yy, 34, ahora ? TINTA : Color.WHITE);
            String s = ahora ? "" : comoFue(l);
            float mide = Math.min(200, p.ancho(s, 28));
            int q = f.parejas[l.ordinal()];
            Color c = q < 0 || f.estado(l) != Resultado.Estado.NO_QUERIDO ? SUAVE : q == Partida.pareja(f.yo) ? NUESTRO : SUYO;
            p.texto(s, x + an - 20 - mide / 2, yy, 28, c, 1, 200);
        }
        String s;
        Color c = Color.WHITE;
        if (f.fase == Fase.MUS) {
            s = f.muses == 0 ? "¿Hay mus?" : "¿Más mus?";
        } else if (f.fase == Fase.DESCARTE) {
            s = "Descarte";
        } else if (f.fase == Fase.LANCE && f.ultimoEnvite >= 0) {
            boolean ordago = f.propuesto >= Partida.ORDAGO;
            s = ordago ? "¡ÓRDAGO!" : "Se juegan " + f.propuesto + (f.querido > 0 ? " (queridos " + f.querido + ")" : "");
            c = ordago ? SUYO : ORO;
        } else {
            s = f.fase == Fase.LANCE ? "Sin envites" : "";
        }
        p.texto(s, w / 2, y - 4.2f * al, 38, c, 1, an - 20);
    }

    private String comoFue(Lance l) {
        int n = f.enJuego[l.ordinal()];
        switch (f.estado(l)) {
            case EN_PASO:
                return "en paso";
            case QUERIDO:
                return "van " + n;
            case NO_QUERIDO:
                return "deje " + n;
            case SIN_RIVAL:
                return "sin rival";
            case NO_HAY:
                return "no hay";
            case ORDAGO:
                return "órdago";
            default:
                return "";
        }
    }

    private void misCartas() {
        if (f.meToca()) {
            p.luz(true);
            p.color(ORO, .3f + .15f * MathUtils.sin(reloj * 5));
            p.batch.draw(r.resplandor, -60, abajo + Y_CARTAS - 300, w + 120, 600);
            p.luz(false);
            p.normal();
        }
        Vector2 mazo = new Vector2(w / 2, (techoMesa() + sueloMesa()) / 2);
        for (int i = 0; i < 4; i++) {
            float t = MathUtils.clamp(cartaVida[i] / .34f, 0, 1), k = Interpolation.pow2Out.apply(t);
            if (t <= 0) {
                continue;
            }
            float x = MathUtils.lerp(mazo.x, xCarta(i), k), y = MathUtils.lerp(mazo.y, yCarta(i), k);
            // Llega boca abajo y se da la vuelta al posarse.
            float vuelta = MathUtils.clamp((cartaVida[i] - .3f) / .2f, 0, 1), cara = Math.abs(1 - 2 * vuelta);
            float an = CARTA_ANCHO * (.5f + .5f * k) * Math.max(.04f, cara), al = CARTA_ALTO * (.5f + .5f * k);
            p.panel(x - an / 2 + 3, y - al / 2 - 8, an, al, TINTA, .3f);
            p.batch.draw(vuelta > .5f ? r.cartas[f.cartas[f.yo][i]] : r.dorso, x - an / 2, y - al / 2, an, al);
        }
        if (f.mano == f.yo) {
            p.panel(w / 2 - 95, abajo + Y_CARTAS + CARTA_ALTO / 2 + 10, 190, 42, ORO, 1);
            p.texto("Eres mano", w / 2, abajo + Y_CARTAS + CARTA_ALTO / 2 + 31, 28, TINTA);
        }
    }

    private void bocadillo(int a) {
        float vida = dichoVida[a];
        String todo = f.dichos[a];
        if (todo.isEmpty()) {
            return;
        }
        int barra = todo.indexOf('|');
        String s = barra < 0 ? todo : todo.substring(0, barra), frase = barra < 0 ? "" : todo.substring(barra + 1);
        float dura = frase.isEmpty() ? 2.2f : 3.6f;
        if (vida > dura) {
            return;
        }
        boolean ordago = f.clases[a].equals("ordago");
        float tam = ordago ? 58 : 44, an = Math.max(p.ancho(s, tam), p.ancho(frase, 28)) + 48, al = frase.isEmpty() ? 80 : 116;
        an = Math.min(an, 430);
        int d = a - f.yo & 3;
        float x, y;
        if (d == 0) {
            x = w / 2;
            y = yAvisos();
        } else {
            Vector2 c = sitio(a);
            x = d == 2 ? c.x + 120 + an / 2 : c.x;
            y = d == 2 ? c.y + 20 : c.y + 160;
        }
        x = MathUtils.clamp(x, 24 + an / 2, w - 24 - an / 2);
        float k = Interpolation.swingOut.apply(Math.min(1, vida / .2f)), alfa = Math.min(1, (dura - vida) * 4);
        if (ordago) {
            x += MathUtils.sin(vida * 60) * 8 * Math.max(0, 1 - vida * 1.5f);
        }
        an *= k;
        al *= k;
        p.panel(x - an / 2 - 4, y - al / 2 - 8, an + 8, al + 10, TINTA, .6f * alfa);
        p.panel(x - an / 2, y - al / 2, an, al, ordago ? ORO : BOCADILLO, alfa);
        p.texto(s, x, y + (frase.isEmpty() ? 0 : 22 * k), tam * k, TINTA, alfa, an - 30);
        if (!frase.isEmpty()) {
            p.texto(frase, x, y - 28 * k, 28 * k, APAGADO, alfa, an - 30);
        }
    }

    // ---------------------------------------------------------------- cuentas

    /** Las cartas de todos y lo que cobra cada pareja. Devuelve la altura a la que cabe un botón debajo. */
    public float cuentas() {
        float cx = w / 2, alto = 1010, y1 = Math.min(techoMesa() + 6, (h + abajo + alto) / 2 + 60), y0 = y1 - alto;
        p.color(TINTA, .62f);
        p.batch.draw(r.blanco, 0, 0, w, h - arriba - ALTO_MARCADOR);
        p.normal();
        p.panel(26, y0, w - 52, alto, PANEL, 1);
        int mia = Partida.pareja(f.yo);
        boolean bien = f.ganador == mia;
        String titulo = f.ganador < 0 ? "Se cuentan las cartas" : f.terminado ? bien ? "¡Habéis ganado el coto!" : "Habéis perdido el coto"
            : bien ? "¡Juego para vosotros!" : "Juego para ellos";
        p.texto(titulo, cx, y1 - 48, 52, f.ganador < 0 ? Color.WHITE : bien ? NUESTRO : SUYO, 1, w - 120);
        for (int a = 0; a < 4; a++) {
            boolean nuestro = Partida.pareja(a) == mia;
            float x = cx + (nuestro ? -204 : 204), y = y1 - 180 - (a == f.yo || a == (f.yo + 1 & 3) ? 0 : 222);
            cara(a, x - 144, y + 66, 84);
            izquierda((a == f.yo ? "Tú" : f.nombres[a]) + (a == f.mano ? " · mano" : ""), x - 96, y + 62, 30, nuestro ? NUESTRO : SUYO);
            for (int i = 0; i < 4; i++) {
                p.batch.draw(r.cartas[ordenada(a, i)], x - 180 + i * 88, y - 112, 92, 143);
            }
        }
        float y = y1 - 560;
        for (Lance l : Lance.values()) {
            Resultado.Estado e = f.estado(l);
            if (e == Resultado.Estado.PENDIENTE || e == Resultado.Estado.NO_HAY) {
                continue;
            }
            int k = l.ordinal(), q = f.parejas[k];
            int suma = f.cobrados[k] + (e == Resultado.Estado.NO_QUERIDO ? f.enJuego[k] : 0);
            p.panel(50, y - 32, w - 100, 64, TINTA, .55f);
            izquierda(l.nombre, 76, y, 36, Color.WHITE);
            String como = e == Resultado.Estado.EN_PASO ? "en paso" : e == Resultado.Estado.QUERIDO ? "envite de " + f.enJuego[k]
                : e == Resultado.Estado.NO_QUERIDO ? "deje de " + f.enJuego[k] : e == Resultado.Estado.SIN_RIVAL ? "sin rival" : "órdago";
            izquierda(como, 250, y, 30, SUAVE);
            if (e == Resultado.Estado.ORDAGO || suma > 0) {
                String s = (e == Resultado.Estado.ORDAGO ? "¡Todo! " : "+" + suma + " ") + (q == mia ? "Nosotros" : "Ellos");
                p.texto(s, w - 76 - p.ancho(s, 34) / 2, y, 34, q == mia ? NUESTRO : SUYO);
            } else {
                p.texto("no se cuenta", w - 76 - p.ancho("no se cuenta", 28) / 2, y, 28, APAGADO);
            }
            y -= 72;
        }
        return y0 + 84;
    }

    /** Las cartas de alguien, de mayor a menor. */
    private int ordenada(int a, int i) {
        int[] c = f.cartas[a].clone();
        for (int x = 0; x < 4; x++) {
            for (int z = x + 1; z < 4; z++) {
                int rx = f.reglas.rango(c[x]), rz = f.reglas.rango(c[z]);
                if (rz > rx || rz == rx && Carta.numero(c[z]) > Carta.numero(c[x])) {
                    int t = c[x];
                    c[x] = c[z];
                    c[z] = t;
                }
            }
        }
        return c[i];
    }
}
