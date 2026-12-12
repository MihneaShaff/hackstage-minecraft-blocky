"""Run with Python, Pillow and numpy. Geometry uses centre X/Z and bottom Y."""

from pathlib import Path
import math, sys
import numpy as np
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent
(OUT / "preview").mkdir(exist_ok=True)
sys.path.insert(0, str(OUT.parents[1] / "tools"))
from bbkit import Model, texture, ramp

palette = dict(
    oak="b98a55",
    pine="e5b775",
    teak="905338",
    pink="ff5fb0",
    berry="e03ac8",
    violet="8a3ffc",
    plum="46226b",
    ink="221834",
    coal="343249",
    steel="8d93a6",
    foam="f5f1ea",
    sun="f5b014",
    orange="ff8a3d",
    aqua="43e0ff",
    sea="119da9",
    red="eb424d",
    lemon="fff3a0",
)
wood = ["oak", "pine", "teak"]
sides = (-1, 1)
pack = {}


def start(name, zone, seats="—"):
    global m, b
    m = Model("fur_" + name)
    b = m.bone(m.name + "_root")
    pack[name] = (m, zone, seats)

    for c, value in palette.items():
        kind = (
            "planks"
            if c in wood
            else "metal" if c in ("coal", "steel", "ink") else "painted"
        )
        m.paint(c, kind, value)
        for k in ("fabric", "metal", "neon"):
            m.paint(k + c, k, value)
    for key, colors, width in [
        ("canopy", ["orange", "foam", "pink", "foam"], 4),
        ("sling", ["sea", "foam"], 2),
        ("towel", ["aqua", "aqua", "foam", "aqua", "aqua"], 2),
    ]:
        m.stripes(key, "fabric", [palette[c] for c in colors], width)


def box(c, x, y, z, w, h, d, rx=0, ry=0, rz=0, art=None):
    assert all(isinstance(n, int) and n >= 1 for n in (w, h, d))
    faces = {"*": c} if isinstance(c, str) else c.copy()
    for face, img in (art or {}).items():
        assert (
            img.size
            == {
                "north": (w, h),
                "south": (w, h),
                "up": (w, d),
                "down": (w, d),
                "east": (d, h),
                "west": (d, h),
            }[face]
        )
        faces[face] = m.material(f"{m.name}_{len(m.materials)}", img)
    b.cube(
        (x - w / 2, y, z - d / 2),
        (x + w / 2, y + h, z + d / 2),
        faces,
        rotation=(rx, ry, rz),
        uv="fit",
        light=15 if isinstance(c, str) and c.startswith("neon") else 0,
    )


def surface(c, w, h, kind="painted"):
    return texture(kind, palette[c], w, h)


def pinned(c, w, h):
    img = surface(c, w, h, "planks")
    pen = ImageDraw.Draw(img)
    for x in (1, w - 2):
        for y in (1, h - 2):
            pen.point((x, y), ramp(palette["steel"])[1])
    return img


def cushion(c, x, y, z, w, h, d):
    img = surface(c, w, h, "fabric")
    pen = ImageDraw.Draw(img)
    for i in range(1, w - 1, 3):
        pen.line((i, 1, i + 1, 1), ramp(palette[c])[4])
    box("fabric" + c, x, y, z, w, h, d, art={"north": img})


def foot(angle, length, depth):
    a = math.radians(angle)
    return ((math.cos(a) - 1) * length + abs(math.sin(a)) * depth) / 2


beach, food, stage = "Beach", "Food court", "Festival"
start("lounger", beach, "(0, .49, 0) N")
for s in sides:
    box("teak", s * 6, 4, 0, 1, 2, 30)
    for z in (-12, 12):
        box("oak", s * 5.5, 0, z, 2, 4, 2)
    box("pine", s * 5.5, 5, 8, 1, 14, 1, 36)
for z in (-10, -1, 8):
    box("oak", 0, 5.85, z, 14, 1, 9)
box("towel", 0, 6.85, -5, 10, 1, 20)
box("towel", 0, 6.83, 8.5, 10, 14, 1, 36)
box("fabricfoam", 0, 15.45, 9.65, 9, 3, 2, 36)
box("towel", 0, 4.85, -15.5, 10, 3, 1)

start("parasol", beach)
box("oak", 0, 0, 0, 2, 41, 2)
for y in (1, 24, 34, 40):
    box("sun", 0, y, 0, 3, 2, 3)


# Eight triangular canvas panels. Cut away unused texels on both sides
# of the pitched fabric, leaving only the hem at the outside edge.
def radial(r, angle):
    a = math.radians(angle)
    return -r * math.sin(a), -r * math.cos(a)


for i in range(8):
    angle = 45 * i
    color = ("pink", "foam")[i % 2]
    panel = surface(color, 16, 21, "fabric")
    pen = ImageDraw.Draw(panel)
    for row in range(21):
        inset = int(8 * row / 21)
        if inset:
            pen.line((0, row, inset - 1, row), (0, 0, 0, 0))
            pen.line((16 - inset, row, 15, row), (0, 0, 0, 0))
    x, z = radial(9.8, angle)
    box(
        {},
        x,
        36.75 + 0.42 * (i % 2),
        z,
        16,
        1,
        21,
        -20,
        angle,
        art={"up": panel, "down": panel.transpose(Image.Transpose.FLIP_TOP_BOTTOM)},
    )
    x, z = radial(19.3, angle)
    box("fabric" + color, x, 31 + 0.42 * (i % 2), z, 16, 3, 1, ry=angle)
    if i % 2 == 0:
        x, z = radial(9.6, angle)
        box("pine", x, 35.9, z, 1, 1, 19, -20, angle)

start("folding_chair", beach, "(0, .48, -.06) N")
for s in sides:
    for t in sides:
        box("pine", s * (5.8 + t * 0.5), foot(36, 14, 1), 0, 1, 14, 1, t * 36)
    box("oak", s * 5.75, 6.5, 6, 1, 13, 1, 19)
    box("teak", s * 6.15, 7, -4, 1, 5, 1)
    box("pine", s * 6, 12, 0, 2, 1, 11)
for z in (-5.25, 4.25):
    box("teak", 0, 6, z, 13, 1, 1)
box("sling", 0, 6.68, -0.5, 10, 1, 10)
box("sling", 0, 7.65, 6.5, 10, 11, 1, 19)
box("pine", 0, 17.6, 8, 13, 1, 1)

start("flamingo", beach)
for i in range(8):
    a = math.radians(i * 45)
    box("pink", -9 * math.sin(a), 0.125 * (i % 2), -9 * math.cos(a), 9, 5, 6, 0, i * 45)
for s in sides:
    box("berry", s * 10, 3, 1, 3, 4, 8, -14)
box("pink", 0, 3, 10, 3, 5, 3, 35)
box("pink", 0, 4, -9, 3, 8, 3, -12)
eye = surface("pink", 5, 5)
ImageDraw.Draw(eye).rectangle((2, 1, 3, 2), "#221834")
box("pink", 0, 10, -10, 5, 5, 5, art={"east": eye, "west": eye})
box("foam", 0, 10.25, -13, 3, 3, 2)
box("ink", 0, 9, -14.5, 2, 3, 2, 20)

start("lifeguard", beach, "(0, 1.5, 0) N")
for s in sides:
    for t in sides:
        box("foam", s * 6, foot(10, 23, 2), t * 7, 2, 23, 2, -t * 10)
    box("red", s * 6, 7.25, 0, 3, 1, 17)
    box("foam", s * 6, 23, 5, 1, 11, 1)
    box("foam", s * 6, 23, -4, 1, 5, 1)
    box("red", s * 5.75, 28, 0, 2, 1, 13)
for i in range(5):
    box("red", 0, 3 + i * 4, -8.7 + i * 0.7, 13, 1, 2)
box("oak", 0, 22, 0, 15, 2, 12, art={"up": pinned("oak", 15, 12)})
cross = surface("red", 14, 8)
pen = ImageDraw.Draw(cross)
pen.rectangle((6, 1, 7, 6), "#fff4ea")
pen.rectangle((4, 3, 9, 4), "#fff4ea")
box("red", 0, 27, 5, 14, 8, 2, art={"north": cross, "south": cross})

start("picnic", food, "(±.5625, .47, −.75) S and (±.5625, .47, .75) N")
for x in (-13, 13):
    for t in sides:
        box("oak", x, foot(42, 14, 2), t * 6, 2, 14, 2, -t * 42)
    box("teak", x, 4.5, 0, 3, 2, 28)
    box("teak", x, 9, 0, 3, 2, 14)
for i in range(3):
    box(
        wood[i % 2],
        0,
        10,
        (i - 1) * 5.15,
        36,
        2,
        5,
        art={"up": pinned(wood[i % 2], 36, 5)},
    )
for s in sides:
    box("pine", 0, 6.5, s * 12, 36, 1, 6, art={"up": pinned("pine", 36, 6)})


def pedestal(height):
    for y, w, h, c in [
        (0, 9, 1, "coal"),
        (1, 6, 1, "steel"),
        (2.5, 2, height - 3, "ink"),
        (height - 1, 6, 1, "coal"),
        (2, 3, 1, "sun"),
    ]:
        box(c, 0, y, 0, w, h, w)
    for s in sides:
        box("steel", s * 3, 4, 0, 1, 1, 7)
        box("steel", 0, 4, s * 3, 5, 1, 1)
    box("coal", 0, 3.8, 0, 6, 1, 1)


start("bar_table", food)
pedestal(16)
box("oak", 0, 15.6, 0, 15, 2, 15, art={"up": pinned("pine", 15, 15)})
start("bar_stool", food, "(0, .75, 0) N")
pedestal(9)
cushion("pink", 0, 9, 0, 9, 3, 9)

start("stall", food)
m.stripes("boards", "planks", [palette["sea"], "229da6"], 4)
box("boards", 0, 0.25, 0, 46, 15, 12)
for y in (0, 13):
    box("pine", 0, y, -6, 47, 2, 2)
for s in sides:
    box("oak", s * 21, 14, 1, 3, 23, 3)
    box("teak", s * 21, 35, 0, 2, 2, 20, -13)
box("pine", 0, 14.5, 0, 48, 2, 15, art={"up": pinned("pine", 48, 15)})
box("canopy", 0, 37, 0, 52, 1, 23, -13)
box("canopy", 0, 31.25, -11.25, 53, 4, 1)
box("ink", 0, 32, -10.25, 46, 1, 1)
for x in range(-20, 21, 5):
    box("neonlemon", x, 30, -10.25, 2, 2, 2)
for x, c in [(-16, "red"), (-13, "sun"), (-10, "sea")]:
    box(c, x, 16.5, 0, 2, 4, 2)
    box("foam", x, 20.5, 0, 1, 1, 1)
box("teak", 13, 16.5, 0, 9, 1, 6)
for i in range(2):
    box("pine", 13, 17.5 + i, 0, 6, 1, 4, 0, i * 12)

start("menu", food)
img = surface("coal", 37, 34)
pen = ImageDraw.Draw(img)
letters = dict(
    S=(7, 4, 3, 1, 7),
    H=(5, 5, 7, 5, 5),
    A=(2, 5, 7, 5, 5),
    O=(7, 5, 5, 5, 7),
    R=(6, 5, 7, 6, 5),
    M=(17, 27, 21, 17, 17),
    I=(7, 2, 2, 2, 7),
    C=(7, 4, 4, 4, 7),
    L=(4, 4, 4, 4, 7),
    N=(17, 25, 21, 19, 17),
    G=(15, 8, 11, 9, 15),
    P=(7, 5, 7, 4, 4),
    U=(5, 5, 5, 5, 7),
    B=(6, 5, 6, 5, 6),
)
# Chalk drawings, authored at the final face resolution.
icons = [
    ("ggrrg", "yyyyy", ".wwyy", ".yyw.", "..y..", "..y.."),
    ("bbbbbb", ".b..b.", "bbbbbb", "......", "bbbbbb", "...yy."),
    (".oooo.", "oyyyyo", "oywwyo", "oyywyo", "oyyyyo", ".oooo."),
    ("....yy", "...ywy", "..yyy.", ".yyyg.", "gygg..", "gg...."),
]
chalk = dict(g="8ccd54", r="fb4a47", y="ffd058", w="fff3cf", o="ef973a", b="b75d3e")
for i, name in enumerate(["SHAORMA", "MICI", "LANGOȘ", "PORUMB"]):
    y = i * 8 + 1
    # Leave a gap after the icon and allow room for the diagonals of M and N.
    x = len(icons[i][0]) + 2
    for ch in name:
        glyph = letters["S" if ch == "Ș" else ch]
        width = max(glyph).bit_length()
        for row, bits in enumerate(glyph):
            for k in range(width):
                if bits & (1 << (width - k - 1)):
                    pen.point((x + k, y + row + 1), "#fff3cf")
        if ch == "Ș":
            pen.point((x + 1, y + 6), "#fff3cf")
        x += width + 1
    assert x <= img.width
    if i < 3:
        pen.line((9, y + 7, 35, y + 7), "#534063")
    for row, line in enumerate(icons[i]):
        for col, code in enumerate(line):
            if code != ".":
                pen.point((1 + col, y + row + 1), "#" + chalk[code])
box("teak", 0, 3, 0, 37, 34, 2, art={"north": img})
for s in sides:
    box("pine", s * 19.5, 0, 0, 2, 38, 3)
    box("oak", s * 18, foot(16, 38, 2), 5, 2, 38, 2, -16)
for y in (1, 37):
    box("oak", 0, y, 0, 42, 2, 4)
box("pine", 0, 1.9, -3.5, 39, 1, 3)

start("bins", food)
for s, c in [(-1, "sea"), (1, "orange")]:
    x = s * 6.5
    art = surface(c, 11, 14, "metal")
    pen = ImageDraw.Draw(art)
    if s < 0:
        # Three broken chasing arrows, readable against the teal bin.
        for row, line in enumerate(
            (
                "...##....",
                "..#..#...",
                ".##.#.#..",
                "###..###.",
                ".......#.",
                ".#...#..#",
                "#...##..#",
                "###..###.",
                ".....#...",
            )
        ):
            for col, ch in enumerate(line):
                if ch == "#":
                    pen.point((1 + col, 2 + row), "#f5f1ea")
    else:
        pen.rectangle((3, 5, 7, 10), "#f5f1ea")
        pen.line((2, 3, 8, 3), "#f5f1ea")
        pen.point((5, 2), "#f5f1ea")
    box("metal" + c, x, 0.25, 0, 11, 14, 11, art={"north": art})
    for y in (0, 13):
        box("coal", x, y, 0, 12, 2, 12)
    for j, col in enumerate(("foam", "aqua", "pink", "sun")):
        u = x + (-2 if j % 2 else 2)
        z = -2 if j < 2 else 2
        box("metal" + col, u, 14, z, 3, 3 + j % 2, 3, rz=12 - j * 9)
        if j % 2:
            box("foam", u, 17.75, z, 2, 1, 2)

start("sofa", stage, "(±.5, .475, −.125) N")
for y in (0, 3):
    box("oak", 0, y, 0, 34, 1, 15, art={"up": pinned("oak", 34, 15)})
for x in (-15, 0, 15):
    box("teak", x, 1, 0, 3, 2, 14)
    box("oak", x, 4, 6, 2, 11, 2)
for y in (6, 10, 14):
    box("pine", 0, y, 7, 34, 2, 1)
for s in sides:
    cushion("sea", s * 8, 3.6, -1.5, 16, 4, 11)
    box("fabricaqua", s * 8, 7.5, 4, 15, 9, 3, 12)
    box("fabricpink" if s == 1 else "fabricsun", s * 12, 7.6, 1, 6, 6, 3, 17, 0, s * 13)

start("beanbag", stage, "(0, .475, −.125) N")
box("fabricberry", 0, 0, 0, 14, 3, 13)
cushion("pink", 0, 2.6, 0, 16, 5, 15)
box("fabricpink", 0, 6.6, 5, 13, 6, 5, 15)
for s in sides:
    box("fabricpink", s * 6.75, 5, 1, 3, 4, 11, -16)
    box("fabricberry", s * 7, 3, 0, 3, 4, 11, rz=-s * 15)
box("fabricberry", 0, 10, 5.5, 9, 3, 4, 15)

start("festoon", stage)
box("oak", 0, 0.5, 0, 3, 48, 3)
for y, w in [(0, 9), (1, 7), (2, 5), (38, 4), (46, 4)]:
    box("coal", 0, y, 0, w, 1, w)
for y in (4, 41):
    box("pine", 0, y, 0, 4, 3, 4)
box("sun", 0, 48, 0, 4, 2, 4)
for i in range(6):
    x = 4 + i * 8
    y = 40 + ((x - 24) / 10) ** 2
    box(
        "ink", x, y, 0.125 * (i % 2), 9, 1, 1, rz=math.degrees(math.atan((x - 24) / 50))
    )
    box("coal", x, y - 1.6, 0, 2, 2, 2)
    box("neon" + ["pink", "lemon", "aqua"][i % 3], x, y - 4.5, 0, 3, 3, 3)

start("dj", stage)
box("ink", 0, 0.25, 0, 33, 16, 13)
for y in (1, 14):
    box("violet", 0, y, 0, 34, 1, 15)
for s in sides:
    box("coal", s * 16, 0, 0, 3, 17, 14)
deck = surface("coal", 36, 15, "metal")
pen = ImageDraw.Draw(deck)
for x in (7, 28):
    for r, c in [(5, "steel"), (4, "ink"), (2, "berry"), (1, "lemon")]:
        pen.ellipse((x - r, 7 - r, x + r, 7 + r), "#" + palette[c])
for x in range(14, 23, 2):
    pen.line((x, 3, x, 11), "#221834")
    pen.line((x, 4 + x % 6, x, 5 + x % 6), "#f5f1ea")
    pen.point((x, 12), "#43e0ff")
box("coal", 0, 15.6, 0, 36, 2, 15, art={"up": deck})
eq = surface("ink", 30, 11, "metal")
pen = ImageDraw.Draw(eq)
for i, h in enumerate([3, 5, 7, 4, 2, 5, 8, 9, 6, 4, 7, 8, 6, 4, 2]):
    for j in range(h):
        pen.point((2 * i, 9 - j), "#" + palette[["aqua", "violet", "pink"][j // 3]])
box("neonaqua", 0, 3, -6.75, 30, 11, 1, art={"north": eq})
for s in sides:
    box("ink", s * 15, 17.5, 5, 3, 1, 3)

start("speakers", stage)
for i in range(2):
    y = 16 * i
    handle = surface("coal", 12, 16, "metal")
    ImageDraw.Draw(handle).rectangle((3, 6, 8, 8), "#221834")
    box("coal", 0, y, 0, 15, 16, 12, art={"east": handle, "west": handle})
    speaker = surface("ink", 13, 13, "metal")
    pen = ImageDraw.Draw(speaker)
    for r, c in [(6, "violet"), (5, "ink"), (4, "coal"), (2, "ink"), (1, "steel")]:
        pen.ellipse((6 - r, 6 - r, 6 + r, 6 + r), "#" + palette[c])
    box("ink", 0, y + 1, -6, 13, 13, 1, art={"north": speaker})
    box("neonaqua", 0, y + 14, -6, 4, 1, 1)
    for s in sides:
        box("ink", s * 7, y + 0.5, -6, 2, 15, 2)

start("arrows", stage)
box("oak", 0, 1, 0, 3, 37, 3)
for y in (0, 2, 34):
    box("teak", 0, y, 0, 4, 1, 4)
for i, c in enumerate(("aqua", "pink", "sun")):
    img = surface(c, 26, 7)
    pen = ImageDraw.Draw(img)
    for y in range(7):
        inset = abs(y - 3)
        if inset:
            pen.line((26 - inset, y, 27, y), (0, 0, 0, 0))
        if inset == 3:
            pen.line((0, y, 21, y), (0, 0, 0, 0))
    for x in (12, 14):
        pen.point((x, 3), "#343249")
    if i % 2:
        img = img.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    # Omit rectangular edge faces at the transparent arrow tip.
    front = m.material(f"arrow{i}", img)
    back = m.material(f"back{i}", img.transpose(Image.Transpose.FLIP_LEFT_RIGHT))
    b.cube(
        (-13, 11 + i * 8, -3),
        (13, 18 + i * 8, -2),
        {"north": front, "south": back},
        uv="fit",
    )
    # Close the shaft edges without filling the transparent corners.
    box(
        {"up": c, "down": c, "east" if i % 2 == 0 else "west": c},
        2 * (-1) ** i,
        12 + i * 8,
        -2.5,
        22,
        5,
        1,
    )
    box("teak", 0, 13 + i * 8, -1.5, 4, 3, 1)
box("sun", 0, 37, 0, 4, 2, 4)

start("planet", stage, "(0, .48, −.125) N")
box("plum", 0, 0, 0, 14, 2, 12)
box("fabricviolet", 0, 2, 0, 18, 3, 15)
cushion("violet", 0, 4.7, -1, 16, 3, 12)
face = surface("violet", 22, 13, "fabric")
pen = ImageDraw.Draw(face)
for x in (2, 12):
    pen.rectangle((x, 2, x + 7, 5), "#161529")
    pen.rectangle((x + 1, 6, x + 6, 6), "#161529")
    pen.line((x + 1, 3, x + 2, 3), "#f5f1ea")
pen.line((0, 3, 21, 3), "#161529")
for x in (3, 13):
    pen.line((x, 3, x + 1, 3), "#f5f1ea")
pen.rectangle((6, 8, 15, 10), "#161529")
pen.rectangle((8, 11, 13, 11), "#161529")
pen.line((7, 8, 14, 8), "#f5f1ea")
pen.rectangle((9, 10, 12, 11), "#ff5fb0")
box("fabricviolet", 0, 7.5, 6, 22, 13, 5, art={"north": face})
box("fabricviolet", 0, 20.5, 6, 16, 3, 5)
box("fabricberry", 0, 23.5, 6, 9, 1, 4)
for s in sides:
    box("fabricviolet", s * 9.25, 4, 0, 4, 6, 11)
    box("sun", s * 10, 9, 0, 6, 2, 15)
    box("sun", s * 14, 10, 0, 3, 2, 11, rz=s * 24)


def scene(name, items, yaw, pitch, size):
    global m, b
    m = Model(name)
    for index, (item, x, z, angle) in enumerate(items):
        src = pack[item][0]
        m.materials.update(src.materials)
        m.paints.update(src.paints)
        root = m.bone("object" + str(index), pivot=(x, 0, z), rotation=(0, angle, 0))
        for cube in src.roots[0].cubes:
            root.cubes.append(
                {
                    **cube,
                    **{
                        key: tuple(np.array(cube[key]) + [x, 0, z])
                        for key in ("origin", "frm", "to")
                    },
                }
            )
    _, place = m._atlas()
    points = np.concatenate([q[0] for q in m._quads(place, None, 0)])
    x = points[:, 0].min() - 14
    b = m.bone("scale")
    for s in sides:
        box("coal", x + 2 * s, 0, 0, 4, 11, 4)
        box("sea", x + 6 * s, 11, 0, 4, 11, 4)
    box("sea", x, 11, 0, 8, 11, 4)
    m.paint("head", "painted", "d69f75")
    box("head", x, 21.8, 0, 7, 7, 7)
    m.render(
        OUT / "preview" / f"{name}.png",
        yaw=yaw,
        pitch=pitch,
        size=size,
        player=False,
        background="b8dce7",
        zoom=0.94,
    )


lines = [
    "# NEBUNIRU furniture",
    "",
    "Run `python make.py` with Pillow and numpy. All models have one static bone and no animations. Anchor at ground level under the centre, facing north (−Z). Seat coordinates are local (X, Y, Z) in blocks at the cushion or bench surface. Rotate offsets and compass directions together. ± indicates two places. The preview figure is 1.8 m tall.",
    "",
    "| Model | X × Y × Z (blocks) | Cubes | Location | Seats |",
    "|---|---|---:|---|---|",
]
for name, (model, zone, seats) in pack.items():
    assert len(model.bones) == 1 and 8 <= model.cube_count() <= 50
    assert not model.lint(), model.name
    model.save(OUT / (model.name + ".bbmodel"))
    _, p = model._atlas()
    pts = np.concatenate([q[0] for q in model._quads(p, None, 0)])
    assert abs(pts[:, 1].min()) < 0.01, name
    dims = " × ".join(f"{v:.2f}" for v in np.ptp(pts, axis=0) / 16)
    print(name, model.cube_count(), round(pts[:, 1].min(), 2))
    lines.append(
        f"| `{model.name}` | {dims} | {model.cube_count()} | {zone} | {seats} |"
    )
    for suffix, yaw, pitch in [("", 18, 15), ("_rear", -143, 26)]:
        scene(model.name + suffix, [(name, 0, 0, 0)], yaw, pitch, 560)
lines += [
    "",
    "Each unit of geometry spans one texel. The generator checks face artwork against the cube dimensions and runs the Minecraft texture lint before saving. The menu board is sized for full Romanian labels at that resolution.",
    "",
    "The lifeguard platform and high stool are elevated seats. The flamingo is decorative. The festoon includes six glowing pendant lamps. Anchor at the pole and repeat every 3 blocks along local +X. The final cord end needs a support. The sign arrows are intentionally blank.",
]
(OUT / "README.md").write_text("\n".join(lines) + "\n")
scene(
    "beach",
    [
        ("lifeguard", 42, 20, -15),
        ("parasol", 0, 18, 0),
        ("lounger", 16, -5, -16),
        ("folding_chair", -24, 0, 4),
        ("flamingo", -4, -23, 32),
    ],
    22,
    22,
    1100,
)
scene(
    "food_court",
    [
        ("stall", 12, 26, 0),
        ("menu", -51, 22, 12),
        ("bins", 51, 17, -20),
        ("picnic", 24, -17, -12),
        ("bar_table", -14, -12, 0),
        ("bar_stool", -26, -14, 0),
        ("bar_stool", -9, -22, 0),
    ],
    17,
    22,
    1100,
)
