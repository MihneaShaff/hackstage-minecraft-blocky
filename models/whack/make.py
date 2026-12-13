"""Generate the midway cabinet, three targets and mallet."""

from pathlib import Path
import sys
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent
ROOT = OUT.parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from bbkit import Model, ramp, texture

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
        kind = {
            "blue": "neon",
            "lemon": "neon",
            "gold": "metal",
            "teal": "metal",
            "plum": "planks",
            "cocoa": "fabric",
            "caramel": "fabric",
            "red": "fabric",
        }.get(k, "painted")
        m.paint(k, kind, color)
    m.stripes("wrap", "fabric", ["43e0ff", "178fb0"], 2)
    return m, m.bone(m.name)


def save(m, yaw=25, pitch=15):
    assert not m.lint(), m.name
    print(m.name, m.cube_count())
    m.save(OUT / (m.name + ".bbmodel"))
    m.render(
        OUT / "preview" / (m.name + ".png"), yaw=yaw, pitch=pitch, background="#96c7da"
    )


def cabinet():
    m, b = model("cabinet")
    c = b.cube
    sign = texture("painted", "361455", 76, 15)
    font = dict(
        D="e99999e",
        I="e44444e",
        L="888888f",
        C="7888887",
        A="699f999",
        P="e99e888",
        **{"-": "000e000", "!": "4444404"}
    )
    d = ImageDraw.Draw(sign)
    for offset, color in [(1, "#bf2e88"), (0, "#fff198")]:
        for i, char in enumerate("DA-I LA CAP!"):
            for y, row in enumerate(font.get(char, "")):
                for x in range(4):
                    if int(row, 16) & (8 >> x):
                        d.point((4 + i * 6 + x, 3 + y + offset), color)
    m.material("sign", sign)
    side = texture("painted", "722bd2", 55, 14)
    # Draw the little planet at the exact resolution of the side panel.
    planet = (
        ".......lllll.......",
        ".....llvvvvvll.....",
        "....lvvhhvvvvvl....",
        "....lvvvvvvvvvl....",
        "...vkkkkkkkkkkkv...",
        "..gvkhkkkvkkkhkvg..",
        ".g.vvkkkvvvkkkvv.g.",
        "g..vppvvvvvvvppv..g",
        ".ggvkvwwwwwwwvkvgg.",
        "...gggvvvvvvvggg...",
        "....lvgggggggvl....",
        "....lvvvvvvvvvl....",
        ".....llvvvvvll.....",
        ".......lllll.......",
    )
    inks = dict(l="plum", v="violet", h="lemon", k="black", p="pink", w="white", g="gold")
    for y, row in enumerate(planet):
        for x, code in enumerate(row):
            if code != ".":
                side.putpixel((18+x, y), tuple(bytes.fromhex(PALETTE[inks[code]])) + (255,))
    d = ImageDraw.Draw(side)
    for x, y in [(5, 5), (12, 9), (42, 4), (48, 8)]:
        d.line((x - 1, y, x + 1, y), "#ffeb79")
        d.line((x, y - 1, x, y + 1), "#fff5de")
    m.material("planet", side)
    panel = texture("metal", "59238d", 76, 8)
    d = ImageDraw.Draw(panel)
    for x in range(6, 71, 8):
        d.rectangle((x - 3, 1, x + 2, 6), "#281443")
        d.rectangle((x - 2, 2, x + 1, 4), "#f5b014")
        d.line((x - 2, 2, x + 1, 2), "#ffeb79")
    m.material("buttons", panel)
    c((-37, 0, -29), (37, 2, 29), "ink")
    c((-39, 2, -30), (39, 3, 30), "blue", light=15)
    c((-38, 3, -30), (38, 11, 30), {"north": "buttons", "*": "plum"}, uv="fit")
    c((-39, 11, -31), (39, 12, 31), "pink")
    c((-36, 12, -31), (36, 13, 31), "black")
    for r, z in enumerate([-20, -2, 16]):
        y = 14 + 3 * r
        # The dark base shows through nine open wells.
        for a, end in [(-36, -28), (-14, -7), (7, 14), (28, 36)]:
            c((a, 13, z - 7), (end, y, z + 7), "violet")
        for dz in [-8, 8]:
            c((-36, 13, z + dz - 1), (36, y, z + dz + 1), "violet")
        for x in [-21, 0, 21]:
            for s in [-1, 1]:
                c(
                    (x - 8, y, z + s * 8 - 1),
                    (x + 8, y + 1, z + s * 8 + 1),
                    "blue",
                    light=15,
                )
                c(
                    (x + s * 8 - 1, y, z - 7),
                    (x + s * 8 + 1, y + 1, z + 7),
                    "blue",
                    light=15,
                )
    for x in (-38, 38):
        c(
            (x - 2, 3, -29),
            (x + 2, 17, 26),
            {"east": "planet", "west": "planet", "*": "berry"},
            uv="fit",
        )
        c((x - 2, 17, -29), (x + 2, 18, 26), "gold")
        c((x - 2, 13, 26), (x + 2, 32, 31), "berry")
        for y in range(20, 32, 5):
            c((x - 1, y, 25), (x + 1, y + 2, 26), "lemon", light=15)
    c((-36, 13, 25), (36, 32, 30), "plum")
    c((-36, 26, 24), (36, 28, 25), "blue", light=15)
    c((-40, 32, 24), (40, 53, 32), "pink")
    c((-38, 35, 23), (38, 50, 24), {"north": "sign", "*": "ink"}, uv="fit", light=15)
    for y in [33, 50]:
        for x in range(-36, 37, 6):
            c(
                (x - 1, y, 23),
                (x + 1, y + 2, 24),
                "lemon" if x % 12 else "white",
                light=15,
            )
    save(m, 28, 23)


def fabric(m, color):
    tones = ramp(color, contrast=0.7)
    for name, i in [("fur", 2), ("sun", 3), ("shade", 0)]:
        m.paint(name, "fabric", tones[i])
    return {"up": "sun", "down": "shade", "*": "fur"}


def mole(m, c, gold):
    color = "f5b014" if gold else "884d3a"
    coat = fabric(m, color)
    belly = ramp("ffdf73" if gold else "d99768", contrast=0.7)
    face = texture("fabric", color, 12, 12)
    d = ImageDraw.Draw(face)
    # Belly, muzzle and paired incisors.
    d.rectangle((3, 8, 8, 11), belly[2])
    d.line((3, 11, 8, 11), belly[1])
    d.rectangle((2, 6, 9, 7), belly[3])
    d.rectangle((3, 7, 8, 8), "#442334")
    d.rectangle((4, 7, 5, 9), "#fff5de")
    d.rectangle((6, 7, 7, 9), "#e4dbe3")
    d.line((4, 9, 7, 9), "#cac2cb")
    d.rectangle((4, 5, 7, 6), "#e14b85")
    d.line((4, 5, 7, 5), "#ff91b2")
    # Dark glasses with a single bridge and a two-pixel glint on each lens.
    d.line((0, 2, 11, 2), "#150f2d")
    for x in [0, 7]:
        d.rectangle((x, 2, x + 4, 3), "#150f2d")
        d.line((x + 1, 4, x + 3, 4), "#30244a")
        d.line((x + 1, 2, x + 2, 2), "#7aeaff")
    m.material("face", face)
    c((-6, 0, -4), (6, 12, 4), dict(coat, north="face"), uv="fit")
    for x in (-4, 4):
        c((x - 1, 12, -1), (x + 1, 14, 1), coat)
        c((x - 1, 1, -6), (x + 1, 4, -4), "lemon" if gold else "caramel")
    if gold:
        crown = texture("metal", "ffb414", 6, 2)
        ImageDraw.Draw(crown).rectangle((2, 0, 3, 1), "#43e0ff")
        m.material("jewel", crown)
        c((-3, 12, -3), (3, 14, 0), {"north": "jewel", "*": "gold"}, uv="fit")
        for x in [-3, -0.5, 2]:
            c((x, 14, -3), (x + 1, 15, -1), "lemon", light=15)


def crab(m, c):
    coat = fabric(m, "e33244")
    face = texture("fabric", "e33244", 10, 9)
    d = ImageDraw.Draw(face)
    d.rectangle((4, 1, 5, 4), "#fff5de")
    d.rectangle((4, 6, 5, 7), "#fff5de")
    for x in (0, 7):
        d.line((x, 7, x + 2, 7), "#af1c44")
    m.material("warning", face)
    c((-5, 0, -4), (5, 9, 4), dict(coat, north="warning"), uv="fit")
    for s in (-1, 1):
        x = s * 3
        eye = texture("painted", "fff5de", 3, 4)
        d = ImageDraw.Draw(eye)
        d.rectangle((1 if s < 0 else 0, 1, 2 if s < 0 else 1, 2), "#140f29")
        name = "left" if s < 0 else "right"
        m.material(name, eye)
        c((x - 1.5, 9, -3), (x + 1.5, 13, 0), {"north": name, "*": "white"}, uv="fit")
        x = s * 5
        c((x - 2, 3, -6), (x + 2, 7, -4), "orange")
        for dx in (-2, 1):
            c((x + dx, 7, -6), (x + dx + 1, 9, -4), coat)


def target(name):
    m, b = model(name)
    gold = name == "mole_gold"
    if name == "bomb":
        crab(m, b.cube)
    else:
        mole(m, b.cube, gold)
    stars = m.bone(m.name + "_stars", pivot=(0, 16, 0))
    flash = Image.new("RGBA", (5, 5))
    d = ImageDraw.Draw(flash)
    d.polygon(
        [(2, 0), (3, 1), (4, 2), (3, 3), (2, 4), (1, 3), (0, 2), (1, 1)], "#f5b014"
    )
    d.line((2, 1, 2, 3), "#fff5de")
    d.line((1, 2, 3, 2), "#fff5de")
    m.material("flash", flash)
    for x in [-6, 0, 6]:
        y = 16 if x else 19
        stars.cube(
            (x - 2.5, y - 2.5, -1),
            (x + 2.5, y + 2.5, 0),
            {"north": "flash", "south": "flash"},
            uv="fit",
            light=15,
        )
    tiny = (0.001,) * 3
    for action, length, loop in [
        ("idle", 1, "loop"),
        ("pop", 0.18, "hold"),
        # Keep the target below the deck until its tracker closes. Reverting
        # to the bind pose would also make the unscaled hit stars visible.
        ("hit", 0.34, "hold"),
        ("hide", 0.2, "hold"),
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
            a.move(b, {0: (0, 0, 0), 0.12: (0, 0, 0), 0.34: (0, -13, 0)})
        else:
            # Fit even the 15-unit crown under the well floor (y=13) in
            # the back row (y=20), without crossing ground in front (y=14).
            hidden, shown = (0, length) if action == "pop" else (length, 0)
            a.move(b, {hidden: (0, -13, 0), shown: (0, 0, 0)})
            a.scale(b, {hidden: (1, 0.35, 1), shown: (1, 1, 1)})
    assert not m.lint(), m.name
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
    c((-1, 8, -1), (1, 12, 1), "plum")
    c((-2, 0, -2), (2, 8, 2), "wrap")
    c((-2, 12, -2), (2, 14, 2), "gold")
    c((-6, 14, -4), (6, 22, 4), "pink")
    for x in [-7, 6]:
        c((x, 13, -5), (x + 1, 23, 5), "gold")
    for x in [-9, 7]:
        c((x, 14, -4), (x + 2, 22, 4), "teal")
    save(m)


cabinet()
for variant in ["mole", "mole_gold", "bomb"]:
    target(variant)
hammer()
