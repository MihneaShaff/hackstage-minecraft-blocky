"""Common paint, modelling and catalogue helpers for circus and beach props."""
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "tools"))
from bbkit import Model, ramp, texture

COLORS = dict(ink="#2a1548", sea="#126598", cyan="#43e0ff", teal="#18bba7",
              gold="#f5b014", red="#eb3658", orange="#ff8a3d", pink="#ff5fb0",
              plum="#8a3ffc", grape="#e03ac8", milk="#f5f1ea", fur="#aa6039",
              tan="#ffcf86", wood="#b98a55", metal="#8d93a6", leaf="#66c957",
              lime="#cced57", mint="#78f9c4", lamp="#ffdb63", glow="#43e0ff")
BOTH = (-1, 1)
ZERO = (0, 0, 0)


def prop(name):
    m = Model(name)
    for k, color in COLORS.items():
        kind = {"lamp": "neon", "glow": "neon", "wood": "planks",
                "metal": "metal", "gold": "metal", "ink": "metal"}.get(k, "painted")
        m.paint(k, kind, color)
    m.stripes("candy", "fabric", [COLORS["red"], COLORS["milk"]], 5)
    m.stripes("sun", "fabric", [COLORS["orange"], COLORS["gold"]], 4)
    m.stripes("wave", "fabric", [COLORS["teal"], COLORS["cyan"]], 5)
    return m, m.bone(name)


def box(b, color, x, y, z, w, h, d, rot=ZERO, pivot=None):
    """X/Z centre, bottom Y."""
    b.cube((x-w/2, y, z-d/2), (x+w/2, y+h, z+d/2), color, rotation=rot,
           origin=pivot, uv="fit", light=15 if color in ("lamp", "glow") else 0)


def child(b, name, pivot, rot=ZERO):
    return b.bone(b.model.name + "_" + name, pivot, rot)


def eyes(b, x, y, z, gap=4, size=3):
    for s in BOTH:
        box(b, "ink", x+s*gap, y, z-.5, size, size+1, 1)
        box(b, "milk", x+s*gap+.5, y+size-1, z-1.5, 1, 1, 1)


def shades(b, x, y, z, size=8):
    box(b, "ink", x, y+size/2, z-.5, 2*size+4, 2, 1)
    for s in BOTH:
        a = x+s*(size/2+1)
        box(b, "ink", a, y, z-2, size, size-2, 2)
        box(b, "glow", a+1, y+size-5, z-3.5, 3, 1, 1)


def idle(b, seconds, rotation):
    b.model.animation("idle", seconds).rotate(b, {
        0: ZERO, seconds/4: rotation, seconds/2: ZERO,
        3*seconds/4: tuple(-v for v in rotation), seconds: ZERO})


def art(m, key, w, h, draw):
    img = Image.new("RGBA", (w, h))
    draw(ImageDraw.Draw(img))
    return m.material(key, img)


class Pack:
    def __init__(self, path, title, intro):
        self.path = Path(path).resolve().parent
        self.rows = [f"# {title}", "", intro, "",
                     f"Run `python3 models/{self.path.name}/make.py` with NumPy and Pillow. "
                     "Sizes are rest pose bounds in blocks. Front faces north at yaw 180. "
                     "Bone names start with the ID. The table shows the root and suffixes.", "",
                     "| ID and preview | X × Y × Z | Cubes | Bones | Animations | Anchor |",
                     "|---|---|---:|---|---|---|"]

    def add(self, m, anchor="floor centre", yaw=26, pitch=18):
        if m.save(self.path / (m.name + ".bbmodel")):
            raise ValueError(m.name)
        assert 5 <= m.cube_count() <= 60
        m.render(self.path / "preview" / (m.name + ".png"), yaw=yaw, pitch=pitch, size=480)
        pts = np.concatenate([q[0] for q in m._quads(m._atlas()[1], None, 0)])
        size = " × ".join(f"{v:.2f}" for v in np.ptp(pts, axis=0)/16)
        bones = ", ".join(k[len(m.name):] or "root" for k in m.bones)
        anims = ", ".join(m.animations) or "—"
        self.rows.append(f"| [{m.name}](preview/{m.name}.png) | {size} | {m.cube_count()} | "
                         f"{bones} | {anims} | {anchor} |")

    def finish(self):
        (self.path / "README.md").write_text("\n".join(self.rows) + "\n")
