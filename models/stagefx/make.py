"""Run with Python, Pillow and numpy. All swatches are painted at model resolution."""
from pathlib import Path
import sys

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "tools"))
from bbkit import FACES, Model

GRAPHITE = ("#121224", "#232539", "#35394b", "#545969", "#89909b")
RUBBER = ("#111024", "#1b1c2a", "#292b39", "#363942", "#515456")
STEEL = ("#30324e", "#545e79", "#8d93a6", "#c0cad1", "#f5f1ea")
ICE = ("#142760", "#1957a8", "#149bd2", "#43e0ff", "#ebfffb")
AMBER = ("#702344", "#c44235", "#ff8a3d", "#ffcf57", "#fff9e0")
PINK = ("#421960", "#8a28a0", "#e03ac8", "#ff5fb0", "#fff0ce")
ZERO = (0, 0, 0)
UNIT = (1, 1, 1)


def paint(w, h, style, face):
    """Separate swatches for lids, soles and vertical panels, including small fittings."""
    up, down = face == "up", face == "down"
    metal = style in ("alloy", "pipe", "frost")
    p = STEEL if metal else RUBBER if style in ("boot", "grille") else GRAPHITE
    glow = {"ice": ICE, "pink": PINK, "bulb": AMBER, "lens": ICE,
            "standby": ("#15172b", "#1a2543", "#213959", "#28587a", "#598fb0")}
    image = Image.new("RGBA", (w, h))
    px = image.load()
    for y in range(h):
        for x in range(w):
            left, bottom = min(x, w-1-x), h-1-y
            shade = 3 if up else 1 if down else 2
            if left == 0 or y == 0 or bottom == 0:
                shade = 1 if up or (y == 0 and not down) else 0
            elif y == 1 or x == 1:
                shade = 3 if not up else 4
            elif bottom == 1:
                shade = 1
            if style == "boot" and left > 1 and min(y, bottom) > 1:
                # Stagger pairs of tread marks. Leave a strip of rubber
                # between rows so distant bases do not shimmer.
                shade -= int(y % 3 == 2 and (x + 2*(y//3)) % 5 < 2)
            color = p[shade]
            if style in ("pipe", "tank", "frost", "tube") and not (up or down):
                shade = (0 if left == 0 or bottom == 0 else 1 if left == 1 else
                         4 if x == w//2-1 else 3 if x <= w//2 else 2)
                color = p[min(shade, 2) if y == 0 else shade]
                if style == "frost" and y in (2, 3) and left:
                    color = ICE[min(3, shade)]
            if style in ("vent", "grille") and left >= 2 and min(y, bottom) >= 2:
                if style == "vent":
                    color = p[(0, 1, 3)[(y-2) % 3]]
                else:
                    # Two-pixel perforations in offset rows.
                    color = p[0 if y % 2 == 0 and (x+y) % 4 < 2 else 2]
            if style == "hazard" and not (up or down) and bottom and y:
                color = (AMBER[3 if y == 1 else 2] if (x+y) % 6 < 3 else p[1])
            if style in glow:
                ramp = glow[style]
                if style in ("bulb", "lens", "standby"):
                    dx, dy = x+.5-w/2, y+.5-h/2
                    r = (dx*dx + dy*dy)**.5
                    if r > w/2:
                        continue
                    idx = 0 if r > w/2-1 else 1 if dy > h/4 else 2 if dx > 0 else 3
                    color = ramp[4 if r <= 1 or (x == w//3 and y == h//3) else idx]
                else:
                    color = ramp[1 if not left else 4 if y == h//2 else 2 if not bottom else 3]
            px[x, y] = rgba(color)
    draw = ImageDraw.Draw(image)
    if style in ("pipe", "tube") and up and w >= 5:
        draw.ellipse((0, 0, w-1, h-1), fill=STEEL[2], outline=STEEL[1])
        draw.ellipse((1, 1, w-2, h-2), fill=RUBBER[0])
        draw.line((w//2-1, h-2, w//2, h-2), fill=STEEL[4])
    if style in ("panel", "vent", "alloy", "grille") and min(w, h) >= 8 and not down:
        for x in (1, w-3):
            for y in (1, h-3):
                draw.rectangle((x, y, x+1, y+1), fill=p[1])
                draw.line((x, y, x+1, y), fill=p[4])
    return image


def rgba(hex_color):
    return tuple(bytes.fromhex(hex_color[1:])) + (255,)


def box(bone, start, end, style="panel", *, lit=False, **pose):
    """Reuse exact-size face textures. Custom images are registered by name in materials."""
    w, h, d = (b-a for a, b in zip(start, end))
    mats = {}
    for face, size in zip(FACES, [(w, h), (d, h)]*2 + [(w, d)]*2):
        kind = style.get(face, style.get("*")) if isinstance(style, dict) else style
        if kind is None:
            continue
        if kind.startswith("@"):
            name = kind[1:]
        else:
            side = face if face in ("up", "down") else "side"
            name = f"{kind}_{side}_{size[0]}_{size[1]}"
            if name not in bone.model.materials:
                bone.model.material(name, paint(*size, kind, side))
        assert bone.model.materials[name].size == size
        mats[face] = name
    bone.cube(start, end, mats, light=15 if lit else 0, **pose)


def rest(model, bone):
    model.animation("idle", 2).rotate(bone, {0: ZERO, 2: ZERO})


def feet(b, x=8, z=8):
    for i in (-x, x-4):
        for k in (-z, z-4):
            box(b, (i, 0, k), (i+4, 2, k+4), "boot")


def flame():
    m = Model("fx_flame_unit")
    b = m.bone("body")
    n = b.bone("nozzle", (0, 13, 0))
    feet(b)
    box(b, (-8, 2, -8), (8, 5, 8), "boot")
    box(b, (-7, 5, -6), (7, 10, 7), {"*": "vent", "north": "panel"})
    # Sliding indicator behind a fixed bezel. The nozzle stroke selects each lamp row.
    mask = paint(14, 5, "vent", "side")
    ImageDraw.Draw(mask).rectangle((9, 2, 11, 2), fill=(0, 0, 0, 0))
    m.material("bezel", mask)
    box(b, (-7, 5, -8), (7, 10, -7), {"north": "@bezel", "east": "panel", "west": "panel"})
    lamp = Image.new("RGBA", (3, 5), GRAPHITE[0])
    for y, ramp in ((0, AMBER), (2, ICE)):
        for x in range(3):
            lamp.putpixel((x, y), rgba(ramp[4 if x == 1 else 3]))
    m.material("indicator", lamp)
    box(n, (-5, 5, -7), (-2, 10, -6), {"north": "@indicator"}, lit=True)
    box(b, (-8, 10, -8), (8, 14, 8), "hazard")
    box(b, (-6, 14, -6), (6, 15, 6), "alloy")
    box(n, (-4, 12, -4), (4, 18, 4), "tank")
    box(n, (-5, 18, -5), (5, 20, 5), "pipe")
    m.animation("idle", 2).move(n, {0: ZERO, 1.65: ZERO, 1.7: (0, -1, 0), 1.95: (0, -1, 0), 2: ZERO})
    m.animation("fire", .6, "once").move(n, {0: ZERO, .1: (0, -2, 0), .45: (0, -2, 0), .6: ZERO})
    m.animation("hold", .5).move(n, {0: (0, -2, 0), .25: (0, -1.8, 0), .5: (0, -2, 0)})
    return m


def cryo():
    m = Model("fx_co2_jet")
    b = m.bone("body")
    n = b.bone("nozzle", (0, 17, 0))
    box(b, (-8, 0, -7), (8, 3, 7), "boot")
    box(b, (-5, 3, -5), (5, 16, 5), "frost")
    for x in (-7, 5):
        box(b, (x, 3, -3), (x+2, 15, 3), "panel")
    for y in (4, 13):
        box(b, (-6, y, -6), (6, y+2, 6), "tank")
    box(b, (-3, 16, -3), (3, 18, 3), "tank")
    box(b, (-3, 8, -6), (3, 10, -5), "ice", lit=True)
    for y, top, r, kind in ((17, 23, 3, "pipe"), (22, 24, 4, "ice"), (24, 27, 5, "pipe")):
        box(n, (-r, y, -r), (r, top, r), kind, lit=kind == "ice",
            rotation=(-22.5, 0, 0), origin=n.pivot)
    rest(m, b)
    m.animation("blast", .4, "once").rotate(n, {0: ZERO, .05: (5, 0, 2), .15: (-3, 0, -2),
                                               .25: (2, 0, 1), .4: ZERO})
    return m


def rack():
    m = Model("fx_firework_rack")
    b = m.bone("body")
    feet(b, 12, 12)
    box(b, (-12, 2, -12), (12, 4, 12), "panel")
    for x in (-7, 0, 7):
        for z in (-7, 0, 7):
            box(b, (x-3, 4, z-3), (x+3, 16, z+3), "tube")
    for x in (-12, 10):
        for z in (-12, 10):
            box(b, (x, 4, z), (x+2, 13, z+2), "alloy")
        box(b, (x, 9, -10), (x+2, 12, 10), "panel")
    for z in (-12, 10):
        box(b, (-10, 9, z), (10, 13, z+2), "hazard")
    rest(m, b)
    m.animation("launch", .35, "once").move(b, {0: ZERO, .1: (0, -1, 0), .35: ZERO})
    return m


def laser():
    m = Model("fx_laser_head")
    b = m.bone("body")
    a = b.bone("aperture", (0, 5, -6))
    feet(b, 8, 7)
    box(b, (-8, 2, -6), (8, 9, 7), {"*": "panel", "west": "vent", "east": "vent"})
    box(b, (-7, 9, -5), (7, 10, 6), "vent")
    box(b, (-7, 3, -7), (7, 8, -6), "grille")
    box(a, (-3, 2, -8), (3, 8, -7), {"north": "lens"}, lit=True)
    dim = (.65, .65, .55)
    m.animation("idle", 2).scale(a, {0: dim, 2: dim})
    m.animation("on", 1).scale(a, {0: UNIT, .5: (1.2, 1.2, 1.2), 1: UNIT})
    m.animation("strobe", .2).move(a, {0: ZERO, .05: ZERO, .1: (0, 0, 2), .15: (0, 0, 2), .2: ZERO})
    return m


def spot():
    m = Model("fx_moving_head")
    b = m.bone("base")
    y = b.bone("yoke", (0, 4, 0))
    h = y.bone("head", (0, 17, 0))
    box(b, (-8, 0, -7), (8, 2, 7), "boot")
    box(b, (-8, 2, -6), (8, 5, 6), "vent")
    box(b, (-3, 2, -7), (3, 4, -6), "ice", lit=True)
    box(y, (-6, 5, -5), (6, 7, 5), "tank")
    box(y, (-9, 7, -4), (9, 9, 4), "panel")
    for x in (-9, 6):
        box(y, (x, 9, -3), (x+3, 21, 3), "panel")
        cap = -10 if x < 0 else 9
        box(y, (cap, 15, -2), (cap+1, 19, 2), "alloy")
    box(h, (-6, 11, -5), (6, 23, 6), {"*": "panel", "up": "vent", "south": "grille"})
    box(h, (-5, 12, 6), (5, 22, 8), "vent")
    box(h, (-6, 11, -7), (6, 23, -5), "boot")
    box(h, (-5, 12, -8), (5, 22, -7), {"north": "lens"}, lit=True)
    # A quarter turn parks the bright optic in the cradle and exposes the unlit glass.
    box(h, (-5, 23, -5), (5, 24, 5), {"up": "standby"})
    parked = (-90, 0, 0)
    m.animation("idle", 2).rotate(h, {0: parked, 2: parked})
    for name, length, pan, tilt in (("on", 8, 30, 0), ("sweep", 4, 60, 20)):
        a = m.animation(name, length)
        a.rotate(y, {i*length/4: (0, p, 0) for i, p in enumerate((-pan, 0, pan, 0, -pan))})
        a.rotate(h, {i*length/4: (t, 0, 0) for i, t in enumerate((0, tilt, 0, -tilt, 0))})
    m.animation("strobe", .25).rotate(h, {0: ZERO, .15: parked, .25: ZERO}, "step")
    return m


def blinder():
    m = Model("fx_blinder")
    b = m.bone("body")
    box(b, (-10, 0, -3), (10, 20, 4), {"*": "panel", "south": "vent", "up": "vent"})
    for x in (-5, 5):
        for y in (5, 15):
            box(b, (x-5, y-5, -4), (x+5, y+5, -3), {"north": "boot"})
            box(b, (x-4, y-4, -5), (x+4, y+4, -4), {"north": "bulb"}, lit=True)
    rest(m, b)
    m.animation("on", 1).scale(b, {0: UNIT, .5: (1.02, 1.02, 1.1), 1: UNIT})
    m.animation("flash", .3, "once").scale(b, {0: UNIT, .05: (1.08, 1.08, 1.3), .3: UNIT})
    return m


def export(m, folder):
    assert m.cube_count() <= (900 if m.name.startswith("stage_") else 80 if m.name == "fx_moving_head" else 60)
    for a in m.animations.values():
        for channels in a.tracks.values():
            for keys, _ in channels.values():
                if a.loop == "loop":
                    assert keys[0] == keys[a.length]
    m.save(folder / (m.name + ".bbmodel"))
    m.render(folder / "preview" / (m.name + ".png"), yaw=35, pitch=20, player=True,
             background="#8b8b8b", zoom=.89 if m.name.startswith("fx_") else .96)


if __name__ == "__main__":
    for create in (flame, cryo, rack, laser, spot, blinder):
        export(create(), HERE)
