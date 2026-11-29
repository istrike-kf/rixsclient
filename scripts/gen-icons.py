# Gera os ícones brancos da RixsUI (32x32, desenhados em 4x e reduzidos). Uso: python3 scripts/gen-icons.py .
import os, sys, math
from PIL import Image, ImageDraw
root = sys.argv[1]
out = os.path.join(root, "client/versions/1.8.9/src/main/resources/assets/rixsclient/textures/icons")
os.makedirs(out, exist_ok=True)
S = 128
W = (255, 255, 255, 255)

def save(name, im):
    im.resize((32, 32), Image.LANCZOS).save(os.path.join(out, name + ".png"))

def gear():
    im = Image.new("RGBA", (S, S)); d = ImageDraw.Draw(im); c = S / 2
    for i in range(8):
        a = i * math.pi / 4
        pts = []
        for da, r in ((-0.22, 40), (-0.16, 56), (0.16, 56), (0.22, 40)):
            pts.append((c + math.cos(a + da) * r, c + math.sin(a + da) * r))
        d.polygon(pts, fill=W)
    d.ellipse([c - 42, c - 42, c + 42, c + 42], fill=W)
    d.ellipse([c - 18, c - 18, c + 18, c + 18], fill=(0, 0, 0, 0))
    return im

def power():
    im = Image.new("RGBA", (S, S)); d = ImageDraw.Draw(im); c = S / 2
    d.arc([c - 44, c - 40, c + 44, c + 48], 300, 240, fill=W, width=12)
    d.rounded_rectangle([c - 6, c - 52, c + 6, c + 4], 6, fill=W)
    return im

def mods():
    im = Image.new("RGBA", (S, S)); d = ImageDraw.Draw(im)
    for x in (18, 70):
        for y in (18, 70):
            d.rounded_rectangle([x, y, x + 40, y + 40], 10, fill=W)
    return im

def user():
    im = Image.new("RGBA", (S, S)); d = ImageDraw.Draw(im); c = S / 2
    d.ellipse([c - 22, 16, c + 22, 60], fill=W)
    d.rounded_rectangle([c - 42, 70, c + 42, 116], 22, fill=W)
    return im

def globe():
    im = Image.new("RGBA", (S, S)); d = ImageDraw.Draw(im); c = S / 2
    d.ellipse([c - 50, c - 50, c + 50, c + 50], outline=W, width=10)
    d.ellipse([c - 22, c - 50, c + 22, c + 50], outline=W, width=8)
    d.line([c - 50, c, c + 50, c], fill=W, width=8)
    return im

def play():
    im = Image.new("RGBA", (S, S)); d = ImageDraw.Draw(im)
    d.polygon([(36, 22), (36, 106), (106, 64)], fill=W)
    return im

for name, fn in (("gear", gear), ("power", power), ("mods", mods), ("user", user), ("globe", globe), ("play", play)):
    save(name, fn())
print("ok")
