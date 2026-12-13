#!/usr/bin/env python3
"""Draws what the LED screens show while an act plays: a four-frame "camera" picture with the real character of models/acts.

Usage (numpy, so on the host): tools/rt sh 'python3 tools/make_act_art.py'
Writes plugins/nibiru-events/plugin/src/main/resources/screens/acts/<act>.png: four frames of 288 x 160, stacked. The IMAG screens
are 9 x 5 blocks = 1152 x 640 pixels, so one pixel here is exactly four on the screen.
"""
import math
import pathlib
import re
import sys

from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from bbkit import load, ramp  # noqa: E402

OUT = ROOT / "plugins/nibiru-events/plugin/src/main/resources/screens/acts"
FONT = {c: bits for c, bits in re.findall(r"def\('(\\?.)', \"([.#]{35})\"\)", (ROOT / "plugins/nibiru-events/plugin/src/main/java/ro/nibiru/events/screen/PixelFont.java").read_text())}
W, H, FRAMES = 288, 160, 4

# act: (model, lines of the name, background, main colour, second colour, pattern, frames: (animation, seconds))
ACTS = {
    "wiz-cafealifa": ("act_wiz_cafealifa", ["WIZ", "CAFEALIFA"], "#1f5c58", "#ffcf8a", "#e0703a", "sun", [("sing", 0), ("sing", 1), ("dance", 1.5), ("sing", 3)]),
    "playboi-carti": ("act_playboi_carti", ["PLAYBOI", "CARTOANE"], "#2b2438", "#f5f1ea", "#a6404e", "board", [("sing", .25), ("dance", .5), ("sing", 2.25), ("dance", 1.5)]),
    "tigaia": ("act_tigaia", ["TIGAIA"], "#7a2f2a", "#ffcf5a", "#ff8a3d", "flames", [("dance", 0), ("dance", .6), ("sing", 1), ("dance", 2.6)]),
    "don-tolanit": ("act_don_tolanit", ["DON", "TOLANIT"], "#2a2160", "#ffcf8a", "#ff8a3d", "moon", [("dance", 0), ("dance", 1), ("dance", 2), ("dance", 3)]),
    "lil-auzi": ("act_lil_auzi", ["LIL AUZI?"], "#123f3a", "#43e0ff", "#ff5fb0", "bars", [("dance", .5), ("dance", 1.5), ("dance", 2.5), ("dance", 3)]),
    "asap-imediat": ("act_asap_imediat", ["A$AP", "IMEDIAT"], "#293052", "#ff9a5c", "#f5f1ea", "clock", [("dance", .5), ("sing", 1), ("dance", 2.5), ("sing", 3)]),
    "50-de-bani": ("act_50_de_bani", ["50 DE", "BANI"], "#3a1a5c", "#ffd45c", "#c97f12", "coins", [("sing", 0), ("dance", .5), ("sing", 2), ("dance", 1.5)]),
    "bad-bunica": ("act_bad_bunica", ["BAD", "BUNICA"], "#8a2f5c", "#ffcf5a", "#7fb04a", "flowers", [("dance", 0), ("dance", 1), ("sing", 1), ("dance", 3)]),
    "gazda": ("act_gazda", ["NEBUNIRU"], "#4a1a6e", "#ff5fb0", "#43e0ff", "bars", [("talk", 0), ("talk", 1), ("wave", .5), ("talk", 3.5)]),
}


def text(d, x, y, line, size, color, shadow):
    for dx, dy, c in ((size, size, shadow), (0, 0, color)):
        for i, ch in enumerate(line):
            for k, bit in enumerate(FONT[ch]):
                if bit == "#":
                    px, py = x + dx + (i * 6 + k % 5) * size, y + dy + k // 5 * size
                    d.rectangle((px, py, px + size - 1, py + size - 1), fill=c)


def pattern(d, kind, f, tone, main, second):
    """A large flat drawing behind the artist. f counts frames, so it moves a little; nothing here flashes."""
    if kind == "sun":
        for i, r in enumerate((70, 56, 42)):
            d.ellipse((205 - r, 70 - r, 205 + r, 70 + r), fill=(tone[1], second, main)[i])
        for y in range(104, 160, 14):
            for x in range(-32 + (f * 8 + y) % 32, W, 32):
                d.rectangle((x, y, x + 18, y + 3), fill=tone[3])
    elif kind == "board":
        for y in range(0, H, 20):
            for x in range(0, W, 20):
                if (x // 20 + y // 20 + f) % 2:
                    d.rectangle((x, y, x + 19, y + 19), fill=tone[1])
    elif kind == "flames":
        for x in range(0, W, 24):
            h = 26 + 18 * ((x // 24 + f) % 3)
            d.polygon([(x, H), (x + 12, H - h), (x + 24, H)], fill=second)
            d.polygon([(x + 6, H), (x + 12, H - h // 2), (x + 18, H)], fill=main)
    elif kind == "moon":
        d.ellipse((150, 8, 270, 128), fill=tone[3])
        d.ellipse((126, -2, 238, 110), fill=tone[2])
        for i in range(14):
            x, y = (i * 83) % W, (i * 47) % 90
            s = 2 if (i + f) % 4 else 4
            d.rectangle((x, y, x + s, y + s), fill=main)
    elif kind == "bars":
        for i, x in enumerate(range(4, W, 16)):
            h = 20 + 22 * ((i * 5 + f * 3) % 5)
            d.rectangle((x, H - h, x + 10, H), fill=tone[3] if i % 3 else second)
    elif kind == "clock":
        d.ellipse((140, 6, 284, 150), fill=tone[3])
        d.ellipse((150, 16, 274, 140), fill=tone[1])
        for i in range(12):
            a = i * 30
            x, y = 212 + 54 * math.sin(math.radians(a)), 78 - 54 * math.cos(math.radians(a))
            d.rectangle((x - 2, y - 2, x + 2, y + 2), fill=main)
    elif kind == "coins":
        for i in range(16):
            x, y = (i * 67 + 11) % W, (i * 41 + f * 12) % (H + 20) - 10
            d.ellipse((x, y, x + 15, y + 15), fill=second)
            d.ellipse((x + 2, y + 2, x + 13, y + 13), fill=main)
            d.rectangle((x + 6, y + 5, x + 8, y + 10), fill=second)
    elif kind == "flowers":
        for i in range(15):
            x, y = (i * 61 + 8) % W, (i * 37 + 10 + f * 3) % H
            c = (main, second, "#ff5fb0")[i % 3]
            for dx, dy in ((0, -6), (6, 0), (0, 6), (-6, 0)):
                d.rectangle((x + dx - 3, y + dy - 3, x + dx + 2, y + dy + 2), fill=c)
            d.rectangle((x - 3, y - 3, x + 2, y + 2), fill=tone[0])


def portrait(model, anim, time, path):
    """The character from the waist up, cut out on a transparent ground."""
    model.render(path, yaw=22, pitch=6, size=200, anim=anim, time=time, player=False, background="#00ff00", camera=(6.4, 0, 25))
    im = Image.open(path).convert("RGB")
    out = Image.new("RGBA", im.size)
    px, cut = im.load(), out.load()
    for y in range(im.height):
        for x in range(im.width):
            if px[x, y] != (0, 255, 0):
                cut[x, y] = px[x, y] + (255,)
    path.unlink()
    return out


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for act, (name, lines, ground, main_color, second, kind, poses) in ACTS.items():
        model, tone = load(ROOT / f"models/acts/{name}.bbmodel"), ramp(ground)
        sheet = Image.new("RGB", (W, H * FRAMES))
        for f, (anim, t) in enumerate(poses):
            im = Image.new("RGB", (W, H), tone[2])
            d = ImageDraw.Draw(im)
            pattern(d, kind, f, tone, main_color, second)
            who = portrait(model, anim, t, OUT / "_tmp.png")
            im.paste(who, (112, -22), who)
            size = min(5, (165 if len(lines) > 1 else 190) // (max(map(len, lines)) * 6))
            y = H - 14 - len(lines) * (size * 8 + 3)
            for line in lines:
                text(d, 10, y, line, size, main_color, tone[0])
                y += size * 8 + 3
            d.rectangle((0, 0, W - 1, 3), fill=second)
            d.rectangle((0, H - 4, W - 1, H - 1), fill=second)
            sheet.paste(im, (0, f * H))
        sheet.quantize(64, dither=Image.Dither.NONE).save(OUT / f"{act}.png", optimize=True)
        print(act, (OUT / f"{act}.png").stat().st_size)


if __name__ == "__main__":
    main()
