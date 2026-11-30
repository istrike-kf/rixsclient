# Recolore os sprites de interface do Smash Client (roxo/ciano) para o Rixs (vermelho/laranja).
# Uso: python3 scripts/gen-ui-sprites.py <pasta-sprites-do-smash> .
import colorsys, os, sys
from PIL import Image
src, root = sys.argv[1], sys.argv[2]
out = os.path.join(root, "client/versions/1.8.9/src/main/resources/assets/rixsclient/textures/ui/sprites")
os.makedirs(out, exist_ok=True)
NAMES = ["card", "card_on", "card_hover", "panel", "tab", "tab_on", "tab_hover", "switch_on",
         "switch_off", "bl_switch_on", "bl_switch_off", "chip", "chip_hover", "knob", "knob_ring",
         "track", "track_fill", "textbox", "textbox_focus", "glow_line", "close", "arrow_left",
         "arrow_right"]

def recolor(p):
    r, g, b, a = p
    if a == 0:
        return p
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    deg = h * 360
    if 170 <= deg <= 300 and s > 0.05:
        # roxo (~265) -> vermelho Rixs (~350); ciano (~195) -> laranja (~22)
        nd = (350 + (265 - deg) * (32 / 70)) % 360
        if v < 0.35:
            s = s * 0.35  # fundos escuros: quase neutros, um toque de vinho
            v = v * 0.72
        h = nd / 360
    r2, g2, b2 = colorsys.hsv_to_rgb(h, s, v)
    return (int(r2 * 255), int(g2 * 255), int(b2 * 255), a)

for n in NAMES:
    path = os.path.join(src, n + ".png")
    if not os.path.isfile(path):
        continue
    im = Image.open(path).convert("RGBA")
    im.putdata([recolor(p) for p in list(im.getdata())])
    im.save(os.path.join(out, n + ".png"))
print("ok")

# Card ligado: card normal com uma borda nova em degradê (vermelho -> laranja), sem o brilho de dentro.
from PIL import ImageDraw
card = Image.open(os.path.join(out, "card.png")).convert("RGBA")
w, h = card.size
grad = Image.new("RGBA", (w, h))
gp = grad.load()
for x in range(w):
    t = x / (w - 1)
    c = (int(255 + (255 - 255) * t), int(45 + (138 - 45) * t), int(85 + (61 - 85) * t), 255)
    for y in range(h):
        gp[x, y] = c
mask = Image.new("L", (w, h), 0)
md = ImageDraw.Draw(mask)
md.rounded_rectangle([1, 1, w - 2, h - 2], radius=22, outline=255, width=4)
fixed = card.copy()
fixed.paste(grad, (0, 0), mask)
fixed.save(os.path.join(out, "card_on.png"))
print("card_on ok")
