#!/usr/bin/env python3
"""Offline cast and placement checks (PyYAML). Run /ne life check on the pasted world too."""
import json
import math
import re
import textwrap
from pathlib import Path

import yaml

from check_texts import wrong

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "plugins/nibiru-events/plugin/src/main/resources"
SKINS = ROOT / "resourcepack/assets/nibiru/textures/entity/npc"
SLIM = set("staff_2 waiter_2 bartender_1 dj_1 artist_2 parent_2 kid_2 teen_2 teen_4 bulbuc ladita opa".split())
LAYOUTS = {p.stem: json.loads(p.read_text()) for p in (ROOT / "layouts").glob("*.json")}


class UniqueKeys(yaml.SafeLoader):
    def construct_mapping(self, node, deep=False):
        result = super().construct_mapping(node, deep)
        assert len(result) == len(node.value), f"Duplicate key near {node.start_mark}"
        return result


def read(path):
    with path.open() as stream:
        return yaml.load(stream, Loader=UniqueKeys)


def home(zone, area, npc):
    anchor = anchors.get(area.get("center", zone))
    x, y, z, yaw = [anchor[k] for k in ("x", "y", "z", "yaw")] if anchor else area["at"]
    r, up, f = npc["offset"]
    c, s = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    return (round(x-r*c-f*s, 4), y+up, round(z-r*s+f*c, 4))


# Audited clear strips in ShoreLife, Street, Shop, Brands, SkatePark, ZiplineCorner and Landmarks.
# Each entry is (feet Y, first X, last X, first Z, last Z), inclusive block coordinates.
CLEAR = {
    "nord-castel": (80, 227, 231, -319, -317),
    "nord-terasa": (80, -170, -162, -302, -300),
    "nord-ponton": (80, 181, 187, -376, -374),
    "vest-foisor": (84, -368, -365, -265, -261),
    "vest-ponton": (80, -434, -432, -232, -226),
    "sud-porumb": (80, -125, -123, 256, 260),
    "sud-umbra": (80, -29, -23, 404, 406),
    "sud-bar": (80, 12, 20, 387, 389),
    "bulevard-foame": (80, -38, -34, 297, 298),
    "bulevard-critic": (80, 2, 4, 310, 312),
    "bulevard-livrare": (80, 84, 86, 311, 312),
    "shop-poze": (80, 125, 131, 243, 244),
    "plaza-bule": (80, 130, 134, 326, 328),
    "plaza-colete": (80, 164, 168, 326, 328),
    "plaza-poze": (80, 203, 205, 326, 328),
    "tribuna-skate": (82, 176, 176, 182, 189),
    "tribuna-sud": (83, 178, 178, 200, 206),
    "turn-curaj": (80, 214, 217, 249, 253),
    "circ-public": (80, -252, -249, 130, 135),
    "sud-vest-radio": (80, -326, -318, 251, 253),
    "est-radio": (80, 251, 253, 345, 353),
}


def placement(zone, key, pos):
    x, y, z = pos
    X, Z = math.floor(x), math.floor(z)
    strip = CLEAR[zone]
    if zone == "sud-vest-radio" and key != "dj":
        strip = (80, -326, -318, 246, 247)
    if zone == "est-radio" and key != "dj":
        strip = (80, 246, 247, 345, 353)
    Y, left, right, low, high = strip
    assert y == Y and left <= X <= right and low <= Z <= high and x-X == z-Z == .5, (zone, key, pos)
    assert not (200 <= X <= 214 and 373 <= Z <= 414), (zone, "landing")
    assert not (206 <= X <= 208 and 264 <= Z <= 400), (zone, "zipline")
    for layout in LAYOUTS.values():
        for name, box in layout["boxes"].items():
            if name in {"play", "skate.park", "skate.stand", "zipline.corner"}:
                continue  # These envelopes include the spectator areas.
            a, b, c, d, e, f = box
            assert not (a <= X <= d and c <= Z <= f and b <= y+1 and y <= e), (zone, key, name)
        for name, point in layout["points"].items():
            assert math.dist(pos, point[:3]) >= 2.5, (zone, key, name)
        for model in layout.get("models", []):
            assert math.dist(pos, model["at"][:3]) >= 3, (zone, key, model["id"])


def speech(who, line):
    assert line and not wrong(line), (who, line)
    assert len(textwrap.wrap(line, width=20, break_on_hyphens=False)) <= 3, (who, line)
    owner = lines.setdefault(line.casefold(), who)
    assert owner == who, (who, owner, line)


anchors = read(RES / "zones.yml")["anchors"]
life = read(RES / "life.yml")
staff = read(RES / "venue-staff.yml")
areas = {**life["areas"], "food-row": life["food-row"]}
areas.update({k: staff[k] for k in ("spacetheatre-door", "fool-club", "trampoline-crew")})
courier = read(ROOT / "plugins/nibiru-courier/src/main/resources/courier.yml")
occupied = {k: v["at"][:3] for k, v in dict(courier["addresses"], depot=courier["depot"]).items()}
lines = {}
assert CLEAR.keys() <= areas.keys()
assert {"brands", "circus", "decor", "food", "shop", "skate", "zipline"} <= LAYOUTS.keys()
for zone, area in areas.items():
    cast = area["npcs"]
    assert re.fullmatch("[a-z0-9-]+", zone) and not wrong(area.get("name", "")), zone
    if zone in life["areas"]:  # LifeSpec never starts an area without a radius or a zone
        trigger = area.get("trigger") or {}
        assert trigger.get("radius", 0) > 0 or trigger.get("zone"), zone + " has no trigger"
    for key, npc in cast.items():
        who = f"{zone}/{key}"
        assert re.fullmatch("[a-z0-9-]+", key) and npc["show-name"] and npc["name"], who
        assert not wrong(npc["name"]) and 3 <= len(npc["talk"]) <= 8, who
        skin = npc["skin"]
        assert (SKINS / (skin + ".png")).is_file(), who
        model = "slim" if skin in SLIM else "wide"
        assert npc.get("model", model) == model, who
        for line in npc["talk"]:
            speech(who, line)
        pos = home(zone, area, npc)
        if zone in CLEAR:
            placement(zone, key, pos)
        if zone.startswith("corner-") and key in {"suca", "fina", "riri", "puiu", "model"}:
            r, up, f = npc["offset"]
            assert abs(r) == 4 and up == 0 and 5 <= f <= 8, who  # StandCheck crowd edge
        for other, place in occupied.items():
            assert math.dist(pos, place) >= .9, (who, other, pos)
        occupied[who] = pos
    speakers = set()
    for beat in area["scene"]["beats"]:
        target = beat["npc"]
        assert target in cast or target.endswith("*") and any(k.startswith(target[:-1]) for k in cast), (zone, target)
        if "say" in beat:
            speech(f"{zone}/{target}", beat["say"])
            speakers.add(target)
    if zone in CLEAR:
        assert speakers == cast.keys(), zone
print(f"OK: {len(areas)} scenes, {sum(len(a['npcs']) for a in areas.values())} NPCs, {len(lines)} distinct lines")
