package com.duxman.celulas.motor;

/** Distancias y cruces entre puntos y segmentos. */
public final class Geometria {
    private Geometria() {
    }

    public static float aSegmento(float px, float py, float x1, float y1, float x2, float y2) {
        float t = Math.max(0, Math.min(1, proyeccion(px, py, x1, y1, x2, y2)));
        return (float) Math.hypot(px - x1 - (x2 - x1) * t, py - y1 - (y2 - y1) * t);
    }

    /** Parte del segmento, de 0 a 1, que queda más cerca del punto. Puede salirse si el punto cae más allá. */
    public static float proyeccion(float px, float py, float x1, float y1, float x2, float y2) {
        float dx = x2 - x1, dy = y2 - y1, l = dx * dx + dy * dy;
        return l == 0 ? 0 : ((px - x1) * dx + (py - y1) * dy) / l;
    }

    /** Punto del primer segmento (de 0 a 1) en que lo corta el segundo, o -1 si no se cruzan. */
    public static float cruce(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy) {
        float rx = bx - ax, ry = by - ay, sx = dx - cx, sy = dy - cy;
        float d = rx * sy - ry * sx;
        if (Math.abs(d) < 1e-9f) {
            return -1;
        }
        float t = ((cx - ax) * sy - (cy - ay) * sx) / d;
        float u = ((cx - ax) * ry - (cy - ay) * rx) / d;
        return t >= 0 && t <= 1 && u >= 0 && u <= 1 ? t : -1;
    }

    static float entreSegmentos(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy) {
        if (cruce(ax, ay, bx, by, cx, cy, dx, dy) >= 0) {
            return 0;
        }
        return Math.min(Math.min(aSegmento(ax, ay, cx, cy, dx, dy), aSegmento(bx, by, cx, cy, dx, dy)),
            Math.min(aSegmento(cx, cy, ax, ay, bx, by), aSegmento(dx, dy, ax, ay, bx, by)));
    }
}
