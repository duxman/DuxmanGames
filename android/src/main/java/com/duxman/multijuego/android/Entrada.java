package com.duxman.multijuego.android;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * Lo que abre el icono de la app. Si ya había algo abierto (por ejemplo, el bingo), Android puede poner esta
 * pantalla encima: entonces se cierra sin más y se sigue por donde se estaba.
 */
public class Entrada extends Activity {
    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (isTaskRoot()) {
            startActivity(new Intent(this, Lanzador.class));
        }
        finish();
    }
}
