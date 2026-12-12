"""Generate the midway cabinet, three targets and mallet."""

from pathlib import Path
import sys
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent
ROOT = OUT.parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from bbkit import Model, noise

PALETTE = dict(
    ink="281443",
    plum="59238d",
    violet="8a3ffc",
    pink="ff5fb0",
    berry="c62a83",
    orange="ff8237",
    gold="f5b014",
    lemon="ffeb79",
    white="fff5de",
    blue="43e0ff",
    teal="178fb0",
    cocoa="894536",
    caramel="cc7850",
    black="140f29",
    red="ed344c",
)


def model(name):
    m = Model("whack_" + name)
    for k, color in PALETTE.items():
        im = noise(color, 6, 32, 24)
        d = ImageDraw.Draw(im, "RGBA")
        for y, shade in [(13, 18), (18, 30), (22, 40)]:
            # Paint stepped shadows into the material.
            for j in range(y, 24):
                for i in range(32):
                    im.putpixel(
                        (i, j),
                        tuple(max(0, c - shade // 2) for c in im.getpixel((i, j))[:3])
                        + (255,),
                    )
        d.line((0, 0, 31, 0), tuple(min(255, c + 32) for c in im.getpixel((0, 0))[:3]))
        m.material(k, im)
    return m, m.bone(m.name)


def save(m, yaw=25, pitch=15):
    print(m.name, m.cube_count())
    m.save(OUT / (m.name + ".bbmodel"))
    m.render(
        OUT / "preview" / (m.name + ".png"), yaw=yaw, pitch=pitch, background="#96c7da"
    )


def cabinet():
    m, b = model("cabinet")
    c = b.cube
    sign = noise("361455", 6, 75, 15)
    font = dict(
        D="e99999e",
        Ă="699f999",
        I="e44444e",
        L="888888f",
        C="7888887",
        A="699f999",
        P="e99e888",
        **{"-": "000e000", "!": "4444404"}
    )
    d = ImageDraw.Draw(sign)
    for offset, color in [(1, "#bf2e88"), (0, "#fff198")]:
        for i, char in enumerate("DĂ-I LA CAP!"):
            for y, row in enumerate(font.get(char, "")):
                for x in range(4):
                    if int(row, 16) & (8 >> x):
                        d.point((4 + i * 6 + x, 5 + y + offset), color)
    d.line([(10, 1), (11, 2), (12, 2), (13, 1)], "#fff198")
    m.material("sign", sign)
    side = noise("722bd2", 7, 48, 24)
    side.alpha_composite(
        Image.open(ROOT / "plugins/nibiru-ui/art/mascot.png").convert("RGBA"), (8, 0)
    )
    m.material("planet", side)
    for y, h, w, z, k in [
        (0, 2, 37, 29, "ink"),
        (2, 1, 39, 30, "blue"),
        (3, 8, 38, 30, "plum"),
        (11, 1, 39, 31, "pink"),
        (12, 1, 39, 31, "ink"),
    ]:
        c((-w, y, -z), (w, y + h, z), k, uv="fit")
    for x in range(-32, 33, 8):
        c((x - 3, 4, -30.6), (x + 3, 10, -30), "violet")
        c((x - 2, 7, -31), (x + 2, 9, -30.6), "gold", light=15)
    for r, z in enumerate([-20, -2, 16]):
        y = 14 + 3 * r
        # Four piers and two crossbars leave real 14-unit openings.
        for a, end in [(-37, -28), (-14, -7), (7, 14), (28, 37)]:
            c((a, 13, z - 8.9), (end, y, z + 8.9), "violet", uv="fit")
        for dz in [-8, 8]:
            c((-37, 13, z + dz - 0.95), (37, y, z + dz + 0.95), "violet")
        for x in [-21, 0, 21]:
            c((x - 7, 13, z - 7), (x + 7, y - 0.25, z + 7), "black")
            for s in [-1, 1]:
                c(
                    (x - 8, y, z + s * 7.9 - 0.8),
                    (x + 8, y + 0.65, z + s * 7.9 + 0.8),
                    "blue",
                    light=15,
                )
                c(
                    (x + s * 7.9 - 0.8, y, z - 7),
                    (x + s * 7.9 + 0.8, y + 0.65, z + 7),
                    "teal",
                )
    for s in [-1, 1]:
        x = s * 38
        c(
            (x - 2, 3.2, -29),
            (x + 2, 17, 26),
            {"side": "planet", "north": "berry", "south": "berry", "*": "pink"},
            uv="fit",
        )
        c((x - 2.2, 17, -29.2), (x + 2.2, 18, 26.2), "gold")
        c((x - 2, 13, 26.3), (x + 2, 48, 31), "berry")
        for y in range(21, 46, 6):
            c((x - 1, y, 25.6), (x + 1, y + 2, 26.3), "lemon", light=15)
    c((-36, 13, 25.1), (36, 33, 30), "plum", uv="fit")
    c((-36, 26, 24.5), (36, 28, 25.1), "blue", light=15)
    c((-40, 32, 24), (40, 53, 32), "pink", uv="fit")
    c((-38, 35, 23), (38, 50, 24), {"north": "sign", "*": "ink"}, uv="fit", light=15)
    for y in [33, 50.4]:
        for x in range(-36, 37, 6):
            c(
                (x - 1, y, 23),
                (x + 1, y + 2, 24),
                "lemon" if x % 12 else "white",
                light=15,
            )
    save(m, 28, 23)


def target(name):
    m, b = model(name)
    c = b.cube
    bomb = name == "bomb"
    gold = name == "mole_gold"
    coat, trim = (
        ("red", "orange")
        if bomb
        else ("gold", "lemon") if gold else ("cocoa", "caramel")
    )
    c((-5, 0, -4), (5, 11, 4), coat, uv="fit")
    c((-4, 11, -3), (4, 12, 3), trim)
    c((-4, 1, -4.3), (4, 5, -4), trim)
    for s in (-1, 1):
        x = s * 3
        if bomb:
            c((x - 1, 10, -4.2), (x + 1, 14, -2), "white")
            c((x - 0.7, 11, -4.5), (x + 0.7, 13, -4.2), "black")
            x = s * 5.5
            c((x - 1.4, 4, -5), (x + 1.4, 8, -2), "orange")
            for dx in (-0.8, 0.8):
                c((x + dx - 0.6, 8, -4.9), (x + dx + 0.6, 10, -2.1), "red")
        else:
            c((x - 1, 10, 0), (x + 1, 13, 2), coat)
            c((x - 0.7, 11, -0.3), (x + 0.7, 12.5, 0), "pink")
            c((x - 2, 7, -4.8), (x + 2, 10, -4), "black")
            c((x - 1.6, 9, -5), (x - 0.2, 9.6, -4.8), "blue", light=15)
            c((s * 0.8 - 0.7, 3.5, -5), (s * 0.8 + 0.7, 6, -4.3), "white")
            c((s * 5 - 1, 1, -4), (s * 5 + 1, 4, -1), trim)
    if bomb:
        c((-1, 5, -4.6), (1, 9, -4), "white", light=15)
        c((-1, 2, -4.6), (1, 4, -4), "white", light=15)
    else:
        c((-2, 8, -4.7), (2, 9, -4), "black")
        c((-2, 5.5, -5.7), (2, 7.5, -4), "pink")
        if gold:
            c((-3, 12, -2), (3, 13, 0), "orange")
            for x in [-2, 0, 2]:
                c((x - 0.6, 13, -2), (x + 0.6, 14.5, 0), "lemon", light=15)
    stars = m.bone(m.name + "_stars", pivot=(0, 16, 0))
    for x in [-6, 0, 6]:
        y = 16 if x else 19
        stars.cube((x - 2, y, -1), (x + 2, y + 1, 0), "lemon", light=15)
        stars.cube((x - 0.5, y - 1.5, -1.1), (x + 0.5, y + 2.5, 0.1), "lemon", light=15)
    tiny = (0.001,) * 3
    for action, length, loop in [
        ("idle", 1, "loop"),
        ("pop", 0.18, "hold"),
        ("hit", 0.34, "once"),
        ("hide", 0.2, "once"),
    ]:
        a = m.animation(action, length, loop)
        a.scale(
            stars,
            (
                {0: tiny, 0.08: (1,) * 3, 0.24: (1,) * 3, 0.34: tiny}
                if action == "hit"
                else {0: tiny}
            ),
        )
        if action == "idle":
            a.rotate(b, {0: (0, 0, -4), 0.5: (0, 0, 4), 1: (0, 0, -4)})
        elif action == "hit":
            a.scale(b, {0: (1,) * 3, 0.08: (1.1, 0.45, 1.1), 0.34: (0.8, 0.3, 0.8)})
            a.move(b, {0: (0, 0, 0), 0.12: (0, 0, 0), 0.34: (0, -10, 0)})
        else:
            down, up = (0, -15, 0), (0, 0, 0)
            a.move(
                b, {0: down, length: up} if action == "pop" else {0: up, length: down}
            )
    print(m.name, m.cube_count())
    m.save(OUT / (m.name + ".bbmodel"))
    m.render(
        OUT / "preview" / (m.name + ".png"),
        anim="idle",
        time=0.25,
        yaw=22,
        pitch=10,
        size=720,
    )
    if gold:
        m.render(
            OUT / "preview" / "bonus.png",
            anim="idle",
            time=0.4,
            yaw=24,
            pitch=10,
            player=False,
        )


def hammer():
    m, b = model("hammer")
    c = b.cube
    c((-1, 0, -1), (1, 17, 1), "violet")
    for y in [0, 2, 4, 6, 12]:
        c((-1.3, y, -1.3), (1.3, y + 1, 1.3), "blue")
    c((-6, 14, -4), (6, 22, 4), "pink", uv="fit")
    for s in [-1, 1]:
        for x, w, k in [(4, 0.6, "lemon"), (6.7, 0.7, "berry"), (8, 0.6, "blue")]:
            c((s * x - w, 13.6, -4.4), (s * x + w, 22.4, 4.4), k)
    save(m)


cabinet()
for variant in ["mole", "mole_gold", "bomb"]:
    target(variant)
hammer()
