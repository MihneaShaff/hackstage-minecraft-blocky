#!/usr/bin/env python3
"""Generate the parody-logo pixel murals (1 px = 1 block) used by NibiruCore's site generator.

Output: plugins/nibiru-core/plugin/src/main/resources/murals/*.png. Every opaque pixel uses one exact colour
from PALETTE so Java can map it 1:1 to a block (Mural.java keeps the same table).

  nebuniru.png  - "NEBUNIRU" (nebun = crazy): bouncing geometric wordmark + a planet mascot in sunglasses
  plaja.png     - "PLAJĂ, TE ROG!": white brush letters with navy shadow on a watermelon-slice triangle
  mascot.png    - the planet mascot alone (selfie wall)

Run: python3 tools/make_murals.py   (needs Pillow; uses macOS system fonts)
"""
import math
import os
import random

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "plugins/nibiru-core/plugin/src/main/resources/murals")
SS = 8  # supersampling factor for smooth shapes before snapping to blocks

PALETTE = {  # name -> (block, rgb); rgb roughly the block's average texture colour
    "white": ("white_concrete", (207, 213, 214)),
    "black": ("black_concrete", (8, 10, 15)),
    "navy": ("blue_terracotta", (74, 59, 91)),
    "magenta": ("magenta_concrete", (169, 48, 159)),
    "pink": ("pink_concrete", (214, 101, 143)),
    "purple": ("purple_concrete", (100, 32, 156)),
    "lime": ("lime_concrete", (94, 168, 24)),
    "green": ("green_concrete", (73, 91, 36)),
    "pale": ("lime_terracotta", (103, 117, 53)),
    "melon": ("red_concrete", (142, 33, 33)),
    "flesh": ("pink_terracotta", (161, 78, 78)),
    "yellow": ("yellow_concrete", (241, 175, 21)),
    "orange": ("orange_concrete", (224, 97, 1)),
    "cyan": ("light_blue_concrete", (36, 137, 199)),
    "gray": ("gray_concrete", (54, 57, 61)),
}
FUTURA = "/System/Library/Fonts/Supplemental/Futura.ttc"
IMPACT = "/System/Library/Fonts/Supplemental/Impact.ttf"


def col(name):
    return PALETTE[name][1] + (255,)


class Layered:
    """Paint shapes at SS× resolution into named masks, then snap to 1 px = 1 block (last layer wins)."""

    def __init__(self, w, h):
        self.w, self.h = w, h
        self.layers = []  # (colour name, mask image L)

    def layer(self, name):
        m = Image.new("L", (self.w * SS, self.h * SS), 0)
        self.layers.append((name, m))
        return ImageDraw.Draw(m)

    def paste_mask(self, name, mask):
        self.layers.append((name, mask))

    def render(self, threshold=0.5):
        out = Image.new("RGBA", (self.w, self.h), (0, 0, 0, 0))
        px = out.load()
        for name, m in self.layers:
            small = m.resize((self.w, self.h), Image.BOX).load()
            for y in range(self.h):
                for x in range(self.w):
                    if small[x, y] >= threshold * 255:
                        px[x, y] = col(name)
        return out


def S(*v):
    return [int(round(a * SS)) for a in v]


def text_mask(w, h, txt, font_path, size, index=0, x=0, y=0, angle=0.0, stroke=0):
    """Text drawn at SS× into its own canvas, optionally rotated about its centre."""
    font = ImageFont.truetype(font_path, size * SS, index=index)
    m = Image.new("L", (w * SS, h * SS), 0)
    tile = Image.new("L", (w * SS, h * SS), 0)
    d = ImageDraw.Draw(tile)
    d.text((x * SS, y * SS), txt, font=font, fill=255, stroke_width=stroke * SS, stroke_fill=255)
    if angle:
        bb = tile.getbbox() or (0, 0, 1, 1)
        cx, cy = (bb[0] + bb[2]) / 2, (bb[1] + bb[3]) / 2
        tile = tile.rotate(angle, resample=Image.BICUBIC, center=(cx, cy))
    m.paste(255, (0, 0), tile)
    return m


def shift(mask, dx, dy):
    out = Image.new("L", mask.size, 0)
    out.paste(mask, (dx * SS, dy * SS))
    return out


def roughen(mask, seed, amount=0.9):
    """Brush look: nibble random bites out of the edges (deterministic)."""
    rnd = random.Random(seed)
    d = ImageDraw.Draw(mask)
    bb = mask.getbbox()
    if not bb:
        return mask
    for _ in range(int((bb[2] - bb[0]) * (bb[3] - bb[1]) / (SS * SS) * amount * 0.25)):
        x, y = rnd.randint(bb[0], bb[2]), rnd.randint(bb[1], bb[3])
        r = rnd.randint(SS // 3, SS)
        d.ellipse([x - r, y - r, x + r, y + r], fill=0)
    return mask


def mascot(L, cx, cy, r):
    """Planet mascot: magenta ball, pink band, yellow ring, sunglasses, huge grin."""
    ring_back = L.layer("yellow")
    ring_back.ellipse(S(cx - r * 1.75, cy - r * 0.42, cx + r * 1.75, cy + r * 0.42), outline=255, width=int(r * 0.22 * SS))
    body = L.layer("magenta")
    body.ellipse(S(cx - r, cy - r, cx + r, cy + r), fill=255)
    band = L.layer("pink")
    band.pieslice(S(cx - r, cy - r, cx + r, cy + r), 200, 340, fill=255)
    hole = L.layer("magenta")
    hole.ellipse(S(cx - r * 0.86, cy - r * 0.9, cx + r * 0.86, cy + r * 0.86), fill=255)
    # Front half of the ring crosses the lower body.
    front = L.layer("yellow")
    front.arc(S(cx - r * 1.75, cy - r * 0.42, cx + r * 1.75, cy + r * 0.42), 15, 165, fill=255, width=int(r * 0.22 * SS))
    # Sunglasses.
    g = L.layer("black")
    gw, gh, gy = r * 0.58, r * 0.4, cy - r * 0.38
    g.rounded_rectangle(S(cx - r * 0.72, gy, cx - r * 0.72 + gw, gy + gh), radius=int(r * 0.15 * SS), fill=255)
    g.rounded_rectangle(S(cx + r * 0.72 - gw, gy, cx + r * 0.72, gy + gh), radius=int(r * 0.15 * SS), fill=255)
    g.rectangle(S(cx - r * 0.2, gy + gh * 0.2, cx + r * 0.2, gy + gh * 0.45), fill=255)
    g.line(S(cx - r * 0.72, gy + gh * 0.3, cx - r * 0.98, gy + gh * 0.1), fill=255, width=int(r * 0.1 * SS))
    g.line(S(cx + r * 0.72, gy + gh * 0.3, cx + r * 0.98, gy + gh * 0.1), fill=255, width=int(r * 0.1 * SS))
    glint = L.layer("white")
    glint.rectangle(S(cx - r * 0.62, gy + gh * 0.15, cx - r * 0.48, gy + gh * 0.4), fill=255)
    glint.rectangle(S(cx + r * 0.2, gy + gh * 0.15, cx + r * 0.34, gy + gh * 0.4), fill=255)
    # Grin: black mouth, white teeth, pink tongue.
    m = L.layer("black")
    m.chord(S(cx - r * 0.6, cy - r * 0.15, cx + r * 0.6, cy + r * 0.62), 0, 180, fill=255)
    t = L.layer("white")
    t.rectangle(S(cx - r * 0.5, cy + r * 0.22, cx + r * 0.5, cy + r * 0.3), fill=255)
    tg = L.layer("pink")
    tg.ellipse(S(cx - r * 0.18, cy + r * 0.38, cx + r * 0.22, cy + r * 0.6), fill=255)


def nebuniru():
    font = ImageFont.truetype(FUTURA, 24, index=2)
    W, H = int(46 + sum(font.getlength(c) + 1 for c in "NEBUNIRU") + 8), 46
    L = Layered(W, H)
    panel = L.layer("lime")
    panel.rounded_rectangle(S(0, 4, W - 1, H - 1), radius=8 * SS, fill=255)
    inner = L.layer("white")
    inner.rounded_rectangle(S(2, 6, W - 3, H - 3), radius=6 * SS, fill=255)
    mascot(L, 22, 24, 14)
    # Bouncing, wobbling geometric letters.
    x = 44
    for i, ch in enumerate("NEBUNIRU"):
        dy = [2, -1, 3, 0, 2, -2, 1, -1][i]
        ang = [-6, 5, -3, 7, -5, 4, -7, 6][i]
        m = text_mask(W, H, ch, FUTURA, 24, index=2, x=x, y=7 + dy, angle=ang)
        L.paste_mask("black", m)
        x += font.getlength(ch) + 1
    # A magenta drip off the last U, for the "melting from the heat" joke.
    d = L.layer("magenta")
    d.rounded_rectangle(S(x - 12, 28, x - 10, 37), radius=SS, fill=255)
    d.ellipse(S(x - 12.8, 35.5, x - 9.2, 39.5), fill=255)
    return L.render(), x


def plaja(k=0.7):
    """k scales the whole logo (1.0 = 104 x 88 blocks)."""
    W, H = int(round(104 * k)), int(round(88 * k))
    L = Layered(W, H)
    tri = lambda i: [(S(i * 1.15)[0], S(i * 0.7)[0]), (S(W - i * 1.15)[0], S(i * 0.7)[0]), (S(W / 2)[0], S(H - i * 1.25)[0])]
    for inset, c in [(0, "green"), (2.6 * k + 0.4, "lime"), (4.4 * k + 0.6, "pale"), (5.6 * k + 0.8, "melon")]:
        L.layer(c).polygon(tri(inset), fill=255)
    seeds = L.layer("black")
    for sx, sy in [(18, 10), (86, 10), (50, 62), (36, 56), (66, 56), (52, 74), (26, 50), (78, 48), (44, 66), (60, 68)]:
        seeds.ellipse(S(sx * k - 0.8, sy * k - 1.2, sx * k + 0.8, sy * k + 1.2), fill=255)
    # White brush letters with a navy drop shadow and black outline, slightly tilted like the original.
    size = int(round(24 * k))
    font = ImageFont.truetype(IMPACT, size)
    for txt, y, ang in [("PLAJA,", 4 * k, -3), ("TE ROG!", 30 * k, -3)]:
        x = (W - font.getlength(txt)) / 2 - 1
        m = text_mask(W, H, txt, IMPACT, size, x=x, y=y, angle=ang)
        L.paste_mask("navy", shift(m, 1 if k < 0.85 else 2, 1 if k < 0.85 else 2))
        L.paste_mask("black", text_mask(W, H, txt, IMPACT, size, x=x, y=y, angle=ang, stroke=1))
        L.paste_mask("white", m)
    return L.render(threshold=0.55)


def mascot_only():
    L = Layered(32, 24)
    mascot(L, 16, 12, 9.5)
    return L.render()


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    neb, end = nebuniru()
    neb.save(os.path.join(OUT, "nebuniru.png"))
    plaja().save(os.path.join(OUT, "plaja.png"))
    mascot_only().save(os.path.join(OUT, "mascot.png"))
    for n in ("nebuniru", "plaja", "mascot"):
        im = Image.open(os.path.join(OUT, n + ".png"))
        print(n, im.size, "text ends at x=%.0f" % end if n == "nebuniru" else "")
