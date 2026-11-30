# Gera as texturas originais dos cosméticos (chapéus, asas e capa animada) e as prévias do Armário.
# Uso: python3 scripts/gen-cosmetics.py .
import sys, os
from PIL import Image, ImageDraw
root = sys.argv[1]
tex = os.path.join(root, "client/versions/1.8.9/src/main/resources/assets/rixsclient/textures")
os.makedirs(tex + "/hat", exist_ok=True); os.makedirs(tex + "/wings", exist_ok=True)
prev = os.path.join(root, "assets/cosmetics"); pub = os.path.join(root, "launcher/public/cosmetics")

def box(img, u, v, w, h, d, side, top=None, bottom=None):
    dr = ImageDraw.Draw(img)
    top = top or side; bottom = bottom or side
    dr.rectangle([u + d, v, u + d + w - 1, v + d - 1], fill=top)
    dr.rectangle([u + d + w, v, u + d + 2 * w - 1, v + d - 1], fill=bottom)
    dr.rectangle([u, v + d, u + 2 * d + 2 * w - 1, v + d + h - 1], fill=side)

RED = (255, 45, 85, 255); BLACK = (22, 22, 26, 255); DARK = (34, 34, 40, 255)
GOLD = (245, 197, 66, 255); GOLD2 = (196, 148, 32, 255)

# Cartola
im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
box(im, 0, 0, 11, 1, 11, BLACK, DARK, BLACK)
box(im, 0, 12, 8, 7, 8, BLACK, DARK, BLACK)
dr = ImageDraw.Draw(im)
dr.rectangle([0, 12 + 8 + 5, 31, 12 + 8 + 6], fill=RED)  # faixa vermelha
im.save(tex + "/hat/cartola.png")

# Coroa
im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
box(im, 0, 0, 9, 2, 9, GOLD, GOLD2, GOLD2)
dr = ImageDraw.Draw(im)
for x in range(1, 36, 4):
    dr.point((x, 10), fill=RED if (x // 4) % 2 == 0 else (60, 200, 120, 255))
box(im, 40, 0, 1, 2, 1, GOLD)
im.save(tex + "/hat/coroa.png")

# Asas
def wings(name, base, stripe, edge):
    im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    px = im.load()
    for face_u in (1, 16):  # frente e trás (14x16)
        for x in range(14):
            for y in range(16):
                tx = x if face_u == 16 else 13 - x  # x=0 perto do corpo
                if y > 15 - tx * 0.55 - (tx % 3 == 2) * 1:
                    continue
                c = stripe if tx % 3 == 0 and y > 3 else base
                if y < 2 or tx == 13:
                    c = edge
                px[face_u + x, 1 + y] = c
    dr = ImageDraw.Draw(im)
    dr.rectangle([0, 1, 0, 16], fill=edge); dr.rectangle([15, 1, 15, 16], fill=edge)
    dr.rectangle([1, 0, 28, 0], fill=edge)
    im.save(tex + "/wings/" + name + ".png")
    return im
w1 = wings("rixs", (26, 26, 31, 255), RED, (200, 30, 60, 255))
w2 = wings("anjo", (245, 245, 250, 255), (210, 215, 225, 255), (255, 255, 255, 255))

# Capa animada (8 quadros com um brilho vermelho passando)
base = Image.open(tex + "/cape/rixs.png").convert("RGBA")
frames = 8
strip = Image.new("RGBA", (64, 32 * frames))
for f in range(frames):
    fr = base.copy(); p = fr.load()
    for x in range(64):
        for y in range(32):
            r, g, b, a = p[x, y]
            if a == 0:
                continue
            d = abs(((x + y) - f * 12) % 96 - 6)
            k = max(0.0, 1 - d / 6.0)
            p[x, y] = (min(255, int(r + (255 - r) * k * 0.9)), int(g * (1 - k * 0.5)), int(b + (85 - b) * k * 0.5), a)
    strip.paste(fr, (0, 32 * f))
strip.save(tex + "/cape/rixs-animada.png")

# Prévias para o Armário (64x64, fundo transparente)
def preview(src, crop, name):
    pv = src.crop(crop).resize((64, 64), Image.NEAREST)
    for d in (prev, pub):
        os.makedirs(d, exist_ok=True); pv.save(os.path.join(d, name))
preview(Image.open(tex + "/hat/cartola.png"), (8, 20, 16, 27), "hat-cartola.png")
preview(Image.open(tex + "/hat/coroa.png"), (9, 9, 18, 11), "hat-coroa.png")
preview(w1, (1, 1, 15, 17), "wings-rixs.png")
preview(w2, (1, 1, 15, 17), "wings-anjo.png")
print("ok")
first = strip.crop((0, 0, 64, 32))
for d in (prev, pub):
    first.save(os.path.join(d, "rixs-animada.png"))

# ---------------------------------------------------------------- novos cosméticos (0.3)
import math, random

def cape_faces(im, fn):
    """Pinta frente (1,1) e costas (12,1) da capa (10x16) e as bordas com fn(x, y) -> cor."""
    px = im.load()
    for (u, v) in ((1, 1), (12, 1)):
        for x in range(10):
            for y in range(16):
                px[u + x, v + y] = fn(x, y)
    for y in range(16):
        px[0, 1 + y] = fn(0, y); px[11, 1 + y] = fn(9, y)
    for x in range(10):
        px[1 + x, 0] = fn(x, 0); px[11 + x, 0] = fn(x, 15)

def strip_frames(name, frames, fn):
    strip = Image.new("RGBA", (64, 32 * frames))
    for f in range(frames):
        im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
        cape_faces(im, lambda x, y: fn(x, y, f))
        strip.paste(im, (0, 32 * f))
    strip.save(tex + "/cape/" + name + ".png")
    first = strip.crop((0, 0, 64, 32))
    for d in (prev, pub):
        first.save(os.path.join(d, name + ".png"))

# Galáxia: nebulosa roxa/azul com estrelas que piscam.
rnd = random.Random(7)
stars = [(rnd.randrange(10), rnd.randrange(16), rnd.random()) for _ in range(22)]
def galaxy(x, y, f):
    n = 0.5 + 0.5 * math.sin(x * 0.7 + y * 0.45 + f * 0.785) * math.cos(y * 0.3 - x * 0.2)
    r = int(20 + 70 * n); g = int(10 + 25 * n); b = int(45 + 110 * n)
    for (sx, sy, ph) in stars:
        if sx == x and sy == y:
            tw = 0.5 + 0.5 * math.sin(f * 0.785 * 2 + ph * 6.28)
            v = int(140 + 115 * tw)
            return (v, v, 255, 255)
    return (r, g, b, 255)
strip_frames("galaxia", 8, galaxy)

# Fogo: chamas subindo (vermelho -> laranja -> amarelo).
def fire(x, y, f):
    t = (y + f * 2) % 16
    flick = 0.5 + 0.5 * math.sin(x * 1.3 + f * 0.785 + y * 0.4)
    heat = max(0.0, min(1.0, (y / 15.0) * 0.8 + flick * 0.35))
    r = 255; g = int(40 + 190 * heat * heat); b = int(20 * heat)
    if heat < 0.25:
        r = int(90 + 600 * heat); g = int(10 + 60 * heat)
    return (r, g, b, 255)
strip_frames("fogo", 8, fire)

# Neon: preto com linhas vermelhas e ciano.
im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
def neon(x, y):
    if x in (0, 9) or y in (0, 15):
        return (255, 45, 85, 255)
    if (x + y) % 5 == 0:
        return (40, 230, 255, 255)
    return (12, 12, 18, 255)
cape_faces(im, neon)
im.save(tex + "/cape/neon.png")
for d in (prev, pub):
    im.save(os.path.join(d, "neon.png"))

# Cartola melhorada: brilho no topo e faixa com detalhe.
im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
box(im, 0, 0, 11, 1, 11, (18, 18, 22, 255), (40, 40, 48, 255), (12, 12, 14, 255))
box(im, 0, 12, 8, 7, 8, (20, 20, 25, 255), (46, 46, 56, 255), (12, 12, 14, 255))
dr = ImageDraw.Draw(im)
for x in range(32):
    shade = 22 + (6 if x % 8 in (2, 3) else 0)
    dr.line([x, 20, x, 24], fill=(shade, shade, shade + 6, 255))
dr.rectangle([0, 25, 31, 26], fill=RED)
dr.line([0, 25, 31, 25], fill=(255, 120, 140, 255))
im.save(tex + "/hat/cartola.png")

# Boné: copa preta, aba vermelha.
im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
box(im, 0, 0, 9, 3, 9, (24, 24, 30, 255), (34, 34, 42, 255), (18, 18, 22, 255))
dr = ImageDraw.Draw(im)
dr.rectangle([9, 9 + 1, 17, 9 + 2], fill=RED)  # "R" estilizado na frente
box(im, 0, 12, 8, 1, 5, RED, (255, 80, 110, 255), (180, 20, 50, 255))
im.save(tex + "/hat/bone.png")

# Auréola: dourado claro.
im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
box(im, 0, 0, 3, 1, 1, (255, 236, 150, 255), (255, 250, 210, 255), (230, 190, 90, 255))
im.save(tex + "/hat/aureola.png")

# Chifres: base vermelho-escuro, ponta clara.
im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
box(im, 0, 0, 2, 3, 2, (120, 14, 30, 255), (150, 20, 40, 255), (90, 10, 20, 255))
box(im, 0, 6, 1, 2, 1, (235, 220, 210, 255))
im.save(tex + "/hat/chifres.png")

# Asas de dragão: membrana roxa escura com "ossos".
w3 = wings("dragao", (52, 20, 60, 255), (110, 60, 130, 255), (25, 10, 30, 255))

# Prévias novas para o Armário.
preview(Image.open(tex + "/hat/cartola.png"), (8, 20, 16, 27), "hat-cartola.png")
preview(Image.open(tex + "/hat/bone.png"), (9, 9, 18, 12), "hat-bone.png")
preview(Image.open(tex + "/hat/aureola.png"), (0, 0, 8, 2), "hat-aureola.png")
preview(Image.open(tex + "/hat/chifres.png"), (0, 2, 8, 5), "hat-chifres.png")
preview(w3, (1, 1, 15, 17), "wings-dragao.png")
print("novos ok")
