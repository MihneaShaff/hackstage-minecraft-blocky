"""Balloons and the puck of the two games next to the zipline tower. Run from the repository root."""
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


if __name__ == "__main__":
    models = [balloon("pink", "#ff5fb0"), balloon("cyan", "#43e0ff"), balloon("orange", "#ff8a3d"),
              balloon("gold", "#f5b014", light=15), puck()]
    for m in models:
        m.mask_seams()
        m.save(HERE / f"{m.name}.bbmodel")
        m.render(HERE / "preview" / f"{m.name}.png", yaw=35, pitch=15, size=500, player=False)
