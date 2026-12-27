package com.duxman.multijuego.android;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.duxman.multijuego.Catalogo;
import com.duxman.multijuego.Multijuego;

/** El menú y los juegos de libGDX. */
public class Lanzador extends AndroidApplication {
    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        AndroidApplicationConfiguration c = new AndroidApplicationConfiguration();
        c.useImmersiveMode = true;
        c.useAccelerometer = false;
        c.useCompass = false;
        initialize(new Multijuego(Catalogo.juegos(abrir(com.duxman.bingo.bombo.MainActivity.class),
            abrir(com.duxman.bingo.cartones.MainActivity.class), new EnlaceWifi(this))), c);
    }

    private Runnable abrir(final Class<? extends Activity> pantalla) {
        return new Runnable() {
            @Override
            public void run() {
                // SINGLE_TOP: dos toques seguidos no la abren dos veces.
                startActivity(new Intent(Lanzador.this, pantalla).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP));
            }
        };
    }
}
