"""Small kit for writing Blockbench models as Python: build, export .bbmodel (BetterModel 3.9 on 26.4), render previews.

    import sys; sys.path.insert(0, "tools")
    from bbkit import Model, noise, tile
    m = Model("palm")
    m.paint("bark", "bark", "#8a6a45")                 # painted at the exact size of every face, 1 texel = 1 unit
    m.material("sign", my_pil_image)                   # hand-drawn art: draw it at the size of the face it goes on
    trunk = m.bone("trunk", pivot=(0, 0, 0))
    trunk.cube((-2, 0, -2), (2, 40, 2), "bark", rotation=(0, 0, 5), origin=(0, 0, 0))
    crown = trunk.bone("crown", pivot=(0, 40, 0))
    sway = m.animation("idle", length=4, loop="loop")
    sway.rotate(crown, {0: (0, 0, 0), 2: (0, 0, 4), 4: (0, 0, 0)})
    m.save("models/palm/palm.bbmodel")
    m.render("models/palm/preview.png", yaw=35, pitch=20, size=900, anim="idle", time=1)

Units: 16 = one block. +Y up, -Z north. Origin (0,0,0) = the spot the model stands on.
Faces: material can be one name, or a dict {"north","south","east","west","up","down","side","*": name}; None hides a face.
Painted materials (`m.paint`) ignore `uv`: every face gets its own texture at 1 texel = 1 unit.
Drawn materials (`m.material`): "tile" (default) repeats the image 1:1, "fit" puts the whole image on the face, so it must
already have the size of the face. `save()` checks the Minecraft texture rules of models/README.md and prints what breaks them.
"""
import base64, colorsys, io, json, math, random, uuid, zlib
from pathlib import Path
import numpy as np
from PIL import Image

FACES = ("north", "east", "south", "west", "up", "down")


def rgb(c):
    if isinstance(c, str):
        c = c.lstrip("#")
        return tuple(int(c[i:i + 2], 16) for i in range(0, len(c), 2))
    return tuple(c)


def tile(color, w=16, h=None):
    c = rgb(color)
    return Image.new("RGBA", (w, h or w), c if len(c) == 4 else c + (255,))


def ramp(color, n=5, contrast=1.0):
    """`n` tones from shadow to light around `color`. Shadows turn colder and more saturated, lights warmer and paler, in even steps:
    what vanilla textures do (oak planks: 7 tones, value 40 to 76 %, saturation 57 to 49 %)."""
    h, s, v = colorsys.rgb_to_hsv(*(c / 255 for c in rgb(color)[:3]))
    grey, out, mid = s < 0.12, [], (n - 1) / 2
    for i in range(n):
        k = (i - mid) / max(mid, 1) * contrast            # -1 darkest, 0 the colour itself, 1 lightest
        goal = 0.70 if k < 0 else 0.14                    # shadows move to blue-purple, lights to yellow
        turn = (goal - h + 0.5) % 1 - 0.5
        step = 0.0 if grey else max(-0.035, min(0.035, turn)) * abs(k)
        value = v * (1 + 0.42 * k) if k < 0 else v + (1 - v) * 0.55 * k + 0.04 * k
        sat = s * (1 - 0.12 * k) if k < 0 else s * (1 - 0.38 * k)
        if grey and k < 0:
            h, sat = 0.68, s + 0.06 * -k                  # greys and whites get a cold shadow, never a dirty one
        out.append(tuple(round(255 * min(1, max(0, c))) for c in colorsys.hsv_to_rgb((h + step) % 1, min(1, sat), min(1, value))))
    return out


def _streaks(g, r, density, tones, longest=5, across=False):
    """Runs of 2+ pixels in a neighbouring tone: texture without single-pixel noise."""
    h, w = g.shape
    for _ in range(round(w * h * density / 3)):
        n = r.randint(2, longest)
        x, y, t = r.randrange(w), r.randrange(h), r.choice(tones)
        if across:
            g[y:min(h, y + n), x] = t
        else:
            g[y, x:min(w, x + n)] = t


def _edges(g, top=3, bottom=1, sides=False):
    """Light comes from above: lit first row, shaded last row. Skipped on faces too thin to show it."""
    h, w = g.shape
    if h >= 4:
        g[0], g[-1] = top, bottom
    if sides and w >= 6 and h >= 4:
        g[1:-1, 0], g[1:-1, -1] = top, bottom


def _planks(g, r):
    h, w = g.shape
    if h > w * 1.5:                                       # boards run along the long side
        t = g.T.copy()
        _planks(t, r)
        g[:] = t.T
        return
    for y in range(0, h, 4):
        row = g[y:y + 4]
        row[:] = r.choice((2, 2, 3))
        _streaks(row[:3] if len(row) > 3 else row, r, 0.5, (1, 3, 2), 6)
        if h > 4 and len(row) == 4:
            row[3] = 0
        if w > 14:
            x = r.randrange(4, w - 4)
            row[:3, x] = 0
    if h <= 4:
        _edges(g)


def _metal(g, r):
    _streaks(g, r, 0.25, (2, 3), 7)
    _edges(g, 4, 0, True)


def _painted(g, r):
    _streaks(g, r, 0.16, (1, 3), 4)
    _edges(g, 3, 1)


def _fabric(g, r):
    for y in range(0, g.shape[0], 2):                     # a loose weave: short stitches, every second row shifted
        for x in range(y % 4, g.shape[1], 4):
            g[y, x:x + 2] = 3
            if r.random() < 0.4 and y + 1 < g.shape[0]:
                g[y + 1, x + 2:x + 4] = 1
    _edges(g, 3, 1)


def _stone(g, r):
    _streaks(g, r, 0.6, (1, 1, 3), 5)
    _edges(g, 3, 1)


def _bark(g, r):
    _streaks(g, r, 1.1, (0, 1, 3), 6, across=True)


def _leaves(g, r):
    for _ in range(round(g.size / 5)):
        x, y, t = r.randrange(g.shape[1]), r.randrange(g.shape[0]), r.choice((0, 1, 1, 3, 4, -1))
        g[y, x:x + 2] = t
        g[y:y + 2, x] = t


def _neon(g, r):
    h, w = g.shape
    g[:] = 4
    if h >= 3 and w >= 3:
        g[0] = g[-1] = 3
        g[:, 0] = g[:, -1] = 3


CONTRAST = dict(painted=0.5, fabric=0.5, stone=0.7, metal=0.8)      # quiet surfaces, like vanilla concrete, wool and iron
PAINTERS = dict(planks=_planks, metal=_metal, painted=_painted, fabric=_fabric, stone=_stone, bark=_bark, leaves=_leaves, neon=_neon)


def texture(kind, color, w, h, seed=0):
    """One painted texture of w x h texels with the 5 tones of `color` (or a list of 5 tones)."""
    tones = [rgb(c) for c in color] if isinstance(color, list) else ramp(color, contrast=CONTRAST.get(kind, 1.0))
    assert len(tones) == 5, "a painted material needs 5 tones, dark to light"
    g = np.full((h, w), 2)
    PAINTERS[kind](g, random.Random(zlib.crc32(f"{kind}{seed}{w}x{h}".encode())))
    table = np.array([t[:3] + (255,) for t in tones] + [(0, 0, 0, 0)], "uint8")
    return Image.fromarray(table[g])


def noise(color, amount=10, w=16, h=None, seed=0):
    """Kept for old scripts. No random noise any more: a calm painted surface in 4 tones. Prefer `Model.paint`."""
    return texture("stone" if amount > 10 else "painted", color, w, h or w, seed)


def _rot(deg):
    x, y, z = (math.radians(v) for v in deg)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return (np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
            @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]))


def _about(origin, r):
    m = np.eye(4)
    o = np.array(origin, float)
    m[:3, :3], m[:3, 3] = r, o - r @ o
    return m


class Bone:
    def __init__(self, model, name, pivot, rotation, parent):
        assert name not in model.bones, f"duplicate bone {name}"
        self.model, self.name, self.pivot, self.rotation, self.parent = model, name, tuple(pivot), tuple(rotation), parent
        self.children, self.cubes, self.uuid = [], [], model.uid("bone", name)
        model.bones[name] = self

    def bone(self, name, pivot=(0, 0, 0), rotation=(0, 0, 0)):
        b = Bone(self.model, name, pivot, rotation, self)
        self.children.append(b)
        return b

    def cube(self, frm, to, material, rotation=(0, 0, 0), origin=None, uv="tile", light=0, inflate=0):
        """Axis-aligned box in model space, then rotated (degrees, any angle) around `origin` (default: its centre)."""
        assert all(a <= b for a, b in zip(frm, to)), f"from must be <= to: {frm} {to}"
        if origin is None:
            origin = tuple((a + b) / 2 for a, b in zip(frm, to))
        self.cubes.append(dict(frm=tuple(frm), to=tuple(to), material=material, rotation=tuple(rotation),
                               origin=tuple(origin), uv=uv, light=light, inflate=inflate))
        return self


class Animation:
    def __init__(self, model, name, length, loop):
        assert loop in ("loop", "once", "hold")
        self.model, self.name, self.length, self.loop, self.tracks = model, name, length, loop, {}

    def _add(self, channel, bone, keys, interpolation):
        b = bone if isinstance(bone, str) else bone.name
        assert b in self.model.bones, b
        self.tracks.setdefault(b, {})[channel] = (dict(sorted(keys.items())), interpolation)
        return self

    def rotate(self, bone, keys, interpolation="linear"):
        """{seconds: (x, y, z) degrees}, added to the bone's rest rotation. Keep steps under 180 degrees."""
        return self._add("rotation", bone, keys, interpolation)

    def move(self, bone, keys, interpolation="linear"):
        return self._add("position", bone, keys, interpolation)

    def scale(self, bone, keys, interpolation="linear"):
        return self._add("scale", bone, keys, interpolation)

    def at(self, bone, channel, t):
        default = (1, 1, 1) if channel == "scale" else (0, 0, 0)
        keys = self.tracks.get(bone, {}).get(channel)
        if not keys:
            return default
        times = list(keys[0])
        if t <= times[0]:
            return keys[0][times[0]]
        for a, b in zip(times, times[1:]):
            if t <= b:
                f = (t - a) / (b - a)
                return tuple(x + (y - x) * f for x, y in zip(keys[0][a], keys[0][b]))
        return keys[0][times[-1]]


def load(path):
    """A saved .bbmodel as a Model again, for rendering (its textures are already baked)."""
    doc = json.loads(Path(path).read_text())
    m = Model(doc["name"])
    sheet = Image.open(io.BytesIO(base64.b64decode(doc["textures"][0]["source"].split(",", 1)[1]))).convert("RGBA")
    cubes, groups = {e["uuid"]: e for e in doc["elements"]}, {g["uuid"]: g for g in doc["groups"]}

    def walk(node, parent):
        g = groups[node["uuid"]]
        b = (parent or m).bone(g["name"], g["origin"], g["rotation"])
        for kid in node["children"]:
            if isinstance(kid, dict):
                walk(kid, b)
                continue
            e, faces = cubes[kid], {}
            for f, face in e["faces"].items():
                if face["texture"] is not None:
                    u0, v0, u1, v1 = face["uv"]
                    box = (int(u0), int(v0), max(int(u0) + 1, math.ceil(u1)), max(int(v0) + 1, math.ceil(v1)))
                    faces[f] = "_".join(map(str, box))
                    m.materials.setdefault(faces[f], sheet.crop(box))
            b.cube(e["from"], e["to"], faces, e.get("rotation", (0, 0, 0)), e["origin"], "fit", e["light_emission"], e["inflate"])

    for node in doc["outliner"]:
        walk(node, None)
    names = {b.uuid: b.name for b in m.bones.values()}
    for a in doc["animations"]:
        anim = m.animation(a["name"], a["length"], a["loop"])
        for uid, track in a["animators"].items():
            for k in track["keyframes"]:
                point = tuple(float(k["data_points"][0][c]) for c in "xyz")
                keys, _ = anim.tracks.setdefault(names.get(uid, track["name"]), {}).setdefault(k["channel"], ({}, k["interpolation"]))
                keys[k["time"]] = point
    return m


class Model:
    def __init__(self, name):
        assert name.replace("_", "").isalnum() and name == name.lower(), "model ids are lowercase a-z0-9_"
        self.name, self.bones, self.roots, self.materials, self.animations = name, {}, [], {}, {}
        self.paints, self.baked = {}, {}

    def uid(self, *parts):
        return str(uuid.uuid5(uuid.NAMESPACE_URL, "nebuniru/" + "/".join(map(str, (self.name,) + parts))))

    def material(self, name, image):
        self.materials[name] = image.convert("RGBA")
        return name

    def paint(self, name, kind, color, seed=0):
        """A material painted to measure for every face. kind: planks, metal, painted, fabric, stone, bark, leaves, neon.
        `color`: the mid tone (a 5-tone hue-shifted ramp is made from it) or your own list of 5 tones, dark to light."""
        assert kind in PAINTERS, f"{kind}: use one of {', '.join(PAINTERS)}"
        self.paints[name] = (kind, color, seed)
        return name

    def stripes(self, name, kind, colors, width=4, seed=0):
        """Vertical stripes of several colours (awnings, barriers), each with its own ramp."""
        self.paints[name] = (kind, tuple(colors), (seed, width))
        return name

    def bone(self, name, pivot=(0, 0, 0), rotation=(0, 0, 0)):
        b = Bone(self, name, pivot, rotation, None)
        self.roots.append(b)
        return b

    def animation(self, name, length, loop="loop"):
        self.animations[name] = Animation(self, name, length, loop)
        return self.animations[name]

    def cube_count(self):
        return sum(len(b.cubes) for b in self.bones.values())

    # ---------------------------------------------------------------- atlas + uv

    @staticmethod
    def _size(cube, face):
        sx, sy, sz = (b - a for a, b in zip(cube["frm"], cube["to"]))
        return {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}[face]

    def _bake(self, cube, face):
        """Key of the picture for one face, painted or repeated to the exact size of the face."""
        name = self._material(cube, face)
        if name is None:
            return None
        w, h = (max(1, math.ceil(v - 0.01)) for v in self._size(cube, face))
        if name in self.paints:
            key = (name, w, h)
            if key not in self.baked:
                kind, color, seed = self.paints[name]
                if isinstance(color, tuple) and isinstance(color[0], (str, tuple, list)):
                    seed, width = seed
                    img = Image.new("RGBA", (w, h))
                    for x in range(0, w, width):
                        c = texture(kind, color[x // width % len(color)], width, h, seed + x)
                        img.paste(c, (x, 0))
                else:
                    img = texture(kind, color, w, h, seed)
                self.baked[key] = img
            return key
        src = self.materials[name]
        if cube["uv"] == "fit":
            key = (name, 0, 0)
            self.baked.setdefault(key, src)
        else:
            key = (name, w, h)
            if key not in self.baked:
                img = Image.new("RGBA", (w, h))
                for y in range(0, h, src.height):
                    for x in range(0, w, src.width):
                        img.paste(src, (x, y))
                self.baked[key] = img
        return key

    def mask_seams(self):
        """For fixed joins in a bone, let the last opaque trim own the shared pixels.

        Work on copies, never the material shared by other faces. Only cut out
        whole texels covered by an opaque, flush face. Leave partial pixels,
        rotations, inflated boxes and different bones alone.
        """
        axes = {"north": (0, 1, 2), "south": (0, 1, 2), "east": (2, 1, 0),
                "west": (2, 1, 0), "up": (0, 2, 1), "down": (0, 2, 1)}
        for bone in self.bones.values():
            for side, (i, j, k) in axes.items():
                planes = {}
                for n, cube in enumerate(bone.cubes):
                    if any(cube["rotation"]) or cube["inflate"] or self._material(cube, side) is None:
                        continue
                    lo, hi = cube["frm"], cube["to"]
                    if min(hi[i]-lo[i], hi[j]-lo[j]) <= 0:
                        continue
                    depth = (hi if side in ("south", "east", "up") else lo)[k]
                    planes.setdefault(round(depth, 6), []).append((n, cube))
                for plane in planes.values():
                    if len(plane) < 2:
                        continue
                    faces = [(n, c, self.baked[self._bake(c, side)]) for n, c in plane]
                    # Cut mesh back to meet solid caps, never punch holes in a cap for mesh.
                    opaque = [img.getchannel("A").getextrema()[0] == 255 for _, _, img in faces]
                    for pos, (n, cube, img) in enumerate(faces):
                        if img.size != tuple(math.ceil(s-1e-6) for s in self._size(cube, side)):
                            continue
                        a, b = cube["frm"], cube["to"]
                        mask = None
                        for q, (_, other, _) in enumerate(faces):
                            if not opaque[q] or (opaque[pos] and q <= pos):
                                continue
                            lo, hi = other["frm"], other["to"]
                            x, y = max(a[i], lo[i]), max(a[j], lo[j])
                            u, v = min(b[i], hi[i]), min(b[j], hi[j])
                            left, right = (b[i]-u, b[i]-x) if side in ("north", "east") else (x-a[i], u-a[i])
                            top, bottom = (y-a[j], v-a[j]) if side == "up" else (b[j]-v, b[j]-y)
                            # A clipped last texel is covered if the cut reaches the edge.
                            box = (math.ceil(left-1e-6), math.ceil(top-1e-6),
                                   img.width if right >= b[i]-a[i]-1e-6 else math.floor(right+1e-6),
                                   img.height if bottom >= b[j]-a[j]-1e-6 else math.floor(bottom+1e-6))
                            if box[0] >= box[2] or box[1] >= box[3]:
                                continue
                            if mask is None:
                                mask = img.copy()
                            mask.paste((0, 0, 0, 0), box)
                        if mask is not None:
                            cube["material"] = {f: self._material(cube, f) for f in FACES}
                            cube["material"][side] = self.material(f"join_{bone.name}_{n}_{side}", mask)
        self.baked.clear()

    def _atlas(self):
        """Shelf-packs every baked face once. 1 px padding keeps neighbours from bleeding."""
        for b in self.bones.values():
            for c in b.cubes:
                for f in FACES:
                    self._bake(c, f)
        # identical pictures share one place
        same, unique = {}, {}
        for key, img in self.baked.items():
            same[key] = unique.setdefault((img.size, img.tobytes()), key)
        items = sorted(((k, self.baked[k]) for k in unique.values()), key=lambda kv: (-kv[1].height, -kv[1].width, str(kv[0])))
        side = 16
        while True:
            x = y = shelf = 0
            place, ok = {}, True
            for name, img in items:
                w, h = img.width + 2, img.height + 2
                if x + w > side:
                    x, y, shelf = 0, y + shelf, 0
                if w > side or y + h > side:
                    ok = False
                    break
                place[name] = (x + 1, y + 1)
                x, shelf = x + w, max(shelf, h)
            if ok:
                break
            side *= 2
            assert side <= 2048, "the texture is over 2048 px: split the model or repeat face sizes"
        sheet = Image.new("RGBA", (side, side))
        for name, (x, y) in place.items():
            img = self.baked[name]
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1), (0, 0)):   # the padding repeats the edge pixels
                sheet.paste(img, (x + dx, y + dy))
        return sheet, {k: place[v] for k, v in same.items()}

    def lint(self, show=6):
        """The Minecraft texture rules that can be measured. Returns the problems, worst first."""
        out, seen = [], set()
        for b in self.bones.values():
            for c in b.cubes:
                dims = [q - p for p, q in zip(c["frm"], c["to"])]
                if any(0 < d < 1 for d in dims):
                    out.append((3, f"mixel: {b.name} has a cube thinner than 1 texel ({' x '.join(f'{d:g}' for d in dims)})"))
                for f in FACES:
                    key = self._bake(c, f)
                    if key is None:
                        continue
                    (w, h), img = self._size(c, f), self.baked[key]
                    if key[1] == 0 and (abs(img.width - w) > 1 or abs(img.height - h) > 1):
                        out.append((1, f"mixel: {key[0]} is {img.width}x{img.height} on a {w:g}x{h:g} face"))
                    if key in seen:
                        continue
                    seen.add(key)
                    px = np.asarray(img).astype(int)
                    solid = px[..., 3] > 25
                    codes = np.where(solid, px[..., 0] << 16 | px[..., 1] << 8 | px[..., 2], -1)
                    tones = len(np.unique(codes[solid]))
                    if 0 < (px[..., 3] < 250).sum() - (px[..., 3] < 5).sum():
                        out.append((4, f"half-transparent pixels in {key[0]}"))
                    if tones == 1 and min(img.size) >= 6 and not c["light"]:
                        out.append((2, f"flat: {key[0]} is one colour on a {img.width}x{img.height} face"))
                    if tones > 32 or (key[0] in self.paints and tones > 12 and not isinstance(self.paints[key[0]][1], tuple)):
                        out.append((2, f"palette: {key[0]} uses {tones} colours"))
                    if min(img.size) >= 8 and solid.all():
                        pad = np.pad(codes, 1, constant_values=-2)
                        alone = ((codes != pad[:-2, 1:-1]) & (codes != pad[2:, 1:-1]) & (codes != pad[1:-1, :-2]) & (codes != pad[1:-1, 2:])).mean()
                        if alone > 0.35:
                            out.append((2, f"noise: {alone:.0%} single pixels in {key[0]} (vanilla blocks: 10-30 %)"))
        counts = {}
        for item in out:
            counts[item] = counts.get(item, 0) + 1
        problems = [text + (f"  x{n}" if n > 1 else "") for (_, text), n in sorted(counts.items(), key=lambda kv: (kv[0][0], -kv[1]))]
        for text in problems[:show]:
            print("  rule broken:", text)
        if len(problems) > show:
            print(f"  ... and {len(problems) - show} more")
        return problems

    @staticmethod
    def _material(cube, face):
        m = cube["material"]
        if not isinstance(m, dict):
            return m
        for key in (face, "side" if face not in ("up", "down") else None, "*"):
            if key in m:
                return m[key]
        return None

    def _uv(self, cube, face, place):
        key = self._bake(cube, face)
        if key is None:
            return None
        (ax, ay), img = place[key], self.baked[key]
        w, h = (img.width, img.height) if key[1] == 0 else self._size(cube, face)
        return [ax, ay, ax + max(0.5, min(w, img.width)), ay + max(0.5, min(h, img.height))]

    # ---------------------------------------------------------------- export

    def save(self, path, *, repaint=False):
        """For legacy exports, repaint=True retains the original rig and UUIDs."""
        sheet, place = self._atlas()
        buf = io.BytesIO()
        sheet.save(buf, "PNG")
        elements, groups = [], []

        def walk(b):
            groups.append(dict(name=b.name, uuid=b.uuid, export=True, locked=False, scope=0, selected=False, visibility=True,
                               origin=list(b.pivot), rotation=list(b.rotation), color=0, children=[], reset=False, shade=True,
                               mirror_uv=False, autouv=0, isOpen=True))
            kids = []
            for i, c in enumerate(b.cubes):
                uid, faces = self.uid("cube", b.name, i), {}
                for f in FACES:
                    uv = self._uv(c, f, place)
                    faces[f] = {"uv": [0, 0, 0, 0], "texture": None} if uv is None else {"uv": uv, "texture": 0}
                e = dict(name=f"{b.name}_{i}", box_uv=False, render_order="default", locked=False, export=True, scope=0,
                         allow_mirror_modeling=True, **{"from": list(c["frm"])}, to=list(c["to"]), autouv=0, color=0,
                         light_emission=c["light"], inflate=c["inflate"], origin=list(c["origin"]), faces=faces, type="cube", uuid=uid)
                if any(c["rotation"]):
                    e["rotation"] = list(c["rotation"])
                elements.append(e)
                kids.append(uid)
            return dict(uuid=b.uuid, isOpen=True, children=kids + [walk(k) for k in b.children])

        outliner = [walk(b) for b in self.roots]
        animations = []
        for a in self.animations.values():
            animators = {}
            for bone, channels in a.tracks.items():
                frames = []
                for channel, (keys, interp) in channels.items():
                    for t, v in keys.items():
                        frames.append(dict(channel=channel, data_points=[dict(zip("xyz", map(lambda n: f"{n:g}", v)))],
                                           uuid=self.uid("key", a.name, bone, channel, t), time=t, color=-1, interpolation=interp))
                animators[self.bones[bone].uuid] = dict(name=bone, type="bone", rotation_global=False, quaternion_interpolation=False,
                                                        keyframes=frames)
            animations.append(dict(uuid=self.uid("anim", a.name), name=a.name, loop=a.loop, override=False, length=a.length, snapping=20,
                                   selected=False, anim_time_update="", blend_weight="", start_delay="", loop_delay="", animators=animators))
        tex = dict(name=f"{self.name}.png", path="", folder="", namespace="", id="0", group="", scope=0, width=sheet.width,
                   height=sheet.height, uv_width=sheet.width, uv_height=sheet.height, particle=False, use_as_default=False,
                   layers_enabled=False, sync_to_project="", file_format="png", render_mode="default", render_sides="auto",
                   wrap_mode="limited", pbr_channel="color", fps=7, frame_time=1, frame_order_type="loop", frame_order="",
                   frame_interpolate=False, visible=True, internal=True, saved=False, uuid=self.uid("texture"),
                   source="data:image/png;base64," + base64.b64encode(buf.getvalue()).decode())
        doc = dict(meta=dict(format_version="5.0", model_format="free", box_uv=False), name=self.name, model_identifier="",
                   visible_box=[1, 1, 0], variable_placeholders="", resolution=dict(width=sheet.width, height=sheet.height),
                   elements=elements, groups=groups, outliner=outliner, textures=[tex], animations=animations)
        path = Path(path)
        if repaint and path.exists():
            old = json.loads(path.read_bytes())
            if old["name"] != self.name or len(old["textures"]) != 1:
                raise ValueError(f"{path}: expected the original single-atlas model")
            for src, dst in zip(elements, old["elements"], strict=True):
                for key in ("from", "to", "origin", "rotation"):
                    if not np.allclose(src.get(key, (0, 0, 0)), dst.get(key, (0, 0, 0)), rtol=0, atol=1e-6):
                        raise ValueError(f"{path}: repaint would change {dst['name']} {key}")
                for side, face in src["faces"].items():
                    dst["faces"][side]["uv"] = face["uv"]
            old["resolution"] = doc["resolution"]
            for key in ("source", "height", "width", "uv_height", "uv_width"):
                old["textures"][0][key] = tex[key]
            doc = old
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(doc, separators=(",", ":")))
        print(f"{path}: {len(elements)} cubes, {len(groups)} bones, texture {sheet.width}px, {path.stat().st_size // 1024} KB, "
              f"animations: {', '.join(self.animations) or 'none'}")
        return self.lint()

    # ---------------------------------------------------------------- preview

    def _quads(self, place, anim, t):
        a = self.animations[anim] if anim else None
        out = []

        def walk(b, parent):
            rot, pos, scl = b.rotation, (0, 0, 0), (1, 1, 1)
            if a:
                rot = tuple(x + y for x, y in zip(rot, a.at(b.name, "rotation", t)))
                pos, scl = a.at(b.name, "position", t), a.at(b.name, "scale", t)
            local = _about(b.pivot, _rot(rot) @ np.diag(scl))
            local[:3, 3] += pos
            m = parent @ local
            for c in b.cubes:
                cm = m @ _about(c["origin"], _rot(c["rotation"]))
                i = c["inflate"]
                (x0, y0, z0), (x1, y1, z1) = [v - i for v in c["frm"]], [v + i for v in c["to"]]
                # top-left, top-right, bottom-right, bottom-left seen from outside
                corners = dict(north=[(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
                               south=[(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                               east=[(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
                               west=[(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
                               up=[(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
                               down=[(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)])
                for f in FACES:
                    uv = self._uv(c, f, place)
                    if uv is not None:
                        pts = np.array([list(p) + [1] for p in corners[f]], float) @ cm.T
                        out.append((pts[:, :3], uv, c["light"]))
            for k in b.children:
                walk(k, m)

        for b in self.roots:
            walk(b, np.eye(4))
        return out

    def render(self, path, yaw=35, pitch=20, size=900, anim=None, time=0, background="#aecbe8", player=True, zoom=1.0, camera=None):
        """Orthographic picture. yaw 0 looks at the north (front) face, 180 at the back. `player` adds a 1.8 m person for scale.
        Returns the camera (scale, centre); pass it to the next render to keep frames of an animation aligned."""
        sheet, place = self._atlas()
        tex = np.asarray(sheet, float)
        quads = self._quads(place, anim, time)
        view = _rot((pitch, 0, 0)) @ _rot((0, 180 + yaw, 0))
        pts = np.concatenate([q[0] for q in quads]) @ view.T
        low, high = pts.min(0), pts.max(0)
        if player:
            px = min(q[0][:, 0].min() for q in quads) - 14
            for (a, b, col) in (((-4, 0, -2), (4, 12, 2), (62, 70, 120)), ((-8, 12, -2), (8, 24, 2), (60, 160, 160)), ((-4, 24, -4), (4, 32, 4), (200, 150, 120))):
                (x0, y0, z0), (x1, y1, z1) = a, b
                box = [[(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                       [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
                       [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)]]
                quads += [(np.array(p, float) + (px, 0, 0), col, 0) for p in box]
            p2 = np.array([[px - 8, 0, 0], [px + 8, 32, 0]]) @ view.T
            low, high = np.minimum(low, p2.min(0)), np.maximum(high, p2.max(0))
        s = size * 0.92 / max(high[0] - low[0], high[1] - low[1]) * zoom
        cx, cy = (low[0] + high[0]) / 2, (low[1] + high[1]) / 2
        s, cx, cy = camera or (s, cx, cy)
        img = np.ones((size, size, 3)) * np.array(rgb(background))
        depth = np.full((size, size), -1e9)
        sun = np.array([-0.35, 0.8, -0.5])
        sun /= np.linalg.norm(sun)
        see = []
        for p, uv, light in quads:
            n = np.cross(p[1] - p[0], p[3] - p[0])
            ln = np.linalg.norm(n)
            if ln < 1e-9:
                continue
            shade = 1.0 if light else 0.62 + 0.38 * max(0.0, float(-n @ sun / ln))
            v = p @ view.T
            see.append((v, uv, shade))
        for v, uv, shade in see:
            q = np.stack([(v[:, 0] - cx) * s + size / 2, size / 2 - (v[:, 1] - cy) * s], 1)
            o, e1, e2 = q[0], q[1] - q[0], q[3] - q[0]
            det = e1[0] * e2[1] - e1[1] * e2[0]
            if abs(det) < 1e-6:
                continue
            x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0)
            x1, y1 = np.minimum(np.ceil(q.max(0)).astype(int) + 1, size)
            if x0 >= x1 or y0 >= y1:
                continue
            gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
            dx, dy = gx - o[0], gy - o[1]
            a, b = (dx * e2[1] - dy * e2[0]) / det, (dy * e1[0] - dx * e1[1]) / det
            z = v[0, 2] + a * (v[1, 2] - v[0, 2]) + b * (v[3, 2] - v[0, 2])
            hit = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (z > depth[y0:y1, x0:x1])
            if not hit.any():
                continue
            if len(uv) == 3:
                col, alpha = np.broadcast_to(np.array(uv, float), gx.shape + (3,)), np.full(gx.shape, 255.0)
            else:
                u = np.clip((uv[0] + a * (uv[2] - uv[0])).astype(int), 0, tex.shape[1] - 1)
                w = np.clip((uv[1] + b * (uv[3] - uv[1])).astype(int), 0, tex.shape[0] - 1)
                col, alpha = tex[w, u, :3], tex[w, u, 3]
            hit &= alpha > 25
            f = (alpha / 255)[..., None]
            region = img[y0:y1, x0:x1]
            region[hit] = (col * shade * f + region * (1 - f))[hit]
            solid = hit & (alpha > 200)
            depth[y0:y1, x0:x1][solid] = z[solid]
        Path(path).parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(img.clip(0, 255).astype("uint8")).save(path)
        return s, cx, cy
