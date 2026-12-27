package com.duxman.multijuego;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.duxman.multijuego.base.Anfitrion;
import com.duxman.multijuego.base.Ficha;
import com.duxman.multijuego.base.FichaExterna;

import java.util.List;

/** La app: enseña el menú o el juego elegido. Solo hay un juego cargado a la vez. */
public class Multijuego implements ApplicationListener, Anfitrion {
    private static final float FUNDIDO = .18f;

    private final List<Ficha> juegos;
    private Menu menu;
    private ApplicationListener juego;

    /** Adónde se va: un juego, o el menú si {@code destino} es null. Solo vale con {@code cambiando}. */
    private Ficha destino;
    private boolean cambiando;
    /** El texto del velo: el nombre del juego que se abre. */
    private String cartel;
    private float velo;

    public Multijuego(List<Ficha> juegos) {
        this.juegos = juegos;
    }

    @Override
    public void create() {
        menu = new Menu(juegos, new Menu.Oyente() {
            @Override
            public void elegido(Ficha f, int accion) {
                if (f instanceof FichaExterna) {
                    ((FichaExterna) f).abrir(accion);
                } else {
                    cambiar(f);
                }
            }
        });
        menu.mostrar();
    }

    @Override
    public void volverAlMenu() {
        cambiar(null);
    }

    private void cambiar(Ficha nuevo) {
        if (!cambiando) {
            cambiando = true;
            destino = nuevo;
            cartel = nuevo == null ? null : nuevo.nombre;
            // Hasta que termine el cambio no se atienden toques.
            Gdx.input.setInputProcessor(null);
        }
    }

    @Override
    public void render() {
        float dt = Math.min(1 / 20f, Gdx.graphics.getDeltaTime());
        if (cambiando && velo >= 1) {
            hacerCambio();
        } else {
            velo = Math.max(0, Math.min(1, velo + (cambiando ? dt : -dt) / FUNDIDO));
        }
        if (juego != null) {
            juego.render();
        } else {
            menu.dibujar(dt);
        }
        if (velo > 0) {
            menu.velo(velo, cartel);
        }
    }

    private void hacerCambio() {
        cambiando = false;
        if (juego != null) {
            juego.pause();
            juego.dispose();
            juego = null;
        }
        if (destino == null) {
            menu.mostrar();
        } else {
            juego = destino.crear(this);
            juego.create();
            juego.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        }
    }

    @Override
    public void resize(int ancho, int alto) {
        if (ancho <= 0 || alto <= 0) {
            return;
        }
        menu.medir(ancho, alto);
        if (juego != null) {
            juego.resize(ancho, alto);
        }
    }

    @Override
    public void pause() {
        if (juego != null) {
            juego.pause();
        }
    }

    @Override
    public void resume() {
        if (juego != null) {
            juego.resume();
        }
    }

    @Override
    public void dispose() {
        if (juego != null) {
            juego.dispose();
        }
        menu.soltarRecursos();
    }

    // ---- para la prueba visual

    protected ApplicationListener juego() {
        return juego;
    }

    protected boolean quieto() {
        return !cambiando && velo == 0;
    }

    protected Vector2 centroBoton(int tarjeta, int accion) {
        return menu.centroBoton(tarjeta, accion);
    }

    protected Viewport vistaMenu() {
        return menu.vista();
    }
}
