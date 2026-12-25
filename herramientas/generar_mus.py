"""Genera la baraja, las caras y los sonidos del Mus. No usa imágenes ni sonidos de terceros.

Uso: python3 herramientas/generar_mus.py
Aprovecha las ayudas de generar_torres.py. Necesita Pillow y numpy.
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

import generar_torres as base
from generar_torres import S, Lienzo, campana, melodia, mezcla, ruido, tiempo

ASSETS = os.path.join(base.RAIZ, "assets", "mus")
LETRA = os.path.join(base.RAIZ, "assets", "comun")
CW, CH = 200, 310
NUMEROS = (1, 2, 3, 4, 5, 6, 7, 10, 11, 12)
PALOS = ("oros", "copas", "espadas", "bastos")
COLOR = ((222, 150, 20), (206, 44, 48), (36, 96, 190), (40, 140, 66))
PIEL, NEGRO, ORO = (250, 206, 166), (44, 40, 56), (255, 200, 60)
CREMA = (255, 250, 236)


# ------------------------------------------------------------------ baraja
def simbolo(palo):
    """El dibujo del palo, en un cuadro de 200."""
    l = Lienzo(200)
    if palo == 0:
        l.circulo(100, 100, 82, (246, 180, 32), borde=4, brillo=.5)
        l.circulo(100, 100, 62, (255, 214, 92), borde=3, luz=.3, sombra=.15)
        for i in range(12):
            g = i * math.tau / 12
            l.circulo(100 + 72 * math.cos(g), 100 + 72 * math.sin(g), 4.5, (206, 60, 40), borde=0)
        l.poli([(100 + (44 if i % 2 == 0 else 20) * math.sin(i * math.pi / 8), 100 - (44 if i % 2 == 0 else 20) * math.cos(i * math.pi / 8))
                for i in range(16)], (222, 74, 44), borde=2.5)
        l.circulo(100, 100, 13, ORO, borde=2)
    elif palo == 1:
        l.poli([(66, 180), (134, 180), (120, 158), (110, 150), (110, 118), (90, 118), (90, 150), (80, 158)], (236, 172, 40), borde=4)
        l.pieza(lambda d: (d.pieslice([v * S for v in (36, -30, 164, 132)], 0, 180, fill=255), d.rectangle([v * S for v in (36, 40, 164, 52)], fill=255)),
                (214, 48, 52), borde=4, brillo=.4)
        l.circulo(100, 42, 64, (255, 206, 80), ry=16, borde=4)
        l.circulo(100, 43, 50, (128, 26, 40), ry=10, borde=2, luz=.1)
        l.caja(76, 112, 124, 126, 7, (255, 206, 80), borde=3)
        l.circulo(100, 84, 12, (255, 206, 80), borde=2.5)
    elif palo == 2:
        l.poli([(100, 2), (114, 26), (112, 136), (88, 136), (86, 26)], (150, 196, 240), borde=4, luz=.6)
        l.poli([(100, 8), (100, 134), (90, 134), (89, 28)], (210, 232, 252), borde=0, luz=.4, sombra=.05)
        l.caja(56, 134, 144, 150, 8, (246, 190, 50), borde=4)
        l.circulo(57, 142, 11, (246, 190, 50), borde=3)
        l.circulo(143, 142, 11, (246, 190, 50), borde=3)
        l.caja(91, 150, 109, 182, 5, (196, 50, 54), borde=3.5)
        l.circulo(100, 187, 11, (246, 190, 50), borde=3.5)
    else:
        l.poli([(84, 192), (72, 70), (76, 22), (100, 6), (126, 22), (130, 70), (114, 192)], (96, 164, 66), borde=4, brillo=.35)
        for x, y, r in ((74, 78, 12), (128, 52, 13), (120, 118, 10), (84, 140, 9)):
            l.circulo(x, y, r, (72, 132, 54), borde=3)
            l.circulo(x, y, r * .5, (190, 128, 66), borde=1.5)
        l.caja(78, 160, 118, 172, 5, (206, 60, 50), borde=2.5)
    return l.fin()


SIMBOLOS = None


def sello(im, palo, cx, cy, tam, giro=0):
    q = SIMBOLOS[palo].resize((int(tam), int(tam)), Image.LANCZOS)
    if giro:
        q = q.rotate(giro, Image.BICUBIC)
    capa = Image.new("RGBA", im.size, (0, 0, 0, 0))
    capa.paste(q, (int(cx - tam / 2), int(cy - tam / 2)))
    im.alpha_composite(capa)


def cifra(n, alto, color):
    """Un número escrito con la letra común."""
    hoja = Image.open(os.path.join(LETRA, "letra.png")).getchannel("A")
    letras = {}
    for linea in open(os.path.join(LETRA, "letra.fnt"), encoding="utf-8"):
        if linea.startswith("char id="):
            d = dict(c.split("=") for c in linea.split()[1:])
            letras[int(d["id"])] = {k: int(v) for k, v in d.items()}
    m, x = Image.new("L", (200, 100), 0), 4
    for c in (letras[ord(c)] for c in str(n)):
        m.paste(hoja.crop((c["x"], c["y"], c["x"] + c["width"], c["y"] + c["height"])), (x + c["xoffset"], c["yoffset"]))
        x += c["xadvance"]
    m = m.crop(m.getbbox())
    m = m.resize((max(1, m.width * alto // m.height), alto), Image.LANCZOS)
    im = Image.new("RGBA", m.size, color + (0,))
    im.putalpha(m)
    return im


def figura(l, n, palo):
    """Sota, caballo o rey. Todos con la cara de los dibujos animados del resto del juego."""
    c = COLOR[palo]
    osc, claro = mezcla(c, NEGRO, .35), mezcla(c, (255, 255, 255), .55)

    def cara(x, y, r):
        l.circulo(x, y, r, PIEL, borde=2.5, luz=.25, sombra=.12)
        for k in (-1, 1):
            l.circulo(x + k * r * .38, y - r * .05, r * .13, NEGRO, borde=0, luz=0, sombra=0)
        l.circulo(x, y + r * .22, r * .17, (238, 160, 130), borde=1, luz=.2, sombra=.05)

    if n == 12:
        l.poli([(48, 262), (62, 150), (138, 150), (152, 262)], c, borde=3)
        l.poli([(84, 262), (90, 150), (110, 150), (116, 262)], CREMA, borde=2, sombra=.1)
        for y in (176, 204, 232):
            l.circulo(100, y, 5, ORO, borde=1.5)
        l.caja(44, 252, 156, 268, 7, CREMA, borde=2.5, sombra=.15)
        l.caja(54, 146, 146, 166, 10, CREMA, borde=2.5, sombra=.15)
        cara(100, 112, 31)
        l.pieza(lambda d: (d.pieslice([v * S for v in (68, 88, 132, 164)], 10, 170, fill=255)), (146, 92, 50), borde=2.5)
        l.linea([(92, 131), (108, 131)], (130, 40, 40, 255), 4)
        l.poli([(68, 92), (62, 54), (80, 72), (100, 46), (120, 72), (138, 54), (132, 92)], ORO, borde=3, brillo=.4)
        for x, y in ((62, 54), (100, 46), (138, 54)):
            l.circulo(x, y, 5.5, (214, 48, 52), borde=2)
        l.circulo(150, 196, 10, PIEL, borde=2.5)
        l.circulo(52, 206, 10, PIEL, borde=2.5)
    elif n == 10:
        for x in (84, 116):
            l.caja(x - 11, 208, x + 11, 262, 6, claro, borde=2.5)
            l.pieza(lambda d, x=x: d.ellipse([v * S for v in (x - 18, 252, x + 14, 272)], fill=255), (110, 66, 44), borde=2.5)
        l.poli([(60, 216), (70, 146), (130, 146), (140, 216)], c, borde=3)
        l.caja(66, 184, 134, 196, 4, ORO, borde=2)
        l.poli([(74, 146), (126, 146), (100, 172)], CREMA, borde=2, sombra=.12)
        l.pieza(lambda d: d.pieslice([v * S for v in (62, 72, 138, 160)], 150, 390, fill=255), (180, 104, 44), borde=2.5)
        cara(100, 116, 30)
        l.linea([(91, 131), (100, 135), (109, 131)], (130, 40, 40, 255), 3.5)
        l.poli([(60, 96), (76, 64), (132, 66), (142, 96)], osc, borde=3, brillo=.25)
        l.poli([(128, 78), (166, 44), (150, 92)], (240, 236, 224), borde=2.5)
        l.circulo(146, 190, 10, PIEL, borde=2.5)
        l.circulo(54, 190, 10, PIEL, borde=2.5)
    else:
        cab = (236, 226, 214) if palo in (0, 3) else (176, 116, 70)
        for x, y in ((52, 262), (78, 266), (122, 266), (146, 262)):
            l.caja(x - 8, 206, x + 8, y, 5, cab, borde=2.5)
            l.caja(x - 10, y - 9, x + 10, y + 4, 4, NEGRO, borde=1.5)
        l.linea([(154, 188), (176, 206), (172, 240)], mezcla(cab, NEGRO, .55) + (255,), 13)
        l.circulo(100, 200, 62, cab, ry=30, borde=3)
        l.poli([(46, 206), (24, 130), (44, 112), (78, 150), (84, 190)], cab, borde=3)
        l.poli([(10, 158), (4, 138), (34, 108), (56, 122), (40, 150)], cab, borde=3)
        l.poli([(40, 112), (44, 90), (58, 112)], cab, borde=2.5)
        l.linea([(54, 110), (72, 134), (82, 158)], mezcla(cab, NEGRO, .55) + (255,), 10)
        l.circulo(36, 126, 4, NEGRO, borde=0, luz=0, sombra=0)
        l.linea([(20, 148), (60, 168), (96, 168)], (150, 40, 44, 255), 3.5)
        l.caja(78, 170, 134, 194, 8, (200, 52, 56), borde=2.5)
        l.poli([(78, 182), (84, 122), (130, 122), (136, 182)], c, borde=3)
        l.caja(96, 176, 118, 232, 7, claro, borde=2.5)
        l.pieza(lambda d: d.ellipse([v * S for v in (84, 222, 120, 240)], fill=255), (110, 66, 44), borde=2.5)
        cara(107, 94, 26)
        l.linea([(99, 108), (115, 108)], (130, 40, 40, 255), 3.5)
        l.pieza(lambda d: d.pieslice([v * S for v in (76, 48, 138, 118)], 180, 360, fill=255), osc, borde=3)
        l.caja(68, 78, 146, 88, 5, osc, borde=2.5)
        l.poli([(110, 56), (150, 34), (140, 66)], (240, 236, 224), borde=2.5)
        l.circulo(84, 160, 9, PIEL, borde=2.5)


SITIOS = {2: ((0, -1), (0, 1)), 3: ((0, -1), (0, 0), (0, 1)), 4: ((-1, -1), (1, -1), (-1, 1), (1, 1)),
          5: ((-1, -1), (1, -1), (0, 0), (-1, 1), (1, 1)), 6: ((-1, -1), (1, -1), (-1, 0), (1, 0), (-1, 1), (1, 1)),
          7: ((-1, -1), (1, -1), (-1, 0), (1, 0), (-1, 1), (1, 1), (0, -.5))}


def carta(palo, i):
    n = NUMEROS[i]
    c = COLOR[palo]
    l = Lienzo(CW, CH)
    l.caja(3, 3, CW - 3, CH - 3, 17, CREMA, borde=2, luz=.6, sombra=.05)
    d = ImageDraw.Draw(l.im)
    a, m = (70, 76, 120, 255), 12
    # Cada palo tiene sus cortes en la raya de arriba y abajo: ninguno, uno, dos o tres.
    d.rounded_rectangle([v * S for v in (m, m, CW - m, CH - m)], 10 * S, outline=a, width=int(2.4 * S))
    for k in range(palo):
        x = CW / 2 + (k - (palo - 1) / 2) * 26
        for y in (m, CH - m):
            d.rectangle([v * S for v in (x - 6, y - 4, x + 6, y + 4)], fill=mezcla(CREMA, (255, 255, 255), .4) + (255,))
    if n >= 10:
        figura(l, n, palo)
    im = l.fin()
    if n == 1:
        sello(im, palo, CW / 2, CH / 2, 176)
    elif n >= 10:
        x, y, t = {12: (154, 170, 62), 10: (52, 160, 62), 11: (154, 150, 58)}[n]
        sello(im, palo, x, y, t)
    else:
        t = {2: 108, 3: 82}.get(n, 62)
        dx, dy = 44, {2: 58, 3: 82}.get(n, 76)
        for x, y in SITIOS[n]:
            sello(im, palo, CW / 2 + x * dx, CH / 2 + y * dy, t)
    q = cifra(n, 30, mezcla(c, NEGRO, .25))
    f = Image.new("RGBA", (q.width + 8, q.height + 8), mezcla(CREMA, (255, 255, 255), .5) + (255,))
    f.putalpha(Image.new("L", f.size, 255))
    f.alpha_composite(q, (4, 4))
    im.alpha_composite(f, (17, 17))
    im.alpha_composite(f.rotate(180), (CW - 17 - f.width, CH - 17 - f.height))
    return im


def dorso():
    l = Lienzo(CW, CH)
    l.caja(3, 3, CW - 3, CH - 3, 17, CREMA, borde=2, luz=.6, sombra=.05)
    l.caja(14, 14, CW - 14, CH - 14, 10, (178, 36, 52), borde=0, luz=.12, sombra=.2)
    capa = Image.new("RGBA", l.im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(capa)
    for f in range(-1, 16):
        for c in range(-1, 10):
            x, y = 14 + c * 22 + (11 if f % 2 else 0), 14 + f * 20
            d.polygon([(px * S, py * S) for px, py in ((x, y - 8), (x + 8, y), (x, y + 8), (x - 8, y))], fill=(240, 150, 120, 255))
    m = Image.new("L", l.im.size, 0)
    ImageDraw.Draw(m).rounded_rectangle([v * S for v in (18, 18, CW - 18, CH - 18)], 8 * S, fill=255)
    vacio = Image.new("RGBA", l.im.size, (0, 0, 0, 0))
    l.im.alpha_composite(Image.composite(capa, vacio, m))
    l.circulo(CW / 2, CH / 2, 34, CREMA, borde=3)
    im = l.fin()
    sello(im, 0, CW / 2, CH / 2, 58)
    return im


# ------------------------------------------------------------------ la gente del pueblo
T = 240
CX, OJOS, BOCA = 120, 118, 170
# Trozo de la cara que ocupan los gestos. Los mismos números están en Rostro.
CAJA_OJOS, CAJA_BOCA = (70, 66, 170, 146), (90, 142, 160, 202)


def cuerpo(l, color, cuello=None):
    l.pieza(lambda d: d.pieslice([v * S for v in (28, 186, 212, 330)], 180, 360, fill=255), color, borde=3.5)
    if cuello:
        l.poli([(88, 188), (152, 188), (120, 230)], cuello, borde=2.5, sombra=.12)


def cabeza(l, piel=PIEL, rx=58, ry=66, y=132, orejas=True):
    if orejas:
        for k in (-1, 1):
            l.circulo(CX + k * rx, y - 2, 13, mezcla(piel, (226, 120, 100), .2), ry=17, borde=3)
    l.circulo(CX, y, rx, piel, ry=ry, borde=3.5, luz=.25, sombra=.12)


def mofletes(l, y=150, sep=38, color=(244, 130, 120)):
    for k in (-1, 1):
        l.circulo(CX + k * sep, y, 11, color, ry=8, borde=0, luz=.2, sombra=0)


def nariz(l, r=13, ry=11, y=142, color=(242, 160, 128)):
    l.circulo(CX, y, r, color, ry=ry, borde=2.5, luz=.35, sombra=.12)


def bigote(l, color, w=44, y=156, puntas=0):
    for k in (-1, 1):
        l.poli([(CX, y - 6), (CX + k * w * .5, y - 9), (CX + k * w, y + 4 - puntas), (CX + k * w * .62, y + 6), (CX + k * w * .2, y + 5), (CX, y + 1)], color, borde=2.5)
        if puntas:
            l.circulo(CX + k * w, y + 1 - puntas, 6, color, borde=2.5)


def alcalde():
    l = Lienzo(T)
    cuerpo(l, (52, 56, 92), CREMA)
    l.poli([(56, 204), (78, 194), (176, 240), (128, 240)], (206, 48, 52), borde=2.5)
    l.poli([(63, 201), (70, 197), (160, 240), (146, 240)], ORO, borde=0)
    cabeza(l, rx=64, ry=62, y=136)
    mofletes(l, 152, 44)
    for k in (-1, 1):
        l.poli([(CX + k * 58, 104), (CX + k * 70, 112), (CX + k * 66, 160), (CX + k * 54, 144)], (92, 60, 40), borde=2.5)
    nariz(l, 16, 13, color=(240, 130, 110))
    bigote(l, (92, 60, 40), 50, puntas=14)
    l.caja(76, 8, 164, 84, 10, (44, 42, 60), borde=3.5, brillo=.3)
    l.caja(76, 62, 164, 80, 3, (206, 48, 52), borde=2)
    l.caja(48, 76, 192, 92, 8, (44, 42, 60), borde=3.5)
    return l.fin()


def boticario():
    l = Lienzo(T)
    cuerpo(l, (240, 244, 252), (190, 214, 236))
    for k in (-1, 1):
        l.poli([(CX, 214), (CX + k * 24, 203), (CX + k * 24, 226)], (52, 150, 90), borde=2.5)
    l.circulo(CX, 214, 6, (40, 120, 74), borde=2)
    for k in (-1, 1):
        l.circulo(CX + k * 54, 118, 22, (186, 190, 204), ry=30, borde=3)
    cabeza(l, rx=52, ry=74, y=124)
    for x in (-14, 0, 14):
        l.linea([(CX + x * .4, 54), (CX + x, 40)], (130, 134, 150, 255), 3)
    nariz(l, 10, 17, 144)
    for k in (-1, 1):
        l.circulo(CX + k * 25, OJOS, 24, (206, 232, 250), borde=4, luz=.5, sombra=.02)
    l.linea([(CX - 4, 114), (CX + 4, 114)], (70, 60, 80, 255), 5)
    l.poli([(108, 188), (132, 188), (120, 206)], (186, 190, 204), borde=2.5)
    return l.fin()


def cura():
    l = Lienzo(T)
    cuerpo(l, (46, 42, 58))
    l.caja(92, 186, 148, 206, 6, (250, 250, 255), borde=2.5, sombra=.1)
    for y in (216, 232):
        l.circulo(CX, y, 4, (120, 116, 136), borde=1.5)
    cabeza(l, rx=68, ry=64, y=138)
    mofletes(l, 154, 46, (242, 110, 110))
    nariz(l, 15, 13, color=(236, 120, 110))
    l.linea([(94, 188), (120, 196), (146, 188)], (224, 160, 130, 255), 3)
    l.poli([(66, 92), (58, 50), (84, 60), (120, 44), (156, 60), (182, 50), (174, 92)], (46, 42, 58), borde=3.5, brillo=.2)
    l.linea([(120, 48), (120, 90)], (90, 84, 110, 255), 3)
    l.circulo(CX, 42, 12, (120, 60, 140), borde=3)
    return l.fin()


def guardia():
    l = Lienzo(T)
    cuerpo(l, (72, 116, 74))
    l.caja(92, 190, 148, 204, 4, (56, 92, 58), borde=2.5)
    for k in (-1, 1):
        l.caja(CX + k * 70 - 18, 200, CX + k * 70 + 18, 212, 5, ORO, borde=2.5)
    l.poli([(60, 214), (76, 202), (150, 240), (120, 240)], (230, 190, 70), borde=2.5)
    cabeza(l, rx=60, ry=64, y=134, piel=(240, 190, 148))
    l.pieza(lambda d: d.pieslice([v * S for v in (66, 120, 174, 204)], 20, 160, fill=255), (214, 164, 126), borde=0, luz=0, sombra=.05)
    nariz(l, 14, 12)
    bigote(l, (48, 38, 40), 42, y=157)
    l.poli([(38, 92), (58, 44), (96, 60), (144, 60), (182, 44), (202, 92), (160, 84), (80, 84)], (40, 40, 52), borde=3.5, brillo=.35)
    l.caja(60, 78, 180, 90, 5, (40, 40, 52), borde=2)
    l.circulo(CX, 72, 8, (206, 48, 52), borde=2)
    l.circulo(CX, 72, 4, ORO, borde=0)
    return l.fin()


def tabernera():
    l = Lienzo(T)
    pelo = (196, 74, 40)
    l.circulo(CX, 44, 32, pelo, borde=3.5, brillo=.3)
    l.circulo(CX, 112, 74, pelo, ry=72, borde=3.5)
    cuerpo(l, (208, 60, 84))
    l.pieza(lambda d: d.pieslice([v * S for v in (76, 170, 164, 232)], 0, 180, fill=255), PIEL, borde=2.5, sombra=.1)
    l.poli([(70, 240), (80, 214), (160, 214), (170, 240)], (250, 250, 255), borde=2.5, sombra=.1)
    cabeza(l, rx=56, ry=64, y=134)
    mofletes(l, 154, 36)
    nariz(l, 10, 9)
    l.pieza(lambda d: d.pieslice([v * S for v in (60, 52, 180, 150)], 180, 360, fill=255), pelo, borde=3)
    l.pieza(lambda d: d.ellipse([v * S for v in (72, 86, 160, 124)], fill=255), PIEL, borde=0, luz=.22, sombra=0)
    for k in (-1, 1):
        l.circulo(CX + k * 60, 156, 8, ORO, borde=2.5)
    for i in range(5):
        g = i * math.tau / 5
        l.circulo(172 + 11 * math.cos(g), 70 + 11 * math.sin(g), 9, (255, 236, 244), borde=2)
    l.circulo(172, 70, 7, ORO, borde=2)
    return l.fin()


def pastor():
    l = Lienzo(T)
    cuerpo(l, (126, 88, 58))
    for x, y in ((56, 214), (76, 204), (96, 222), (70, 232), (184, 214), (164, 204), (144, 222), (170, 232)):
        l.circulo(x, y, 15, (244, 238, 222), borde=2.5)
    barba = (120, 78, 48)
    l.circulo(CX, 164, 62, barba, ry=52, borde=3.5)
    cabeza(l, rx=57, ry=54, y=124, piel=(236, 182, 140))
    l.pieza(lambda d: d.pieslice([v * S for v in (62, 96, 178, 218)], 14, 166, fill=255), barba, borde=0, luz=.2)
    l.circulo(CX, BOCA, 22, (150, 100, 66), ry=15, borde=0, luz=.1, sombra=0)
    mofletes(l, 142, 40)
    nariz(l, 18, 14, 142, (236, 128, 104))
    bigote(l, barba, 40, 157)
    l.circulo(CX + 4, 74, 76, (52, 64, 110), ry=26, borde=3.5, brillo=.25)
    l.caja(66, 82, 174, 96, 6, (38, 46, 82), borde=2.5)
    l.caja(116, 38, 124, 54, 3, (52, 64, 110), borde=2.5)
    l.linea([(142, 172), (186, 160)], (230, 200, 90, 255), 4)
    return l.fin()


def abuela():
    l = Lienzo(T)
    pelo = (218, 220, 232)
    l.circulo(CX, 48, 27, pelo, borde=3.5)
    l.linea([(84, 34), (158, 60)], (150, 90, 60, 255), 5)
    l.circulo(CX, 114, 68, pelo, ry=62, borde=3.5)
    cuerpo(l, (92, 70, 120))
    l.poli([(34, 226), (76, 186), (120, 214), (164, 186), (206, 226), (164, 240), (76, 240)], (150, 110, 180), borde=3)
    l.circulo(CX, 214, 10, (240, 230, 200), borde=2.5)
    cabeza(l, rx=54, ry=60, y=136, piel=(248, 212, 184))
    mofletes(l, 156, 34, (244, 160, 150))
    for k in (-1, 1):
        l.linea([(CX + k * 45, 128), (CX + k * 51, 124)], (206, 150, 126, 255), 2.5)
        l.linea([(CX + k * 45, 135), (CX + k * 52, 136)], (206, 150, 126, 255), 2.5)
    l.pieza(lambda d: d.pieslice([v * S for v in (64, 56, 176, 140)], 180, 360, fill=255), pelo, borde=3)
    l.pieza(lambda d: d.ellipse([v * S for v in (76, 88, 164, 122)], fill=255), (248, 212, 184), borde=0, luz=.2, sombra=0)
    nariz(l, 11, 10, 146)
    for k in (-1, 1):
        l.circulo(CX + k * 25, OJOS + 2, 23, (226, 238, 250), borde=3.5, luz=.5, sombra=.02)
    l.linea([(CX - 3, 118), (CX + 3, 118)], (90, 70, 90, 255), 4)
    return l.fin()


def inventor():
    l = Lienzo(T)
    pelo = (246, 246, 252)
    for i in range(11):
        g = math.pi * (1.12 - 1.24 * i / 10)
        x, y = CX + math.cos(g) * 60, 104 - math.sin(g) * 50
        l.poli([(x - math.sin(g) * 20, y - math.cos(g) * 20), (CX + math.cos(g) * (104 if i % 2 else 90), 104 - math.sin(g) * (96 if i % 2 else 80)),
                (x + math.sin(g) * 20, y + math.cos(g) * 20)], pelo, borde=3, sombra=.15)
    l.circulo(CX, 104, 64, pelo, ry=54, borde=0, luz=.1, sombra=.1)
    cuerpo(l, (92, 150, 170), CREMA)
    l.poli([(114, 200), (126, 200), (130, 240), (110, 240)], (240, 130, 50), borde=2.5)
    cabeza(l, rx=54, ry=66, y=132)
    nariz(l, 12, 15, 144)
    bigote(l, pelo, 34, 159)
    l.caja(62, 76, 178, 88, 5, (110, 72, 50), borde=2.5)
    for k in (-1, 1):
        l.circulo(CX + k * 25, 80, 22, (190, 130, 60), borde=3)
        l.circulo(CX + k * 25, 80, 15, (120, 220, 220), borde=2.5, brillo=.7)
    return l.fin()


GENTE = (alcalde, boticario, cura, guardia, tabernera, pastor, abuela, inventor)


def ojos(tipo):
    l = Lienzo(T)
    ceja = (70, 48, 44, 255)
    for k in (-1, 1):
        x = CX + k * 25
        cerrado = tipo == "cerrados" or tipo == "guino" and k > 0
        if cerrado:
            l.linea([(x - 14, OJOS + 1), (x - 6, OJOS + 7), (x + 6, OJOS + 7), (x + 14, OJOS + 1)], NEGRO + (255,), 5)
        else:
            l.circulo(x, OJOS, 15, (255, 255, 255), ry=17, borde=2.5, luz=0, sombra=.06)
            l.circulo(x - k * 3, OJOS + 2, 7, NEGRO, ry=8, borde=0, luz=0, sombra=0)
            l.circulo(x - k * 3 + 2.5, OJOS - 2, 2.4, (255, 255, 255), borde=0, luz=0, sombra=0)
        alto = OJOS - (38 if tipo == "cejas" else 22) + (6 if cerrado else 0)
        l.linea([(x - 13, alto + (3 if k < 0 else 0)), (x, alto - 4), (x + 13, alto + (3 if k > 0 else 0))], ceja, 7)
    return l.fin()


def boca(tipo):
    l = Lienzo(T)
    y, labio, dentro = BOCA, (196, 72, 72), (110, 30, 44)
    if tipo == "normal":
        l.linea([(CX - 17, y - 2), (CX - 6, y + 4), (CX + 6, y + 4), (CX + 17, y - 2)], dentro + (255,), 5)
    elif tipo == "habla":
        l.pieza(lambda d: d.pieslice([v * S for v in (CX - 20, y - 22, CX + 20, y + 18)], 0, 180, fill=255), dentro, borde=3)
        l.circulo(CX, y + 11, 11, (236, 110, 110), ry=5, borde=0)
        l.caja(CX - 14, y - 3, CX + 14, y + 2, 2, (255, 255, 255), borde=0, luz=0, sombra=0)
    elif tipo.startswith("muerde"):
        x = CX + (12 if tipo.endswith("lado") else 0)
        l.linea([(CX - 18, y - 3), (CX + 20, y - 3)], dentro + (255,), 5)
        l.circulo(x, y + 6, 17, labio, ry=9, borde=2.5)
        l.caja(x - 11, y - 5, x - 1, y + 6, 2, (255, 255, 255), borde=1.8, luz=0, sombra=.05)
        l.caja(x + 1, y - 5, x + 11, y + 6, 2, (255, 255, 255), borde=1.8, luz=0, sombra=.05)
    elif tipo.startswith("lengua"):
        x = CX + (14 if tipo.endswith("lado") else 0)
        l.linea([(CX - 20, y - 4), (CX - 6, y), (CX + 6, y), (CX + 20, y - 4)], dentro + (255,), 6)
        l.caja(x - 10, y - 2, x + 10, y + 21, 10, (240, 104, 116), borde=2.8)
        l.linea([(x, y + 3), (x, y + 11)], (190, 60, 80, 255), 2.4)
    else:  # torcida
        l.linea([(CX - 14, y + 7), (CX + 4, y + 4), (CX + 20, y - 3), (CX + 28, y - 13)], dentro + (255,), 7)
        l.circulo(CX + 30, y - 14, 5, (232, 150, 120), borde=2)
    return l.fin()


# ------------------------------------------------------------------ lo demás
def piedra(color, w):
    l = Lienzo(64)
    l.circulo(32, 34, w, color, ry=w * .8, borde=3, brillo=.5)
    return l.fin()


def icono_ojo():
    im = Image.new("RGBA", (96 * S, 96 * S), (255, 255, 255, 0))
    d = ImageDraw.Draw(im)
    b = (255, 255, 255, 255)
    d.ellipse([v * S for v in (8, 8, 88, 88)], outline=b, width=7 * S)
    d.ellipse([v * S for v in (27, 32, 41, 50)], fill=b)
    d.line([v * S for v in (53, 42, 72, 38)], fill=b, width=7 * S)
    d.arc([v * S for v in (28, 38, 68, 74)], 25, 155, fill=b, width=7 * S)
    return im.resize((96, 96), Image.LANCZOS)


def icono_wifi():
    im = Image.new("RGBA", (96 * S, 96 * S), (255, 255, 255, 0))
    d = ImageDraw.Draw(im)
    for r in (22, 40, 58):
        d.arc([v * S for v in (48 - r, 74 - r, 48 + r, 74 + r)], 225, 315, fill=(255, 255, 255, 255), width=10 * S)
    d.ellipse([v * S for v in (40, 66, 56, 82)], fill=(255, 255, 255, 255))
    return im.resize((96, 96), Image.LANCZOS)


def flecha():
    im = Image.new("RGBA", (96 * S, 96 * S), (255, 255, 255, 0))
    ImageDraw.Draw(im).line([v * S for v in (38, 24, 62, 48, 38, 72)], fill=(255, 255, 255, 255), width=12 * S, joint="curve")
    return im.resize((96, 96), Image.LANCZOS)


def sonidos():
    azar = np.random.default_rng(12)
    g = base.guardar_wav
    t = tiempo(.09)
    roce = ruido(azar, .09, 3) * np.exp(-34 * t) * np.minimum(1, t * 200)
    g("carta", roce, .3)
    total = np.zeros(int(base.HZ * .62))
    for i in range(8):
        a = int(base.HZ * .062 * i)
        total[a:a + len(roce)] += ruido(azar, .09, 3)[:len(roce)] * np.exp(-34 * t) * (.8 + .4 * azar.random())
    g("reparto", total, .32)
    t = tiempo(.16)
    g("paso", (np.sin(2 * np.pi * 150 * t) + .5 * ruido(azar, .16, 14)) * np.exp(-34 * t), .4)
    golpe = (np.sin(2 * np.pi * (190 * t - 220 * t * t)) + .6 * ruido(azar, .16, 8)) * np.exp(-24 * t)
    dos = np.zeros(int(base.HZ * .32))
    dos[:len(golpe)] += golpe
    dos[int(base.HZ * .12):int(base.HZ * .12) + len(golpe)] += golpe
    g("envite", dos, .5)
    t = tiempo(.9)
    g("ordago", np.sin(2 * np.pi * (70 * t)) * np.exp(-5 * t) + .7 * ruido(azar, .9, 24) * np.exp(-9 * t)
      + .5 * sum(np.sin(2 * np.pi * f * t) for f in (196, 233, 294)) / 3 * np.exp(-3 * t), .65)
    g("si", melodia([523, 659], .07, .25, 9), .32)
    g("no", melodia([440, 370], .08, .25, 9), .3)
    g("turno", campana(880, .22, 14), .25)
    g("sena", melodia([988, 1319], .06, .2, 14), .2)
    g("piedra", campana(1400, .07, 50) + .5 * ruido(azar, .07, 2) * np.exp(-60 * tiempo(.07)), .3)
    g("ganar", melodia([523, 659, 784, 1047, 1319], .12, .8), .6)
    g("perder", melodia([523, 466, 392, 330], .17, .7), .45)
    g("boton", campana(660, .12, 30), .35)


def main():
    global SIMBOLOS
    base.ASSETS = ASSETS
    os.makedirs(os.path.join(ASSETS, "sonidos"), exist_ok=True)
    SIMBOLOS = [simbolo(i) for i in range(4)]
    p = {f"carta_{palo * 10 + i}": carta(palo, i) for palo in range(4) for i in range(10)}
    p["dorso"] = dorso()
    for i, f in enumerate(GENTE):
        p[f"cara_{i}"] = f()
    for n in ("normal", "cejas", "guino", "cerrados"):
        p["ojos_" + n] = ojos(n).crop(CAJA_OJOS)
    for n in ("normal", "habla", "muerde", "muerde_lado", "lengua", "lengua_lado", "torcida"):
        p["boca_" + n] = boca(n).crop(CAJA_BOCA)
    p["amarraco"], p["piedra"] = piedra((240, 180, 60), 26), piedra((214, 218, 232), 19)
    p["panel"] = base.redondeado(100, 100, 38, (255, 255, 255, 255))
    p["blanco"] = Image.new("RGBA", (40, 40), (255, 255, 255, 255))
    p["resplandor"] = base.resplandor(160)
    p["icono_sena"], p["icono_wifi"], p["icono_flecha"] = icono_ojo(), icono_wifi(), flecha()
    for i in ("pausa", "pista", "estrella"):
        p["icono_" + i] = base.icono(i)
    base.empaquetar(p, os.path.join(ASSETS, "juego"))
    sonidos()


if __name__ == "__main__":
    main()
