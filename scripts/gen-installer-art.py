# Gera as imagens do instalador do launcher (Windows) na identidade Rixs: fundo quase preto,
# o corte (slash) carmim e cantos chanfrados. Desenha os logos a partir dos SVGs oficiais
# (assets/logo/*.svg: só polígonos M/L/Z), em 4x, e reduz com LANCZOS.
#
# Saída (BMP 24 bits) em launcher/src-tauri/installer/:
#   nsis-sidebar.bmp  164x314  boas-vindas e conclusão do instalador NSIS
#   nsis-header.bmp   150x57   cabeçalho das outras páginas do NSIS (fica à esquerda, fundo branco)
#   wix-banner.bmp    493x58   faixa do topo do MSI (texto preto do WiX à esquerda)
#   wix-dialog.bmp    493x312  boas-vindas e conclusão do MSI (texto preto do WiX à direita de x≈180)
#
# Uso: python3 scripts/gen-installer-art.py [raiz-do-repo] [--preview PASTA]
#   --preview grava também PNGs ampliados e maquetes das telas para conferir o resultado.
import math
import os
import re
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

args = [a for a in sys.argv[1:] if not a.startswith("--")]
ROOT = os.path.abspath(args[0] if args else os.path.join(os.path.dirname(__file__), ".."))
PREVIEW = None
if "--preview" in sys.argv:
    PREVIEW = sys.argv[sys.argv.index("--preview") + 1]
    os.makedirs(PREVIEW, exist_ok=True)

LOGO = os.path.join(ROOT, "assets/logo")
OUT = os.path.join(ROOT, "launcher/src-tauri/installer")
FONTS = os.path.join(ROOT, "client/versions/1.8.9/src/main/resources/assets/rixsclient/fonts")
os.makedirs(OUT, exist_ok=True)

SS = 4  # supersampling
BG = (11, 11, 14)
BG2 = (14, 15, 20)
RED = (255, 46, 77)
RED_DEEP = (196, 16, 58)
WHITE = (244, 245, 248)
MUTED = (138, 138, 149)
PAPER = (255, 255, 255)
# Ângulo do corte do logo (a barra do "R/"): ~60° com a horizontal.
SLASH = math.atan2(129.99 * -1, 227.48 * -1)
SLASH_DX = 129.99 / 227.48  # deslocamento x por unidade de y subindo


# ------------------------------------------------------------------ leitura dos SVGs do logo
def _poly(d):
    subs, cur = [], []
    for cmd, x, y in re.findall(r"([MLZ])\s*(?:(-?[\d.]+),(-?[\d.]+))?", d):
        if cmd == "M":
            if cur:
                subs.append(cur)
            cur = [(float(x), float(y))]
        elif cmd == "L":
            cur.append((float(x), float(y)))
        elif cmd == "Z" and cur:
            subs.append(cur)
            cur = []
    if cur:
        subs.append(cur)
    return subs


def load_svg(name):
    src = open(os.path.join(LOGO, name), encoding="utf-8").read()
    vb = [float(v) for v in re.search(r'viewBox="([^"]+)"', src).group(1).split()]
    mask = re.search(r"<mask.*?</mask>", src, re.S)
    cut = _poly(re.search(r'<path d="([^"]+)"', mask.group(0)).group(1)) if mask else []
    body = src.replace(mask.group(0), "") if mask else src
    group = re.search(r"<g mask=[^>]*>(.*?)</g>", body, re.S)
    masked_src = group.group(1) if group else ""
    items = []
    for m in re.finditer(r"<path([^>]*)/>", body):
        attrs = m.group(1)
        d = re.search(r'\sd="([^"]+)"', attrs).group(1)
        fill = re.search(r'fill="([^"]+)"', attrs).group(1)
        items.append(
            {
                "subs": _poly(d),
                "evenodd": "evenodd" in attrs,
                "fill": fill,
                "masked": m.group(0) in masked_src,
            }
        )
    rect = re.search(r'<rect width="(\d+)" height="(\d+)" rx="(\d+)" fill="([^"]+)"', body)
    return {"vb": vb, "items": items, "cut": cut, "rect": rect}


def _hex(c):
    if c.startswith("url("):
        return None  # gradiente do ícone
    c = c.lstrip("#")
    return tuple(int(c[i : i + 2], 16) for i in (0, 2, 4))


def render_svg(name, width, mono=None, only_mark=False):
    """Desenha o SVG com `width` px de largura (RGBA). mono: pinta tudo de uma cor."""
    svg = load_svg(name)
    vx, vy, vw, vh = svg["vb"]
    s = width / vw
    h = int(round(vh * s))
    out = Image.new("RGBA", (width, h), (0, 0, 0, 0))
    tf = lambda pts: [((x - vx) * s, (y - vy) * s) for x, y in pts]
    cut = Image.new("L", (width, h), 0)
    for sub in svg["cut"]:
        ImageDraw.Draw(cut).polygon(tf(sub), fill=255)
    for it in svg["items"]:
        m = Image.new("L", (width, h), 0)
        for sub in it["subs"]:
            one = Image.new("L", (width, h), 0)
            ImageDraw.Draw(one).polygon(tf(sub), fill=255)
            m = ImageChops.logical_xor(m.convert("1"), one.convert("1")).convert("L") if it[
                "evenodd"
            ] else ImageChops.lighter(m, one)
        if it["masked"]:
            m = ImageChops.subtract(m, cut)
        col = _hex(it["fill"])
        if mono:
            layer = Image.new("RGBA", (width, h), mono)
        elif col is None:
            layer = gradient((width, h), RED, RED_DEEP, diagonal=True).convert("RGBA")
        else:
            layer = Image.new("RGBA", (width, h), col + (255,))
        a = ImageChops.multiply(layer.getchannel("A"), m)
        layer.putalpha(a)
        out = Image.alpha_composite(out, layer)
    return out


# ------------------------------------------------------------------ utilitários de desenho
def gradient(size, c1, c2, diagonal=False):
    """Degradê vertical (ou diagonal) de c1 para c2."""
    w, h = size
    ramp = Image.linear_gradient("L")  # 256x256, preto em cima
    if diagonal:
        ramp = ramp.rotate(45, resample=Image.BICUBIC, expand=True).crop((90, 90, 272, 272))
    t = ramp.resize((w, h), Image.BILINEAR)
    return Image.composite(Image.new("RGB", (w, h), c2), Image.new("RGB", (w, h), c1), t)


def radial(size, center, radius, color, alpha):
    w, h = size
    m = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(m)
    steps = 40
    for i in range(steps, 0, -1):
        r = radius * i / steps
        v = int(alpha * (1 - i / steps) ** 1.6)
        d.ellipse([center[0] - r, center[1] - r, center[0] + r, center[1] + r], fill=v)
    m = m.filter(ImageFilter.GaussianBlur(radius / 12))
    layer = Image.new("RGBA", (w, h), color + (0,))
    layer.putalpha(m)
    return layer


def stripes(size, spacing, alpha, fade=None):
    """Textura de listras finas no ângulo do corte do logo."""
    w, h = size
    m = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(m)
    off = h * SLASH_DX
    x = -off
    while x < w + off:
        d.line([(x, h), (x + off, 0)], fill=alpha, width=max(1, SS // 2))
        x += spacing
    if fade is not None:
        m = ImageChops.multiply(m, fade)
    layer = Image.new("RGBA", (w, h), (255, 255, 255, 0))
    layer.putalpha(m)
    return layer


def slash_beam(size, through, length, width, color, glow, core_alpha=255):
    """Barra diagonal (paralela ao corte do logo) passando por `through`, com brilho."""
    w, h = size
    cx, cy = through
    ux, uy = SLASH_DX / math.hypot(SLASH_DX, 1), -1 / math.hypot(SLASH_DX, 1)
    nx, ny = -uy, ux
    half = length / 2
    pts = [
        (cx - ux * half + nx * width / 2, cy - uy * half + ny * width / 2),
        (cx + ux * half + nx * width / 2, cy + uy * half + ny * width / 2),
        (cx + ux * half - nx * width / 2, cy + uy * half - ny * width / 2),
        (cx - ux * half - nx * width / 2, cy - uy * half - ny * width / 2),
    ]
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).polygon(pts, fill=core_alpha)
    # Some nas pontas.
    fade = Image.new("L", (w, h), 0)
    fd = ImageDraw.Draw(fade)
    for i in range(30, 0, -1):
        f = i / 30
        fd.ellipse(
            [cx - half * f, cy - half * f, cx + half * f, cy + half * f],
            fill=int(255 * min(1, (1 - f) * 2.2)),
        )
    m = ImageChops.multiply(m, fade.filter(ImageFilter.GaussianBlur(half / 10)))
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    if glow:
        g = Image.new("RGBA", (w, h), color + (0,))
        g.putalpha(m.filter(ImageFilter.GaussianBlur(glow)).point(lambda v: min(255, v * 2)))
        out = Image.alpha_composite(out, g)
    core = Image.new("RGBA", (w, h), color + (0,))
    core.putalpha(m)
    return Image.alpha_composite(out, core)


def paste(base, img, xy, alpha=1.0):
    if alpha < 1:
        img = img.copy()
        img.putalpha(img.getchannel("A").point(lambda v: int(v * alpha)))
    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    layer.paste(img, (int(xy[0]), int(xy[1])), img)
    return Image.alpha_composite(base, layer)


def font(size, weight="semibold"):
    return ImageFont.truetype(os.path.join(FONTS, f"poppins-{weight}.ttf"), size)


def tracked(base, text, xy, size, fill, spacing, weight="semibold", anchor="l"):
    """Texto com espaçamento largo entre letras (anchor: l, c ou r)."""
    f = font(size, weight)
    widths = [f.getlength(ch) for ch in text]
    total = sum(widths) + spacing * (len(text) - 1)
    x = xy[0] - (total / 2 if anchor == "c" else total if anchor == "r" else 0)
    d = ImageDraw.Draw(base)
    for ch, cw in zip(text, widths):
        d.text((x, xy[1]), ch, font=f, fill=fill)
        x += cw + spacing
    return total


def vignette(size, strength):
    w, h = size
    m = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(m)
    d.ellipse([-w * 0.35, -h * 0.2, w * 1.35, h * 1.2], fill=255)
    m = m.filter(ImageFilter.GaussianBlur(min(w, h) / 5))
    v = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    v.putalpha(ImageChops.invert(m).point(lambda a: int(a * strength)))
    return v


def finish(img, size):
    return img.convert("RGB").resize(size, Image.LANCZOS)


def save(img, name):
    path = os.path.join(OUT, name)
    img.convert("RGB").save(path, "BMP")
    if PREVIEW:
        stem = os.path.splitext(name)[0]
        img.save(os.path.join(PREVIEW, f"inst-{stem}.png"))
        z = 3 if img.width < 300 else 2
        img.resize((img.width * z, img.height * z), Image.NEAREST).save(
            os.path.join(PREVIEW, f"inst-{stem}-zoom.png")
        )
    print("ok", path, img.size)


# ------------------------------------------------------------------ peças
def hero_panel(w, h, chamfer_color=PAPER):
    """Painel vertical cinematográfico (barra lateral do NSIS e lado esquerdo do MSI)."""
    W, H = w * SS, h * SS
    base = gradient((W, H), (16, 14, 20), BG).convert("RGBA")
    # Luz carmim por trás do logo e no pé.
    base = Image.alpha_composite(base, radial((W, H), (W * 0.62, H * 0.36), W * 0.95, RED, 70))
    base = Image.alpha_composite(base, radial((W, H), (W * 0.1, H * 1.02), W * 0.9, RED_DEEP, 60))
    # Listras finas, mais fortes embaixo.
    fade = gradient((W, H), (0, 0, 0), (255, 255, 255)).convert("L").point(lambda v: v)
    base = Image.alpha_composite(base, stripes((W, H), 7 * SS, 22, fade))
    # "R" gigante fantasma, saindo pela direita.
    ghost = render_svg("rixs-symbol.svg", int(W * 1.45), mono=(255, 255, 255, 255))
    base = paste(base, ghost, (W * 0.12, H * 0.5), alpha=0.035)

    # Logo empilhado oficial.
    logo_w = int(W * 0.76)
    logo = render_svg("rixs-logo-stacked-dark.svg", logo_w)
    lx, ly = (W - logo_w) / 2, H * 0.11
    # O corte do "R" continua como um feixe que atravessa o painel.
    sx = lx + 214.9 / 336 * logo_w
    sy = ly + 183.6 / 460 * logo.height
    base = Image.alpha_composite(
        base, slash_beam((W, H), (sx, sy), H * 1.25, 1.3 * SS, RED, 9 * SS, core_alpha=150)
    )
    base = Image.alpha_composite(
        base,
        slash_beam((W, H), (sx + 15 * SS, sy + 10 * SS), H * 0.7, 0.6 * SS, RED, 0, core_alpha=70),
    )
    shadow = render_svg("rixs-logo-stacked-dark.svg", logo_w, mono=(0, 0, 0, 255))
    shadow.putalpha(shadow.getchannel("A").filter(ImageFilter.GaussianBlur(5 * SS)))
    base = paste(base, shadow, (lx, ly + 3 * SS), alpha=0.8)
    base = paste(base, logo, (lx, ly))

    # Assinatura: traço carmim + "ENTRA NA RIXA."
    ty = H - 44 * SS
    d = ImageDraw.Draw(base)
    bx = 14 * SS
    d.polygon(
        [(bx, ty + 4 * SS), (bx + 14 * SS, ty + 4 * SS), (bx + 12 * SS, ty + 6 * SS), (bx, ty + 6 * SS)],
        fill=RED,
    )
    tracked(base, "ENTRA NA RIXA.", (bx, ty + 10 * SS), int(8.6 * SS), WHITE, 2.1 * SS)
    tracked(base, "MINECRAFT 1.8.9 · PVP", (bx, ty + 22 * SS), int(6.2 * SS), MUTED, 1.6 * SS, "medium")

    base = Image.alpha_composite(base, vignette((W, H), 0.55))
    # Canto chanfrado (45°) embaixo à direita, com filete carmim.
    c = 26 * SS
    d = ImageDraw.Draw(base)
    d.polygon([(W, H - c), (W, H), (W - c, H)], fill=chamfer_color)
    d.line([(W - c - SS, H + SS), (W + SS, H - c - SS)], fill=RED, width=int(1.5 * SS))
    return base


def nsis_sidebar():
    return finish(hero_panel(164, 314), (164, 314))


def nsis_header():
    w, h = 150, 57
    W, H = w * SS, h * SS
    img = Image.new("RGBA", (W, H), PAPER + (255,))
    # Bloco escuro com a borda direita cortada no ângulo do logo.
    edge_b, edge_t = 112 * SS, 112 * SS + H * SLASH_DX
    dark = gradient((W, H), (20, 18, 25), BG).convert("RGBA")
    dark = Image.alpha_composite(dark, radial((W, H), (W * 0.15, H * 1.1), W * 0.5, RED, 55))
    dark = Image.alpha_composite(dark, stripes((W, H), 6 * SS, 14))
    m = Image.new("L", (W, H), 0)
    ImageDraw.Draw(m).polygon([(0, 0), (edge_t, 0), (edge_b, H), (0, H)], fill=255)
    img.paste(dark, (0, 0), m)
    d = ImageDraw.Draw(img)
    d.line([(edge_b + 3 * SS, H), (edge_t + 3 * SS, 0)], fill=RED, width=int(2.2 * SS))
    d.line([(edge_b + 9 * SS, H), (edge_t + 9 * SS, 0)], fill=RED + (90,), width=int(0.8 * SS))
    logo = render_svg("rixs-logo-horizontal-dark.svg", int(98 * SS))
    img = paste(img, logo, (7 * SS, (H - logo.height) / 2))
    return finish(img, (w, h))


def wix_banner():
    w, h = 493, 58
    W, H = w * SS, h * SS
    img = Image.new("RGBA", (W, H), PAPER + (255,))
    # Listras bem leves no branco, só perto do bloco escuro.
    fade = Image.new("L", (W, H), 0)
    fd = ImageDraw.Draw(fade)
    for i in range(60):
        x0 = W * (0.45 + 0.35 * i / 60)
        fd.rectangle([x0, 0, W, H], fill=int(255 * i / 60))
    st = stripes((W, H), 6 * SS, 26, fade)
    st = Image.composite(
        Image.new("RGBA", (W, H), (20, 21, 26, 255)), Image.new("RGBA", (W, H), (0, 0, 0, 0)), st.getchannel("A")
    )
    img = Image.alpha_composite(img, st)
    edge_b = 372 * SS
    edge_t = edge_b + H * SLASH_DX
    dark = gradient((W, H), (20, 18, 25), BG).convert("RGBA")
    dark = Image.alpha_composite(dark, radial((W, H), (W * 0.98, H * 0.5), W * 0.2, RED, 60))
    m = Image.new("L", (W, H), 0)
    ImageDraw.Draw(m).polygon([(edge_b, H), (edge_t, 0), (W, 0), (W, H)], fill=255)
    img.paste(dark, (0, 0), m)
    d = ImageDraw.Draw(img)
    d.line([(edge_b - 4 * SS, H), (edge_t - 4 * SS, 0)], fill=RED, width=int(2.4 * SS))
    logo = render_svg("rixs-logo-horizontal-dark.svg", int(104 * SS))
    img = paste(img, logo, (W - logo.width - 8 * SS, (H - logo.height) / 2))
    return finish(img, (w, h))


def wix_dialog():
    w, h = 493, 312
    W, H = w * SS, h * SS
    img = Image.new("RGBA", (W, H), PAPER + (255,))
    # "R/" fantasma bem claro no canto de baixo à direita da área de texto.
    ghost = render_svg("rixs-symbol.svg", int(H * 0.95), mono=(14, 15, 20, 255))
    img = paste(img, ghost, (W - ghost.width * 0.78, H - ghost.height * 0.72), alpha=0.04)
    panel = hero_panel(164, 312)
    img.paste(panel, (0, 0))
    d = ImageDraw.Draw(img)
    # Filete fino do corte acompanhando a borda do painel.
    d.line([(164 * SS + 2 * SS, 0), (164 * SS + 2 * SS, H - 30 * SS)], fill=RED + (255,), width=SS)
    return finish(img, (w, h))


# ------------------------------------------------------------------ maquetes para conferir
def mock_pages(side, head, banner, dialog):
    f_title = font(15, "semibold")
    f_body = font(11, "medium")
    # NSIS: página de boas-vindas (497x314) e página interna com cabeçalho.
    page = Image.new("RGB", (497, 360), (240, 240, 240))
    page.paste(side, (0, 0))
    pd = ImageDraw.Draw(page)
    pd.rectangle([164, 0, 497, 314], fill=(255, 255, 255))
    pd.text((176, 14), "Bem-vindo ao instalador\ndo Rixs Launcher", font=f_title, fill=(0, 0, 0))
    pd.text((176, 70), "Este assistente vai guiar a\ninstalação do Rixs Launcher.", font=f_body, fill=(0, 0, 0))
    pd.line([(0, 314), (497, 314)], fill=(160, 160, 160))
    pd.rectangle([330, 326, 405, 349], outline=(120, 120, 120), fill=(225, 225, 225))
    pd.rectangle([412, 326, 487, 349], outline=(120, 120, 120), fill=(225, 225, 225))
    page.save(os.path.join(PREVIEW, "inst-mock-nsis-welcome.png"))
    inner = Image.new("RGB", (497, 200), (240, 240, 240))
    ImageDraw.Draw(inner).rectangle([0, 0, 497, 57], fill=(255, 255, 255))
    inner.paste(head, (0, 0))
    ImageDraw.Draw(inner).text((160, 10), "Escolher local", font=font(12, "semibold"), fill=(0, 0, 0))
    ImageDraw.Draw(inner).text((168, 30), "Onde instalar o Rixs Launcher.", font=f_body, fill=(0, 0, 0))
    ImageDraw.Draw(inner).line([(0, 57), (497, 57)], fill=(160, 160, 160))
    inner.save(os.path.join(PREVIEW, "inst-mock-nsis-page.png"))
    msi = Image.new("RGB", (493, 312 + 58 + 40), (240, 240, 240))
    msi.paste(dialog, (0, 0))
    md = ImageDraw.Draw(msi)
    md.text((180, 26), "Bem-vindo ao assistente de\ninstalação do Rixs Launcher", font=f_title, fill=(0, 0, 0))
    msi.paste(banner, (0, 352))
    md.text((15, 357), "Pasta de destino", font=font(11, "semibold"), fill=(0, 0, 0))
    md.text((25, 374), "Clique em Avançar para instalar.", font=f_body, fill=(0, 0, 0))
    msi.save(os.path.join(PREVIEW, "inst-mock-msi.png"))


side, head, banner, dialog = nsis_sidebar(), nsis_header(), wix_banner(), wix_dialog()
save(side, "nsis-sidebar.bmp")
save(head, "nsis-header.bmp")
save(banner, "wix-banner.bmp")
save(dialog, "wix-dialog.bmp")
if PREVIEW:
    mock_pages(side, head, banner, dialog)
