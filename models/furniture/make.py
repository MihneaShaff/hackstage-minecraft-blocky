"""Run with Python, Pillow and numpy. Geometry uses centre X/Z and bottom Y."""

from pathlib import Path
import math, sys, random
import numpy as np
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent
sys.path.insert(0, str(OUT.parents[1] / "tools"))
from bbkit import Model, tile, rgb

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
    green="8ccd54",
)
wood = ["oak", "pine", "teak"]
sides = (-1, 1)
pack = {}


def start(name, zone, seats="—"):
    global m, b
    m = Model("fur_" + name)
    b = m.bone(m.name + "_root")
    pack[name] = (m, zone, seats)


def paint(c, w, h):
    key = f"{c}_{w}_{h}"
    if key in m.materials:
        return key
    a = tile(palette[c], w, h)
    r = random.Random(key)
    vertical = h > w * 2
    for y in range(h):
        for x in range(w):
            u, v = (y, x) if vertical else (x, y)
            if c in wood:
                d = [0, 12, -15, 0, -15, 12, 0][(v * 3 + u // (4 + v % 5)) % 7]
            else:
                d = -16 if (u + v // 3) % 9 == 2 else 10 if (u + v // 4) % 9 == 3 else 0
            if h > 2 and y == h - 1:
                d = -32
            elif w > 2 and x == w - 1:
                d = -18
            elif y == 0 or x == 0:
                d = 22
            a.putpixel(
                (x, y), tuple(max(0, min(i + d, 255)) for i in rgb(palette[c])) + (255,)
            )
    if c in wood and max(w, h) > 10:
        draw = ImageDraw.Draw(a)
        for _ in range(max(w, h) // 7):
            x, y = r.randrange(w), r.randrange(h)
            draw.line(
                (x, y, x + (0 if vertical else 4), y + (4 if vertical else 0)),
                fill=tuple(i - 27 for i in rgb(palette[c])),
            )
    return m.material(key, a)


def box(c, x, y, z, w, h, d, rx=0, ry=0, rz=0, lit=False, art=None):
    W, H, D = [max(1, round(i)) for i in (w, h, d)]
    faces = {
        "*": paint(c, W, H),
        "east": paint(c, D, H),
        "west": paint(c, D, H),
        "up": paint(c, W, D),
        "down": paint(c, W, D),
    }
    if art:
        faces["north"] = m.material("art" + str(len(m.materials)), art)
    b.cube(
        (x - w / 2, y, z - d / 2),
        (x + w / 2, y + h, z + d / 2),
        faces,
        rotation=(rx, ry, rz),
        uv="fit",
        light=15 if lit else 0,
    )


def pad(c, x, y, z, w, h, d):
    box(c, x, y, z, w, h, d)
    box("foam", x, y + h * 0.63, z, w + 0.25, 0.32, d + 0.25)
    box(c, x, y + h - 0.15, z, w - 1, 0.55, d - 1)


def bolt(x, y, z):
    box("steel", x, y, z, 0.75, 0.75, 0.45)


beach = "Beach"
food = "Food court"
stage = "Festival"
start("lounger", beach, "(0, .49, 0) N")
for s in sides:
    box("teak", s * 5.6, 4, -0.5, 1.4, 1.7, 29)
    for z in (-12, 12):
        box("oak", s * 5.6, 0, z, 1.2, 4.4, 2)
        box("steel", s * 6.37, 4.5, z, 0.35, 0.8, 0.8)
    box("pine", s * 5.65, 5.2, 9, 1, 13, 1, 36)
for z in (5, 8, 11, 13):
    box("oak", 0, 5.6, z, 12.9, 0.9, 1.8)
for i in range(8):
    box(wood[i % 2], 0, 5.6, -14 + i * 2.35, 12.9, 0.9, 2.1)
box("aqua", 0, 6.45, -5.7, 10, 1.35, 19)
box("aqua", 0, 5.45, 8.35, 10, 13, 1.4, 36)
for z in (-14, -12.5, -11):
    box("foam", 0, 7.7, z, 10.25, 0.25, 0.7)
box("foam", 0, 14.4, 9.7, 9, 3, 2, 36)
box("pink", 0, 14.55, 8.8, 6, 0.45, 1.1, 36)
for x in range(-4, 5):
    box("foam", x, 6, -15.38, 0.55, 1.7, 0.45)

start("parasol", beach)
box("teak", 0, 0, 0, 1.6, 41, 1.6)
for y in (1, 22, 32, 39):
    box("sun", 0, y, 0, 2.1, 1.4, 2.1)
# Stepped round hem, with matching front and rear canvas slopes.
for i in range(-4, 5):
    x = i * 4.5
    reach = [20, 19, 18, 15, 10][abs(i)]
    c = "pink" if i % 2 == 0 else "foam"
    peak = 40.5 - abs(i) * 0.78
    slope = (peak - 34) / reach
    for side in sides:
        angle = side * math.degrees(math.atan(slope))
        length = math.hypot(reach, peak - 34)
        box(
            c,
            x,
            (peak + 34) / 2 - 0.5,
            side * reach / 2,
            4.49,
            1.1,
            length + 0.1,
            angle,
        )
        box(c, x, 31.8, side * reach, 4.48, 2.4, 0.85)
        box(c, x, 31.1, side * reach, 3.35, 0.9, 0.73)
        if i % 2 == 0:
            box(
                "pine",
                x,
                (peak + 34) / 2 - 1.1,
                side * reach / 2,
                0.55,
                0.65,
                length,
                angle,
            )
for side in sides:
    for end in sides:
        box("pink", side * 20, 33.25, end * 5, 0.7, 2.5, 10.4, end * 18.7)
    box("pine", side * 9.5, 38, 0, 20, 0.8, 0.9, rz=-side * 10)
    box("oak", side * 5, 35, 0, 12, 0.75, 0.75, rz=side * 27)
box("sun", 0, 41, 0, 3, 1.6, 3)
box("orange", 0, 42.5, 0, 1.6, 1, 1.6)

start("folding_chair", beach, "(0, .48, -.06) N")
for s in sides:
    for t in sides:
        box("pine", s * (5.6 + t * 0.55), -1.022, 0, 1, 14.4, 1.2, t * 36)
    box("teak", s * 5.3, 6.5, 6.3, 1, 13, 1, 19)
    box("steel", s * 6.8, 6.5, 0, 0.4, 1.5, 1.5)
    box("oak", s * 5.9, 12.1, 0, 1.7, 0.8, 11)
    box("oak", s * 5.9, 7, -4, 1, 5.3, 1)
for i in range(7):
    c = ("sea", "foam")[i % 2]
    box(c, (i - 3) * 1.5, 6.95, -0.5, 1.49, 0.75, 10)
    box(c, (i - 3) * 1.5, 7, 6, 1.49, 11, 0.8, 19)
for z in (-5.25, 4):
    box("oak", 0, 6, z, 12.8, 1, 1)
box("pine", 0, 17.55, 7.9, 12, 1, 1)

start("flamingo", beach)
for i in range(12):
    a = math.radians(30 * i)
    for j, (r, w, h) in enumerate([(9, 5, 4.6), (9, 6.4, 3.2)]):
        box(
            "pink",
            -r * math.sin(a),
            0.7 * j + 0.012 * i,
            -r * math.cos(a),
            5.2 - 0.17 * j,
            h,
            w,
            0,
            i * 30,
        )
for s in sides:
    box("berry", s * 10, 3.1, 1, 3, 3, 8, -12)
    box("pink", s * 10.4, 4, 2, 2.5, 2.7, 7, -12)
box("pink", 0, 3, 10, 3, 4, 3, 30)
box("pink", 0, 3, -9, 3.7, 8, 3.6, -12)
box("pink", 0, 9, -9, 4.5, 4, 5)
box("foam", 0, 9.4, -12, 3, 2.5, 2)
box("ink", 0, 8.1, -13.6, 2.7, 3, 1.6, 20)
for s in sides:
    box("ink", s * 2.3, 11, -10, 0.4, 1, 1)
    box("foam", s * 2.52, 11.5, -10, 0.15, 0.4, 0.4)

start("lifeguard", beach, "(0, 1.5, 0) N")
for s in sides:
    for t in sides:
        box("foam", s * 6, -0.035, t * 7, 1.6, 23, 1.6, -t * 10)
    box("red", s * 6, 7, 0, 1.75, 1.4, 17)
    box("foam", s * 6, 23, 5, 1.5, 12, 1.5)
    box("foam", s * 6, 23, -4, 1.5, 6, 1.5)
    box("red", s * 6, 28, 0, 2, 1.3, 13)
    box("pine", s * 6, 21, 0, 1.7, 2, 13)
for i in range(5):
    box("red", 0, 3 + i * 4, -8.7 + i * 0.7, 13, 1.1, 2.3)
    box("oak", 0, 22.9, -4.8 + i * 2.4, 14, 1.1, 2.2)
box("red", 0, 27, 5, 14, 8, 1.8)
for z in (4, 6):
    box("foam", 0, 28, z, 2, 6, 0.55)
    box("foam", 0, 30, z, 6, 2, 0.8)
for x in (-5, 5):
    for y in (28, 33):
        bolt(x, y, 4)

start("picnic", food, "(±.5625, .47, −.75) S and (±.5625, .47, .75) N")
for x in (-13, 13):
    for t in sides:
        box("oak", x, -1.167, t * 6, 2, 14.3, 2, -t * 42)
        bolt(x, 6, t * 14)
    box("teak", x, 5, 0, 2.3, 1.5, 28)
    box("teak", x, 9, 0, 2.4, 1.7, 14)
for i in range(5):
    box(wood[i % 2], 0, 10.5, (i - 2) * 2.85, 36, 1.5, 2.65)
for s in sides:
    for z in (10.6, 13.4):
        box("pine", 0, 6.35, s * z, 36, 1.15, 2.6)
for x in (-13, 13):
    for z in (-13, -10, -6, 0, 6, 10, 13):
        box("steel", x, 7.4 if abs(z) > 8 else 11.9, z, 0.55, 0.25, 0.55)


def pedestal(height):
    for y, w, h, c in [
        (0, 9, 0.7, "coal"),
        (0.6, 6, 0.7, "steel"),
        (1.2, 2, height - 2, "ink"),
        (height - 2, 5, 1.2, "coal"),
        (2, 2.3, 0.7, "sun"),
    ]:
        box(c, 0, y, 0, w, h, w)
    for s in sides:
        box("steel", s * 3, 4, 0, 0.65, 0.65, 6.5)
        box("steel", 0, 4.1, s * 3, 5.5, 0.65, 0.65)
    box("coal", 0, 3.9, 0, 6, 0.6, 1)


start("bar_table", food)
pedestal(17)
box("teak", 0, 15.65, 0, 13, 0.85, 13)
for i in range(5):
    box(wood[i % 2], 0, 16.4, (i - 2) * 3, 15, 1.2, 2.9)
for x in (-6, 6):
    for z in (-6, 6):
        box("sun", x, 17.45, z, 0.7, 0.3, 0.7)
start("bar_stool", food, "(0, .75, 0) N")
pedestal(10)
pad("pink", 0, 9.2, 0, 9, 2.4, 9)
box("sun", 0, 8.7, 0, 8, 0.7, 8)

start("stall", food)
box("teak", 0, 0, 0, 45, 15, 12)
for i in range(15):
    box(("sea", "aqua", "sea")[i % 3], (i - 7) * 3, 1, -6, 2.85, 13, 1)
for y in (0.4, 13.4):
    box("pine", 0, y, -6.5, 46, 1.3, 1)
for s in sides:
    box("oak", s * 21, 0, 1, 2.4, 37.5, 2.4)
    for y in (18, 33):
        box("teak", s * 21, y, 1, 2.8, 1.2, 2.8)
    box("teak", s * 21, 35, 0, 1.8, 2, 20, -13)
    for y in (2, 12):
        bolt(s * 21, y, -6.5)
for i in range(5):
    box(wood[i % 2], 0, 14.9, i * 3 - 6, 48, 1.6, 2.9)
for i in range(11):
    x = (i - 5) * 4.7
    c = ("orange", "foam", "pink", "foam")[i % 4]
    box(c, x, 37, 0, 4.69, 1.3, 23, -13)
    box(c, x, 31.7, -11, 4.65, 3.3, 1)
    box(c, x, 31, -11, 3.5, 0.9, 0.85)
    box("lemon", x, 33, -7, 1.4, 1.6, 1.4, lit=True)
box("ink", 0, 34.4, -7, 46, 0.6, 0.65)
for x, c in [(-16, "red"), (-13, "sun"), (-10, "sea")]:
    box(c, x, 16.45, 0, 2, 3.6, 2)
    box("foam", x, 20, 0, 2.2, 0.65, 2.2)
    box(c, x, 20.5, 0, 0.7, 1, 0.7)
box("teak", 13, 16.45, 0, 9, 0.6, 6)
for i in range(3):
    box("pine", 13, 17 + i * 0.65, 0, 6, 0.7, 4, 0, i * 8)
# Hand-lettered chalkboard with four miniature food illustrations.
start("menu", food)
img = tile("28253b", 42, 50)
pen = ImageDraw.Draw(img)
letters = dict(
    S="74317",
    H="55755",
    A="25755",
    O="75557",
    R="65765",
    M="57755",
    I="72227",
    C="74447",
    L="44447",
    N="57775",
    G="74557",
    P="75744",
    U="55557",
    B="65656",
)
for i, name in enumerate(["SHAORMA", "MICI", "LANGOȘ", "PORUMB"]):
    y = i * 12 + 3
    for j, ch in enumerate(name):
        for row, n in enumerate(letters["S" if ch == "Ș" else ch]):
            for k in range(3):
                if int(n) & (4 >> k):
                    pen.point((13 + j * 4 + k, y + row + 1), "#fff3cf")
        if ch == "Ș":
            pen.point((14 + j * 4, y + 7), "#fff3cf")
    pen.line((2, y + 9, 39, y + 9), "#534063")
    if i == 0:
        pen.polygon([(2, y), (10, y), (7, y + 8), (5, y + 8)], "#f5ba66")
        pen.line((3, y, 9, y), "#8ccd54", 2)
        pen.line((5, y, 7, y), "#fb4a47")
        pen.line((4, y + 2, 8, y + 5), "#fff1c5", 2)
    elif i == 1:
        for t in (0, 3, 6):
            pen.line((3, y + t, 9, y + t), "#ae5337", 2)
            pen.point((5, y + t), "#ffd058")
    elif i == 2:
        pen.ellipse((2, y, 10, y + 7), "#ef973a")
        pen.ellipse((4, y + 1, 9, y + 5), "#ffe398")
        pen.line((5, y + 3, 8, y + 3), "#fffefa")
    else:
        pen.line((3, y + 6, 9, y), "#ffbd15", 4)
        pen.line((2, y + 7, 8, y + 5), "#86c84c", 2)
        for t in range(3):
            pen.point((5 + t, y + 4 - t), "white")
box("teak", 0, 3, 0, 22, 26, 1.8, art=img)
for s in sides:
    box("pine", s * 11.5, 0, 0, 1.5, 30, 2.2)
    box("oak", s * 10, 0.58, 4, 1.4, 29, 1.7, -16)
    for y in (4, 27):
        bolt(s * 11.5, y, -1.2)
for y in (2.2, 28.5):
    box("oak", 0, y, 0, 24, 1.4, 2.5)
box("pine", 0, 2, -1, 23, 1, 4)
box("foam", 5, 3, -2, 3, 0.6, 0.6)

start("bins", food)
for s, c in [(-1, "sea"), (1, "orange")]:
    x = s * 6.6
    box("coal", x, 0, 0, 11, 15, 11)
    for y in (0.6, 12.4, 14.7):
        box(c, x, y, 0, 11.5, 1.2, 11.5)
    for j in range(5):
        box("teak" if j % 2 else "oak", x + 2.2 * (j - 2), 2, -5.5, 2, 10, 1)
    box(c, x, 4, -6, 7, 6, 0.7)
    if s < 0:
        for i in range(3):
            a = math.radians(i * 120)
            box(
                "foam",
                x + 1.6 * math.sin(a),
                6.6 + 1.6 * math.cos(a),
                -6.5 - i * 0.11,
                3,
                0.8,
                0.4,
                rz=-120 * i,
            )
            box(
                "foam",
                x + 2 * math.sin(a + 0.62),
                6.3 + 2 * math.cos(a + 0.62),
                -6.7 - i * 0.11,
                1,
                1.5,
                0.4,
                rz=-120 * i,
            )
    else:
        box("foam", x, 5, -6.5, 3, 3, 0.5)
        box("foam", x, 8.3, -6.5, 4, 0.65, 0.5)
    for j, col in enumerate(("foam", "aqua", "pink", "sun")):
        u = x + (-2.2 if j % 2 else 2.2)
        z = -2 if j < 2 else 2
        box(col, u, 15, z, 3, 2 + j * 0.45, 3, rz=12 - j * 9)
        box("foam", u, 16.8 + j * 0.45, z, 1.4, 1, 1.4)

start("sofa", stage, "(±.5, .475, −.125) N")
for y in (0, 3):
    for i in range(5):
        box(wood[i % 2], 0, y, (i - 2) * 3, 34, 1, 2.75)
for x in (-15, 0, 15):
    box("teak", x, 0.9, 0, 3, 2.2, 14)
    box("oak", x, 3.8, 6, 2, 12, 2)
for y in (6, 10, 14):
    box("pine", 0, y, 7, 34, 2, 1.4)
for s in sides:
    pad("sea", s * 8, 4, -1.5, 15.6, 3.2, 11.5)
    box("aqua", s * 8, 7, 4, 15.5, 9, 3.3, 12)
    box("foam", s * 8, 14.7, 3, 14, 0.45, 1.5, 12)
    box("pink" if s == 1 else "sun", s * 12, 7.6, 1, 6, 6, 2.8, 17, 0, s * 13)
    box("foam", s * 12, 10, -0.5, 1, 1, 0.5)
    for y in (6.6, 14.6):
        bolt(s * 15, y, 7.8)

start("beanbag", stage, "(0, .475, −.125) N")
for i, (y, w, h, d, z) in enumerate(
    [
        (0, 13, 2, 12, 0),
        (1.8, 16, 3, 15, 0),
        (4.5, 15, 2, 14, 0),
        (6.3, 12, 1.3, 12, 0),
        (7.5, 13, 2, 6, 4),
        (9.3, 11, 2, 5, 5),
        (11, 8, 1.5, 4, 5),
    ]
):
    box("berry" if i < 2 else "pink", 0, y, z, w, h, d)
for s in sides:
    box("pink", s * 6, 5.6, 1, 3.2, 3.6, 10, -16)
    box("berry", s * 6, 8.8, 1, 0.5, 0.5, 9, -16)
box("foam", 0, 4.6, -7.2, 3, 1.5, 0.7)
box("sun", 0, 4.9, -7.7, 1, 1, 0.5)

start("festoon", stage)
box("teak", 0, 0, 0, 3, 49, 3)
for y, w in [(0, 9), (1, 7), (2, 5), (38, 3.5), (46, 3.5)]:
    box("coal", 0, y, 0, w, 1.3, w)
for y in (4, 5, 6, 41, 42, 43):
    box("pine", 0, y, 0, 3.5, 0.83, 3.5)
box("sun", 0, 48, 0, 4, 1.6, 4)
for i in range(6):
    x = 4 + i * 8
    y = 40 + ((x - 24) / 10) ** 2
    box(
        "ink",
        x,
        y,
        0,
        8 * math.hypot(1, (x - 24) / 50) + 0.13,
        0.55,
        0.65,
        rz=math.degrees(math.atan((x - 24) / 50)),
    )
    box("coal", x, y - 1.6, 0, 1.3, 2, 1.3)
    col = ["pink", "lemon", "aqua"][i % 3]
    box(col, x, y - 4, 0, 2.6, 2.6, 2.6, lit=True)
    box(col, x, y - 4.6, 0, 1.5, 0.8, 1.5, lit=True)

start("dj", stage)
box("ink", 0, 0, 0, 34, 16, 13)
for y in (1, 14):
    box("violet", 0, y, 0, 35, 1, 14)
for s in sides:
    box("coal", s * 16, 0, 0, 2.4, 17, 14.4)
    for y in (2, 12):
        bolt(s * 16, y, -7.3)
box("coal", 0, 16, 0, 36, 1.6, 15)
for i in range(19):
    h = [3, 6, 9, 7, 4, 2, 6, 8, 4, 10][i % 10]
    for j in range(h // 2 + 1):
        box(
            ["aqua", "aqua", "violet", "pink", "pink", "lemon"][j],
            (i - 9) * 1.5,
            2.6 + j * 1.8,
            -6.7,
            1.1,
            1.3,
            0.6,
            lit=True,
        )
for s in sides:
    for i, (w, c) in enumerate([(10, "steel"), (9, "ink"), (4, "berry"), (1, "lemon")]):
        box(c, s * 10, 17.55 + i * 0.35, 0, w, 0.45, w)
    for i in range(4):
        box(
            "pink" if i % 2 else "aqua",
            s * (3 + i * 1.6),
            17.55,
            6,
            1,
            0.45,
            1,
            lit=True,
        )
for i in range(5):
    box("ink", i * 1.5 - 3, 17.55, 0, 0.7, 0.25, 8)
    box("foam", i * 1.5 - 3, 17.7, 2 - i % 3 * 2, 1.1, 0.65, 1.4)

start("speakers", stage)
for i in range(2):
    y = 16 * i
    box("coal", 0, y, 0, 15, 15.9, 12)
    for s in sides:
        for t in (0, 14):
            box("ink", s * 6.6, y + t, -0.1, 2.1, 1.8, 12.6)
        box("steel", s * 7.5, y + 7, 0, 0.35, 2, 5)
        box("ink", s * 7.75, y + 7.5, 0, 0.35, 1, 4)
    for j, (w, c) in enumerate(
        [(11, "ink"), (9, "violet"), (8, "coal"), (5, "ink"), (3, "steel")]
    ):
        for t in range(2):
            box(
                c,
                0,
                y + 7.8 - w / 2,
                -6.25 - j * 0.33 - t * 0.14,
                w,
                w,
                0.55,
                rz=45 * t,
            )
    box("aqua", 0, y + 14, -6.25, 4, 0.65, 0.6, lit=True)
    for s in sides:
        for t in (1, 14):
            bolt(s * 6.6, y + t, -6.5)

start("arrows", stage)
box("oak", 0, 0, 0, 2.5, 38, 2.5)
for y in (0, 2, 34):
    box("teak", 0, y, 0, 3.3, 1.6, 3.3)
for i, c in enumerate(("aqua", "pink", "sun")):
    s = (-1) ** i
    y = 12 + i * 8
    box(c, 2 * s, y, -2, 21, 5, 1.8)
    for j in range(4):
        box(c, s * (13 + j), y - 1 + j, -2, 1, 7 - 2 * j, 1.5)
    for x in (-1, 1):
        bolt(x, y + 2, -3)
    box("pine", 0, y + 1, 0, 2.9, 1, 3)
box("sun", 0, 37, 0, 3, 2, 3)

start("planet", stage, "(0, .48, −.125) N")
box("plum", 0, 0, 0, 14, 2, 12)
box("violet", 0, 1.8, 0, 18, 3, 14)
pad("violet", 0, 4.6, -1, 16, 2.7, 12)
for i, (y, w, h) in enumerate(
    [(4, 18, 3), (6.8, 22, 12), (18.6, 18, 2.6), (21, 14, 2.3), (23, 9, 1.5)]
):
    box("plum" if i == 0 else "violet", 0, y, 6, w, h, 4.5)
box("berry", 0, 23.9, 5, 6, 1, 2.8)
for s in sides:
    box("violet", s * 9, 4, 0, 4, 6, 12)
    box("sun", s * 10, 9, 0, 5, 2, 15)
    box("sun", s * 13, 10, 0, 2, 2, 12)
    box("sun", s * 14.5, 11, 0, 1.5, 2, 8)
    box("ink", s * 5, 15, 3.5, 8, 4.5, 1.2)
    box("ink", s * 5, 14.2, 3.4, 6, 1.2, 1.15)
    box("foam", s * 5 + 1, 17, 2.8, 2, 1, 0.4)
    box("berry", s * 8, 19.5, 3.6, 2, 1, 0.6)
box("ink", 0, 16.9, 3.45, 21, 1.25, 1)
box("ink", 0, 10.4, 3.5, 10, 2.1, 1)
box("ink", 0, 9.3, 3.4, 7, 1.4, 1)
box("foam", 0, 11.7, 2.9, 9, 1, 0.55)
box("pink", 0, 9.5, 2.8, 4, 1.2, 0.7)


def scene(name, items, yaw, pitch, size):
    global m, b
    m = Model(name)
    for index, (item, x, z, angle) in enumerate(items):
        src = pack[item][0]
        m.materials.update(src.materials)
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
        box("coal", x + 1.85 * s, 0, 0, 3.6, 10.8, 4)
        box("sea", x + 5.4 * s, 10.8, 0, 3.6, 10.8, 3.6)
    box("sea", x, 10.8, 0, 7.2, 10.8, 3.7)
    box("pine", x, 21.6, 0, 7.2, 7.2, 7.2)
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
    assert len(model.bones) == 1 and model.cube_count() <= 120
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
        ("menu", -39, 18, 12),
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
