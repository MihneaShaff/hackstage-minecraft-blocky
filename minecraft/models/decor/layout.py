"""Place props in proven flat sand pockets in Coast.column / ShoreLife.dress.

u runs along each strand, v runs out to sea. Model bounds include idle extrema.
No terrain noise sampling needed in these pockets.
"""
import json
from math import ceil
from pathlib import Path
import sys
import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "tools"))
from bbkit import load

# Origin, outward vector, length and inland yaw from ShoreLife.STRANDS
strands = [
    (235, -285, 0, -1, 572, 0),
    (-343, -280, -1, 0, 504, -90),
    (-339, 230, 0, 1, 186, 180),
    (-97, 372, 0, 1, 322, 180),
    (230, 366, 1, 0, 113, 90),
    (-100, 247, -1, 0, 113, -90),
]

# Distances in blocks. Face visitors across the walk, except the seaward telescopes.
sites = [
    # North, east to west
    [(26,4,"charger"), (41,34,"crab_band"), (72,4,"duck"),
     (118,4,"castle"), (147,23,"stranded"), (147,30,"sunbather"),
     (187,4,"cool_palm"), (233,4,"surf_arch"), (253,34,"diver"),
     (279,4,"socks"), (305,30,"melt"), (339,23,"hammock"),
     (371,4,"domino"), (394,4,"gull"), (417,4,"telescope"),
     (463,4,"pond"), (531,23,"treasure")],
    # West, rail side
    [(26,4,"duck"), (43,34,"message"), (72,4,"selfie"),
     (95,4,"cocktail"), (147,23,"dolphin"), (164,4,"charger"),
     (210,4,"finger"), (234,34,"hermit"), (256,4,"surf_arch"),
     (279,4,"melt"), (339,23,"pond"), (371,4,"hammock"),
     (401,30,"gull"), (445,34,"treasure"), (486,4,"donut")],
    # South of the Big Top and the old lawns
    [(26,4,"finger"), (42,34,"crab_band"), (72,4,"cool_palm"),
     (118,4,"donut"), (147,23,"selfie"), (164,4,"sunbather")],
    # Beyond food and brands, stopping well west of the zipline
    [(17,30,"melt"), (26,4,"gull"), (61,34,"diver"), (95,4,"socks"),
     (141,4,"cocktail"), (147,23,"stranded"), (164,4,"sunbather"),
     (209,30,"message"), (233,4,"domino"), (279,4,"hermit")],
    # Outside the two short district edges
    [(26,4,"selfie"), (51,30,"telescope"), (51,23,"duck"),
     (72,4,"castle"), (91,34,"charger"), (95,4,"dolphin")],
    [(26,4,"gull"), (43,34,"crab_band"), (51,23,"hammock"),
     (72,4,"surf_arch"), (61,34,"message"), (95,4,"cool_palm")],
]

# Moved after `/nebuniru circus check` on the world copy (docs/CIRCUS.md): planned block -> block it stands on now.
MOVED = {
}

reasons = {
    "duck": "Sailor duck marks a gap in the palms for families.",
    "pond": "Paired birds give the long walk a quiet stopping point.",
    "cool_palm": "Headphones distinguish this mid-walk landmark from the real palms.",
    "crab_band": "A miniature concert faces walkers from the outer sand.",
    "gull": "A chip thief catches visitors walking back from refreshments.",
    "castle": "The little flag makes a meeting point visible above the sand.",
    "cocktail": "The umbrella echoes the shore bar along the walk.",
    "melt": "The dripping cone gives the snack stop a sunny punchline.",
    "stranded": "The wreck starts a beach scene with the nearby alien.",
    "sunbather": "The alien gets space to stretch out without taking a real lounger.",
    "dolphin": "A low splash silhouette breaks up a dry stretch of sand.",
    "message": "A washed-up letter gives beachcombers a find on the sand.",
    "surf_arch": "A photo arch sits parallel to the walk with no path through its feet.",
    "donut": "A low float leaves the palms visible behind it.",
    "charger": "The octopus offers a phone joke at a resting spot.",
    "socks": "Wayward laundry brightens the gap between trunks.",
    "selfie": "The frame gives photographers standing room on the sand.",
    "diver": "A lost helmet sits on dry sand just inland of the surf.",
    "domino": "A crowned game piece marks a meeting place outside the games.",
    "hammock": "A shaded rest scene fits the wider gap between fixtures.",
    "telescope": "The scope points out to sea from a clear strip of sand.",
    "finger": "A foam hand welcomes walkers without obscuring a venue.",
    "hermit": "A bucket crab sits low enough to keep the shore in view.",
    "treasure": "A moving lid rewards a detour from the boardwalk.",
}


def envelope(path):
    model = load(path)
    atlas = model._atlas()[1]
    loop = model.animations.get("idle")
    samples = [(None, 0)] if not loop else [("idle", loop.length*i/32) for i in range(33)]
    pts = np.concatenate([q[0] for anim, t in samples for q in model._quads(atlas, anim, t)])/16
    assert abs(pts[:, 1].min()) < .001 and pts[:, 1].max() < 5, path.stem
    return [ceil(n-.5) for n in np.abs(pts).max(axis=0)[[0, 2]]]


def clear(i, u, v):
    # Local proof for every covered column, including the outermost tips.
    length = strands[i][4]
    assert 0 < u < length
    assert 1 <= v <= 6 or 16 <= v <= 35  # lamps 7, walk 8..14
    if 16 <= v <= 32:
        assert 5 <= u%96 <= 29 or 47 <= u%96 <= 56  # dune exemption
    # Stay away from the adjacent strand at the two inside corners.
    if i == 4:
        assert 366-u-230 > v
    if i == 5:
        assert 247+u-230 > v
    if i == 2:
        assert 239-u > v
    # Nearest palm trunks lean < 2 blocks below y=85. Lowest fronds are above.
    for p in range(12, length-7, 23):
        assert v > 9 or abs(p-u) > 3 and (p%3 == 0 or abs(p+5-u) > 3)
    for start in range(0, length-30, 96):
        a = u-start
        assert not (8 <= a <= 26 and 15 <= v <= 28)  # bar, guard and stairs
        if start+64 < length and i < 4 and start%192 == 0:
            assert v < 12 or abs(a-51) > 4
        assert v < 10 or v > 21 or not 61 <= a <= 76
        # First possible towel group starts at v=35.
        if v >= 35:
            assert all(abs(a-n) > 4 for n in (6, 19, 32, 71, 84))


def build():
    bounds = {p.stem[6:]: envelope(p) for p in HERE.glob("decor_*.bbmodel")}
    models, occupied = [], set()
    for i, (x, z, dx, dz, length, yaw) in enumerate(strands):
        def world(u, v):
            return x+u*dz+v*dx, z-u*dx+v*dz
        for u, v, name in sites[i]:
            w, d = bounds[name]
            cells = set()
            for a in range(u-w, u+w+1):
                for b in range(v-d, v+d+1):
                    clear(i, a, b)
                    xx, zz = world(a, b)
                    assert not (200 <= xx <= 214 and 373 <= zz <= 414)
                    assert not (-343 <= xx <= 420 and -285 <= zz <= 230)
                    assert not (-100 <= xx <= 230 and 230 <= zz <= 372)
                    cells.add((xx, zz))
            assert cells.isdisjoint(occupied)
            occupied.update(cells)
            xx, zz = world(u, v)
            xx, zz = MOVED.get((xx, zz), (xx, zz))
            facing = yaw
            if v < 7 or name == "telescope":
                facing = yaw-180 if yaw >= 0 else yaw+180
            pocket = ("Palm gap" if v < 7 else "Outer sand" if v == 34 else "Flat dune break")
            models.append(dict(id="decor_"+name, at=[xx+.5, 80, zz+.5], yaw=facing,
                               note=pocket + ". " + reasons[name]))
    assert len(models) == 60 and {m["id"][6:] for m in models} == bounds.keys()
    layout = dict(models=models, points={}, boxes={})
    (HERE.parents[1] / "layouts/decor.json").write_text(json.dumps(layout, indent=2)+"\n")


if __name__ == "__main__":
    build()
