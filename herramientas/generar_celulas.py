"""Genera los gráficos y sonidos de Células. No usa imágenes ni sonidos de terceros.

Uso: python3 herramientas/generar_celulas.py
Aprovecha las ayudas de generar_torres.py. Necesita Pillow y numpy.
"""
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

import generar_torres as base
from generar_torres import S, Lienzo, campana, melodia, mezcla, ruido, tiempo

ASSETS = os.path.join(base.RAIZ, "assets", "celulas")
BLANCO = (255, 255, 255)
# Células de nadie, de la persona y de los tres rivales. Cada colonia tiene además su propia forma.
COLORES = ((138, 150, 172), (38, 208, 190), (240, 78, 104), (247, 166, 44), (166, 110, 246))
N = 280


def silueta(d, tipo, n, extra=0.0):
    """Dibuja la forma de una colonia en una máscara de lado n."""
    c, r = n / 2, n * .335 + extra
    d.ellipse((c - r, c - r, c + r, c + r), fill=255)
    if tipo == 1:  # cilios
        for i in range(22):
            g = i * math.tau / 22
            l = n * (.105 if i % 2 else .075)
            x, y = c + math.cos(g) * (r + l), c + math.sin(g) * (r + l)
            a = n * .013 + extra
            d.line((c + math.cos(g) * r * .9, c + math.sin(g) * r * .9, x, y), fill=255, width=int(a * 2))
            d.ellipse((x - a, y - a, x + a, y + a), fill=255)
    elif tipo == 2:  # púas
        for i in range(12):
            g = i * math.tau / 12
            p = [(c + math.cos(g + s) * r * .96, c + math.sin(g + s) * r * .96) for s in (-.2, .2)]
            t = r + n * .115
            d.polygon(p + [(c + math.cos(g) * t, c + math.sin(g) * t)], fill=255)
    elif tipo == 3:  # lóbulos
        for i in range(8):
            g = i * math.tau / 8
            x, y, a = c + math.cos(g) * r * .93, c + math.sin(g) * r * .93, n * .115 + extra
            d.ellipse((x - a, y - a, x + a, y + a), fill=255)
    elif tipo == 4:  # ventosas
        for i in range(10):
            g = i * math.tau / 10
            x, y, a = c + math.cos(g) * (r + n * .075), c + math.sin(g) * (r + n * .075), n * .034 + extra
            d.line((c + math.cos(g) * r * .9, c + math.sin(g) * r * .9, x, y), fill=255, width=int(n * .026 + extra * 2))
            d.ellipse((x - a, y - a, x + a, y + a), fill=255)


def radial(n, paradas, cx=.5, cy=.5, radio=.5):
    """Degradado circular. Cada parada es (distancia de 0 a 1, color RGBA)."""
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32)
    r = np.hypot(xx - cx * n, yy - cy * n) / (radio * n)
    v = np.stack([np.interp(r, [p[0] for p in paradas], [p[1][k] for p in paradas]) for k in range(4)], -1)
    return Image.fromarray(v.clip(0, 255).astype(np.uint8), "RGBA")


def recortar(im, mascara):
    a = np.asarray(im).copy()
    a[..., 3] = (a[..., 3].astype(np.float32) * np.asarray(mascara, np.float32) / 255).astype(np.uint8)
    return Image.fromarray(a, "RGBA")


def borde(tipo):
    """Lo que asoma alrededor del cuerpo. Gira despacio, por eso va aparte."""
    n, color = N * 2, COLORES[tipo]
    fuera, dentro = Image.new("L", (n, n), 0), Image.new("L", (n, n), 0)
    silueta(ImageDraw.Draw(fuera), tipo, n, 5)
    silueta(ImageDraw.Draw(dentro), tipo, n)
    im = Image.new("RGBA", (n, n), mezcla(color, (10, 12, 34), .72) + (0,))
    im.putalpha(fuera.filter(ImageFilter.GaussianBlur(1)))
    claro, oscuro = mezcla(color, BLANCO, .3), mezcla(color, (10, 12, 34), .25)
    im.alpha_composite(recortar(radial(n, ((0, oscuro + (255,)), (.7, oscuro + (255,)), (.95, claro + (255,)))), dentro))
    return im.resize((N, N), Image.LANCZOS)


def cuerpo(tipo):
    """Cuerpo gelatinoso con un núcleo oscuro donde se lee la energía."""
    n, color = N * 2, COLORES[tipo]
    r = .335
    m = Image.new("L", (n, n), 0)
    ImageDraw.Draw(m).ellipse([n * (.5 - r), n * (.5 - r), n * (.5 + r), n * (.5 + r)], fill=255)
    tinta = (12, 14, 38)
    im = recortar(radial(n, ((0, mezcla(color, tinta, .35) + (255,)), (.55, mezcla(color, tinta, .18) + (255,)),
                             (.86, color + (255,)), (.95, mezcla(color, BLANCO, .55) + (255,)), (1, mezcla(color, BLANCO, .2) + (255,))),
                         radio=r), m)
    # Orgánulos: manchas claras y oscuras entre el núcleo y la membrana.
    azar = random.Random(20 + tipo)
    capa = Image.new("RGBA", (n, n), color + (0,))
    d = ImageDraw.Draw(capa)
    for i in range(11):
        g, a = i * math.tau / 11 + azar.random() * .4, n * (.008 + .014 * azar.random())
        x, y = n * (.5 + math.cos(g) * .268), n * (.5 + math.sin(g) * .268)
        d.ellipse((x - a, y - a, x + a, y + a), fill=mezcla(color, BLANCO if i % 2 else tinta, .5) + (150,))
    im.alpha_composite(capa)
    nucleo = Image.new("L", (n, n), 0)
    q = .215
    ImageDraw.Draw(nucleo).ellipse([n * (.5 - q), n * (.5 - q), n * (.5 + q), n * (.5 + q)], fill=235)
    im.alpha_composite(recortar(radial(n, ((0, mezcla(color, tinta, .8) + (255,)), (1, mezcla(color, tinta, .66) + (255,))), radio=q),
                                nucleo.filter(ImageFilter.GaussianBlur(3))))
    # Reflejo de arriba a la izquierda.
    luz = Image.new("L", (n, n), 0)
    d = ImageDraw.Draw(luz)
    d.arc([n * (.5 - r * .86), n * (.5 - r * .86), n * (.5 + r * .86), n * (.5 + r * .86)], 200, 262, fill=230, width=int(n * .024))
    d.arc([n * (.5 - r * .86), n * (.5 - r * .86), n * (.5 + r * .86), n * (.5 + r * .86)], 270, 279, fill=200, width=int(n * .024))
    blanco = Image.new("RGBA", (n, n), BLANCO + (0,))
    blanco.putalpha(luz.filter(ImageFilter.GaussianBlur(3)))
    im.alpha_composite(blanco)
    return im.resize((N, N), Image.LANCZOS)


def tubo():
    """Tramo de camino visto de lado: se estira a lo largo y se tiñe."""
    y = np.linspace(-1, 1, 64, dtype=np.float32)
    v = np.interp(y, [-1, -.72, -.35, .1, .72, 1], [95, 150, 255, 215, 130, 95])
    a = np.clip((1 - np.abs(y)) * 14, 0, 1) * 255
    out = np.repeat(np.stack([v, v, v, a], -1)[:, None], 16, 1)
    return Image.fromarray(out.astype(np.uint8), "RGBA")


def bola():
    n = 256
    m = Image.new("L", (n, n), 0)
    ImageDraw.Draw(m).ellipse((4, 4, n - 5, n - 5), fill=255)
    im = radial(n, ((0, BLANCO + (255,)), (.35, (240, 240, 240, 255)), (1, (120, 120, 120, 255))), .38, .34, .68)
    return recortar(im, m).resize((64, 64), Image.LANCZOS)


def aro(n, grosor, borroso=0):
    k = n * 2
    m = Image.new("L", (k, k), 0)
    ImageDraw.Draw(m).ellipse((8, 8, k - 9, k - 9), outline=255, width=grosor * 2)
    im = Image.new("RGBA", (k, k), BLANCO + (0,))
    im.putalpha(m.filter(ImageFilter.GaussianBlur(borroso)))
    return im.resize((n, n), Image.LANCZOS)


def burbuja():
    n = 192
    m = Image.new("L", (n, n), 0)
    ImageDraw.Draw(m).ellipse((4, 4, n - 5, n - 5), fill=255)
    im = recortar(radial(n, ((0, BLANCO + (20,)), (.7, BLANCO + (40,)), (.94, BLANCO + (170,)), (1, BLANCO + (90,)))), m)
    ImageDraw.Draw(im).ellipse((48, 40, 76, 68), fill=BLANCO + (210,))
    return im.resize((96, 96), Image.LANCZOS)


def cristal():
    """Una piedra de las barreras."""
    l = Lienzo(96)
    l.poli([(20, 60), (26, 30), (50, 16), (74, 28), (80, 58), (60, 78), (34, 78)], (150, 164, 196), borde=3, luz=.45, sombra=.35)
    l.poli([(34, 36), (50, 24), (62, 34), (48, 46)], (214, 224, 246), borde=0, luz=.3, sombra=.05)
    return l.fin()


def dedo():
    """Mano que señala, para enseñar a jugar."""
    l = Lienzo(128)
    piel = (255, 222, 190)
    l.caja(34, 62, 96, 116, 22, piel, borde=3.5, luz=.3, sombra=.12)
    for x, y in ((56, 52), (71, 55), (85, 60)):
        l.caja(x, y, x + 17, 92, 8, piel, borde=3, luz=.3, sombra=.1)
    l.caja(38, 12, 56, 84, 9, piel, borde=3.5, luz=.35, sombra=.08)
    l.caja(37, 70, 92, 108, 16, piel, borde=0, luz=.12, sombra=.1)
    return l.fin()


def icono_reloj():
    im = Image.new("RGBA", (96 * S, 96 * S), BLANCO + (0,))
    d = ImageDraw.Draw(im)
    d.ellipse([v * S for v in (12, 12, 84, 84)], outline=BLANCO + (255,), width=9 * S)
    d.line([v * S for v in (48, 28, 48, 50, 63, 59)], fill=BLANCO + (255,), width=8 * S, joint="curve")
    return im.resize((96, 96), Image.LANCZOS)


def icono_potenciador(nombre):
    im = Image.new("RGBA", (96 * S, 96 * S), BLANCO + (0,))
    d = ImageDraw.Draw(im)
    b = BLANCO + (255,)
    q = lambda pts: [(x * S, y * S) for x, y in pts]
    if nombre == "escudo":
        d.polygon(q([(48, 10), (80, 22), (80, 46), (74, 62), (62, 76), (48, 86), (34, 76), (22, 62), (16, 46), (16, 22)]), fill=b)
        d.polygon(q([(48, 22), (48, 73), (38, 65), (30, 54), (26, 43), (26, 30)]), fill=BLANCO + (110,))
    elif nombre == "energia":
        d.polygon(q([(56, 8), (22, 54), (44, 54), (36, 88), (74, 38), (51, 38)]), fill=b)
    elif nombre == "hielo":
        for i in range(6):
            g = i * math.pi / 3 + math.pi / 6
            p = lambda r, a=0.0: (48 + math.cos(g + a) * r, 48 + math.sin(g + a) * r)
            d.line(q([(48, 48), p(40)]), fill=b, width=7 * S)
            d.line(q([p(37, .33), p(22), p(37, -.33)]), fill=b, width=6 * S, joint="curve")
    elif nombre == "furia":
        d.polygon(q([(50, 6), (60, 24), (74, 40), (79, 58), (73, 75), (60, 86), (48, 89), (36, 86), (23, 76), (17, 59), (22, 42), (31, 32), (35, 45), (43, 37)]), fill=b)
        d.polygon(q([(49, 50), (59, 63), (60, 74), (53, 83), (45, 83), (37, 75), (39, 63)]), fill=BLANCO + (0,))
    elif nombre == "contra":  # flecha que da la vuelta
        d.arc([v * S for v in (18, 24, 78, 84)], 150, 20, fill=b, width=12 * S)
        d.polygon(q([(4, 52), (42, 52), (22, 80)]), fill=b)
    return im.resize((96, 96), Image.LANCZOS)


def sonidos():
    azar = np.random.default_rng(8)
    g = base.guardar_wav
    t = tiempo(.26)
    g("abrir", np.sin(2 * np.pi * (230 * t + 620 * t * t)) * np.minimum(1, t * 60) * np.exp(-7 * t), .4)
    t = tiempo(.16)
    g("conectar", np.sin(2 * np.pi * (520 * t - 900 * t * t)) * np.exp(-20 * t) + .4 * campana(880, .16, 26), .4)
    t = tiempo(.24)
    g("cortar", ruido(azar, .24, 4) * np.exp(-24 * t) + .7 * np.sin(2 * np.pi * (900 * t - 1500 * t * t)) * np.exp(-14 * t), .4)
    t = tiempo(.2)
    g("impacto", np.sin(2 * np.pi * (260 * t - 380 * t * t)) * np.exp(-15 * t) + .5 * ruido(azar, .2, 20) * np.exp(-26 * t), .5)
    t = tiempo(.18)
    g("llegar", np.sin(2 * np.pi * (330 * t + 900 * t * t)) * np.exp(-14 * t) * np.minimum(1, t * 120), .32)
    g("conquistar", melodia([523, 784, 1047], .07, .4, 7), .5)
    g("perdida", melodia([440, 330], .1, .4, 8), .45)
    t = tiempo(.2)
    g("error", np.sin(2 * np.pi * (210 - 300 * t) * t) * np.exp(-14 * t), .4)
    g("potenciador", melodia([784, 1047, 1319, 1568], .05, .35, 9), .45)
    g("hueco", melodia([988, 1319], .07, .25, 12), .35)
    g("alarma", melodia([740, 740], .12, .16, 18), .4)
    g("fiebre", melodia([392, 523, 392, 523], .13, .3, 8), .45)
    g("ganar", melodia([523, 659, 784, 1047, 1319], .12, .8), .6)
    g("perder", melodia([523, 466, 392, 330], .17, .7), .45)
    g("boton", campana(660, .12, 30), .35)


def main():
    base.ASSETS = ASSETS
    os.makedirs(os.path.join(ASSETS, "sonidos"), exist_ok=True)
    p = {"tubo": tubo(), "bola": bola(), "aro": aro(256, 7), "burbuja": burbuja(), "muro": cristal(), "dedo": dedo(),
         "panel": base.redondeado(100, 100, 38, (255, 255, 255, 255)), "resplandor": base.resplandor(160),
         "blanco": Image.new("RGBA", (40, 40), (255, 255, 255, 255)), "icono_reloj": icono_reloj()}
    for i in range(len(COLORES)):
        p[f"borde_{i}"], p[f"cuerpo_{i}"] = borde(i), cuerpo(i)
    for i in ("pausa", "pista", "estrella"):
        p["icono_" + i] = base.icono(i)
    for i in ("escudo", "energia", "hielo", "furia", "contra"):
        p["icono_" + i] = icono_potenciador(i)
    base.empaquetar(p, os.path.join(ASSETS, "juego"))
    sonidos()


if __name__ == "__main__":
    main()
