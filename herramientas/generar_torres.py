"""Genera todos los gráficos y sonidos del juego. No usa imágenes ni sonidos de terceros.

Uso: python3 herramientas/generar_torres.py [fuente.ttf]
Necesita Pillow y numpy. La letra es Quicksand (licencia SIL OFL).
"""
import math
import os
import sys
import wave

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(RAIZ, "assets", "torres")
FUENTE = sys.argv[1] if len(sys.argv) > 1 else "/usr/share/fonts/truetype/quicksand/Quicksand-Bold.ttf"
S = 4  # se dibuja a 4x y se reduce, para que los bordes queden suaves
TINTA = (30, 24, 48)


def mezcla(a, b, t):
    return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))


class Lienzo:
    """Dibuja piezas con degradado, contorno oscuro y brillo. Coordenadas en píxeles finales."""

    def __init__(self, w, h=None):
        self.w, self.h = w, h or w
        self.im = Image.new("RGBA", (self.w * S, self.h * S), (0, 0, 0, 0))

    def mascara(self, forma):
        m = Image.new("L", self.im.size, 0)
        forma(ImageDraw.Draw(m))
        return m

    def pieza(self, forma, color, borde=3.0, luz=.35, sombra=.35, brillo=0.0):
        m = self.mascara(forma)
        caja = m.getbbox()
        if caja is None:
            return
        if borde:
            k = int(borde * S) * 2 + 1
            fuera = m.filter(ImageFilter.MaxFilter(k)) if k < 30 else m.filter(ImageFilter.MaxFilter(k // 2 | 1)).filter(ImageFilter.MaxFilter(k // 2 | 1))
            tinta = Image.new("RGBA", self.im.size, mezcla(color, TINTA, .78) + (0,))
            tinta.putalpha(fuera.filter(ImageFilter.GaussianBlur(S * .4)))
            self.im.alpha_composite(tinta)
        x0, y0, x1, y1 = caja
        yy, xx = np.mgrid[0:y1 - y0, 0:x1 - x0].astype(np.float32)
        t = np.clip((yy / max(1, y1 - y0)) * .75 + (xx / max(1, x1 - x0)) * .25, 0, 1)[..., None]
        a, b = np.array(mezcla(color, (255, 255, 255), luz)), np.array(mezcla(color, TINTA, sombra))
        relleno = Image.new("RGBA", self.im.size, color + (0,))
        relleno.paste(Image.fromarray((a * (1 - t) + b * t).astype(np.uint8), "RGB"), (x0, y0))
        relleno.putalpha(m)
        self.im.alpha_composite(relleno)
        if brillo:
            w, h = x1 - x0, y1 - y0
            g = Image.new("L", self.im.size, 0)
            ImageDraw.Draw(g).ellipse((x0 + w * .14, y0 + h * .07, x0 + w * .62, y0 + h * .42), fill=int(255 * brillo))
            g = g.filter(ImageFilter.GaussianBlur(3 * S))
            blanco = Image.new("RGBA", self.im.size, (255, 255, 255, 0))
            blanco.putalpha(ImageChops.multiply(g, m))
            self.im.alpha_composite(blanco)

    def circulo(self, x, y, r, color, ry=None, **k):
        ry = ry or r
        self.pieza(lambda d: d.ellipse([v * S for v in (x - r, y - ry, x + r, y + ry)], fill=255), color, **k)

    def caja(self, x0, y0, x1, y1, r, color, **k):
        self.pieza(lambda d: d.rounded_rectangle([v * S for v in (x0, y0, x1, y1)], r * S, fill=255), color, **k)

    def poli(self, pts, color, **k):
        self.pieza(lambda d: d.polygon([(x * S, y * S) for x, y in pts], fill=255), color, **k)

    def linea(self, pts, color, grosor):
        d = ImageDraw.Draw(self.im)
        q = [(x * S, y * S) for x, y in pts]
        d.line(q, fill=color, width=int(grosor * S), joint="curve")
        r = grosor * S / 2
        for x, y in (q[0], q[-1]):
            d.ellipse((x - r, y - r, x + r, y + r), fill=color)

    def ojos(self, x, y, sep, r, enfado=True, pupila=TINTA):
        for lado in (-1, 1):
            cx = x + lado * sep
            self.circulo(cx, y, r, (255, 255, 255), borde=1.6, luz=0, sombra=.08)
            self.circulo(cx + r * .1, y + r * .15, r * .5, pupila, borde=0, luz=0, sombra=0)
            if enfado:
                self.linea([(cx - lado * r * 1.1, y - r * .55), (cx + lado * r * 1.1, y - r * 1.45)], TINTA + (255,), r * .55)

    def fin(self):
        return self.im.resize((self.w, self.h), Image.LANCZOS)


# ------------------------------------------------------------------ terreno
C = 128  # píxeles de una casilla


def camino(curva):
    """Tierra clara en gris, que el juego tiñe según el paisaje. El recto va de arriba abajo."""
    n = C * S
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32) / n
    d = np.abs(np.hypot(xx, yy) - .5) if curva else np.abs(xx - .5)  # curva: une arriba e izquierda
    azar = np.random.default_rng(5 if curva else 4)
    grano = Image.fromarray((azar.random((32, 32)) * 255).astype(np.uint8)).resize((n, n), Image.BICUBIC)
    g = np.asarray(grano, np.float32) / 255 - .5
    v = 232 + g * 16
    v = np.where(d > .285, 176 + g * 14, v)     # bordillo
    v = np.where((d > .16) & (d < .19), v - 14, v)  # rodadas
    a = np.clip((.345 - d) * n / 4, 0, 1) * 255
    out = np.stack([v, v, v, a], -1).clip(0, 255).astype(np.uint8)
    im = Image.fromarray(out, "RGBA")
    dib = ImageDraw.Draw(im)
    for _ in range(9):
        x, y = azar.random(2) * n
        dd = abs(math.hypot(x, y) / n - .5) if curva else abs(x / n - .5)
        if dd < .24:
            r = (2 + azar.random() * 3) * S
            dib.ellipse((x - r, y - r * .8, x + r, y + r * .8), fill=(196, 196, 196, 255))
    return im.resize((C, C), Image.LANCZOS)


def sombra_elipse(w, h, a=.42):
    im = Image.new("L", (w, h), 0)
    ImageDraw.Draw(im).ellipse((w * .1, h * .1, w * .9, h * .9), fill=int(255 * a))
    out = Image.new("RGBA", (w, h), (10, 8, 30, 0))
    out.putalpha(im.filter(ImageFilter.GaussianBlur(min(w, h) * .06)))
    return out


def arbol():
    l = Lienzo(C)
    l.caja(57, 80, 71, 116, 5, (128, 84, 50))
    for x, y, r in ((42, 66, 25), (86, 66, 25), (64, 72, 26)):
        l.circulo(x, y, r, (52, 150, 76))
    l.circulo(64, 44, 31, (74, 184, 92), brillo=.45)
    return l.fin()


def pino():
    l = Lienzo(C)
    l.caja(57, 92, 71, 118, 4, (120, 80, 56))
    for y, w in ((100, 42), (76, 35), (52, 27)):
        l.poli([(64, y - 44), (64 + w, y), (64 - w, y)], (56, 132, 120))
        l.poli([(64, y - 44), (64 + w * .52, y - 21), (64 + w * .2, y - 26), (64, y - 18), (64 - w * .22, y - 26), (64 - w * .52, y - 21)],
               (240, 250, 255), borde=0, luz=.2, sombra=.08)
    return l.fin()


def cactus():
    l = Lienzo(C)
    v = (72, 164, 92)
    l.caja(22, 46, 40, 78, 9, v)
    l.caja(24, 64, 60, 80, 8, v)
    l.caja(88, 34, 106, 68, 9, v)
    l.caja(70, 54, 104, 70, 8, v)
    l.caja(49, 14, 79, 116, 15, v, brillo=.35)
    for y in range(28, 110, 14):
        l.linea([(58, y), (58, y + 5)], (220, 246, 200, 220), 2)
        l.linea([(70, y + 6), (70, y + 11)], (220, 246, 200, 220), 2)
    l.circulo(64, 15, 8, (250, 110, 150))
    return l.fin()


def roca():
    l = Lienzo(C)
    l.poli([(14, 104), (20, 68), (48, 40), (84, 44), (110, 76), (114, 104), (92, 114), (34, 114)], (140, 142, 160))
    l.poli([(48, 42), (82, 46), (72, 70), (40, 72)], (186, 188, 204), borde=0, luz=.3, sombra=.05)
    l.poli([(72, 70), (82, 46), (107, 77), (92, 88)], (116, 118, 138), borde=0, luz=.05, sombra=.1)
    return l.fin()


def cristal():
    l = Lienzo(C)
    for x, h, w, g in ((36, 58, 13, -12), (92, 54, 13, 12), (64, 92, 19, 0)):
        c = (255, 116, 70)
        l.poli([(x - w, 112), (x - w + g, 112 - h * .7), (x + g * 1.4, 112 - h), (x + w + g, 112 - h * .7), (x + w, 112)], c, luz=.5)
        l.poli([(x, 112), (x + g, 112 - h * .66), (x + g * 1.4, 112 - h), (x + w + g, 112 - h * .7), (x + w, 112)],
               (206, 56, 48), borde=0, luz=.05, sombra=.2)
    l.poli([(18, 116), (30, 98), (98, 98), (112, 116)], (84, 66, 82))
    return l.fin()


def castillo():
    l = Lienzo(216, 216)
    piedra, tejado = (206, 206, 226), (62, 126, 236)
    for x in (18, 158):
        l.caja(x, 84, x + 40, 194, 4, piedra)
        l.poli([(x - 7, 86), (x + 20, 36), (x + 47, 86)], tejado, brillo=.3)
        l.caja(x + 15, 104, x + 25, 124, 5, (58, 50, 90), borde=0)
    l.caja(48, 104, 168, 200, 4, (222, 222, 238))
    for x in range(48, 166, 27):
        l.caja(x, 92, x + 15, 112, 2, (222, 222, 238))
    l.caja(78, 60, 138, 150, 4, piedra)
    l.poli([(68, 64), (108, 8), (148, 64)], tejado, brillo=.3)
    l.caja(100, 78, 116, 100, 8, (255, 214, 92), borde=2)
    l.pieza(lambda d: (d.ellipse([v * S for v in (84, 132, 132, 180)], fill=255), d.rectangle([v * S for v in (84, 156, 132, 200)], fill=255)), (120, 76, 48))
    for x in (96, 108, 120):
        l.linea([(x, 142), (x, 198)], (70, 42, 34, 255), 2.4)
    return l.fin()


# ------------------------------------------------------------------ torres
COLOR_TORRE = {"ballesta": (232, 160, 64), "canon": (226, 82, 74), "hielo": (84, 196, 246), "rayo": (170, 104, 246), "laser": (64, 210, 140)}


def pie(color):
    l = Lienzo(C)
    pts = [(64 + 52 * math.sin(math.pi / 8 + i * math.pi / 4), 64 - 52 * math.cos(math.pi / 8 + i * math.pi / 4)) for i in range(8)]
    l.poli([(x, y + 7) for x, y in pts], (96, 98, 122))
    l.poli(pts, (168, 172, 196))
    l.circulo(64, 64, 38, color, borde=2.5, luz=.1, sombra=.45)
    l.circulo(64, 64, 29, (70, 70, 98), borde=2, luz=.1, sombra=.3)
    return l.fin()


def cabeza(tipo):
    """Vista desde arriba, apuntando a la derecha."""
    l = Lienzo(C + 24, C)
    x, y, c = 76, 64, COLOR_TORRE[tipo]
    if tipo == "ballesta":
        l.linea([(92, 24), (74, 64), (92, 104)], (236, 232, 220, 255), 2.5)
        l.pieza(lambda d: d.line([(a * S, b * S) for a, b in ((90, 22), (106, 36), (112, 64), (106, 92), (90, 106))], fill=255, width=10 * S, joint="curve"), c)
        l.caja(44, 55, 122, 73, 6, (150, 96, 56), brillo=.3)
        l.caja(56, 61, 132, 67, 2, (240, 236, 226), borde=2)
        l.poli([(130, 54), (147, 64), (130, 74)], (206, 214, 232))
        l.circulo(54, 64, 15, c, brillo=.5)
    elif tipo == "canon":
        l.caja(62, 44, 132, 84, 9, (92, 96, 122), brillo=.4)
        l.caja(122, 38, 142, 90, 7, (120, 126, 154))
        l.circulo(62, 64, 32, c, brillo=.55)
        l.circulo(62, 64, 12, (255, 214, 120), borde=2)
    elif tipo == "hielo":
        for g in range(6):
            a = g * math.pi / 3
            u, v = math.cos(a), math.sin(a)
            px, py = x + 44 * u, y + 44 * v
            l.poli([(x + 14 * v, y - 14 * u), (px, py), (x - 14 * v, y + 14 * u)], (150, 226, 255), luz=.6)
        l.circulo(x, y, 23, c, brillo=.7)
        l.circulo(x, y, 10, (236, 252, 255), borde=0, luz=0, sombra=.05)
    elif tipo == "rayo":
        for r, k in ((36, (94, 74, 150)), (27, (140, 92, 214))):
            l.circulo(x, y, r, k, borde=3)
        for g in range(4):
            a = g * math.pi / 2 + math.pi / 4
            l.circulo(x + 33 * math.cos(a), y + 33 * math.sin(a), 9, (250, 206, 92), borde=2.4)
        l.circulo(x, y, 18, (226, 196, 255), brillo=.9)
    else:
        l.caja(40, 42, 84, 86, 10, (62, 92, 104), brillo=.3)
        l.caja(74, 50, 140, 59, 4, (214, 226, 236))
        l.caja(74, 69, 140, 78, 4, (214, 226, 236))
        l.caja(78, 59, 134, 69, 2, (120, 255, 190), borde=2, luz=.5, sombra=0)
        l.circulo(62, 64, 18, c, brillo=.7)
    return l.fin()


def copa(tipo):
    """Pie y cabeza juntos, para los botones."""
    im = Image.new("RGBA", (C + 24, C + 12), (0, 0, 0, 0))
    im.alpha_composite(pie(COLOR_TORRE[tipo]), (12, 6))
    im.alpha_composite(cabeza(tipo).rotate(38, Image.BICUBIC, center=(76, 64)), (0, 2))
    return im


# ------------------------------------------------------------------ enemigos
def pies(l, y, sep, r, color):
    for lado in (-1, 1):
        l.circulo(64 + lado * sep, y, r, color, ry=r * .72)


def enemigo(tipo):
    l = Lienzo(C)
    if tipo == "soldado":
        v = (118, 200, 80)
        pies(l, 108, 18, 13, (70, 110, 60))
        l.circulo(64, 70, 41, v, ry=39, brillo=.5)
        l.pieza(lambda d: d.pieslice([q * S for q in (22, 14, 106, 98)], 180, 360, fill=255), (150, 158, 186), brillo=.5)
        l.caja(17, 50, 111, 61, 5, (112, 118, 150))
        l.poli([(56, 18), (64, 2), (72, 18)], (236, 82, 82))
        l.ojos(64, 76, 16, 9.5)
        l.linea([(52, 95), (64, 92), (76, 95)], TINTA + (255,), 3)
    elif tipo == "corredor":
        c = (255, 170, 52)
        l.poli([(26, 42), (8, 8), (48, 28)], c)
        l.poli([(102, 42), (120, 8), (80, 28)], c)
        pies(l, 110, 22, 13, (196, 110, 34))
        l.circulo(64, 68, 42, c, ry=40, brillo=.5)
        l.circulo(64, 88, 20, (255, 232, 190), ry=15, borde=0, luz=.2, sombra=.05)
        l.ojos(64, 60, 17, 10.5)
        l.circulo(64, 79, 6, TINTA, ry=4, borde=0, luz=.2)
        l.poli([(54, 90), (59, 100), (64, 90)], (255, 255, 255), borde=1)
        l.poli([(64, 90), (69, 100), (74, 90)], (255, 255, 255), borde=1)
    elif tipo == "blindado":
        g = (128, 140, 172)
        pies(l, 112, 24, 15, (70, 78, 104))
        l.caja(16, 26, 112, 108, 24, g, brillo=.5)
        l.caja(28, 52, 100, 74, 8, (38, 38, 62), borde=2.5, luz=0, sombra=0)
        for x in (46, 82):
            l.circulo(x, 63, 7, (255, 92, 80), borde=0, luz=.4, sombra=0)
        l.caja(57, 20, 71, 52, 4, (92, 102, 134))
        for x, y in ((28, 38), (100, 38), (28, 94), (100, 94)):
            l.circulo(x, y, 4.5, (206, 214, 236), borde=1.6)
        for x in (46, 58, 70, 82):
            l.linea([(x, 84), (x, 98)], (62, 68, 96, 255), 4)
    elif tipo == "volador":
        m = (150, 92, 220)
        for s in (-1, 1):
            q = lambda a, b: (64 + s * a, b)
            l.poli([q(20, 60), q(46, 22), q(62, 34), q(60, 78), q(48, 66), q(40, 84), q(30, 70)], (106, 60, 176))
        l.poli([(40, 42), (36, 16), (56, 32)], m)
        l.poli([(88, 42), (92, 16), (72, 32)], m)
        l.circulo(64, 62, 33, m, ry=34, brillo=.5)
        l.ojos(64, 56, 13, 9.5, pupila=(190, 30, 60))
        l.poli([(50, 76), (55, 90), (60, 77)], (255, 255, 255), borde=1)
        l.poli([(68, 77), (73, 90), (78, 76)], (255, 255, 255), borde=1)
    elif tipo == "enjambre":
        r = (236, 78, 96)
        for x in (28, 100):
            for y in (62, 82, 98):
                l.linea([(64, y - 6), (x + (6 if x < 64 else -6), y - 10), (x + (-10 if x < 64 else 10), y + 6)], mezcla(r, TINTA, .75) + (255,), 6)
        l.linea([(50, 40), (38, 16)], TINTA + (255,), 5)
        l.linea([(78, 40), (90, 16)], TINTA + (255,), 5)
        l.circulo(64, 76, 36, r, ry=35, brillo=.6)
        l.linea([(64, 60), (64, 108)], mezcla(r, TINTA, .6) + (255,), 4)
        l.circulo(64, 48, 24, (74, 52, 84), ry=18)
        l.ojos(64, 48, 11, 8)
    elif tipo == "sanador":
        pies(l, 112, 16, 12, (120, 84, 60))
        l.poli([(64, 34), (106, 104), (98, 114), (30, 114), (22, 104)], (240, 244, 252))
        l.poli([(64, 4), (98, 62), (30, 62)], (82, 204, 170), brillo=.4)
        l.circulo(64, 60, 27, (246, 206, 168), ry=23, brillo=.3)
        l.ojos(64, 57, 11, 7.5, enfado=False)
        l.linea([(55, 71), (64, 75), (73, 71)], TINTA + (255,), 3)
        l.caja(58, 84, 70, 110, 2, (66, 196, 130), borde=0)
        l.caja(51, 91, 77, 103, 2, (66, 196, 130), borde=0)
    return l.fin()


def jefe():
    l = Lienzo(216)
    r = (206, 60, 78)
    l.poli([(44, 66), (6, 8), (84, 44)], (244, 228, 196))
    l.poli([(172, 66), (210, 8), (132, 44)], (244, 228, 196))
    for s in (66, 150):
        l.circulo(s, 190, 27, (124, 36, 60), ry=18)
    l.circulo(108, 114, 82, r, ry=78, brillo=.5)
    l.circulo(108, 152, 48, (246, 178, 150), ry=34, borde=0, luz=.2, sombra=.12)
    l.poli([(62, 44), (70, 12), (90, 32), (108, 6), (126, 32), (146, 12), (154, 44)], (255, 206, 70), brillo=.5)
    l.circulo(108, 32, 6, (90, 200, 255), borde=2)
    l.ojos(108, 96, 31, 18, pupila=(150, 20, 40))
    l.caja(70, 138, 146, 162, 10, (60, 16, 36), borde=3, luz=0, sombra=0)
    for x in (76, 92, 108, 124):
        l.poli([(x, 138), (x + 7, 151), (x + 14, 138)], (255, 255, 255), borde=0, luz=0, sombra=.1)
    return l.fin()


# ------------------------------------------------------------------ varios
def proyectiles():
    f = Lienzo(64, 32)
    f.caja(6, 14, 46, 18, 1, (150, 96, 56), borde=2)
    f.poli([(42, 7), (60, 16), (42, 25)], (226, 232, 246), borde=2)
    f.poli([(4, 7), (18, 14), (18, 18), (4, 25), (9, 16)], (236, 82, 82), borde=2)
    b = Lienzo(48)
    b.circulo(24, 24, 17, (70, 72, 96), brillo=.9)
    h = Lienzo(48)
    h.poli([(24, 3), (36, 24), (24, 45), (12, 24)], (150, 230, 255), luz=.7)
    return {"flecha": f.fin(), "bala": b.fin(), "copo": h.fin()}


def resplandor(n):
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32)
    r = np.hypot(xx - (n - 1) / 2, yy - (n - 1) / 2) / (n / 2)
    a = np.clip(1 - r, 0, 1) ** 2
    out = np.full((n, n, 4), 255, np.uint8)
    out[..., 3] = (a * 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def haz():
    y = np.abs(np.linspace(-1, 1, 64, dtype=np.float32))
    a = np.clip(1 - y, 0, 1) ** 1.6
    out = np.full((64, 16, 4), 255, np.uint8)
    out[..., 3] = (a[:, None] * 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def alcance():
    """Círculo de alcance: relleno muy suave y borde marcado."""
    n = 500
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32)
    r = np.hypot(xx - (n - 1) / 2, yy - (n - 1) / 2)
    a = np.where(r < 246, 46.0, 0) + np.clip(3.5 - np.abs(r - 244), 0, 1) * 170
    out = np.full((n, n, 4), 255, np.uint8)
    out[..., 3] = a.clip(0, 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def redondeado(w, h, r, relleno):
    im = Image.new("RGBA", (w * S, h * S), (255, 255, 255, 0))
    ImageDraw.Draw(im).rounded_rectangle((S, S, (w - 1) * S, (h - 1) * S), r * S, fill=relleno)
    return im.resize((w, h), Image.LANCZOS)


def icono(nombre):
    im = Image.new("RGBA", (96 * S, 96 * S), (255, 255, 255, 0))
    d = ImageDraw.Draw(im)
    b = (255, 255, 255, 255)
    q = lambda *v: [x * S for x in v]
    if nombre == "pausa":
        d.rounded_rectangle(q(26, 22, 42, 74), 5 * S, fill=b)
        d.rounded_rectangle(q(54, 22, 70, 74), 5 * S, fill=b)
    elif nombre == "jugar":
        d.polygon(q(30, 18, 78, 48, 30, 78), fill=b)
    elif nombre == "pista":
        d.ellipse(q(25, 12, 71, 58), fill=b)
        d.polygon(q(33, 48, 63, 48, 58, 64, 38, 64), fill=b)
        d.rounded_rectangle(q(38, 67, 58, 73), 3 * S, fill=b)
        d.rounded_rectangle(q(41, 76, 55, 82), 3 * S, fill=b)
    elif nombre == "estrella":
        d.polygon([((48 + (44 if i % 2 == 0 else 20) * math.sin(i * math.pi / 5)) * S,
                    (50 - (44 if i % 2 == 0 else 20) * math.cos(i * math.pi / 5)) * S) for i in range(10)], fill=b)
    elif nombre == "corazon":
        d.ellipse(q(12, 18, 52, 58), fill=b)
        d.ellipse(q(44, 18, 84, 58), fill=b)
        d.polygon(q(16, 49, 80, 49, 48, 84), fill=b)
    elif nombre == "candado":
        d.arc(q(30, 14, 66, 62), 180, 360, fill=b, width=9 * S)
        d.rounded_rectangle(q(22, 42, 74, 82), 8 * S, fill=b)
        d.ellipse(q(42, 52, 54, 64), fill=(255, 255, 255, 0))
        d.rectangle(q(45.5, 60, 50.5, 73), fill=(255, 255, 255, 0))
    elif nombre == "mejorar":
        d.polygon(q(48, 12, 82, 48, 14, 48), fill=b)
        d.rounded_rectangle(q(36, 44, 60, 82), 4 * S, fill=b)
    elif nombre == "cerrar":
        d.line(q(26, 26, 70, 70), fill=b, width=12 * S)
        d.line(q(70, 26, 26, 70), fill=b, width=12 * S)
    return im.resize((96, 96), Image.LANCZOS)


def moneda():
    l = Lienzo(96)
    l.circulo(48, 48, 40, (255, 196, 40), brillo=.6)
    l.circulo(48, 48, 27, (255, 214, 92), borde=2)
    l.caja(43, 34, 53, 62, 3, (214, 140, 20), borde=0)
    return l.fin()


def fragmento():
    im = Image.new("RGBA", (32 * S, 32 * S), (255, 255, 255, 0))
    ImageDraw.Draw(im).rounded_rectangle([v * S for v in (6, 6, 26, 26)], 6 * S, fill=(255, 255, 255, 255))
    return im.resize((32, 32), Image.LANCZOS)


def mata():
    im = Image.new("RGBA", (48 * S, 32 * S), (255, 255, 255, 0))
    d = ImageDraw.Draw(im)
    for x, dx, h in ((12, -7, 16), (18, -3, 23), (24, 0, 27), (30, 4, 22), (36, 8, 15)):
        d.polygon([v * S for v in (x - 3, 30, x + 3, 30, x + dx, 30 - h)], fill=(255, 255, 255, 255))
    return im.resize((48, 32), Image.LANCZOS)


def sin_bordes_negros(hoja):
    """Extiende el color de cada pieza a lo transparente que la rodea. Si fuera negro, al reducir la
    imagen en el móvil saldría una línea oscura alrededor de todo."""
    v = np.asarray(hoja, np.float32)
    alfa = v[..., 3:] / 255
    color, falta = v[..., :3].copy(), alfa[..., 0] == 0
    for radio in (1, 2, 4, 9):
        def suave(c):
            borde = np.pad(c, radio, mode="edge")
            suma = sum(np.roll(borde, k, 1) for k in range(-radio, radio + 1))
            suma = sum(np.roll(suma, k, 0) for k in range(-radio, radio + 1))
            return suma[radio:-radio, radio:-radio] / (2 * radio + 1) ** 2
        peso = suave(alfa[..., 0])
        toca = falta & (peso > 1e-3)
        for i in range(3):
            color[..., i][toca] = (suave(v[..., i] * alfa[..., 0]) / np.maximum(peso, 1e-3))[toca]
        falta &= ~toca
    return Image.fromarray(np.concatenate([color, v[..., 3:]], -1).clip(0, 255).astype(np.uint8), "RGBA")


def empaquetar(piezas, ruta, ancho=2048):
    x = y = alto = 0
    sitios = {}
    for nombre, im in sorted(piezas.items(), key=lambda kv: -kv[1].height):
        if x + im.width + 4 > ancho:
            x, y, alto = 0, y + alto + 4, 0
        sitios[nombre] = (x + 2, y + 2)
        x += im.width + 4
        alto = max(alto, im.height)
    total = 1
    while total < y + alto + 4:
        total *= 2
    hoja = Image.new("RGBA", (ancho, total), (0, 0, 0, 0))
    lineas = ["juego.png", f"size: {ancho},{total}", "format: RGBA8888", "filter: MipMapLinearLinear,Linear", "repeat: none"]
    for nombre, (px, py) in sitios.items():
        im = piezas[nombre]
        if nombre.startswith("camino"):
            # Se repite el borde para que no se vean rayas entre casillas.
            for dx, dy in ((-2, 0), (2, 0), (0, -2), (0, 2), (-1, 0), (1, 0), (0, -1), (0, 1)):
                hoja.paste(im, (px + dx, py + dy))
        hoja.paste(im, (px, py))
        lineas += [nombre, "  rotate: false", f"  xy: {px}, {py}", f"  size: {im.width}, {im.height}"]
        if nombre == "panel":
            lineas.append("  split: 40, 40, 40, 40")
        lineas += [f"  orig: {im.width}, {im.height}", "  offset: 0, 0", "  index: -1"]
    sin_bordes_negros(hoja).save(ruta + ".png")
    with open(ruta + ".atlas", "w") as f:
        f.write("\n".join(lineas) + "\n")


def fuente(ruta, tam=76):
    letras = "".join(chr(c) for c in range(32, 127)) + "áéíóúüñÁÉÍÓÚÜÑ¡¿·×…%"
    letras = "".join(dict.fromkeys(letras))
    f = ImageFont.truetype(FUENTE, tam)
    asc, desc = f.getmetrics()
    hoja = Image.new("L", (1024, 1024), 0)
    d = ImageDraw.Draw(hoja)
    x, y, filas = 2, 2, []
    for ch in letras:
        x0, y0, x1, y1 = f.getbbox(ch)
        w, h = max(0, math.ceil(x1 - x0)), max(0, math.ceil(y1 - y0))
        if x + w + 4 > 1024:
            x, y = 2, y + asc + desc + 4
        if w:
            d.text((x - x0, y - y0), ch, font=f, fill=255)
        filas.append(f"char id={ord(ch)} x={x} y={y} width={w} height={h} xoffset={round(x0)} yoffset={round(y0)} "
                     f"xadvance={round(f.getlength(ch))} page=0 chnl=15")
        x += w + 4
    alto = 512 if y + asc + desc < 512 else 1024
    hoja = hoja.crop((0, 0, 1024, alto))
    rgba = Image.new("RGBA", hoja.size, (255, 255, 255, 0))
    rgba.putalpha(hoja)
    rgba.save(ruta + ".png")
    cab = [f'info face="Quicksand" size={tam} bold=1 italic=0 charset="" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=2,2',
           f"common lineHeight={asc + desc} base={asc} scaleW=1024 scaleH={alto} pages=1 packed=0",
           'page id=0 file="letra.png"', f"chars count={len(filas)}"]
    with open(ruta + ".fnt", "w", encoding="utf-8") as g:
        g.write("\n".join(cab + filas) + "\n")


# ------------------------------------------------------------------ sonidos
HZ = 44100


def guardar_wav(nombre, onda, volumen=.7):
    onda = onda / max(1e-6, np.abs(onda).max()) * volumen
    with wave.open(os.path.join(ASSETS, "sonidos", nombre + ".wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(HZ)
        w.writeframes((onda * 32767).astype("<i2").tobytes())


def tiempo(dur):
    return np.arange(int(HZ * dur)) / HZ


def campana(frec, dur, caida=9.0):
    t = tiempo(dur)
    onda = sum(a * np.sin(2 * np.pi * frec * k * t) * np.exp(-caida * j * t)
               for k, a, j in ((1, 1, 1), (2.01, .45, 1.6), (3.02, .22, 2.4), (5.1, .10, 4)))
    return onda * np.minimum(1, t * 400)


def melodia(notas, paso, dur, caida=5):
    total = np.zeros(int(HZ * (paso * len(notas) + dur)))
    for i, n in enumerate(notas):
        o = campana(n, dur, caida)
        k = int(HZ * paso * i)
        total[k:k + len(o)] += o
    return total


def ruido(azar, dur, suave):
    return np.convolve(azar.normal(size=int(HZ * dur)), np.ones(suave) / suave, "same")


def sonidos():
    azar = np.random.default_rng(3)
    t = tiempo(.13)
    guardar_wav("ballesta", ruido(azar, .13, 5) * np.exp(-38 * t) * .8 + np.sin(2 * np.pi * (520 - 1500 * t) * t) * np.exp(-30 * t), .3)
    t = tiempo(.42)
    guardar_wav("canon", np.sin(2 * np.pi * (120 - 110 * t) * t) * np.exp(-9 * t) + ruido(azar, .42, 26) * 3 * np.exp(-13 * t), .6)
    t = tiempo(.5)
    guardar_wav("explosion", ruido(azar, .5, 40) * np.exp(-9 * t) * np.minimum(1, t * 300), .6)
    guardar_wav("hielo", campana(1760, .3, 14) + .6 * campana(2350, .3, 16), .28)
    t = tiempo(.22)
    guardar_wav("rayo", ruido(azar, .22, 3) * np.exp(-16 * t) * (np.sin(2 * np.pi * 55 * t) > -.2) + .5 * np.sign(np.sin(2 * np.pi * 110 * t)) * np.exp(-18 * t), .32)
    t = tiempo(.28)
    guardar_wav("laser", np.sin(2 * np.pi * (1500 * t - 2100 * t * t)) * np.exp(-11 * t) * np.minimum(1, t * 300), .32)
    t = tiempo(.14)
    guardar_wav("muerte", np.sin(2 * np.pi * (430 * t - 1100 * t * t)) * np.exp(-14 * t) * np.minimum(1, t * 300), .4)
    t = tiempo(.4)
    guardar_wav("golpe", np.sin(2 * np.pi * (170 * t - 130 * t * t)) * np.exp(-8 * t) + ruido(azar, .4, 14) * np.exp(-22 * t), .7)
    t = tiempo(.2)
    guardar_wav("construir", ruido(azar, .2, 9) * np.exp(-34 * t) + np.sin(2 * np.pi * 210 * t) * np.exp(-24 * t), .5)
    guardar_wav("mejorar", melodia([659, 988, 1319], .06, .3, 8), .45)
    guardar_wav("vender", melodia([1319, 1760], .06, .25, 12), .4)
    t = tiempo(.2)
    guardar_wav("error", np.sin(2 * np.pi * (210 - 300 * t) * t) * np.exp(-14 * t), .4)
    cuerno = np.concatenate([sum(np.sin(2 * np.pi * f * k * tiempo(d)) / k for k in (1, 2, 3, 4)) * np.minimum(1, tiempo(d) * 30) * np.minimum(1, (d - tiempo(d)) * 14)
                             for f, d in ((196, .22), (294, .5))])
    guardar_wav("oleada", cuerno, .35)
    guardar_wav("superada", melodia([784, 988, 1175], .09, .4), .45)
    guardar_wav("ganar", melodia([523, 659, 784, 1047, 1319], .12, .8), .6)
    guardar_wav("perder", melodia([523, 466, 392, 330], .17, .7), .45)
    guardar_wav("boton", campana(660, .12, 30), .35)



def main():
    os.makedirs(os.path.join(ASSETS, "sonidos"), exist_ok=True)
    p = {"camino_recto": camino(False), "camino_curva": camino(True), "castillo": castillo(), "enemigo_jefe": jefe(),
         "arbol": arbol(), "pino": pino(), "cactus": cactus(), "roca": roca(), "cristal": cristal(),
         "sombra": sombra_elipse(128, 64), "casilla": redondeado(C, C, 18, (255, 255, 255, 255)),
         "panel": redondeado(100, 100, 38, (255, 255, 255, 255)), "resplandor": resplandor(160), "haz": haz(),
         "alcance": alcance(), "fragmento": fragmento(), "mata": mata(), "moneda": moneda(),
         "blanco": Image.new("RGBA", (40, 40), (255, 255, 255, 255))}
    for t, c in COLOR_TORRE.items():
        p["pie_" + t], p["cabeza_" + t], p["torre_" + t] = pie(c), cabeza(t), copa(t)
    for t in ("soldado", "corredor", "blindado", "volador", "enjambre", "sanador"):
        p["enemigo_" + t] = enemigo(t)
    p.update(proyectiles())
    for i in ("pausa", "jugar", "pista", "estrella", "corazon", "candado", "mejorar", "cerrar"):
        p["icono_" + i] = icono(i)
    empaquetar(p, os.path.join(ASSETS, "juego"))
    fuente(os.path.join(RAIZ, "assets", "comun", "letra"))
    sonidos()


if __name__ == "__main__":
    main()
