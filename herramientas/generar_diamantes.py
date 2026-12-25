"""Genera todos los gráficos y sonidos del juego. No usa imágenes ni sonidos de terceros.

Uso: python3 herramientas/generar_diamantes.py [fuente.ttf]
Necesita Pillow y numpy. La letra es Quicksand (licencia SIL OFL).
"""
import math
import os
import sys
import wave

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(RAIZ, "assets", "diamantes")
FUENTE = sys.argv[1] if len(sys.argv) > 1 else "/usr/share/fonts/truetype/quicksand/Quicksand-Bold.ttf"
S = 4  # se dibuja a 4x y se reduce, para que los bordes queden suaves
T = 168  # tamaño final de una gema

COLORES = [(236, 38, 76), (22, 186, 100), (38, 118, 255), (255, 186, 16), (164, 62, 240), (190, 232, 250)]


def mezcla(a, b, t):
    return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))


def luz(color, v):
    """v entre -1 (sombra) y 1 (brillo)."""
    return mezcla(color, (255, 255, 255), v * 0.75) if v > 0 else mezcla(color, tuple(int(c * 0.22) for c in color), -v)


def regular(n, r, giro=0.0, ex=1.0, ey=1.0):
    return [(math.sin(giro + 2 * math.pi * i / n) * r * ex, -math.cos(giro + 2 * math.pi * i / n) * r * ey) for i in range(n)]


def corte(ancho, alto, esquina):
    a, h, e = ancho, alto, esquina
    return [(-a + e, -h), (a - e, -h), (a, -h + e), (a, h - e), (a - e, h), (-a + e, h), (-a, h - e), (-a, -h + e)]


FORMAS = [
    corte(0.80, 0.80, 0.34),
    corte(0.66, 0.88, 0.26),
    regular(12, 0.90, math.pi / 12),
    [(0, -0.96), (0.42, -0.42), (0.96, 0), (0.42, 0.42), (0, 0.96), (-0.42, 0.42), (-0.96, 0), (-0.42, -0.42)],
    regular(6, 0.94),
    None,
]
FORMAS[3] = [(0, -0.98), (0.49, -0.49), (0.98, 0), (0.49, 0.49), (0, 0.98), (-0.49, 0.49), (-0.98, 0), (-0.49, -0.49)]


def lienzo(w, h=None):
    return Image.new("RGBA", (w * S, (h or w) * S), (0, 0, 0, 0))


def reducir(im):
    return im.resize((im.width // S, im.height // S), Image.LANCZOS)


def con_borde_y_brillo(cuerpo, color):
    """Añade contorno oscuro y sombra suave por detrás."""
    alfa = cuerpo.getchannel("A")
    borde = alfa.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(S * 0.6))
    out = Image.new("RGBA", cuerpo.size, (0, 0, 0, 0))
    sombra = Image.new("RGBA", cuerpo.size, (4, 2, 24, 0))
    sombra.putalpha(ImageChops.offset(alfa, 0, 5 * S).filter(ImageFilter.GaussianBlur(4 * S)).point(lambda a: int(a * 0.55)))
    out.alpha_composite(sombra)
    contorno = Image.new("RGBA", cuerpo.size, mezcla(color, (10, 0, 30), 0.62) + (0,))
    contorno.putalpha(borde)
    out.alpha_composite(contorno)
    out.alpha_composite(cuerpo)
    return out


def brillo(cuerpo, elipse, fuerza):
    capa = Image.new("L", cuerpo.size, 0)
    ImageDraw.Draw(capa).ellipse(elipse, fill=int(255 * fuerza))
    capa = capa.filter(ImageFilter.GaussianBlur(5 * S))
    blanco = Image.new("RGBA", cuerpo.size, (255, 255, 255, 0))
    blanco.putalpha(ImageChops.multiply(capa, cuerpo.getchannel("A")))
    cuerpo.alpha_composite(blanco)


def destello(d, x, y, r):
    d.polygon([(x, y - r), (x + r * .16, y - r * .16), (x + r, y), (x + r * .16, y + r * .16),
               (x, y + r), (x - r * .16, y + r * .16), (x - r, y), (x - r * .16, y - r * .16)], fill=(255, 255, 255, 235))


def gema(forma, color, arcoiris=False):
    im = lienzo(T)
    d = ImageDraw.Draw(im)
    m = T * S / 2
    r = m * 0.86
    P = lambda p, k=1.0: (m + p[0] * r * k, m + p[1] * r * k)
    n = len(forma)
    for i in range(n):
        a, b = forma[i], forma[(i + 1) % n]
        medio = ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2)
        base = color
        if arcoiris:
            base = COLORES[(i // 2) % 5]
        for k, (tri, giro) in enumerate([((P(a), P(medio), P(a, .60)), -.35), ((P(medio), P(b), P(b, .60)), .35),
                                         ((P(a, .60), P(medio), P(b, .60)), 0)]):
            ang = math.atan2(medio[1], medio[0]) + giro
            v = math.cos(ang - math.radians(-120))
            v = v * 0.75 + (0.18 if k == 2 else -0.08) + (0.10 if (i + k) % 2 else -0.06)
            d.polygon(tri, fill=luz(base, max(-0.85, min(0.9, v))) + (255,))
    # Mesa de la gema con degradado diagonal
    mesa = Image.new("L", im.size, 0)
    ImageDraw.Draw(mesa).polygon([P(p, .60) for p in forma], fill=255)
    yy, xx = np.mgrid[0:im.height, 0:im.width].astype(np.float32) / im.width
    t = np.clip((xx * 0.6 + yy) / 1.6, 0, 1)[..., None]
    c0, c1 = np.array(luz(color, .30)), np.array(luz(color, -.12))
    if arcoiris:
        c0, c1 = np.array((255, 255, 255)), np.array((196, 170, 255))
    grad = Image.fromarray((c0 * (1 - t) + c1 * t).astype(np.uint8), "RGB").convert("RGBA")
    grad.putalpha(mesa)
    im.alpha_composite(grad)
    d = ImageDraw.Draw(im)
    pts = [P(p, .60) for p in forma]
    d.line(pts + [pts[0]], fill=luz(color, .7) + (150,), width=S)
    brillo(im, (m * .42, m * .30, m * 1.05, m * .80), .50)
    im = con_borde_y_brillo(im, color)
    destello(ImageDraw.Draw(im), m * .62, m * .52, m * .17)
    return reducir(im)


def diamante():
    """Brillante visto de lado: la sexta gema, casi blanca."""
    im = lienzo(T)
    d = ImageDraw.Draw(im)
    m = T * S / 2
    r = m * .86
    P = lambda x, y: (m + x * r, m + y * r)
    c = COLORES[5]
    arriba = [-.56, -.19, .19, .56]
    medio = [-.98, -.50, 0, .50, .98]
    ya, ym, yb = -.70, -.20, .90
    for i in range(4):
        d.polygon([P(medio[i], ym), P(arriba[i], ya), P(medio[i + 1], ym)], fill=luz(c, [.35, .85, .30, -.18][i]) + (255,))
    for i in range(3):
        d.polygon([P(arriba[i], ya), P(arriba[i + 1], ya), P(medio[i + 1], ym)], fill=luz(c, [.75, .5, .1][i]) + (255,))
    for i in range(4):
        d.polygon([P(medio[i], ym), P(medio[i + 1], ym), P(0, yb)], fill=luz((130, 200, 240), [.15, .75, -.05, -.35][i]) + (255,))
    d.line([P(-.98, ym), P(.98, ym)], fill=(255, 255, 255, 200), width=S)
    brillo(im, (m * .5, m * .3, m * 1.1, m * .8), .5)
    im = con_borde_y_brillo(im, (90, 160, 215))
    destello(ImageDraw.Draw(im), m * .66, m * .55, m * .2)
    return reducir(im)


def flechas(lineas, horizontal=True, vertical=False):
    """Marca de potenciadora: tantas flechas dobles como líneas rompe."""
    forma = Image.new("L", (T * S, T * S), 0)
    m = T * S / 2

    def dibujar(im):
        d = ImageDraw.Draw(im)
        paso = 30 * S
        largo, g, punta = 54 * S, 4.5 * S, (15 if lineas == 1 else 12) * S
        for i in range(lineas):
            y = m + (i - (lineas - 1) / 2) * paso
            d.rectangle((m - largo + punta, y - g, m + largo - punta, y + g), fill=255)
            d.polygon([(m - largo - 6 * S, y), (m - largo + punta, y - punta), (m - largo + punta, y + punta)], fill=255)
            d.polygon([(m + largo + 6 * S, y), (m + largo - punta, y - punta), (m + largo - punta, y + punta)], fill=255)

    if horizontal:
        dibujar(forma)
    if vertical:
        v = Image.new("L", forma.size, 0)
        dibujar(v)
        forma = ImageChops.lighter(forma, v.rotate(90))
    out = Image.new("RGBA", forma.size, (20, 0, 50, 0))
    out.putalpha(forma.filter(ImageFilter.MaxFilter(27)).filter(ImageFilter.GaussianBlur(S)))
    blanco = Image.new("RGBA", forma.size, (255, 255, 255, 0))
    blanco.putalpha(forma)
    out.alpha_composite(blanco)
    return reducir(out)


def redondeado(w, h, r, relleno, borde=None, grosor=0):
    im = lienzo(w, h)
    ImageDraw.Draw(im).rounded_rectangle((S, S, (w - 1) * S, (h - 1) * S), r * S, fill=relleno, outline=borde, width=grosor * S)
    return reducir(im)


def hielo(capas):
    im = lienzo(128)
    d = ImageDraw.Draw(im)
    a = 150 if capas == 1 else 235
    d.rounded_rectangle((3 * S, 3 * S, 125 * S, 125 * S), 20 * S, fill=(140, 214, 255, a // 2 + 30),
                        outline=(226, 248, 255, a), width=(4 if capas == 1 else 7) * S)
    lineas = [[(14, 40), (44, 14)], [(14, 62), (64, 14)], [(84, 114), (114, 86)]]
    for (x0, y0), (x1, y1) in lineas:
        d.line((x0 * S, y0 * S, x1 * S, y1 * S), fill=(255, 255, 255, a), width=4 * S)
    if capas == 2:
        for p in ([(70, 64), (96, 40), (112, 48)], [(70, 64), (62, 92), (30, 108)], [(70, 64), (50, 52)]):
            d.line([(x * S, y * S) for x, y in p], fill=(255, 255, 255, 230), width=4 * S)
    return reducir(im)


def resplandor(n):
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32)
    r = np.hypot(xx - (n - 1) / 2, yy - (n - 1) / 2) / (n / 2)
    a = np.clip(1 - r, 0, 1) ** 2
    out = np.full((n, n, 4), 255, np.uint8)
    out[..., 3] = (a * 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def rayo():
    """Haz horizontal que se estira de lado a lado."""
    y = np.abs(np.linspace(-1, 1, 64, dtype=np.float32))
    a = np.clip(1 - y, 0, 1) ** 1.6
    out = np.full((64, 16, 4), 255, np.uint8)
    out[..., 3] = (a[:, None] * 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def icono(nombre):
    im = lienzo(96)
    d = ImageDraw.Draw(im)
    b = (255, 255, 255, 255)
    q = lambda *v: [x * S for x in v]
    if nombre == "pausa":
        d.rounded_rectangle(q(26, 22, 42, 74), 5 * S, fill=b)
        d.rounded_rectangle(q(54, 22, 70, 74), 5 * S, fill=b)
    elif nombre == "pista":
        d.ellipse(q(25, 12, 71, 58), fill=b)
        d.polygon(q(33, 48, 63, 48, 58, 64, 38, 64), fill=b)
        d.rounded_rectangle(q(38, 67, 58, 73), 3 * S, fill=b)
        d.rounded_rectangle(q(41, 76, 55, 82), 3 * S, fill=b)
    elif nombre == "estrella":
        pts = []
        for i in range(10):
            r = 44 if i % 2 == 0 else 20
            pts.append(((48 + r * math.sin(i * math.pi / 5)) * S, (50 - r * math.cos(i * math.pi / 5)) * S))
        d.polygon(pts, fill=b)
    elif nombre == "bien":
        d.line(q(22, 50, 42, 70, 76, 28), fill=b, width=13 * S, joint="curve")
    return reducir(im)


def fragmento():
    im = lienzo(32)
    d = ImageDraw.Draw(im)
    d.polygon([(16 * S, 2 * S), (28 * S, 14 * S), (16 * S, 30 * S), (4 * S, 14 * S)], fill=(255, 255, 255, 255))
    d.polygon([(16 * S, 2 * S), (28 * S, 14 * S), (16 * S, 14 * S)], fill=(205, 205, 225, 255))
    return reducir(im)


def empaquetar(piezas, ruta, ancho=1024):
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
        hoja.paste(im, (px, py))
        lineas += [nombre, "  rotate: false", f"  xy: {px}, {py}", f"  size: {im.width}, {im.height}"]
        if nombre in ("panel", "boton"):
            lineas.append("  split: 40, 40, 40, 40")
        lineas += [f"  orig: {im.width}, {im.height}", "  offset: 0, 0", "  index: -1"]
    hoja.save(ruta + ".png")
    with open(ruta + ".atlas", "w") as f:
        f.write("\n".join(lineas) + "\n")



# ------------------------------------------------------------------ sonidos
HZ = 44100


def guardar_wav(nombre, onda, volumen=.7):
    onda = onda / max(1e-6, np.abs(onda).max()) * volumen
    with wave.open(os.path.join(ASSETS, "sonidos", nombre + ".wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(HZ)
        w.writeframes((onda * 32767).astype("<i2").tobytes())


def campana(frec, dur, caida=9.0):
    t = np.arange(int(HZ * dur)) / HZ
    onda = sum(a * np.sin(2 * np.pi * frec * k * t) * np.exp(-caida * j * t)
               for k, a, j in ((1, 1, 1), (2.01, .45, 1.6), (3.02, .22, 2.4), (5.1, .10, 4)))
    return onda * np.minimum(1, t * 400)


def melodia(notas, paso, dur):
    total = np.zeros(int(HZ * (paso * len(notas) + dur)))
    for i, n in enumerate(notas):
        o = campana(n, dur, 5)
        k = int(HZ * paso * i)
        total[k:k + len(o)] += o
    return total


def sonidos():
    azar = np.random.default_rng(3)
    guardar_wav("romper", campana(880, .35, 11) + .6 * campana(1320, .35, 13), .5)
    t = np.arange(int(HZ * .12)) / HZ
    guardar_wav("mover", np.sin(2 * np.pi * (420 + 1800 * t) * t) * np.sin(np.pi * t / .12), .28)
    t = np.arange(int(HZ * .2)) / HZ
    guardar_wav("error", np.sin(2 * np.pi * (210 - 300 * t) * t) * np.exp(-14 * t), .4)
    guardar_wav("crear", melodia([784, 1047, 1568], .055, .35), .5)
    t = np.arange(int(HZ * .55)) / HZ
    ruido = azar.normal(size=t.size)
    ruido = np.convolve(ruido, np.ones(10) / 10, "same")
    barrido = np.sin(2 * np.pi * (1300 * t - 1000 * t * t))
    guardar_wav("rayo", (ruido * 1.3 + barrido * .5) * np.exp(-7 * t) * np.minimum(1, t * 90), .6)
    guardar_wav("ganar", melodia([523, 659, 784, 1047, 1319], .12, .8), .6)
    guardar_wav("perder", melodia([523, 466, 392, 330], .17, .7), .45)
    guardar_wav("boton", campana(660, .12, 30), .35)



def main():
    os.makedirs(os.path.join(ASSETS, "sonidos"), exist_ok=True)
    p = {f"gema{i}": gema(FORMAS[i], COLORES[i]) for i in range(5)}
    p["gema5"] = diamante()
    p["arcoiris"] = gema(regular(10, .92), (206, 190, 255), arcoiris=True)
    for i in (1, 2, 3):
        p[f"fila{i}"] = flechas(i)
        p[f"columna{i}"] = flechas(i).rotate(90)
        p[f"cruz{i}"] = flechas(i, True, True)
    p["hielo1"], p["hielo2"] = hielo(1), hielo(2)
    p["casilla"] = redondeado(128, 128, 18, (255, 255, 255, 255))
    p["panel"] = redondeado(100, 100, 38, (255, 255, 255, 255))
    p["resplandor"] = resplandor(160)
    p["rayo"] = rayo()
    p["fragmento"] = fragmento()
    p["blanco"] = Image.new("RGBA", (8, 8), (255, 255, 255, 255))
    for i in ("pausa", "pista", "estrella", "bien"):
        p["icono_" + i] = icono(i)
    empaquetar(p, os.path.join(ASSETS, "juego"))
    sonidos()


if __name__ == "__main__":
    main()
