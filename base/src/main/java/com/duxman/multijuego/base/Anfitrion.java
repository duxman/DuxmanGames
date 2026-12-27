package com.duxman.multijuego.base;

/** Lo que un juego puede pedirle a la app que lo contiene. */
public interface Anfitrion {
    /** Cierra el juego y enseña el menú. Se puede llamar desde un botón: el cambio se hace en el fotograma siguiente. */
    void volverAlMenu();
}
