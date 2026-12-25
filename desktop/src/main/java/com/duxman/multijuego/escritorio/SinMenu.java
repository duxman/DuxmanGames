package com.duxman.multijuego.escritorio;

import com.badlogic.gdx.Gdx;
import com.duxman.multijuego.base.Anfitrion;

/** Para probar un juego suelto: volver al menú cierra la ventana. */
final class SinMenu implements Anfitrion {
    @Override
    public void volverAlMenu() {
        Gdx.app.exit();
    }
}
