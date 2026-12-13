"""Balloons and the puck of the two games next to the zipline tower, and the big pieces of the high striker at the Lunapark. Run from the repository root."""
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "tools"))
from bbkit import Model


def still(model, bone):
    model.animation("idle", 2).rotate(bone, {0: (0, 0, 0), 2: (0, 0, 0)})


def balloon(name, colour, light=0):
    """The origin is the middle of the balloon: BalloonField works with that point."""
    m = Model("fair_balloon_" + name)
    b = m.bone("balloon")
    still(m, b)
    m.paint("skin", "painted", colour)
    m.paint("knot", "painted", colour, seed=3)
    m.paint("string", "fabric", "#f5f1ea")
    for a, z in (((-7, -4, -5), (7, 5, 5)), ((-5, -5, -7), (5, 6, 7)), ((-4, -8, -4), (4, 8, 4))):
        b.cube(a, z, "skin", light=light)
    b.cube((-1, -10, -1), (1, -8, 1), "knot", light=light)
    b.cube((-.5, -18, -.5), (.5, -10, .5), "string")
    return m


def puck():
    """Runs up the scale of the high striker. The origin is its middle, the front faces north."""
    m = Model("fair_puck")
    b = m.bone("puck")
    still(m, b)
    m.paint("body", "painted", "#f5b014")
    m.paint("edge", "metal", "#f5f1ea")
    b.cube((-7, -3, -3), (7, 3, 3), "body", light=15)
    b.cube((-5, 3, -2), (5, 5, 2), "edge", light=15)
    b.cube((-8, -2, -2), (8, 1, 2), "edge")
    return m


def big_puck():
    """The same puck for the tall tower at the Lunapark, in real texels instead of a stretched small one."""
    m = Model("fair_puck_big")
    b = m.bone("puck")
    still(m, b)
    m.paint("body", "painted", "#f5b014")
    m.paint("edge", "metal", "#f5f1ea")
    m.paint("core", "neon", "#ff5fb0")
    b.cube((-11, -4, -4), (11, 4, 2), "body", light=15)
    b.cube((-13, -3, -3), (13, 2, 1), "edge")
    b.cube((-8, 4, -3), (8, 7, 1), "edge", light=15)
    b.cube((-4, -2, -5), (4, 2, -3), "core", light=15)
    return m


def mallet():
    """The origin is the end of the handle, where it swings. Upright at rest, the head strikes along the x axis."""
    m = Model("fair_mallet")
    b = m.bone("fair_mallet")
    still(m, b)
    m.paint("handle", "planks", "#b98a55")
    m.paint("grip", "fabric", "#8a3ffc")
    m.paint("head", "painted", "#e8473f")
    m.paint("band", "metal", "#f5b014")
    m.paint("face", "painted", "#f5f1ea")
    b.cube((-2, 0, -2), (2, 34, 2), "handle")
    b.cube((-2.4, 1, -2.4), (2.4, 11, 2.4), "grip")
    b.cube((-13, 26, -7), (13, 40, 7), "head")
    for s in (-1, 1):
        b.cube((s * 9 - 2, 25.5, -7.5), (s * 9 + 2, 40.5, 7.5), "band")
        b.cube((s * 14 - 1, 27, -6), (s * 14 + 1, 39, 6), "face")
    b.cube((-1.5, 40, -1.5), (1.5, 42, 1.5), "handle")
    return m


def bell():
    """Hangs from its origin and swings there."""
    m = Model("fair_bell")
    b = m.bone("fair_bell")
    still(m, b)
    m.paint("brass", "metal", "#f5b014")
    m.paint("rim", "metal", "#ffd566")
    m.paint("clapper", "metal", "#8d93a6")
    m.paint("bow", "fabric", "#e03ac8")
    b.cube((-2, -5, -2), (2, 0, 2), "clapper")
    b.cube((-7, -11, -7), (7, -5, 7), "brass", light=8)
    b.cube((-10, -25, -10), (10, -11, 10), "brass", light=8)
    b.cube((-13, -30, -13), (13, -25, 13), "rim", light=8)
    b.cube((-3, -35, -3), (3, -30, 3), "clapper")
    for s in (-1, 1):
        b.cube((s * 5 - 4, -9, -11), (s * 5 + 4, -4, -7), "bow", rotation=(0, 0, s * 22.5))
    return m


if __name__ == "__main__":
    models = [balloon("pink", "#ff5fb0"), balloon("cyan", "#43e0ff"), balloon("orange", "#ff8a3d"),
              balloon("gold", "#f5b014", light=15), puck(), big_puck(), mallet(), bell()]
    for m in models:
        m.mask_seams()
        m.save(HERE / f"{m.name}.bbmodel")
        m.render(HERE / "preview" / f"{m.name}.png", yaw=35, pitch=15, size=500, player=False)
