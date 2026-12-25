package com.duxman.mus.red;

import com.duxman.mus.ia.Inteligencia;
import com.duxman.mus.ia.Memoria;
import com.duxman.mus.ia.Temperamento;
import com.duxman.mus.mesa.Foto;
import com.duxman.mus.mesa.Mesa;
import com.duxman.mus.mesa.Personaje;
import com.duxman.mus.mesa.Puesto;
import com.duxman.mus.motor.Fase;
import com.duxman.mus.motor.Reglas;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class RedTest {
    private interface Condicion {
        boolean cumple();
    }

    private static final int ANUNCIO = 45998;
    private Mesa mesa;
    private MesaAbierta anfitrion;

    @Before
    public void abrir() throws Exception {
        Puesto[] p = new Puesto[4];
        for (int i = 0; i < 4; i++) {
            p[i] = new Puesto(Personaje.values()[i], Temperamento.SEGURO);
        }
        p[0].sentar("casa", "Ana", Personaje.ALCALDE);
        mesa = new Mesa(p, 4);
        anfitrion = new MesaAbierta(mesa, 0, ANUNCIO);
    }

    @After
    public void cerrar() {
        anfitrion.cerrar();
    }

    private void esperar(String que, Condicion c) throws Exception {
        for (int i = 0; i < 1500; i++) {
            anfitrion.atender();
            if (c.cumple()) {
                return;
            }
            Thread.sleep(10);
        }
        throw new AssertionError("No llega: " + que);
    }

    private Buscador.Encontrada directa() {
        return new Buscador.Encontrada("x", "Ana", 3, new InetSocketAddress(InetAddress.getLoopbackAddress(), anfitrion.puerto()));
    }

    private Invitado entrar(String id) throws Exception {
        final Invitado i = new Invitado(new Enlace(), directa(), id, id, Personaje.PASTOR);
        esperar("entrar " + id, () -> i.estado() != Invitado.Estado.CONECTANDO);
        return i;
    }

    @Test
    public void se_encuentra_por_el_anuncio() throws Exception {
        final Buscador b = new Buscador(new Enlace(), 1, ANUNCIO);
        esperar("el anuncio", () -> !b.mesas().isEmpty());
        assertEquals("Ana", b.mesas().get(0).nombre);
        assertEquals(3, b.mesas().get(0).libres);
        b.parar();
    }

    @Test
    public void se_encuentra_preguntando_al_que_comparte_la_wifi() throws Exception {
        final Buscador b = new Buscador(new Enlace() {
            @Override
            public List<InetAddress> candidatos() {
                return Collections.singletonList(InetAddress.getLoopbackAddress());
            }
        }, anfitrion.puerto(), 45997);
        esperar("la respuesta", () -> !b.mesas().isEmpty());
        assertEquals("Ana", b.mesas().get(0).nombre);
        b.parar();
    }

    @Test
    public void se_sientan_cambian_de_sitio_y_el_cuarto_no_cabe() throws Exception {
        final Invitado a = entrar("a");
        assertEquals("el primero, de compañero", 2, a.foto().yo);
        a.sentarse(3);
        esperar("cambiar", () -> a.foto().yo == 3);
        assertTrue(mesa.puestos[3].persona);
        assertFalse(mesa.puestos[2].persona);
        Invitado b = entrar("b"), c = entrar("c"), d = entrar("d");
        assertEquals(Invitado.Estado.SIN_SITIO, d.estado());
        a.salir();
        esperar("irse", () -> !mesa.puestos[3].persona);
        b.salir();
        c.salir();
    }

    @Test
    public void se_juega_entre_varios_y_se_recupera_el_sitio() throws Exception {
        final Invitado a = entrar("a"), b = entrar("b");
        mesa.empezar(new Reglas(true, true, 20, 1, 0, true));
        Inteligencia ia = new Inteligencia(mesa.partida().reglas, 2);
        Memoria memoria = new Memoria();
        Invitado[] gente = {null, b, a, null};
        boolean corte = false;
        int[] visto = {-1, -1, -1, -1};
        for (int i = 0; i < 60000 && !mesa.partida().terminado(); i++) {
            anfitrion.atender();
            mesa.avanzar(.05f);
            if (mesa.partida().numero == 2 && !corte) {
                // Se corta la conexión de «a» y vuelve.
                corte = true;
                a.salir();
                // Sin despedirse, su sitio se guardaría; al despedirse, pasa a la máquina.
                esperar("irse", () -> !mesa.puestos[2].persona);
                gente[2] = entrar("a");
                assertEquals(2, gente[2].foto().yo);
            }
            for (int j = 0; j < 3; j++) {
                Foto f = j == 0 ? mesa.foto(0) : gente[j].foto();
                if (f.descubiertas && !f.listos[j]) {
                    if (j == 0) {
                        mesa.listo(0);
                    } else {
                        gente[j].listo();
                    }
                } else if (f.meToca() && (j == 0 || visto[j] != mesa.version())) {
                    visto[j] = mesa.version();
                    Inteligencia.Decision d = ia.decidir(f, Temperamento.ARRIESGADO, memoria);
                    if (j == 0) {
                        mesa.hacer(0, d.accion, d.valor);
                    } else {
                        gente[j].hacer(d.accion, d.valor);
                    }
                }
            }
            Thread.sleep(1);
        }
        assertTrue("acaba", mesa.partida().terminado());
        final Invitado x = gente[2];
        esperar("ver el final", () -> {
            mesa.avanzar(.1f);
            return x.foto().terminado;
        });
        assertEquals(Fase.RECUENTO, x.foto().fase);
        anfitrion.cerrar();
        esperar("la despedida", () -> x.estado() == Invitado.Estado.CERRADA);
        b.salir();
    }

    @Test
    public void la_basura_no_molesta() throws Exception {
        String[] basura = {"GET / HTTP/1.1", "{}", "{\"t\":\"accion\"}", "{\"t\":\"hola\"}", "{\"t\":\"hola\",\"v\":1,\"id\":\"z\",\"nombre\":\"z\",\"personaje\":99}",
            "[1,2", "{\"t\":5}"};
        for (String s : basura) {
            try (Socket k = new Socket(InetAddress.getLoopbackAddress(), anfitrion.puerto())) {
                Red.escribir(k, s);
                for (int i = 0; i < 10; i++) {
                    anfitrion.atender();
                    Thread.sleep(5);
                }
            }
        }
        assertFalse(mesa.puestos[2].persona);
        assertNotNull(entrar("a").foto());
    }
}
