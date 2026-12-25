package com.duxman.mus.mesa;

import com.duxman.mus.ia.Temperamento;

/** Quién ocupa un asiento. */
public final class Puesto {
    public Personaje personaje;
    public Temperamento temperamento;
    /** Vacío si juega la máquina: entonces se llama como su personaje. */
    public String nombre = "";
    public boolean persona;
    /** Falso si la persona ha perdido la conexión: mientras, juega la máquina por ella. */
    public boolean conectado = true;
    /** Identifica su móvil, para devolverle el sitio si vuelve. */
    public String id = "";
    /** Lo que había antes de que se sentara la persona. */
    private Personaje anterior;

    public Puesto(Personaje personaje, Temperamento temperamento) {
        this.personaje = personaje;
        this.temperamento = temperamento;
    }

    public void sentar(String id, String nombre, Personaje personaje) {
        if (!persona) {
            anterior = this.personaje;
        }
        this.id = id;
        this.nombre = nombre;
        this.personaje = personaje;
        persona = conectado = true;
    }

    public void levantar() {
        if (persona) {
            persona = false;
            conectado = true;
            id = nombre = "";
            personaje = anterior;
        }
    }

    public String comoSeLlama() {
        return persona && !nombre.isEmpty() ? nombre : personaje.nombre;
    }

    boolean juegaMaquina() {
        return !persona || !conectado;
    }
}
