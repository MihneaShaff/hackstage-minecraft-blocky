"""Orthographic review sheets from the shipped coordinates and the actual baked model faces."""
import json
from pathlib import Path
import re

import numpy as np
from PIL import Image, ImageDraw, ImageFont
import bbkit

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = ROOT / "docs/img/stage"
RES = ROOT / "plugins/nibiru-events/plugin/src/main/resources"
COLORS = dict(polished_blackstone_wall="#403955", polished_blackstone="#352d47", polished_deepslate="#424458", black_concrete="#231d34",
              sea_lantern="#acffff", magenta_stained_glass="#ff5fb0", cyan_stained_glass="#43e0ff",
              black_stained_glass="#3f455f", purple_stained_glass="#622da4", iron_bars="#98a4bd",
              ochre_froglight="#ffd88a", polished_blackstone_stairs="#766e89", smooth_stone="#9c9ca3")
SCALE = 13
WIDTH = 2112


def layout():
    # The shipped stage plan uses flow rows, with all anchors facing north.
    stage = (RES / "stage.yml").read_text(encoding="utf-8")
    zones = (RES / "zones.yml").read_text(encoding="utf-8")
    anchors = {name: np.array([float(v) for v in xyz]) for name, *xyz in
               re.findall(r"^  (\w+): \{world: world, x: ([-.\d]+), y: ([-.\d]+), z: ([-.\d]+), yaw: 180", zones, re.M)}
    for name, anchor, offset, yaw in re.findall(r"model: (\w+), anchor: (\w+), offset: (\[.*?\]), yaw: (\d+)", stage):
        yield name, anchors[anchor] + np.array(json.loads(offset))*[1, 1, -1], int(yaw)
    assert stage.count("model: ") == len(re.findall(r"model: \w+, anchor: \w+, offset:", stage))
    fixtures = (RES / "fixtures.yml").read_text(encoding="utf-8")
    for row in re.split("^  [a-z0-9-]+:", fixtures, flags=re.M):
        model = re.search(r"\bmodel: (fx_\w+)", row)
        if not model or "central-only: true" in row:
            continue
        anchor = re.search(r"anchor: (\w+)", row)[1]
        points = re.findall(r"(?:offset|from|to): (\[.*?\])", row)
        n = re.search(r"count: (\d+)", row)
        for offset in np.linspace(json.loads(points[0]), json.loads(points[-1]), int(n[1]) if n else 1):
            yield model[1], anchors[anchor] + offset*[1, 1, -1], 180


def render():
    OUT.mkdir(exist_ok=True, parents=True)
    cache = {}
    scene = []
    for name, pos, yaw in layout():
        if name not in cache:
            path = next(HERE.parent.glob(f"stage*/{name}.bbmodel"))
            m = bbkit.load(path)
            sheet, positions = m._atlas()
            cache[name] = (np.array(sheet), m._quads(positions, None, 0))
        tex, quads = cache[name]
        for points, uv, light in quads:
            scene.append((points @ bbkit._rot((0, yaw-180, 0)).T/16 + pos, tex, uv, light))
    blocks = bbkit.Model("base")
    b = blocks.bone("base")
    stage = (RES / "stage.yml").read_text(encoding="utf-8")
    rows = re.findall(r'min: (\[.*?\]), max: (\[.*?\]), block: "minecraft:(\w+)', stage)
    # Keep the two open stairs through the riser railing visible. All cutouts are horizontal.
    openings = [(json.loads(lo), json.loads(hi)) for lo, hi, block in rows if block == "air"]
    for low, high, block in rows:
        lo, hi = np.array(json.loads(low), float), np.array(json.loads(high), float)+1
        if block in ("air", "black_stained_glass"):
            continue
        if block == "iron_bars":
            k = 0 if hi[0]-lo[0] == 1 else 2
            lo[k] += .35
            hi[k] -= .35
            for start, end in openings:
                if lo[1] == start[1] and lo[2] <= start[2]+.5 < hi[2] and lo[0] <= start[0] < hi[0]:
                    if lo[0] < start[0]:
                        b.cube(lo, (start[0], hi[1], hi[2]), block, uv="fit")
                    lo[0] = end[0]+1
        blocks.material(block, bbkit.tile(COLORS[block], 2))
        b.cube(lo, hi, block, uv="fit")
    for x in [-57.5, 24.5]:
        board = Image.new("RGBA", (144, 80), "#100c23")
        pen = ImageDraw.Draw(board)
        pen.text((72, 22), "DEMO ORBIT", font=ImageFont.load_default(18), anchor="mm", fill="#ff5fb0")
        pen.text((72, 50), "128 BPM", font=ImageFont.load_default(21), anchor="mm", fill="#43e0ff")
        blocks.material("map", board)
        b.cube((x-4.5, 98, 131.8), (x+4.5, 103, 132), {"north": "map"}, uv="fit", light=15)
    atlas, place = blocks._atlas()
    tex = np.array(atlas)
    for points, uv, light in blocks._quads(place, None, 0):
        scene.append((points, tex, uv, light))
    for angle, name, height in [(19, "front", 1030), (90, "top", 1390)]:
        view = bbkit._rot((angle, 0, 0)) @ bbkit._rot((0, 180 if angle != 90 else 0, 0))
        # In plan view north is up, east is right.
        if angle == 90:
            view = np.array([[1, 0, 0], [0, 0, -1], [0, 1, 0]])
        center = np.array([-16.5, 98, 114] if angle != 90 else [-16.5, 80, 113])
        pixels = np.full((height, WIDTH, 3), [17, 15, 36], dtype=np.uint8)
        depth = np.full((height, WIDTH), -np.inf)
        for pts, tex, uv, light in scene:
            v = (pts-center) @ view.T
            q = v[:, :2]*[SCALE, -SCALE] + [WIDTH/2, height/2+30]
            o, u, w = q[0], q[1]-q[0], q[3]-q[0]
            det = u[0]*w[1] - u[1]*w[0]
            if abs(det) < 1e-5:
                continue
            x, y = np.maximum(np.floor(q.min(0)).astype(int), 0)
            r, f = np.minimum(np.ceil(q.max(0)).astype(int), [WIDTH, height])
            if r <= x or f <= y:
                continue
            dx, dy = np.arange(x, r)+.5-o[0], np.arange(y, f)[:, None]+.5-o[1]
            a, c = (dx*w[1]-dy*w[0])/det, (dy*u[0]-dx*u[1])/det
            z = v[0, 2]+a*(v[1, 2]-v[0, 2])+c*(v[3, 2]-v[0, 2])
            col = tex[(uv[1]+c*(uv[3]-uv[1])).astype(int).clip(0, tex.shape[0]-1),
                      (uv[0]+a*(uv[2]-uv[0])).astype(int).clip(0, tex.shape[1]-1)]
            hit = (a >= 0) & (a < 1) & (c >= 0) & (c < 1) & (col[..., 3] > 0) & (z >= depth[y:f, x:r] - 1e-6)
            shade = 1 if light else (.95 if np.ptp(pts[:, 1]) < .01 else .76)
            pixels[y:f, x:r][hit] = col[..., :3][hit]*shade
            depth[y:f, x:r][hit] = z[hit]
        image = Image.fromarray(pixels)
        draw = ImageDraw.Draw(image)
        def label(x, y, text, size, color, anchor="lm"):
            draw.text((x, y), text, font=ImageFont.load_default(size), fill=color, anchor=anchor)
        label(84, 55, "ARENA A", 32, "#fff5e3")
        label(WIDTH-84, 56, "MAIN STAGE    +    " + ("NORTH UP" if angle == 90 else "AUDIENCE VIEW"),
              24, "#43e0ff", "rm")
        draw.line((84, 94, WIDTH-84, 94), "#4d446d", 2)
        if angle == 90:
            # Route centreline, including both gates and the turn onto the deck stairs.
            def plan(x, z):
                return (WIDTH/2+(x+16.5)*SCALE, height/2+30+(z-113)*SCALE)
            route = [(-19.5, 78), (-23.5, 78), (-23.5, 86.5), (-27.5, 86.5),
                     (-27.5, 121.5), (-29.5, 121.5), (-29.5, 128), (-16.5, 128), (-16.5, 100.5)]
            draw.line([plan(*p) for p in route], "#ffd580", 3)
            for z in [87.5, 120.5]:
                x, y = plan(-27.5, z)
                draw.rectangle((x-11, y-5, x+11, y+5), fill="#ffd580", outline="#231d34")
            draw.line((84, 146, 136, 146), "#ffd580", 3)
            label(150, 146, "Crew route", 20, "#fff5e3")
            draw.rectangle((310, 141, 332, 151), fill="#ffd580")
            label(346, 146, "Access gate", 20, "#fff5e3")
            draw.line((WIDTH-84-10*SCALE, 146, WIDTH-84, 146), "#43e0ff", 3)
            label(WIDTH-100-10*SCALE, 146, "10 blocks", 20, "#fff5e3", "rm")
            for x, z, text, side in [(-23, 78, "FRONT OF HOUSE", -1), (-29, 100, "CREW LANE", -1),
                                     (-12, 100, "B-STAGE", 1), (-15, 110, "RUNWAY", 1), (12, 122, "PIT", 1)]:
                px, py = plan(x, z)
                end = WIDTH/2+side*510
                draw.line((px, py, end, py), "#ff5fb0", 2)
                draw.ellipse((px-5, py-5, px+5, py+5), fill="#ff5fb0")
                label(end+side*14, py, text, 21, "#fff5e3", "lm" if side == 1 else "rm")
        image.save(OUT / (name+".png"))
