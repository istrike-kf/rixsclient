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
