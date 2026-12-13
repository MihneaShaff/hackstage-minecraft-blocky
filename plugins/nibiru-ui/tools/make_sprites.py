#!/usr/bin/env python3
"""Our own 3D models as pixel-art sprites for the menus: art/sprites/*.png.

    python3 plugins/nibiru-ui/tools/make_sprites.py [name ...]     (needs Pillow and numpy)

Run it after a model in models/ changed, then make_ui_pack.py. The sprites are committed, so the pack builds without numpy.
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

REPO = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(REPO / "tools"))
from bbkit import load

OUT = Path(__file__).resolve().parent.parent / "art/sprites"
OVER = 5                                   # each sprite pixel is the middle colour of OVER x OVER rendered ones
KEY = (0, 255, 0)


def cut(image, size):
    """Shrinks without blending colours, so edges stay hard."""
    px, out = image.load(), Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            seen = [px[x * OVER + i, y * OVER + j] for i in range(OVER) for j in range(OVER)]
            seen = [c for c in seen if c != KEY]
            if len(seen) * 2 > OVER * OVER:
                seen.sort(key=lambda c: c[0] * 3 + c[1] * 6 + c[2])
                out.putpixel((x, y), seen[len(seen) // 2] + (255,))
    return out


def outline(im, color=(18, 8, 31, 255)):
    """One dark pixel around the shape: keeps it readable on every background."""
    big = Image.new("RGBA", (im.width + 2, im.height + 2))
    big.paste(im, (1, 1))
    src, out = big.load(), big.copy()
    for y in range(big.height):
        for x in range(big.width):
            if src[x, y][3] == 0 and any(0 <= x + a < big.width and 0 <= y + b < big.height and src[x + a, y + b][3]
                                         for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.putpixel((x, y), color)
    return out


CAMERA = []                                # shared by the frames of the turning wheel


def sprite(model, size, yaw, pitch, anim=None, time=0, only=None, spin=0, edge=True):
    m = load(REPO / "models" / f"{model}.bbmodel")
    if only:
        def find(bones):
            for b in bones:
                if b.name == only: return b
                hit = find(b.children)
                if hit: return hit
        m.roots = [find(m.roots)]
    if spin:
        for b in m.bones.values():
            if b.name == "fw_wheel": b.rotation = (0, 0, spin)
            if b.name.startswith("fw_car_"): b.rotation = (0, 0, -spin)
    tmp = OUT / "tmp.png"
    camera = m.render(tmp, yaw=yaw, pitch=pitch, size=size * OVER, player=False, background="#00ff00", anim=anim, time=time,
                      camera=CAMERA[0] if spin else None)
    if not edge: CAMERA[:] = [camera]
    im = cut(Image.open(tmp).convert("RGB"), size)
    tmp.unlink()
    im = im.crop(im.getbbox() if edge else (6, 4, size - 6, size - 4))
    return outline(im) if edge else im


LETTERS = {"S": "01111 10000 01110 00001 11110", "T": "11111 00100 00100 00100 00100", "A": "01110 10001 11111 10001 10001", "I": "111 010 010 010 111",
           "U": "10001 10001 10001 10001 01110", "N": "10001 11001 10101 10011 10001", "E": "11111 10000 11110 10000 11111"}


def gate_sign(im):
    """The strip under the name still has the old slogan on the model; here it says what the place is."""
    d = ImageDraw.Draw(im)
    for x in range(60, 151):                                        # the strip leans: 1 px down every 24
        top = 92 + (x - 60) // 24
        d.line((x, top, x, top + 9), fill=(26, 14, 48, 255))
    x = 78
    for c in "STATIUNE":
        rows = LETTERS[c].split()
        for j, row in enumerate(rows):
            for i, v in enumerate(row):
                if v == "1": im.putpixel((x + i, 95 + (x - 60) // 24 + j), (255, 226, 122, 255))
        x += len(rows[0]) + 2
    return im


SPRITES = {f"wheel{i}": ("ferris_wheel/ferris_wheel", 176, 10, 2, dict(spin=4.5 * i, edge=False)) for i in range(4)}
SPRITES |= {
    "gate": ("entrance/nebuniru_entrance", 236, -14, 5, {}), "planet": ("entrance/nebuniru_entrance", 104, -18, 8, dict(only="ne_planet")),
    "palm": ("vegetation/veg_palm_tall", 150, 20, 4, {}), "palmlights": ("vegetation/veg_palm_festival", 120, 200, 4, {}),
    "mole": ("whack/whack_mole_gold", 84, 30, 18, {}), "cabinet": ("whack/whack_cabinet", 92, 30, 26, {}),
    "nebun": ("vegetation/veg_nebun", 76, 25, 14, {}), "bloom": ("vegetation/veg_orbit_bloom", 76, 25, 14, {}),
    "stall": ("furniture/fur_stall", 92, 28, 18, {}), "dj": ("furniture/fur_dj", 92, 28, 18, {}),
    "speakers": ("furniture/fur_speakers", 84, 28, 14, {}), "parasol": ("furniture/fur_parasol", 84, 28, 14, {}),
    "flamingo": ("furniture/fur_flamingo", 84, 28, 18, {}), "arrows": ("furniture/fur_arrows", 84, 20, 8, {}),
    "lounger": ("furniture/fur_lounger", 84, 30, 22, {}), "bar": ("furniture/fur_bar_table", 70, 28, 16, {}),
    "sofa": ("furniture/fur_sofa", 84, 28, 20, {}), "lifeguard": ("furniture/fur_lifeguard", 88, 28, 12, {}),
    "wheel_s": ("ferris_wheel/ferris_wheel", 112, 24, 4, {}), "gate_s": ("entrance/nebuniru_entrance", 118, -20, 6, {}),
    # small ones for the cards of the main menu
    "card_games": ("whack/whack_cabinet", 46, 30, 26, {}), "card_food": ("furniture/fur_stall", 46, 28, 18, {}),
    "card_programme": ("furniture/fur_dj", 46, 28, 18, {}), "card_tour": ("ferris_wheel/ferris_wheel", 48, 16, 3, {}),
}

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or SPRITES:          # wheel0 before wheel1-3
        model, size, yaw, pitch, more = SPRITES[name]
        if not (REPO / "models" / f"{model}.bbmodel").exists():
            print("skipped, no model:", name)
            continue
        im = sprite(model, size, yaw, pitch, **more)
        if name == "gate": gate_sign(im)
        im.save(OUT / f"{name}.png")
        print(name, im.size)
