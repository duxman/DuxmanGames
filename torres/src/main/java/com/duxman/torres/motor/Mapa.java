package com.duxman.torres.motor;

import java.util.List;

/**
 * Terreno de una fase. Las casillas van de (0, 0), abajo a la izquierda, a (COLUMNAS-1, FILAS-1).
 * El camino entra por arriba y la base está en su última casilla.
 */
public final class Mapa {
    public static final int COLUMNAS = 9, FILAS = 12;
    public static final byte LIBRE = 0, CAMINO = 1, OBSTACULO = 2;
    /** Separación entre los puntos con los que se guarda la ruta. */
    public static final float TRAMO = .1f;

    public final byte[][] casillas = new byte[COLUMNAS][FILAS];
    /** Casillas del camino en orden, como {columna, fila}. */
    public final int[][] camino;
    private final float[] rutaX, rutaY;
    private final int puntos;
    public final float largo;
    private final float inicioX, inicioY, finX, finY;
    public final float largoVuelo;

    public Mapa(List<int[]> camino, List<int[]> obstaculos) {
        this.camino = camino.toArray(new int[0][]);
        for (int[] c : obstaculos) {
            casillas[c[0]][c[1]] = OBSTACULO;
        }
        for (int[] c : camino) {
            casillas[c[0]][c[1]] = CAMINO;
        }
        int n = this.camino.length;
        rutaX = new float[(n + 3) * 11];
        rutaY = new float[rutaX.length];
        int k = 0;
        // Tramo recto de entrada, desde fuera del mapa.
        int[] a = this.camino[0];
        for (int i = 0; i < 15; i++) {
            rutaX[k] = a[0] + .5f;
            rutaY[k++] = a[1] + 2.5f - i * TRAMO;
        }
        for (int i = 0; i < n - 1; i++) {
            int[] c = this.camino[i];
            int[] s = this.camino[i + 1];
            int ex = i == 0 ? 0 : c[0] - this.camino[i - 1][0];
            int ey = i == 0 ? -1 : c[1] - this.camino[i - 1][1];
            int sx = s[0] - c[0], sy = s[1] - c[1];
            float cx = c[0] + .5f, cy = c[1] + .5f;
            boolean recto = ex == sx && ey == sy;
            // La curva es un cuarto de círculo de radio media casilla.
            int pasos = recto ? 10 : 8;
            for (int j = 0; j < pasos; j++) {
                float t = j / (float) pasos;
                if (recto) {
                    rutaX[k] = cx + ex * (t - .5f);
                    rutaY[k++] = cy + ey * (t - .5f);
                } else {
                    double g = t * Math.PI / 2;
                    float av = (float) Math.sin(g) * .5f, la = .5f - (float) Math.cos(g) * .5f;
                    rutaX[k] = cx + ex * (av - .5f) + sx * la;
                    rutaY[k++] = cy + ey * (av - .5f) + sy * la;
                }
            }
        }
        int[] f = this.camino[n - 1];
        int ux = f[0] - this.camino[n - 2][0], uy = f[1] - this.camino[n - 2][1];
        for (int i = 0; i <= 4; i++) {
            rutaX[k] = f[0] + .5f + ux * (i * TRAMO - .5f);
            rutaY[k++] = f[1] + .5f + uy * (i * TRAMO - .5f);
        }
        puntos = k;
        largo = (k - 1) * TRAMO;
        inicioX = rutaX[0];
        inicioY = rutaY[0];
        finX = f[0] + .5f;
        finY = f[1] + .5f;
        largoVuelo = (float) Math.hypot(finX - inicioX, finY - inicioY);
    }

    public float largo(boolean vuela) {
        return vuela ? largoVuelo : largo;
    }

    public float x(float recorrido, boolean vuela) {
        return vuela ? inicioX + (finX - inicioX) * recorrido / largoVuelo : enRuta(rutaX, recorrido);
    }

    public float y(float recorrido, boolean vuela) {
        return vuela ? inicioY + (finY - inicioY) * recorrido / largoVuelo : enRuta(rutaY, recorrido);
    }

    private float enRuta(float[] v, float recorrido) {
        float p = Math.max(0, Math.min(puntos - 1.001f, recorrido / TRAMO));
        int i = (int) p;
        return v[i] + (v[i + 1] - v[i]) * (p - i);
    }

    public boolean dentro(int c, int f) {
        return c >= 0 && f >= 0 && c < COLUMNAS && f < FILAS;
    }

    public boolean libre(int c, int f) {
        return dentro(c, f) && casillas[c][f] == LIBRE;
    }

    public int columnaBase() {
        return camino[camino.length - 1][0];
    }

    public int filaBase() {
        return camino[camino.length - 1][1];
    }
}
