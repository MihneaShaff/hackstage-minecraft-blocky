"""Beraria layout study from the runtime plan: a top-down map and an isometric render with the models and the NPC cast.

Run after make.py: python models/beraria/preview.py   (needs a JDK: JAVA_HOME or javac on the PATH)
Writes docs/img/beraria/layout.png, scene.png, stage.png and bars.png.
"""
import json
import math
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT/'tools'))
import bbkit
from make_brand_art import label, INK, PAPER, GOLD

OUT = ROOT/'docs/img/beraria'
RES = ROOT/'plugins/nibiru-events/plugin/src/main/resources'
SRC = ROOT/'plugins/nibiru-events/plugin/src/main/java/ro/nibiru/events/venue'
X1, X2, Z1, Z2 = -286, -228, -176, -114


def dump():
    java = Path(os.environ.get('JAVA_HOME', ''))/'bin'
    javac = str(java/'javac') if java.exists() else 'javac'
    run = str(java/'java') if java.exists() else 'java'
    with tempfile.TemporaryDirectory() as tmp:
        files = [ROOT/'tools/BerariaDump.java'] + [SRC/f'{n}.java' for n in ('VenuePlan', 'Cable', 'BackstagePlan', 'BerariaPlan')]
        subprocess.run([javac, '-d', tmp] + [str(f) for f in files], check=True)
        out = subprocess.run([run, '-cp', tmp, 'ro.nibiru.events.venue.BerariaDump'], check=True, capture_output=True, text=True)
    return json.loads(out.stdout)


def frame(yaw):
    r = math.radians(yaw)
    return (-math.sin(r), math.cos(r)), (-math.cos(r), -math.sin(r))


def npcs():
    """Absolute homes of the beraria-* venue staff: (area, id, x, y, z, yaw, seated)."""
    text = (RES/'venue-staff.yml').read_text(encoding='utf8')
    out = []
    for block in re.split(r'\n(?=\S)', text):
        head = re.match(r'(beraria-\w+):', block)
        if not head:
            continue
        ax, ay, az, ayaw = json.loads(re.search(r'\n  at: (\[.*?\])', block).group(1))
        fwd, right = frame(ayaw)
        for name, body in re.findall(r'\n    ([\w-]+): \{(.*?)\}(?=\n    [\w-]+: \{|\n  \w|\Z)', block, re.S):
            o = json.loads(re.search(r'offset: (\[.*?\])', body).group(1))
            look = json.loads(re.search(r'look-at: (\[.*?\])', body).group(1))
            x, z = ax + right[0]*o[0] + fwd[0]*o[2], az + right[1]*o[0] + fwd[1]*o[2]
            lx, lz = ax + right[0]*look[0] + fwd[0]*look[2], az + right[1]*look[0] + fwd[1]*look[2]
            yaw = math.degrees(math.atan2(-(lx - x), lz - z))
            skin = re.search(r'skin: (\w+)', body).group(1)
            item = re.search(r'(?:item|pickup): "minecraft:\w+@nibiru:(\w+/\w+)"', body)
            out.append((head.group(1), name, x, ay + o[1], z, yaw, 'pose: seated' in body, skin, item and item.group(1)))
    return out


def beads():
    for x in range(X1, X2, 12):
        for x1, z1, x2, z2 in ((x, Z1, x + 12, Z2), (x + 12, Z1, x, Z2)):
            length = math.hypot(x2 - x1, z2 - z1)
            n = int(length / .8)
            for i in range(1, n):
                t = i / n
                yield x1 + .5 + (x2 - x1)*t, 86 - .2 - min(1.6, length*.06)*4*t*(1 - t), z1 + .5 + (z2 - z1)*t


def clearance(plan):
    """ey's festoon beads must hang free of every model: rotate each model's box into the world and test the beads."""
    boxes = {}
    for model, x, y, z, yaw in plan['pieces']:
        if model not in boxes:
            src = bbkit.load(HERE/f'{model}.bbmodel')
            pts = [c[k] for b in src.bones.values() for c in b.cubes for k in ('frm', 'to')]
            boxes[model] = [min(p[i] for p in pts) for i in range(3)], [max(p[i] for p in pts) for i in range(3)]
        lo, hi = boxes[model]
        fwd, right = frame(yaw)
        corners = [(x + (right[0]*mx - fwd[0]*mz)/16, z + (right[1]*mx - fwd[1]*mz)/16)
                   for mx in (lo[0], hi[0]) for mz in (lo[2], hi[2])]
        xs, zs = [c[0] for c in corners], [c[1] for c in corners]
        for bx, by, bz in beads():
            if min(xs) - .1 < bx < max(xs) + .1 and min(zs) - .1 < bz < max(zs) + .1 and y + lo[1]/16 - .1 < by < y + hi[1]/16 + .1:
                raise SystemExit(f'{model} at {x} {y} {z} touches ey\'s bead at {bx:.2f} {by:.2f} {bz:.2f}')


COLORS = {'spruce_planks': '#7c5a3a', 'stripped_spruce_wood': '#a98352', 'stripped_spruce_log': '#a98352',
          'spruce_slab': '#7c5a3a', 'spruce_stairs': '#6b4c30', 'spruce_fence': '#6b4c30', 'spruce_trapdoor': '#6b4c30',
          'cherry_planks': '#e7b3a4', 'ochre_froglight': '#ffd77a', 'stripped_dark_oak_wood': '#5d3d27',
          'stripped_dark_oak_log': '#5d3d27', 'dark_oak_planks': '#4a3020', 'dark_oak_slab': '#4a3020',
          'packed_mud': '#9c7a5c', 'hay_block': '#d9b23a', 'moss_block': '#5b8f3a', 'azalea': '#6fae4e',
          'flowering_azalea': '#c77fd0', 'azalea_leaves': '#5f9e48', 'flowering_azalea_leaves': '#b07acb',
          'lantern': '#ffc85a', 'deck': '#d8c39a', 'inlay': '#8f8c8a', 'air': None, 'light': None}


def kind(state):
    return state.split('[')[0]


def layout(plan, cast):
    s, pad = 14, 40
    w, h = (X2 - X1 + 7)*s + 2*pad, (Z2 - Z1 + 5)*s + 2*pad + 150
    im = Image.new('RGB', (w, h), '#26203f')
    d = ImageDraw.Draw(im, 'RGBA')

    def px(x, z):
        return pad + (x - X1 + 1)*s, pad + (z - Z1 + 1)*s

    top = {}
    for x, y, z, state in plan['blocks']:
        k = kind(state)
        if COLORS.get(k) and (x, z) not in top or COLORS.get(k) and y >= top[(x, z)][0]:
            top[(x, z)] = (y, k)
    for x in range(X1, X2 + 1):
        for z in range(Z1, Z2 + 1):
            border = x in (X1, X2) or z in (Z1, Z2)
            y, k = top.get((x, z), (79, 'inlay' if border else 'deck'))
            a, b = px(x, z)
            d.rectangle((a, b, a + s - 1, b + s - 1), COLORS[k], '#00000022')
            if y >= 81 and k not in ('lantern',):
                d.rectangle((a + 3, b + 3, a + s - 4, b + s - 4), None, '#ffffff55')
    for x, y, z in beads():
        a, b = px(x - .5, z - .5)
        d.ellipse((a + s/2 - 2, b + s/2 - 2, a + s/2 + 2, b + s/2 + 2), '#ffe7a0')
    for x, y, z, bar in plan['stops']:
        a, b = px(x, z)
        d.rectangle((a + 4, b + 4, a + s - 5, b + s - 5), '#43e0ff' if bar else '#ffffff')
    colors = {'beraria-band': '#ff5fb0', 'beraria-bars': '#43e0ff', 'beraria-guests': '#9dff6a'}
    for area, name, x, y, z, yaw, seated, *_ in cast:
        a, b = px(x - .5, z - .5)
        c = (a + s/2, b + s/2)
        d.ellipse((c[0] - 5, c[1] - 5, c[0] + 5, c[1] + 5), colors[area], INK)
        f = (-math.sin(math.radians(yaw)), math.cos(math.radians(yaw)))
        d.line((c, (c[0] + f[0]*9, c[1] + f[1]*9)), INK, 2)
    for model, x, y, z, yaw in plan['pieces']:
        a, b = px(x - .5, z - .5)
        d.rectangle((a + s/2 - 3, b + s/2 - 3, a + s/2 + 3, b + s/2 + 3), None, GOLD, 2)
    notes = [('STAGE', -281.5, -157), ('HALBA', -261.5, -177.6), ('LIMONADA', -247.5, -177.6),
             ('FRESH', -233.5, -177.6), ('DANCE FLOOR', -273.5, -135.7), ('ARCH', -226, -152), ('MAIN AISLE', -246, -146)]
    for text, x, z in notes:
        a, b = px(x, z)
        label(d, int(a), int(b), text, 2, PAPER)
    legend = [('#ffffff', 'PLAYER SEAT'), ('#43e0ff', 'BAR COUNTER'), ('#ff5fb0', 'BAND + DANCERS'),
              ('#9dff6a', 'SEATED GUESTS'), (GOLD, 'MODEL'), ('#ffe7a0', 'EY STRING LIGHTS')]
    for i, (c, text) in enumerate(legend):
        a, b = pad + (i % 3)*330, h - 120 + (i // 3)*44
        d.rectangle((a, b, a + 20, b + 20), c)
        label(d, a + 34 + 6*len(text), b + 3, text, 2, PAPER)
    label(d, w//2, h - 160, 'BERARIA - TOP VIEW, NORTH UP', 2, GOLD)
    OUT.mkdir(parents=True, exist_ok=True)
    im.save(OUT/'layout.png')


# ------------------------------------------------------------------ isometric scene

def scene(plan, cast):
    cx, cz = (X1 + X2)/2, (Z1 + Z2)/2
    S = lambda x, y, z: ((x - cx)*16, (y - 80)*16, (z - cz)*16)
    m = bbkit.Model('beraria_scene')
    for k, color in COLORS.items():
        if color:
            m.paint(k, 'leaves' if 'leaves' in k or 'azalea' in k else 'neon' if k in ('ochre_froglight', 'lantern')
                    else 'stone' if k in ('inlay', 'packed_mud') else 'painted' if k in ('hay_block', 'moss_block') else 'planks', color)
    m.paint('fencepost', 'planks', '#3b2618')
    blocks = {(x, y, z): s for x, y, z, s in plan['blocks']}
    full = {p for p, s in blocks.items() if kind(s) not in ('air', 'light', 'spruce_fence', 'lantern', 'azalea', 'flowering_azalea',
                                                            'spruce_trapdoor', 'spruce_stairs', 'spruce_slab', 'dark_oak_slab')}
    ground = m.bone('ground')
    for x in range(X1 - 2, X2 + 3):
        for z in range(Z1 - 2, Z2 + 3):
            inside = X1 <= x <= X2 and Z1 <= z <= Z2
            if (x, 79, z) in blocks or (x, 80, z) in full:
                continue
            k = ('inlay' if x in (X1, X2) or z in (Z1, Z2) else 'deck') if inside else 'moss_block'
            ground.cube(S(x, 79, z), S(x + 1, 80, z + 1), {'up': k})
    built = m.bone('built')
    for (x, y, z), state in blocks.items():
        k = kind(state)
        if not COLORS.get(k):
            continue
        a = S(x, y, z)

        def box(x0, y0, z0, x1, y1, z1, mat=k, faces=None, light=0):
            built.cube((a[0] + x0, a[1] + y0, a[2] + z0), (a[0] + x1, a[1] + y1, a[2] + z1), faces or mat, light=light)
        if (x, y, z) in full:
            faces = {}
            for f, (dx, dy, dz) in {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0),
                                    'up': (0, 1, 0), 'down': (0, -1, 0)}.items():
                faces[f] = None if (x + dx, y + dy, z + dz) in full or (f == 'down') else k
            if any(faces.values()):
                box(0, 0, 0, 16, 16, 16, faces=faces, light=15 if k == 'ochre_froglight' else 0)
        elif k in ('spruce_slab', 'dark_oak_slab'):
            box(0, 8, 0, 16, 16, 16) if 'top' in state else box(0, 0, 0, 16, 8, 16)
        elif k == 'spruce_stairs':
            box(0, 0, 0, 16, 8, 16)
            facing = re.search(r'facing=(\w+)', state).group(1)
            box(*{'north': (0, 8, 0, 16, 16, 8), 'south': (0, 8, 8, 16, 16, 16), 'east': (8, 8, 0, 16, 16, 16),
                  'west': (0, 8, 0, 8, 16, 16)}[facing])
        elif k == 'spruce_fence':
            box(6, 0, 6, 10, 16, 10, 'fencepost')
        elif k == 'spruce_trapdoor':
            box(0, 0, 0, 16, 3, 16)
        elif k == 'lantern':
            hang = 'hanging=true' in state
            box(5, 2 if hang else 0, 5, 11, 9 if hang else 7, 11, light=15)
        else:
            box(2, 0, 2, 14, 13, 14)
    # ey's string-light posts and beads, for scale and clearance.
    for x in range(X1, X2 + 1, 12):
        for z in (Z1, Z2):
            a = S(x, 80, z)
            built.cube((a[0] + 6, a[1], a[2] + 6), (a[0] + 10, a[1] + 96, a[2] + 10), 'fencepost')
    for x, y, z in beads():
        a = S(x, y, z)
        built.cube((a[0] - 1.5, a[1] - 1.5, a[2] - 1.5), (a[0] + 1.5, a[1] + 1.5, a[2] + 1.5), 'lantern', light=15)
    cache = {}
    for n, (model, x, y, z, yaw) in enumerate(plan['pieces']):
        src = cache.setdefault(model, bbkit.load(HERE/f'{model}.bbmodel'))
        for k2, img in src.materials.items():
            m.material(model + k2, img)
        origin = S(x, y, z)
        root = m.bone(f'p{n}', origin, (0, 180 - yaw, 0))

        def walk(bone, parent):
            b = parent.bone(f'p{n}{bone.name}', tuple(o + p for o, p in zip(origin, bone.pivot)), bone.rotation)
            for c in bone.cubes:
                shift = lambda p: tuple(o + q for o, q in zip(origin, p))
                b.cube(shift(c['frm']), shift(c['to']), {f: model + v for f, v in c['material'].items()}, c['rotation'],
                       shift(c['origin']), 'fit', c['light'])
            for kid in bone.children:
                walk(kid, b)
        for bone in src.roots:
            walk(bone, root)
    textures = ROOT/'resourcepack/assets/nibiru/textures'
    for n, (area, name, x, y, z, yaw, seated, skin, held) in enumerate(cast):
        image = Image.open(textures/f'entity/npc/{skin}.png').convert('RGBA')
        X, Y, Z = S(x, y, z)
        b = m.bone(f'npc{n}', (X, Y, Z), (0, 180 - yaw, 0))

        def part(x0, y0, w, h, dd, u, v, z0=None, down=False):
            faces = {}
            for face, start, width in [('east', u, dd), ('north', u + dd, w), ('west', u + dd + w, dd), ('south', u + dd*2 + w, w)]:
                faces[face] = m.material(f'{skin}{u}_{v}{face}', image.crop((start, v + dd, start + width, v + dd + h)))
            faces['up'] = m.material(f'{skin}{u}_{v}top', image.crop((u + dd, v, u + dd + w, v + dd)))
            zz = Z - dd/2 if z0 is None else Z + z0
            if down:
                b.cube((X + x0, Y + y0, zz - h + dd), (X + x0 + w, Y + y0 + dd, zz + dd), {k: v for k, v in faces.items() if k != 'up'}, uv='fit')
            else:
                b.cube((X + x0, Y + y0, zz), (X + x0 + w, Y + y0 + h, zz + dd), faces, uv='fit')
        lift = -12 if seated else 0
        part(-4, 24 + lift, 8, 8, 8, 0, 0)
        part(-4, 12 + lift, 8, 12, 4, 16, 16)
        for ax in (-8, 4):
            part(ax, 12 + lift, 4, 12, 4, 40, 16)
        if seated:
            for lx in (-4, 0):
                b.cube((X + lx, Y - 4, Z - 12), (X + lx + 4, Y, Z + 2), m.material(f'{skin}leg', image.crop((4, 20, 8, 32))), uv='tile')
        else:
            for lx in (-4, 0):
                part(lx, 0, 4, 12, 4, 0, 16)
        if held:
            key = 'held' + held.replace('/', '')
            m.material(key, Image.open(textures/f'item/{held}.png'))
            b.cube((X - 11, Y + 9 + lift, Z - 4), (X - 1, Y + 19 + lift, Z - 3), {'north': key, 'south': key}, uv='fit')
    big = OUT/'scene_full.png'
    m.render(big, yaw=150, pitch=34, size=2400, player=False, background='#26203f')
    with Image.open(big) as im:
        im.convert('RGB').resize((1400, 1400), Image.LANCZOS).quantize(256).save(OUT/'scene.png', optimize=True)
        return im.copy()


if __name__ == '__main__':
    plan = dump()
    clearance(plan)
    cast = npcs()
    layout(plan, cast)
    full = scene(plan, cast).convert('RGB')
    (OUT/'scene_full.png').unlink()
    full.crop((470, 780, 1110, 1220)).resize((1280, 880), Image.NEAREST).save(OUT/'stage.png')
    full.crop((1330, 700, 2170, 1120)).resize((1260, 630), Image.LANCZOS).quantize(256).save(OUT/'bars.png', optimize=True)
    print(f"{len(plan['blocks'])} blocks, {len(plan['pieces'])} models, {len(plan['stops'])} stops, {len(cast)} NPCs")
