"""Genera el menú (portadas de los juegos) y el icono de la app a partir de los gráficos de cada juego.

Uso: python3 herramientas/generar_menu.py, después de generar los recursos de los juegos.
Para un juego nuevo: escribir su función de portada y añadirla a PORTADAS.
"""
import os
import random
import shutil

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(RAIZ, "assets")
RES = os.path.join(RAIZ, "android", "src", "main", "res", "drawable-xxxhdpi")
W, H = 960, 480
NOCHE = (20, 18, 58)


def piezas(juego):
    """Lee las piezas del atlas de un juego."""
    hoja = Image.open(os.path.join(ASSETS, juego, "juego.png")).convert("RGBA")
    out, nombre, xy = {}, None, None
    for linea in open(os.path.join(ASSETS, juego, "juego.atlas")):
        t = linea.strip()
        if not linea.startswith(" "):
            nombre = t
        elif t.startswith("xy:"):
            xy = [int(v) for v in t[3:].split(",")]
        elif t.startswith("size:"):
            w, h = (int(v) for v in t[5:].split(","))
            out[nombre] = hoja.crop((xy[0], xy[1], xy[0] + w, xy[1] + h))
    return out


def poner(im, pieza, x, y, tam, giro=0, sombra=True):
    """Centra una pieza de ancho {tam} en (x, y)."""
    q = pieza.resize((int(tam), int(tam * pieza.height / pieza.width)), Image.LANCZOS)
    if giro:
        q = q.rotate(giro, Image.BICUBIC, expand=True)
    x, y = int(x - q.width / 2), int(y - q.height / 2)
    if sombra:
        m = 24
        a = Image.new("L", (q.width + 2 * m, q.height + 2 * m), 0)
        a.paste(q.getchannel("A").point(lambda v: v // 2), (m, m))
        s = Image.new("RGBA", a.size, (8, 6, 28, 0))
        s.putalpha(a.filter(ImageFilter.GaussianBlur(8)))
        pegar(im, s, x - m, y - m + 9)
    pegar(im, q, x, y)


def pegar(im, q, x, y):
    capa = Image.new("RGBA", im.size, (0, 0, 0, 0))
    capa.paste(q, (x, y))
    im.alpha_composite(capa)


def radial(w, h, dentro, fuera, cx, cy, radio):
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    r = np.clip(np.hypot(xx - cx, yy - cy) / radio, 0, 1)[..., None]
    return Image.fromarray((np.array(dentro) * (1 - r) + np.array(fuera) * r).astype(np.uint8), "RGB").convert("RGBA")


def portada_diamantes():
    p = piezas("diamantes")
    im = radial(W, H, (128, 74, 236), (38, 18, 104), 640, 150, 620)
    azar = random.Random(4)
    for _ in range(26):
        x, y, t = azar.random() * W, azar.random() * H, 20 + azar.random() * 50
        q = p["resplandor"].copy()
        q.putalpha(q.getchannel("A").point(lambda v: v // 2))
        poner(im, q, x, y, t, sombra=False)
    for n, x, y, t, g in (("gema4", 70, 70, 120, 14), ("gema1", 232, 92, 136, -10), ("gema3", 905, 262, 130, 12),
                          ("gema2", 402, 78, 150, 8), ("gema0", 850, 92, 168, -12), ("gema5", 625, 150, 250, 0)):
        poner(im, p[n], x, y, t, g)
    return im


def portada_torres():
    p = piezas("torres")
    im = Image.new("RGBA", (W, H), (124, 196, 98, 255))
    d = ImageDraw.Draw(im)
    for f in range(4):
        for c in range(8):
            if (f + c) % 2:
                d.rectangle((c * 120, f * 120, c * 120 + 119, f * 120 + 119), fill=(114, 186, 90, 255))
    recto = p["camino_recto"].rotate(90)
    tierra = Image.merge("RGBA", [c.point(lambda v, k=k: int(v * k)) for c, k in zip(recto.split()[:3], (.87, .69, .46))] + [recto.getchannel("A")])
    for c in range(8):
        pegar(im, tierra.resize((150, 150), Image.LANCZOS), c * 150 - 30, 135)
    for n, x, y in (("arbol", 60, 60), ("arbol", 480, 48), ("roca", 640, 330), ("arbol", 905, 330)):
        poner(im, p[n], x, y, 108)
    for n, x in (("torre_canon", 190), ("torre_hielo", 340), ("torre_rayo", 610)):
        poner(im, p[n], x, 78, 142)
    for n, x, t in (("enemigo_soldado", 80, 100), ("enemigo_corredor", 215, 100), ("enemigo_enjambre", 340, 84), ("enemigo_jefe", 495, 158)):
        poner(im, p[n], x, 200, t)
    poner(im, p["castillo"], 812, 150, 290)
    return im


def portada_celulas():
    p = piezas("celulas")
    im = radial(W, H, (24, 96, 122), (9, 26, 52), 420, 130, 640)
    azar = random.Random(9)
    for _ in range(16):
        q = p["burbuja"].copy()
        q.putalpha(q.getchannel("A").point(lambda v: v // 3))
        poner(im, q, azar.random() * W, azar.random() * H, 16 + azar.random() * 40, sombra=False)
    verde, rojo = (38, 208, 190), (240, 78, 104)

    def camino(x1, y1, x2, y2, color):
        largo = int(np.hypot(x2 - x1, y2 - y1))
        t = p["tubo"].crop((6, 0, 10, 64)).resize((largo, 26), Image.LANCZOS)
        t = Image.merge("RGBA", [c.point(lambda v, k=k: v * k // 255) for c, k in zip(t.split()[:3], color)] + [t.getchannel("A")])
        for x in range(18, largo, 44):
            pegar(t, p["bola"].resize((19, 19), Image.LANCZOS), x, 3)
        poner(im, t, (x1 + x2) / 2, (y1 + y2) / 2, largo, float(-np.degrees(np.arctan2(y2 - y1, x2 - x1))))

    camino(330, 140, 110, 90, verde)
    camino(330, 140, 560, 70, verde)
    camino(330, 140, 555, 150, verde)
    camino(800, 135, 555, 150, rojo)
    for tipo, x, y, t, n in ((0, 110, 90, 170, 12), (3, 560, 62, 150, 24), (4, 610, 262, 120, 9), (2, 800, 135, 260, 74), (1, 330, 140, 290, 96)):
        poner(im, p[f"borde_{tipo}"], x, y, t, 12)
        poner(im, p[f"cuerpo_{tipo}"], x, y, t, sombra=False)
        poner(im, numero(n, 80, (255, 255, 255)), x, y, t * (.2 if n > 9 else .1), sombra=False)
    return im


def numero(n, alto, color):
    """Un número escrito con la letra común."""
    hoja = Image.open(os.path.join(ASSETS, "comun", "letra.png")).getchannel("A")
    letras = {}
    for linea in open(os.path.join(ASSETS, "comun", "letra.fnt"), encoding="utf-8"):
        if linea.startswith("char id="):
            d = dict(c.split("=") for c in linea.split()[1:])
            letras[int(d["id"])] = {k: int(v) for k, v in d.items()}
    cifras = [letras[ord(c)] for c in str(n)]
    m = Image.new("L", (sum(c["xadvance"] for c in cifras) + 8, max(c["height"] for c in cifras)), 0)
    x, techo = 0, min(c["yoffset"] for c in cifras)
    for c in cifras:
        m.paste(hoja.crop((c["x"], c["y"], c["x"] + c["width"], c["y"] + c["height"])), (x + c["xoffset"], c["yoffset"] - techo))
        x += c["xadvance"]
    m = m.crop(m.getbbox())
    m = m.resize((max(1, m.width * alto // m.height), alto), Image.LANCZOS)
    im = Image.new("RGBA", m.size, color + (0,))
    im.putalpha(m)
    return im


def portada_mus():
    p = piezas("mus")
    im = radial(W, H, (44, 150, 96), (14, 66, 46), 480, 120, 640)

    def persona(i, x, y, t, ojos, boca):
        f = p[f"cara_{i}"].copy()
        f.alpha_composite(p["ojos_" + ojos], (70, 66))
        f.alpha_composite(p["boca_" + boca], (90, 142))
        poner(im, f, x, y, t)

    persona(6, 88, 160, 190, "normal", "normal")
    persona(0, 268, 128, 236, "guino", "habla")
    persona(4, 872, 160, 190, "normal", "lengua")
    persona(1, 696, 128, 226, "cejas", "normal")
    for k, c in enumerate((9, 22, 37, 10)):
        d = k - 1.5
        poner(im, p[f"carta_{c}"], 484 + d * 82, 176 + d * d * 9, 132, -d * 11)
    return im


BOLAS = ((198, 47, 59), (37, 99, 196), (23, 128, 78), (180, 87, 10), (122, 60, 184), (11, 122, 140), (184, 45, 124), (91, 99, 0), (62, 74, 107))


def bola(n):
    """Como las del juego: el color depende de la decena."""
    t = 400
    base = BOLAS[min(8, n // 10)]
    claro, oscuro = [tuple(int(a + (b - a) * k) for a, b in zip(base, c)) for c, k in (((255,) * 3, .55), ((0,) * 3, .45))]
    im = radial(t, t, claro, oscuro, t * .32, t * .24, t * .95)
    m = Image.new("L", (t, t), 0)
    ImageDraw.Draw(m).ellipse((2, 2, t - 3, t - 3), fill=255)
    im.putalpha(m)
    ImageDraw.Draw(im).ellipse((t * .19, t * .19, t * .81, t * .81), fill=(255, 255, 255, 255))
    poner(im, numero(n, 120, (27, 37, 89)), t / 2, t / 2, 95 if n < 10 else 185, sombra=False)
    return im


def carton():
    filas = ((4, 0, 22, 0, 45, 0, 61, 78, 0), (0, 13, 0, 36, 0, 57, 0, 71, 90), (8, 0, 29, 0, 48, 0, 66, 0, 84))
    marcados = {22, 45, 13, 57, 90, 8, 66}
    c = 84
    im = Image.new("RGBA", (c * 9 + 12, c * 3 + 12), (43, 58, 140, 255))
    d = ImageDraw.Draw(im)
    for f, fila in enumerate(filas):
        for k, n in enumerate(fila):
            x, y = 6 + k * c, 6 + f * c
            fondo = (196, 204, 232) if not n else (255, 200, 61) if n in marcados else (255, 255, 255)
            d.rectangle((x + 1, y + 1, x + c - 2, y + c - 2), fill=fondo + (255,))
            if n:
                q = numero(n, 34, (27, 37, 89))
                pegar(im, q, x + (c - q.width) // 2, y + (c - q.height) // 2)
    return im


def portada_bingo():
    im = radial(W, H, (74, 104, 226), (27, 37, 96), 480, 120, 640)
    poner(im, carton(), 455, 150, 640, 5)
    for n, x, y, t in ((22, 836, 120, 200), (7, 88, 92, 138), (90, 706, 52, 104), (45, 106, 222, 104), (68, 905, 262, 96)):
        poner(im, bola(n), x, y, t, (n % 5 - 2) * 5)
    return im


PORTADAS = {"diamantes": portada_diamantes, "torres": portada_torres, "celulas": portada_celulas, "mus": portada_mus, "bingo": portada_bingo}


def rematar(im):
    """Oscurece la parte de abajo, donde va el texto, y redondea las esquinas."""
    y = np.linspace(0, 1, H, dtype=np.float32)
    a = np.clip((y - .38) / .27, 0, 1)
    a = (a * a * (3 - 2 * a) * .93 * 255).astype(np.uint8)
    velo = Image.new("RGBA", (W, H), NOCHE + (0,))
    velo.putalpha(Image.fromarray(np.repeat(a[:, None], W, 1), "L"))
    im.alpha_composite(velo)
    m = Image.new("L", (W * 3, H * 3), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, W * 3 - 1, H * 3 - 1), 46 * 3, fill=255)
    im.putalpha(m.resize((W, H), Image.LANCZOS))
    return im


def menu():
    base = piezas("torres")
    p = {"portada_" + n: rematar(f()) for n, f in PORTADAS.items()}
    p["panel"] = base["panel"]
    p["blanco"] = Image.new("RGBA", (8, 8), (255, 255, 255, 255))
    ancho, y, sitios = 2048, 2, {}
    for i, n in enumerate(PORTADAS):  # de dos en dos, para que la hoja no pase de 2048
        sitios["portada_" + n] = (2 + i % 2 * (W + 4), y + i // 2 * (H + 4))
    y += (len(PORTADAS) + 1) // 2 * (H + 4)
    sitios["panel"], sitios["blanco"] = (2, y), (110, y + 4)
    y += 104
    alto = 1024
    while alto < y:
        alto *= 2
    hoja = Image.new("RGBA", (ancho, alto), (0, 0, 0, 0))
    lineas = ["menu.png", f"size: {ancho},{alto}", "format: RGBA8888", "filter: MipMapLinearLinear,Linear", "repeat: none"]
    for n, (x, yy) in sitios.items():
        im = p[n]
        hoja.paste(im, (x, yy))
        xy, tam = (x, yy), im.size
        if n == "blanco":  # solo el centro, para que el borde no se mezcle
            xy, tam = (x + 2, yy + 2), (4, 4)
        lineas += [n, "  rotate: false", f"  xy: {xy[0]}, {xy[1]}", f"  size: {tam[0]}, {tam[1]}"]
        if n == "panel":
            lineas.append("  split: 40, 40, 40, 40")
        lineas += [f"  orig: {tam[0]}, {tam[1]}", "  offset: 0, 0", "  index: -1"]
    os.makedirs(os.path.join(ASSETS, "menu"), exist_ok=True)
    hoja.save(os.path.join(ASSETS, "menu", "menu.png"))
    with open(os.path.join(ASSETS, "menu", "menu.atlas"), "w") as f:
        f.write("\n".join(lineas) + "\n")
    shutil.copy(os.path.join(ASSETS, "torres", "sonidos", "boton.wav"), os.path.join(ASSETS, "menu", "boton.wav"))


def icono_app():
    """Icono adaptable: cuatro fichas con cosas de los juegos. Lo importante cae dentro del círculo central."""
    os.makedirs(RES, exist_ok=True)
    n = 432
    radial(n, n, (92, 112, 246), (30, 22, 96), n / 2, n * .42, n * .7).convert("RGB").save(os.path.join(RES, "icono_fondo.png"))
    d, t = piezas("diamantes"), piezas("torres")
    im = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    lado, hueco = 112, 12
    for i, (q, c, tam) in enumerate(((d["gema0"], (70, 40, 160), 88), (t["castillo"], (112, 196, 98), 94),
                                     (bola(22), (255, 200, 61), 90), (t["enemigo_jefe"], (92, 60, 150), 92))):
        x = n / 2 + (1 if i % 2 else -1) * (lado + hueco) / 2
        y = n / 2 + (1 if i > 1 else -1) * (lado + hueco) / 2
        k = Image.new("RGBA", (lado * 4, lado * 4), (0, 0, 0, 0))
        ImageDraw.Draw(k).rounded_rectangle((0, 0, lado * 4 - 1, lado * 4 - 1), 100, fill=c + (255,), outline=(255, 255, 255, 255), width=18)
        poner(im, k, x, y, lado)
        poner(im, q, x, y, tam, sombra=False)
    im.save(os.path.join(RES, "icono_frente.png"))


if __name__ == "__main__":
    menu()
    icono_app()
