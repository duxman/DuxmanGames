package com.duxman.mus.motor;

/** Las señas de toda la vida. Siempre dicen la verdad. */
public enum Sena {
    NINGUNA("", ""),
    TREINTA_Y_UNA("Treinta y una", "Guiñar un ojo"),
    DUPLES("Duples", "Levantar las cejas"),
    TRES_REYES("Tres reyes", "Morderse el labio a un lado"),
    MEDIAS("Medias", "Torcer la boca"),
    DOS_REYES("Dos reyes", "Morderse el labio"),
    TRES_ASES("Tres ases", "Sacar la lengua a un lado"),
    DOS_ASES("Dos ases", "Sacar la punta de la lengua"),
    CIEGO("Ciego, no llevo nada", "Cerrar los ojos");

    public final String nombre, gesto;

    Sena(String nombre, String gesto) {
        this.nombre = nombre;
        this.gesto = gesto;
    }

    /** La seña que mejor cuenta esas cartas, o NINGUNA si no hay nada que decir. */
    public static Sena de(Jugada j) {
        for (Sena s : values()) {
            if (s != NINGUNA && s.cumple(j)) {
                return s;
            }
        }
        return NINGUNA;
    }

    public boolean cumple(Jugada j) {
        switch (this) {
            case TREINTA_Y_UNA:
                return j.suma == 31;
            case DUPLES:
                return j.pares == Jugada.DUPLES;
            case MEDIAS:
                return j.pares == Jugada.MEDIAS;
            case TRES_REYES:
                return j.reyes == 3;
            case DOS_REYES:
                return j.reyes == 2;
            case TRES_ASES:
                return j.ases == 3;
            case DOS_ASES:
                return j.ases == 2;
            case CIEGO:
                return !j.tienePares() && !j.tieneJuego() && j.reyes == 0;
            default:
                return true;
        }
    }
}
