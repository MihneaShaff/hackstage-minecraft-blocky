"""Generate NEBUNIRU seaside plants and their scale studies."""

import sys
from copy import deepcopy
from pathlib import Path
from math import sin, pi
import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "tools"))
from bbkit import Model, noise, tile, _rot

PACK = []
PALETTE = {
    "jade": "114438 176349 228257 46ae63 91d768",
    "lime": "285333 397636 63a33f 95c94a c9ec71",
    "olive": "535125 818138 a7ac4c d2cb68 ffe498",
    "ice": "194953 27706b 3f9990 78cbb1 c3f3cb",
    "mint": "195346 23795a 47a769 7bd58a cae98d",
    "cosmos": "301653 532299 8a3ffc d458ff 43e0ff",
    "fire": "a22f35 dc4734 ff752d ffac39 ffee89",
    "rose": "99265e d43775 ff5fb0 ff99c4 ffded7",
}


def start(name, site):
    m = Model("veg_" + name)
    PACK.append((m, site))
    return m.bone(m.name + "_base")


def sway(b, length):
    b.model.animation("idle", length).rotate(
        b,
        {
            length
            * i
            / 8: (
                (0, 0, 0)
                if i in (0, 8)
                else (round(1.2 * sin(pi * i / 2), 3), 0, round(3 * sin(pi * i / 4), 3))
            )
            for i in range(9)
        },
    )


def solid(b, c):
    if isinstance(c, str) and c.startswith("#"):
        key = "c" + c[1:]
        if key not in b.model.materials:
            b.model.material(key, noise(c, 7))
        return key
    return c


def box(b, p, d, c, r=(0, 0, 0), lit=False):
    p = np.array(p)
    b.cube(
        p - np.array(d) / 2,
        p + np.array(d) / 2,
        solid(b, c),
        rotation=r,
        light=15 if lit else 0,
    )


def shoot(b, p, a, e, h, w, c, depth=None):
    r = (90 - e, a, 0)
    v = _rot(r) @ np.array([0, h, 0])
    box(b, np.array(p) + v / 2, (w, h, depth or w), c, r)
    return p + v


def leaf(b, p, a, e, h, w, col="jade", shape="spear"):
    # Local Y runs from petiole to tip. Mirror the cutouts on the reverse face.
    W, H = max(3, round(w / 2) * 2 + 1), round(h)
    key = f"{shape}_{col}_{W}_{H}"
    if key not in b.model.materials:
        pic = tile((0, 0, 0, 0), W, H)
        tones = ["#" + s for s in PALETTE[col].split()]
        for y in range(H):
            t = (y + 0.5) / H
            radius = (
                {
                    "spear": (1 - t) ** 0.55,
                    "heart": sin(pi * t**0.73) ** 0.52,
                    "root": 0.18 + 0.82 * t,
                    "mid": 1 - 0.13 * t,
                    "end": 0.9 * (1 - t) ** 0.6,
                    "blade": min(1, 1.9 * (1 - t)),
                }[shape]
                * W
                / 2
            )
            for x in range(W):
                d = abs(x - W // 2)
                vein = y - d // 2
                if d > radius:
                    continue
                if (
                    shape == "heart"
                    and d >= 2
                    and (vein % 4 == 1 or (d == 2 and y == H // 2))
                ):
                    continue
                if (
                    shape in ("mid", "root", "end")
                    and d > 1
                    and vein % 4 == 0
                    and d > radius * (0.22 if vein % 8 else 0.55)
                ):
                    continue
                tone = (
                    1
                    + int(t > 0.28)
                    + int(t > 0.78)
                    + int(vein % 4 == 1)
                    - int(d + 1 > radius)
                )
                if shape == "spear" and d + 1 > radius:
                    tone = 3
                if not d:
                    tone = 3 + int(t > 0.43)
                pic.putpixel(
                    (x, H - 1 - y),
                    tuple(bytes.fromhex(tones[min(4, tone)][1:])) + (255,),
                )
        b.model.material(key, pic)
    p = np.array(p, dtype=float)
    r = (90 - e, a, 0)
    b.cube(
        p - [w / 2, 0, 0.19],
        p + [w / 2, h, 0.19],
        {"north": key, "south": key, "*": None},
        rotation=r,
        origin=p,
        uv="fit",
    )
    return p + _rot(r) @ np.array([0, h, 0])


def tuft(b, p, n, h, w, col, low=20, shape="blade"):
    for i in range(n):
        leaf(
            b,
            p,
            137.51 * i + 11,
            low + (82 - low) * i / n,
            h * (0.78 + 0.1 * (i % 4)),
            w,
            col[i % len(col)],
            shape,
        )


def palm(name, n, lean, width, size, party=False):
    b = start(name, "Promenade lights" if party else "Beach clusters, lean toward sea")
    bark = noise("#a36a44", 11, 20, 16)
    pen = ImageDraw.Draw(bark)
    for x in range(20):
        y = 2 + abs(x % 8 - 4) // 2
        pen.line((x, y, x, y + 1), "#694133")
        pen.point((x, y + 2), "#e2ab6a")
        pen.line((x, 14, x, 15), "#774835")
        if x % 4 == 1:
            pen.line((x, 7, x, 10), "#885039")
    b.model.material("bark", bark)
    p = np.zeros(3)
    for i in range(5):
        shoot(
            b, (0, width * 0.7, 0), 72 * i, -33, width * 1.12, width * 0.44, "#855139"
        )
    last = None
    for i in range(n):
        r = (0, 0, -lean * (0.18 + sin(pi * i / n)))
        w = width * (1 - 0.38 * i / n)
        mat = {"side": "bark", "*": solid(b, "#815136")}
        box(b, p + _rot(r) @ [0, 6, 0], (w, 14, w), mat, r)
        if party:
            for j in range(3):
                t = i * 3 + j
                corner = _rot((0, t * 90, 0)) @ [w * 0.54, 1 + j * 4, w * 0.54]
                lamp = p + _rot(r) @ corner
                if last is not None:
                    dx, dy, dz = lamp - last
                    shoot(
                        b,
                        last,
                        np.degrees(np.arctan2(dx, dz)),
                        np.degrees(np.arctan2(dy, np.hypot(dx, dz))),
                        np.linalg.norm(lamp - last) + 0.25,
                        0.78,
                        "#452345",
                    )
                last = lamp
                if t % 2 == 0:
                    box(
                        b,
                        lamp,
                        (2.9, 3.2, 2.9),
                        ["#ff5fb0", "#43e0ff", "#f5b014", "#f5f1ea"][i % 4],
                        (0, 20, 0),
                        True,
                    )
        p = p + _rot(r) @ [0, 12, 0]
    box(b, p, (10, 9, 10), "#614529", (0, 25, 0))
    for a in (55, 178, 282):
        box(b, p + _rot((0, a, 0)) @ [0, -4, 6], (6, 7, 6), "#a36028", (20, a, 0))
    crown = b.bone(b.model.name + "_crown", p)
    sway(crown, 4 + n * 0.15)
    for i in range(10 if party else 12):
        upper = i >= (7 if party else 8)
        a = (
            i * (360 / 7 if party else 45) + size * 23
            if not upper
            else i * (120 if party else 90) + size * 23 + 20
        )
        q = p
        for j, e in enumerate((62, 29, -17) if upper else (27, -6, -49)):
            h = size * (0.72 if upper else 1) * (1 + 0.08 * (i % 3)) * [16, 21, 19][j]
            angle = a + j * 5
            if (not party and j < 2) or (party and j == 1 and i < 7):
                shoot(
                    crown, q, angle, e, h + 0.3, 1.25, "#9eb649" if upper else "#548035"
                )
            q = leaf(
                crown,
                q,
                angle,
                e,
                h,
                19 * size,
                "lime" if upper or i == 3 else "jade",
                ["root", "mid", "end"][j],
            )


palm("palm_tall", 10, 21, 12, 1.13)
palm("palm_medium", 7, -13, 11, 0.95)
palm("palm_short", 4, 9, 16, 0.82)
palm("palm_festival", 8, 12, 11, 1, True)

b = start("dune_grass", "Dry sand ridges")
for x, z, h in [(-5, 1, 11), (4, 3, 14), (1, -3, 9)]:
    tuft(b, (x, 0.2, z), 6, h, 3, ["olive", "lime"], 36)
    q = shoot(b, (x, 0, z), x * 22, 72, h * 1.1, 0.65, "#bc974c")
    shoot(b, q, x * 22, 67, 4, 1.35, "#fbd991")

b = start("stuf", "Lagoon margins")
sway(b, 5.6)
for i in range(5):
    p = (i * 3 - 6, 0, (i * 5) % 9 - 4)
    a = i * 137
    q = shoot(b, p, a, 80, 24 + i * 7 % 13, 1, "#91aa49")
    shoot(b, q, a, 80, 6, 2.4, "#9f5532")
    for j in range(3):
        leaf(
            b,
            p,
            a + j * 115,
            47 + j * 13,
            15 + j * 6,
            3,
            ["jade", "olive", "lime"][j],
            "blade",
        )

b = start("sea_holly", "Dune edges")
tuft(b, (0, 0.2, 0), 9, 10, 5, ["ice", "mint"])
for i, a in enumerate((30, 150, 270)):
    p = shoot(b, (0, 0, 0), a, 64, 13 + i * 3, 1, "#609d89")
    for j in range(4):
        leaf(b, p, a + j * 90, 15, 5, 3, "ice")
    box(b, p + [0, 1.6, 0], (3.6, 4, 3.6), "#857bdb", (0, a, 0))
    box(b, p + [0, 3.7, 0], (2.6, 1, 2.6), "#c3c4ff", (0, a, 0))

b = start("driftwood", "High tide line, long axis east–west")
p = (-15, 3, 2)
for i, a in enumerate((115, 87, 68)):
    q = shoot(b, p, a, (-1, 5, 13)[i], 11, 6 - i, "#bd956d")
    shoot(b, p, a, (-1, 5, 13)[i], 10.7, 6.3 - i, "#d4b28b", 3)
    if i:
        shoot(b, p, a + 54, 22, 10 - i, 3, "#ae825e")
    p = q
for x in (-7, 6):
    tuft(b, (x, 0.2, -4), 7, 9, 3, ["olive", "lime"], 34)

b = start("agave", "Resort gravel beds")
tuft(b, (0, 0.3, 0), 18, 17, 6, ["ice", "mint", "ice"], 14, "spear")
for i in range(6):
    shoot(b, (0, 0.5, 0), 137.51 * i + 11, 14 + 68 * i / 18, 9, 1.6, "#347d6b")

b = start("monstera", "Shaded garden")
for i in range(10):
    a = 137.51 * i
    p = shoot(b, (0, 0, 0), a, 46 + 4 * i, 9 + i * 1.6, 1.3, "#37865a")
    leaf(b, p, a, -22 + 6 * i, 17, 13, ["jade", "mint", "jade"][i % 3], "heart")

b = start("paradise", "Poolside flower beds")
tuft(b, (0, 0.2, 0), 12, 21, 7, ["jade", "mint"], 23)
for i, a in enumerate((65, 188, 292)):
    p = shoot(b, (0, 0, 0), a, 71, 22 + i * 4, 1.2, "#578f49")
    leaf(b, p, a, 9, 11, 4, "cosmos")
    for j in range(3):
        leaf(b, p, a + j * 17, 34 + j * 26, 8 + j, 3, "fire")

b = start("lavender", "Path border, repeat every 2 blocks along X")
for k, colors in enumerate(
    [["#6d3896", "#9852d8", "#ce91ff"], ["#9053bf", "#b574f8", "#ecbbff"]]
):
    petals = tile(colors[0], 3, 7)
    for y in range(7):
        for x in range(3):
            petals.putpixel(
                (x, y), tuple(bytes.fromhex(colors[(x + y * 2) % 3][1:])) + (255,)
            )
    b.model.material(f"petals{k}", petals)
for i in range(5):
    p = (6 * i - 12, 0.2, 0)
    tuft(b, p, 3, 9, 4, ["mint", "ice"], 38)
    for j in range(2 if i in (0, 4) else 1):
        a = i * 137 + j * 180
        q = shoot(b, p, a, 70, 10 + (i * 3 + j) % 5, 0.85, "#589456")
        shoot(b, q, a, 70, 7, 3, f"petals{j}")

b = start("oleander", "Pink garden hedge")
for i in range(6):
    a = i * 137
    p = shoot(b, (0, 0, 0), a, 38 + i * 8, 18 + i, 1.7, "#736036")
    for j in range(3):
        leaf(
            b,
            p * (0.48 + j * 0.21),
            a + j * 115,
            17 + j * 16,
            16,
            7,
            ["jade", "lime", "jade"][j],
        )
    pic = tile((0, 0, 0, 0), 8, 8)
    for y, row in enumerate(
        [
            "..pp..p.",
            ".pllpppl",
            "pplpppll",
            "lppyypp.",
            ".ppygppp",
            "plppppll",
            ".ppplpp.",
            "..lpp...",
        ]
    ):
        for x, v in enumerate(row):
            if v != ".":
                pic.putpixel(
                    (x, y),
                    dict(
                        p=(255, 95, 176),
                        l=(255, 162, 200),
                        y=(255, 215, 100),
                        g=(215, 65, 112),
                    )[v]
                    + (255,),
                )
    b.model.material("floret", pic)
    box(b, p + [0, 3, 0], (8, 8, 7), "floret", (15, a, 0))

b = start("vines", "Pergola underside, attach at top centre")
sway(b, 5.2)
box(b, (0, -0.7, 0), (22, 1.4, 2), "#406031")
for i in range(4):
    p = (i * 6 - 9, -0.6, 0)
    h = [21, 34, 17, 27][i]
    q = shoot(b, p, 90, -87, h, 1, "#518039")
    for j in range(6):
        leaf(
            b,
            p + (q - p) * j / 6,
            68 + j * 161 + i * 43,
            -43 - j * 5,
            9,
            7,
            ["jade", "lime", "mint"][j % 3],
            "heart",
        )

b = start("nebun", "PLAJĂ photo spots, shades face north")
tuft(b, (0, 0.3, 0), 8, 16, 5, ["lime", "jade"])
skin = noise("#9ac338", 6, 16, 18)
for y in range(18):
    for x in range(16):
        d = abs(x % 6 - 3) + abs(y % 6 - 3)
        if d == 3:
            skin.putpixel((x, y), (104, 155, 47, 255))
        if d == 2 and y % 6 < 3:
            skin.putpixel((x, y), (210, 229, 79, 255))
b.model.material("skin", skin)
box(b, (0, 8.5, 0), (13, 17, 11), "skin")
box(b, (0, 17, 0), (11, 5, 9), "#afd652")
tuft(b, (0, 19, 0), 9, 12, 5, ["mint", "lime", "jade"])
for s in (-1, 1):
    box(b, (4 * s, 12, -6.2), (7, 5, 1.6), "#27183f", (0, 0, 6 * s))
    box(b, (4 * s + 1, 12.4, -7.1), (1, 3, 0.4), "#43e0ff", (0, 0, -29))
    box(b, (6.8 * s, 13, -2), (1, 1, 8), "#27183f")
box(b, (0, 14, -6.5), (16, 1.3, 1.5), "#2a1548")
box(b, (0, 7, -5.7), (5, 1, 0.6), "#f5f1ea", (0, 0, 9))
box(b, (2.6, 7.8, -5.8), (1, 1, 0.55), "#f5f1ea")

b = start("orbit_bloom", "Planets area")
tuft(b, (0, 0.2, 0), 9, 15, 6, ["cosmos", "ice"], 18, "spear")
for i in range(5):
    a = i * 137
    p = shoot(b, (0, 0, 0), a, 49 + i * 9, 13 + i * 2, 2, "#572796")
    p = shoot(b, p, a + 58, 30 + i * 10, 8, 1.5, "#ac55ee")
    box(b, p, (5, 2, 5), "#ff5fb0", (0, a, 0))
    box(b, p + [0, 2, 0], (3.5, 3.5, 3.5), "#43e0ff", (25, a, 28), True)


def study(m):
    # bbkit's stock player is 32 units tall. Draw a 28.8-unit visitor in preview copies only.
    view = deepcopy(m)
    visitor = view.bone("visitor")
    x = min(q[0][:, 0].min() for q in m._quads(m._atlas()[1], None, 0)) - 16
    y = -43 if m.name == "veg_vines" else 0
    for side in (-1, 1):
        box(visitor, (x + side * 1.85, y + 5.4, 0), (3.6, 10.8, 3.6), "#414176")
        box(visitor, (x + side * 5.45, y + 15, 0), (3.5, 8, 3.5), "#dfa37c")
        box(visitor, (x + side * 5.45, y + 19.5, 0), (3.6, 4, 3.7), "#39bac5")
    box(visitor, (x, y + 16.2, 0), (7.2, 10.8, 3.6), "#39bac5")
    box(visitor, (x, y + 25.2, 0), (7.2, 7.2, 7.2), "#dfa37c")
    box(visitor, (x, y + 28, 0), (7.4, 1.6, 7.4), "#663e39")
    return view


def build():
    scene = Model("nursery")
    group = scene.bone("display")
    layout = [
        (73, 65),
        (-30, 84),
        (175, 40),
        (-158, 64),
        (137, -10),
        (87, 12),
        (112, -13),
        (65, -17),
        (20, -6),
        (-14, 14),
        (-64, 13),
        (-90, -18),
        (-130, 7),
        (-191, 38),
        (9, -42),
        (-38, -54),
    ]
    rows = []
    for (m, site), (x, z) in zip(PACK, layout):
        print(m.name, m.cube_count())
        assert m.cube_count() <= (90 if "palm" in m.name else 30)
        m.save(HERE / (m.name + ".bbmodel"))
        view = study(m)
        for label, yaw, pitch in [("front", 21, 15), ("back", 143, 29)]:
            view.render(
                player=False,
                path=HERE / "preview" / f"{m.name}_{label}.png",
                yaw=yaw,
                pitch=pitch,
                size=680,
                background="#ffe6bf",
            )
        points = np.concatenate([q[0] for q in m._quads(m._atlas()[1], None, 0)])
        dims = " × ".join(f"{d:.2f}" for d in np.ptp(points, axis=0) / 16)
        anim = f"idle {m.animations['idle'].length:g}s" if m.animations else "—"
        rows.append(
            f"| {m.name} | {dims} | {m.cube_count()} | {len(m.bones)} | {anim} | {site} |"
        )
        offset = np.array([x, 43 if m.name == "veg_vines" else 0, z])
        for key, pic in m.materials.items():
            scene.material(m.name + key, pic)
        for bone in m.bones.values():
            for c in bone.cubes:
                mat = c["material"]
                if isinstance(mat, dict):
                    mat = {k: m.name + v if v else None for k, v in mat.items()}
                else:
                    mat = m.name + mat
                group.cube(
                    c["frm"] + offset,
                    c["to"] + offset,
                    mat,
                    c["rotation"],
                    c["origin"] + offset,
                    c["uv"],
                    c["light"],
                )
    study(scene).render(
        player=False,
        path=HERE / "preview" / "collection.png",
        yaw=0,
        pitch=13,
        size=2000,
        background="#ffe6bf",
    )
    path = HERE / "preview" / "collection.png"
    Image.open(path).crop((0, 470, 2000, 1530)).save(path)
    (HERE / "README.md").write_text("""# NEBUNIRU seaside nursery

Run `python make.py` with NumPy and Pillow to rebuild the models and previews. Each preview includes a 1.8 m visitor for scale.

Place at ground centre unless indicated. +Y is up and the front faces north (−Z). Dimensions are unanimated bounding boxes in blocks. Rotate neighbouring palms to vary their lean.

| Model | X × Y × Z | Cubes | Bones | Loop | Placement |
|---|---|---:|---:|---|---|
""" + "\n".join(rows) + "\n")


if __name__ == "__main__":
    build()
