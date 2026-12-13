"""eMagie courier gear: the delivery backpack people see on a courier's back, and three parcels.

    python models/courier/make.py

The backpack stands on the courier's feet (origin), facing north like the wearer: the box hangs behind the shoulders,
the straps come round the chest.
"""
from pathlib import Path
import sys
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent
sys.path.insert(0, str(OUT.parents[1] / "tools"))
from bbkit import Model, ramp, texture

APRICOT, NAVY, TEAL, SPARK, CREAM, CARD, TAPE, RED, STEEL = (
    "ffa25e", "2a2250", "1f7f8c", "ffd84a", "fff1d6", "c98a52", "f08a3c", "e5484d", "aab4c8")


def hexes(color, **kw):
    return ["#%02x%02x%02x" % c for c in ramp(color, **kw)]


def spark(d, x, y, big=True):
    """The four-pointed star of eMagie, our own sign."""
    s = hexes(SPARK)
    d.line((x, y - (3 if big else 2), x, y + (3 if big else 2)), fill=s[3])
    d.line((x - (3 if big else 2), y, x + (3 if big else 2), y), fill=s[2])
    if big:
        for dx, dy in [(-1, -1), (1, -1), (-1, 1), (1, 1)]:
            d.point((x + dx, y + dy), fill=s[2] if dy < 0 else s[1])
    d.point((x, y), fill="#fffbe0")


def parcel(d, x, y):
    """A 9 x 7 parcel with tape, seen from the front."""
    c, t = hexes(CARD), hexes(CREAM)
    d.rectangle((x, y, x + 8, y + 6), fill=c[2])
    d.line((x, y, x + 8, y), fill=c[4])
    d.line((x, y + 6, x + 8, y + 6), fill=c[0])
    d.line((x, y + 2, x + 8, y + 2), fill=c[1])
    d.rectangle((x + 3, y, x + 5, y + 6), fill=t[2])
    d.line((x + 3, y + 6, x + 5, y + 6), fill=t[1])


def backpack():
    m = Model("courier_backpack")
    m.paint("bag", "fabric", "#" + APRICOT)
    m.paint("navy", "fabric", "#" + NAVY)
    m.paint("lid", "painted", "#" + APRICOT)
    m.paint("strap", "fabric", "#3a3266")
    m.paint("buckle", "metal", "#" + STEEL)
    m.paint("glow", "neon", "#" + SPARK)
    back = texture("fabric", "#" + APRICOT, 14, 11, 3)
    d = ImageDraw.Draw(back)
    n = hexes(NAVY)
    d.rectangle((1, 1, 12, 9), fill=n[2])
    d.line((1, 1, 12, 1), fill=n[3])
    d.line((1, 9, 12, 9), fill=n[1])
    parcel(d, 2, 3)
    spark(d, 10, 4)
    m.material("logo", back)
    side = texture("fabric", "#" + APRICOT, 10, 11, 5)
    d = ImageDraw.Draw(side)
    t = hexes(CREAM)
    d.rectangle((0, 7, 9, 8), fill=t[2])                       # reflective band
    d.line((0, 8, 9, 8), fill=t[1])
    d.line((4, 2, 5, 2), fill=n[2])
    d.line((3, 3, 6, 3), fill=n[2])                            # pocket with a flap
    d.rectangle((3, 4, 6, 5), fill=n[1])
    m.material("side", side)
    b = m.bone("courier_backpack")
    c = b.cube
    c((-7, 10, 3), (7, 12, 13), "navy")                        # base
    c((-7, 12, 3), (7, 23, 13), {"south": "logo", "east": "side", "west": "side", "*": "bag"}, uv="fit")
    c((-8, 23, 2), (8, 25, 14), {"up": "lid", "*": "navy"})    # lid
    c((-3, 25, 7), (3, 26, 9), "strap")                        # handle
    c((-1, 21, 14), (1, 24, 15), "glow", light=15)             # lamp, so couriers are seen in the evening
    for x in (-4, 4):                                          # straps over the shoulders and round the chest
        c((x - 1, 24, -2.4), (x + 1, 25, 3), "strap")
        c((x - 1, 13, -3.4), (x + 1, 25, -2.4), "strap")
        c((x - 1, 12, -3.4), (x + 1, 13, 3), "strap")
    c((-3, 18, -3.4), (3, 19, -2.4), "buckle")
    return m


def box(name, w, h, dep, draw, tape=TAPE, card=CARD):
    m = Model(name)
    m.paint("card", "planks", "#" + card)
    m.paint("tape", "painted", "#" + tape)
    t = hexes(tape)
    top = texture("painted", "#" + card, w, dep, 2)
    d = ImageDraw.Draw(top)
    d.line((0, dep // 2, w, dep // 2), fill=hexes(card)[0])    # where the flaps meet
    d.rectangle((0, dep // 2 - 1, w, dep // 2 + 1), fill=t[3])
    d.line((0, dep // 2 + 1, w, dep // 2 + 1), fill=t[2])
    m.material("top", top)
    faces = {}
    for key, width in (("front", w), ("sideways", dep)):
        f = texture("painted", "#" + card, width, h, 4 if key == "front" else 6)
        d = ImageDraw.Draw(f)
        if key == "sideways":
            d.rectangle((width // 2 - 1, 0, width // 2 + 1, 2), fill=t[2])
        draw(d, width, h, key)
        m.material(key, f)
        faces[key] = key
    b = m.bone(name)
    b.cube((-w / 2, 0, -dep / 2), (w / 2, h, dep / 2),
           {"north": "front", "south": "front", "side": "sideways", "up": "top", "down": "card"}, uv="fit")
    return m, b


def small():
    def draw(d, w, h, face):
        if face == "front":
            spark(d, w // 2, h // 2)
        else:
            c = hexes(CREAM)
            d.rectangle((1, h - 3, 3, h - 2), fill=c[3])
    return box("courier_parcel_small", 8, 7, 8, draw)[0]


def medium():
    def draw(d, w, h, face):
        c, n = hexes(CREAM), hexes(NAVY)
        if face == "front":
            d.rectangle((2, 3, 8, 7), fill=c[3])               # address label
            d.line((2, 7, 8, 7), fill=c[1])
            d.line((3, 4, 6, 4), fill=n[2])
            d.line((3, 6, 7, 6), fill=n[3])
            spark(d, 11, h - 5, big=False)
        else:
            for x in (3, 8):                                   # this side up
                d.line((x, 3, x, 7), fill=n[1])
                d.line((x - 1, 4, x + 1, 4), fill=n[1])
    return box("courier_parcel_medium", 14, 10, 12, draw)[0]


def fragile():
    def draw(d, w, h, face):
        r, c = hexes(RED), hexes(CREAM)
        d.rectangle((2, 2, w - 3, h - 3), fill=c[3])
        d.line((2, h - 3, w - 3, h - 3), fill=c[1])
        x = w // 2 - 1                                         # a wine glass
        d.rectangle((x - 2, 3, x + 2, 4), fill=r[2])
        d.line((x - 1, 5, x + 1, 5), fill=r[1])
        d.line((x, 6, x, 7), fill=r[1])
        d.line((x - 1, 8, x + 1, 8), fill=r[0])
    m, b = box("courier_parcel_fragile", 12, 12, 12, draw, tape=RED, card="e0a66c")
    shake = m.animation("idle", 2.4)
    shake.rotate(b, {0: (0, 0, 0), 1.9: (0, 0, 0), 2.0: (0, 0, 4), 2.1: (0, 0, -4), 2.2: (0, 0, 3), 2.3: (0, 0, 0), 2.4: (0, 0, 0)})
    return m


if __name__ == "__main__":
    for build, yaw in ((backpack, 150), (small, 30), (medium, 30), (fragile, 30)):
        m = build()
        problems = m.lint()
        assert not problems, problems
        m.save(OUT / (m.name + ".bbmodel"))
        m.render(OUT / "preview" / (m.name + ".png"), yaw=yaw, pitch=18, size=700, background="#96c7da")
        print(m.name, m.cube_count(), "cubes, 0 rule breaks")
    m = backpack()
    m.render(OUT / "preview" / "courier_backpack_front.png", yaw=-30, pitch=12, size=700, background="#96c7da")
