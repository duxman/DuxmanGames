package com.duxman.diamantes.motor;

/** Lo que falta para completar los objetivos de una fase. */
public final class Progreso {
    public final int[] recoger;
    public int hielo;
    public int puntosObjetivo;
    public int puntos;

    public Progreso(Fase fase) {
        recoger = fase.recoger.clone();
        hielo = fase.capasHielo();
        puntosObjetivo = fase.puntos;
    }

    public void sumar(Paso paso) {
        for (int i = 0; i < paso.roturas.size(); i++) {
            int color = paso.roturas.get(i).gema.color;
            if (color != Gema.SIN_COLOR && recoger[color] > 0) {
                recoger[color]--;
            }
        }
        hielo -= paso.hielos.size();
        puntos += paso.puntos;
    }

    public boolean completado() {
        if (hielo > 0 || puntos < puntosObjetivo) {
            return false;
        }
        for (int r : recoger) {
            if (r > 0) {
                return false;
            }
        }
        return true;
    }
}
