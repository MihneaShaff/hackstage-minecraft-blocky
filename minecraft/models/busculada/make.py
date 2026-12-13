"""What the bumper car arena needs besides the cars: floaties, a camera, three power-ups, the oil slick. Run from the repository root.

One bone per model, named like the model, front to the north: NibiruEvents shows each one on a single item display."""
from pathlib import Path
import sys

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "tools"))
from bbkit import Model, ramp

PINK, MAGENTA, ORANGE, GOLD, CYAN, WHITE = "#ff5fb0", "#e03ac8", "#ff8a3d", "#f5b014", "#43e0ff", "#f5f1ea"
INK, RED, STEEL, PURPLE = "#3a2a5c", "#e8473f", "#8d93a6", "#8a3ffc"


def model(name):
    m = Model("busc_" + name)
    b = m.bone(m.name)
    m.animation("idle", 2).rotate(b, {0: (0, 0, 0), 2: (0, 0, 0)})
    m.paint("ink", "painted", INK)
    return m, b


def ring(b, front, side, light=0):
    """A swimming ring around a player with the arms down. The origin is the waist."""
    for s in (-1, 1):
        b.cube((-10, -3, 5 if s > 0 else -11), (10, 3, 11 if s > 0 else -5), front, light=light)
        b.cube((9 if s > 0 else -15, -3, -6), (15 if s > 0 else -9, 3, 6), side, light=light)
        for t in (-1, 1):   # rounded corners
            b.cube((s * 11 - 4.5, -2.8, t * 7.2 - 3), (s * 11 + 4.5, 2.8, t * 7.2 + 3), side, rotation=(0, s * t * 45, 0), light=light)


def eyes(b, x, y, z):
    for s in (-1, 1):
        b.cube((s * x - .5, y, z - .5), (s * x + .5, y + 2, z + .5), "ink")


def duck():
    m, b = model("floatie_duck")
    m.paint("body", "painted", "#ffd21f")
    m.paint("beak", "painted", ORANGE)
    ring(b, "body", "body")
    b.cube((-4, 2, -15), (4, 11, -7), "body")
    b.cube((-3, 5, -18), (3, 7, -15), "beak")
    b.cube((-2, 11, -13), (2, 13, -10), "body", rotation=(22.5, 0, 0))
    b.cube((-3, 2, 9), (3, 7, 13), "body", rotation=(-22.5, 0, 0))
    eyes(b, 4, 8, -12)
    return m


def flamingo():
    m, b = model("floatie_flamingo")
    m.paint("body", "painted", PINK)
    m.paint("light", "painted", "#ffc2dd")
    ring(b, "body", "light")
    b.cube((-2, 1, -13), (2, 15, -9), "body")
    b.cube((-3, 13, -17), (3, 18, -9), "body")
    b.cube((-2, 12, -20), (2, 16, -17), "light")
    b.cube((-2, 10, -20.5), (2, 13, -18.5), "ink")
    b.cube((-2, 2, 9), (2, 8, 14), "light", rotation=(-22.5, 0, 0))
    eyes(b, 3, 15, -14)
    return m


def buoy():
    m, b = model("floatie_colac")
    m.stripes("stripe", "painted", [RED, WHITE], 5)
    m.paint("rope", "fabric", GOLD)
    ring(b, "stripe", "stripe")
    for s in (-1, 1):
        b.cube((-3, -3.5, s * 8 - 3.5), (3, 3.5, s * 8 + 3.5), "rope")
    return m


def star():
    m, b = model("floatie_aur")
    m.paint("gold", "metal", GOLD)
    m.paint("shine", "neon", "#ffe36b")
    ring(b, "gold", "gold", 15)
    b.cube((-5, 3, -11), (5, 13, -8), "shine", light=15)
    b.cube((-5, 3, -11.3), (5, 13, -7.7), "gold", rotation=(0, 0, 45), light=15)
    b.cube((-2, 6, -12.5), (2, 10, -11), "ink")
    return m


def camera():
    """Hangs on the chest of a tourist. The origin is the middle of the neck, at the shoulders."""
    m, b = model("camera")
    m.paint("body", "painted", "#3f8fd0")
    m.paint("strap", "fabric", ORANGE)
    m.paint("metal", "metal", STEEL)
    m.paint("flash", "neon", "#fff6c8")
    for s in (-1, 1):
        b.cube((s * 3 - .5, -7, -3.5), (s * 3 + .5, 1, -2.5), "strap", rotation=(0, 0, s * -15))
        b.cube((s * 3 - .5, 0, -3), (s * 3 + .5, 1, 3), "strap")
    b.cube((-5, -13, -7), (5, -6, -3), "body")
    b.cube((-5.2, -8, -7.2), (5.2, -6.8, -2.8), "metal")
    b.cube((-2.5, -12.5, -10), (2.5, -7.5, -7), "metal")
    b.cube((-1.5, -11.5, -10.6), (1.5, -8.5, -9.4), "ink")
    b.cube((2, -6, -6.5), (5, -4, -3.5), "flash", light=15)
    return m


def horn():
    """Power-ups float: the origin is their middle."""
    m, b = model("horn")
    m.paint("brass", "metal", GOLD)
    m.paint("red", "painted", RED)
    m.paint("mouth", "painted", "#7a2430")
    for i, (r, z) in enumerate(((3, 1), (4.5, -3), (6.5, -6), (9, -9))):
        b.cube((-r, -r, z - 3), (r, r, z + (3 if i else 5)), {"north": "mouth", "*": "brass"} if i == 3 else "brass", light=8)
    b.cube((-4.5, -4.5, 6), (4.5, 4.5, 14), "red")
    b.cube((-3, -3, 14), (3, 3, 16), "red")
    b.cube((-1, -9, 0), (1, -3, 5), "brass")
    return m


def spring():
    m, b = model("arc")
    m.paint("coil", "metal", "#c9d0de")
    m.stripes("pad", "painted", [GOLD, MAGENTA], 4)
    m.paint("base", "painted", PURPLE)
    b.cube((-5, -5, 8), (5, 5, 11), "base")
    for i in range(4):
        z = 6 - i * 4
        b.cube((-5, 3, z - 1), (5, 5, z + 1), "coil", rotation=(0, 0, 0))
        b.cube((-5, -5, z - 3), (5, -3, z - 1), "coil")
        b.cube((3.2, -4.5, z - 2), (5.2, 4.5, z), "coil", rotation=(24, 0, 0))
        b.cube((-5.2, -4.5, z - 2), (-3.2, 4.5, z), "coil", rotation=(-24, 0, 0))
    b.cube((-9, -5.5, -13), (9, 5.5, -9), "pad", light=6)
    return m


def oil():
    m, b = model("ulei")
    m.paint("can", "painted", "#2fae6a")
    m.paint("rim", "metal", STEEL)
    m.paint("label", "painted", GOLD)
    m.paint("drop", "painted", PURPLE)
    b.cube((-6, -8, -4), (6, 5, 4), "can", light=6)
    b.cube((-6.4, -8.4, -4.4), (6.4, -6.8, 4.4), "rim")
    b.cube((-6.4, 4, -4.4), (6.4, 5.6, 4.4), "rim")
    b.cube((-4, -5, -4.6), (4, 2, 4.6), "label")
    b.cube((-1.5, -3.5, -5.2), (1.5, .5, 5.2), "drop")
    b.cube((2, 5, -1.5), (5, 10, 1.5), "rim", rotation=(0, 0, -22.5))
    b.cube((-5, 5, -1), (-1, 8, 1), "ink")
    return m


def slick():
    """Lies on the floor, 2.5 blocks wide: one flat cube with a hard, ragged edge."""
    m, b = model("balta")
    n = 40
    tones = ramp("#4a2f78")
    img = Image.new("RGBA", (n, n))
    for x in range(n):
        for y in range(n):
            a, r = np.arctan2(y - 19.5, x - 19.5), np.hypot(x - 19.5, y - 19.5)
            edge = 16 + 2.4 * np.sin(3 * a + 1) + 1.4 * np.sin(5 * a)
            if r > edge:
                continue
            band = np.hypot(x - 14, y - 13)
            c = tones[1] if r > edge - 2 else ramp(CYAN)[2] if 5 <= band < 7 else ramp(MAGENTA)[2] if 7 <= band < 9 else tones[3] if band < 5 else tones[2]
            img.putpixel((x, y), tuple(c) + (255,))
    m.material("oil", img)
    b.cube((-20, 0, -20), (20, 1, 20), {"up": "oil"}, uv="fit")
    return m


if __name__ == "__main__":
    broken = 0
    for m in (duck(), flamingo(), buoy(), star(), camera(), horn(), spring(), oil(), slick()):
        broken += len(m.save(HERE / f"{m.name}.bbmodel"))
        m.render(HERE / "preview" / f"{m.name}.png", yaw=35, pitch=25, size=500, player=False)
    sys.exit(f"{broken} rules broken" if broken else 0)
