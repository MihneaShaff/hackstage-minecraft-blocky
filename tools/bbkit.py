"""Small kit for writing Blockbench models as Python: build, export .bbmodel (BetterModel 3.9 on 26.4), render previews.

    import sys; sys.path.insert(0, "tools")
    from bbkit import Model, noise, tile
    m = Model("palm")
    m.material("bark", noise("#8a6a45", 14))           # a material is a PIL image, 1 pixel = 1 unit by default
    trunk = m.bone("trunk", pivot=(0, 0, 0))
    trunk.cube((-2, 0, -2), (2, 40, 2), "bark", rotation=(0, 0, 5), origin=(0, 0, 0))
    crown = trunk.bone("crown", pivot=(0, 40, 0))
    sway = m.animation("idle", length=4, loop="loop")
    sway.rotate(crown, {0: (0, 0, 0), 2: (0, 0, 4), 4: (0, 0, 0)})
    m.save("models/palm/palm.bbmodel")
    m.render("models/palm/preview.png", yaw=35, pitch=20, size=900, anim="idle", time=1)

Units: 16 = one block. +Y up, -Z north. Origin (0,0,0) = the spot the model stands on.
Faces: material can be one name, or a dict {"north","south","east","west","up","down","side","*": name}; None hides a face.
`uv="fit"` stretches the material over the face, "tile" (default) crops it 1:1 and repeats by splitting nothing: a face
larger than the material is stretched by the smallest whole factor, so make materials as large as your big faces.
"""
import base64, io, json, math, random, uuid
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


def noise(color, amount=10, w=16, h=None, seed=0):
    """Flat colour with soft per-pixel variation, the basic vanilla-looking texture."""
    img, r, px = tile(color, w, h), random.Random(seed), None
    px = img.load()
    for y in range(img.height):
        for x in range(img.width):
            d = r.randint(-amount, amount)
            p = px[x, y]
            px[x, y] = tuple(max(0, min(255, v + d)) for v in p[:3]) + (p[3],)
    return img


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


class Model:
    def __init__(self, name):
        assert name.replace("_", "").isalnum() and name == name.lower(), "model ids are lowercase a-z0-9_"
        self.name, self.bones, self.roots, self.materials, self.animations = name, {}, [], {}, {}

    def uid(self, *parts):
        return str(uuid.uuid5(uuid.NAMESPACE_URL, "nebuniru/" + "/".join(map(str, (self.name,) + parts))))

    def material(self, name, image):
        self.materials[name] = image.convert("RGBA")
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

    def _atlas(self):
        """Shelf-packs the materials. 1 px padding keeps neighbours from bleeding."""
        side, items = 16, sorted(self.materials.items(), key=lambda kv: (-kv[1].height, kv[0]))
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
            assert side <= 1024, "textures over 1024 px: use smaller materials"
        sheet = Image.new("RGBA", (side, side))
        for name, (x, y) in place.items():
            sheet.paste(self.materials[name], (x, y))
        return sheet, place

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
        name = self._material(cube, face)
        if name is None:
            return None
        img, (ax, ay) = self.materials[name], place[name]
        sx, sy, sz = (b - a for a, b in zip(cube["frm"], cube["to"]))
        w, h = {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}[face]
        if cube["uv"] == "fit":
            w, h = img.width, img.height
        else:
            k = max(1, math.ceil(w / img.width), math.ceil(h / img.height))
            w, h = max(w / k, 0.5), max(h / k, 0.5)
        return [ax, ay, ax + min(w, img.width), ay + min(h, img.height)]

    # ---------------------------------------------------------------- export

    def save(self, path):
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
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(doc, separators=(",", ":")))
        print(f"{path}: {len(elements)} cubes, {len(groups)} bones, texture {sheet.width}px, {path.stat().st_size // 1024} KB, "
              f"animations: {', '.join(self.animations) or 'none'}")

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

    def render(self, path, yaw=35, pitch=20, size=900, anim=None, time=0, background="#aecbe8", player=True, zoom=1.0):
        """Orthographic picture. yaw 0 looks at the north (front) face, 180 at the back. `player` adds a 1.8 m person for scale."""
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
