"""Beraria (zone C) overlay models, drink and prop sprites, review sheets. Run: python models/beraria/make.py

Models (flat into plugins/BetterModel/models on the server):
  beraria_bar_halba, beraria_bar_limonada, beraria_bar_fresh   three bars wrapped 1 px around their block counter
  beraria_backdrop, beraria_speaker, beraria_mic, beraria_drums   the small concert stage
  beraria_arch, beraria_parasol                                  entrance sign and table parasols
Sprites: resourcepack/assets/nibiru/textures/item/drink/<id>.png (beraria.yml ids) and item/prop/{mic,guitar,sticks}.png.
Frames: bbkit's, front = -Z (north face), +X = the model's right, 16 px = 1 block. Every model is checked for coplanar
overlapping faces (z-fighting) before it is saved.
"""
import json
import re
import sys
from pathlib import Path
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT/'tools'))
from bbkit import Model, ramp
from make_brand_art import BRANDS, label, INK, PAPER, GOLD

PACK = ROOT/'resourcepack/assets/nibiru'
OUT = ROOT/'docs/img/beraria'
RES = ROOT/'plugins/nibiru-events/plugin/src/main/resources'
GLOW = ('hot', 'bulb', 'sign', 'menu', 'title', 'lens')
saved = []

# ------------------------------------------------------------------ z-fighting guard

FACE_AXES = {'west': (0, -1), 'east': (0, 1), 'down': (1, -1), 'up': (1, 1), 'north': (2, -1), 'south': (2, 1)}


def coplanar(m):
    """Faces of two axis-aligned cubes that lie in the same plane, point the same way and overlap: they z-fight."""
    faces = []
    for bone in m.bones.values():
        if any(bone.rotation):
            continue
        for i, c in enumerate(bone.cubes):
            if any(c['rotation']):
                continue
            lo = [v - c['inflate'] for v in c['frm']]
            hi = [v + c['inflate'] for v in c['to']]
            for face, (axis, sign) in FACE_AXES.items():
                if m._material(c, face) is None:
                    continue
                plane = hi[axis] if sign > 0 else lo[axis]
                rest = [a for a in range(3) if a != axis]
                faces.append(((axis, sign, round(plane, 4)), [(lo[a], hi[a]) for a in rest], f'{bone.name}#{i}.{face}'))
    bad = []
    for i, (key, rect, name) in enumerate(faces):
        for key2, rect2, name2 in faces[i+1:]:
            if key == key2 and all(min(a[1], b[1]) - max(a[0], b[0]) > 1e-6 for a, b in zip(rect, rect2)):
                bad.append(f'{name} / {name2}')
    return bad


def kit(name, accent, body, wood='#a8794a'):
    m = Model(name)
    for mat, kind, color in [('body', 'painted', body), ('edge', 'metal', accent), ('case', 'metal', '#3a3346'),
                             ('trim', 'metal', '#c9c6cf'), ('wood', 'planks', wood), ('dark', 'planks', '#5d3d27'),
                             ('hot', 'neon', accent), ('bulb', 'neon', '#ffd27a'), ('leaves', 'leaves', '#5aa35c')]:
        m.paint(mat, kind, color)
    m.stripes('awning', 'fabric', [accent, PAPER], 6)
    frame = m.bone('frame')

    def part(x, y, z, w, h, d, mat, bone=None, **kw):
        light = 15 if (mat in GLOW or isinstance(mat, dict) and any(v in GLOW for v in mat.values())) else 0
        (bone or frame).cube((x, y, z), (x + w, y + h, z + d), mat, light=light, **kw)
    return m, part


def save(m):
    bad = coplanar(m)
    assert not bad, f'{m.name}: coplanar faces z-fight: ' + ', '.join(bad[:8])
    problems = m.save(HERE/(m.name + '.bbmodel'))
    assert not problems, problems
    path = HERE/'preview'/(m.name + '.png')
    m.render(path, yaw=23, pitch=14, size=384, background='#26203f', player=m.name.startswith('beraria_bar'),
             anim='idle' if 'idle' in m.animations else None)
    saved.append(path)


# ------------------------------------------------------------------ sprites

def sprite(key):
    im = Image.new('RGBA', (16, 16))
    d = ImageDraw.Draw(im)
    glass, foam, ink = '#d9f3f6', '#fff6dc', INK
    fills = {'bere0': '#f0a72c', 'radler0': '#f7c948', 'limonada': '#f9e45b', 'menta': '#a9e48a', 'zmeura': '#f2709a',
             'portocale': '#ff9a2e', 'mere': '#e8c35a', 'ceai': '#c77a33'}
    if key == 'bere0':  # mug with foam and handle
        d.rectangle((3, 4, 11, 14), fills[key], ink)
        d.rectangle((11, 6, 14, 11), None, ink)
        d.line((12, 7, 12, 10), glass)
        d.rectangle((2, 2, 12, 5), foam, ink)
        d.point((5, 1), foam)
        d.point((9, 1), foam)
        d.line((5, 6, 5, 12), '#ffd27a')
        d.line((8, 7, 8, 13), '#c97c1c')
    elif key in ('apa', 'cola'):  # bottles
        body, cap = ('#7fc8ff', '#3d7dd8') if key == 'apa' else (BRANDS['bulbuc'][1], BRANDS['bulbuc'][2])
        d.rectangle((6, 1, 9, 3), cap, ink)
        d.polygon([(6, 3), (9, 3), (11, 6), (11, 14), (4, 14), (4, 6)], body, ink)
        d.rectangle((5, 8, 10, 11), PAPER if key == 'apa' else cap)
        d.line((5, 5, 5, 13), glass if key == 'apa' else '#b6fff0')
        if key == 'cola':
            d.point((7, 9), PAPER)
            d.point((8, 10), PAPER)
    else:  # tall glass with a fruit slice, straw and ice
        d.polygon([(3, 3), (12, 3), (11, 14), (4, 14)], glass, ink)
        d.polygon([(4, 6), (11, 6), (10, 13), (5, 13)], fills[key])
        d.line((5, 7, 5, 12), PAPER)
        d.rectangle((7, 8, 8, 9), glass)
        straw = {'menta': '#ff5fb0', 'zmeura': '#43e0ff'}.get(key, '#ff5fb0')
        d.line([(9, 6), (11, 1), (13, 1)], straw, 1)
        garnish = {'limonada': '#f7e13d', 'radler0': '#f7e13d', 'menta': '#3f9d4b', 'zmeura': '#c9134f',
                   'portocale': '#ff7a1a', 'mere': '#d9443a', 'ceai': '#ffb067'}[key]
        d.ellipse((1, 1, 6, 6), garnish, ink)
        d.line((3, 2, 3, 4), PAPER)
        if key == 'radler0':
            d.rectangle((3, 2, 12, 4), foam, ink)
    return im


def prop_sprite(key):
    im = Image.new('RGBA', (16, 16))
    d = ImageDraw.Draw(im)
    if key == 'mic':
        d.line((5, 14, 9, 7), '#2b2838', 3)
        d.line((5, 13, 8, 8), '#5b5670')
        d.ellipse((8, 2, 14, 8), '#c9c6cf', INK)
        d.line((9, 5, 13, 5), '#7f7a91')
        d.line((11, 3, 11, 7), '#7f7a91')
    elif key == 'guitar':
        d.line((9, 7, 14, 1), '#5d3d27', 2)
        d.rectangle((13, 0, 15, 2), '#3a3346')
        d.ellipse((1, 7, 9, 15), '#e09a4a', INK)
        d.ellipse((4, 4, 10, 10), '#e09a4a', INK)
        d.ellipse((4, 9, 7, 12), '#3a2418')
        d.line((3, 13, 6, 10), PAPER)
    else:  # two drum sticks
        for x in (0, 4):
            d.line((x + 2, 15, x + 10, 1), '#e8c48a', 2)
            d.line((x + 3, 14, x + 10, 2), '#b8864e')
            d.ellipse((x + 9, 0, x + 11, 2), '#fff4da')
    return im


def item(folder, key, im):
    path = f'item/{folder}/{key}'
    for rel, data in [(f'items/{folder}/{key}.json', {'model': {'type': 'minecraft:model', 'model': 'nibiru:' + path}}),
                      (f'models/{path}.json', {'parent': 'minecraft:item/handheld' if folder == 'prop' else 'minecraft:item/generated',
                                               'textures': {'layer0': 'nibiru:' + path}})]:
        p = PACK/rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(data, indent=2) + '\n')
    tex = PACK/f'textures/{path}.png'
    tex.parent.mkdir(parents=True, exist_ok=True)
    im.save(tex)


# ------------------------------------------------------------------ bars

BARS = {'halba': ('Bar Halba', '#f2a23a', '#7a3e2b'), 'limonada': ('Limonaderie', '#f6d743', '#4e8a5a'),
        'fresh': ('Fresh si ceai', '#ff8a3d', '#2f6f8f')}
SHORT = {'halba': 'HALBA', 'limonada': 'LIMONADA', 'fresh': 'FRESH'}


def menu_art(bar, drinks):
    art = Image.new('RGBA', (96, 44), INK)
    d = ImageDraw.Draw(art)
    d.rectangle((0, 0, 95, 43), None, ramp(BARS[bar][1])[1])
    label(d, 48, 2, 'MENIU - LEI', 1, GOLD)
    n = len(drinks)
    for i, (key, price) in enumerate(drinks):
        cx = round(96 * (i + .5) / n)
        art.alpha_composite(sprite(key), (cx - 8, 11))
        label(d, cx, 29, str(price), 1, GOLD)
    label(d, 48, 37, 'FARA ALCOOL', 1, PAPER)
    return art


def bar(key, drinks):
    title, accent, body = BARS[key]
    m, c = kit('beraria_bar_' + key, accent, body)
    m.paint('top', 'planks', '#c29361')
    m.paint('glassy', 'painted', '#cfe9ea')
    m.material('menu', menu_art(key, drinks))
    sign = Image.new('RGBA', (78, 12), INK)
    d = ImageDraw.Draw(sign)
    label(d, 39, 3, title.upper(), 1, accent)
    m.material('title', sign)
    half = 3 * len(SHORT[key]) + 3
    plaque = Image.new('RGBA', (2 * half, 9), ramp(body)[0])
    label(ImageDraw.Draw(plaque), half, 1, SHORT[key], 1, PAPER)
    m.material('plaque', plaque)
    # Shell 1 px around the block counter (x -56..56, y 0..16, z 0..16), top board overhanging the front.
    c(-57, 0, -1, 114, 15, 1, 'body')
    for x in (-57, 56):
        c(x, 0, 0, 1, 15, 16, 'body')
    c(-58, 15, -3, 116, 3, 20, 'top')
    c(-57, 0, -2, 114, 1, 1, 'dark')
    for x in range(-48, 49, 16):
        if abs(x) > half + 1:
            c(x - 1, 1, -2, 2, 12, 1, 'dark')
    c(-56, 13, -2, 112, 1, 1, 'hot')
    c(-half, 3, -2, 2 * half, 9, 1, {'north': 'plaque', 'side': 'dark', 'up': 'dark', 'down': 'dark'}, uv='fit')
    # Frame with a striped valance, a lit name sign and festoon bulbs down both sides.
    for x in (-56, 53):
        c(x, 18, -2, 3, 50, 3, 'wood')
    c(-56, 68, -2, 112, 3, 3, 'dark')
    c(-56, 64, -3, 112, 4, 1, 'awning')
    for x in range(-50, 51, 10):
        c(x - 2, 62, -3, 4, 2, 1, 'edge')
    for x in (-30, 29):
        c(x, 60, 0, 1, 8, 1, 'case')
    c(-40, 44, -1, 80, 16, 2, 'dark')
    c(-39, 46, -2, 78, 12, 1, {'north': 'title'}, uv='fit')
    for side in (-55, 54):
        c(side, 67, 1, 1, 1, 44, 'case')
        for z in range(5, 44, 6):
            drop = round(4 * (1 - ((z - 23) / 21) ** 2))
            c(side, 67 - drop, z, 1, drop, 1, 'case')
            c(side - 1 if side > 0 else side, 65 - drop, z, 2, 2, 2, 'bulb')
    # Back counter with jars and the lit menu board on the back wall (block wall at z 48..64, three blocks high).
    c(-50, 0, 40, 100, 14, 8, 'body')
    c(-51, 14, 39, 102, 2, 9, 'wood')
    c(-50, 26, 45, 100, 48, 3, 'dark')
    c(-48, 28, 44, 96, 44, 1, {'north': 'menu'}, uv='fit')
    if key == 'halba':
        m.paint('beer', 'painted', '#e9a12f')
        m.paint('foam', 'painted', '#fff1cf')
        c(-14, 18, 6, 28, 2, 6, 'trim')
        c(-2, 20, 7, 4, 12, 4, 'trim')
        c(-14, 32, 6, 28, 4, 6, 'edge')
        for x in (-11, -1, 9):
            c(x, 28, 4, 2, 4, 2, 'trim')
            c(x, 36, 8, 2, 8, 2, 'hot' if x == -1 else 'wood')
        c(-15, 18, -1, 30, 1, 5, 'case')
        for x in (-46, -38, -30, 24, 32, 40):
            c(x, 18, 1, 5, 7, 5, 'beer')
            c(x, 25, 1, 5, 2, 5, 'foam')
            c(x + 5, 20, 2, 1, 4, 2, 'glassy')
        for x in (-44, -28, 20, 36):
            c(x, 16, 41, 8, 10, 6, 'wood')
            c(x + 1, 26, 42, 6, 1, 3, 'trim')
    elif key == 'limonada':
        m.paint('lemon', 'painted', '#f9e45b')
        m.paint('mint', 'painted', '#a9e48a')
        m.paint('rasp', 'painted', '#f2709a')
        for x, juice in [(-40, 'lemon'), (-6, 'mint'), (28, 'rasp')]:
            c(x, 18, 4, 10, 14, 10, juice)
            c(x + 1, 32, 5, 8, 2, 8, 'trim')
            c(x + 4, 20, 3, 2, 2, 1, 'trim')
        c(42, 18, 2, 12, 3, 9, 'wood')
        for x, z in [(43, 3), (47, 6), (51, 3), (43, 7)]:
            c(x, 21, z, 3, 3, 3, 'lemon')
        for x in (-48, -20, 14, 40):
            c(x, 16, 42, 5, 8, 5, 'lemon' if x < 0 else 'rasp')
            c(x + 1, 24, 43, 3, 2, 3, 'trim')
    else:
        m.paint('orange', 'painted', '#ff9a2e')
        m.paint('tea', 'painted', '#c77a33')
        m.paint('cola', 'painted', BRANDS['bulbuc'][1])
        c(-40, 18, 4, 8, 10, 8, 'trim')
        c(-38, 28, 6, 4, 4, 4, 'orange')
        c(-24, 18, 2, 16, 4, 10, 'wood')
        for i in range(3):
            c(-23 + 5 * i, 22, 3, 4, 4, 4, 'orange')
            c(-23 + 5 * i, 22, 8, 4, 4, 4, 'orange')
        for i in range(2):
            c(-20 + 5 * i, 26, 5, 4, 4, 4, 'orange')
        c(8, 18, 4, 10, 14, 10, 'tea')
        c(9, 32, 5, 8, 2, 8, 'trim')
        c(12, 20, 3, 2, 2, 1, 'trim')
        for i in range(4):
            c(28 + 5 * i, 18, 4, 3, 9, 3, 'cola')
            c(28 + 5 * i, 27, 4, 3, 1, 3, 'edge')
        for x in (-46, -30, 18, 34):
            c(x, 16, 41, 8, 6, 6, 'wood')
            c(x + 1, 22, 42, 2, 2, 2, 'orange')
            c(x + 5, 22, 43, 2, 2, 2, 'orange')
    save(m)


# ------------------------------------------------------------------ stage

def backdrop():
    m, c = kit('beraria_backdrop', '#ffb347', '#3a2440')
    m.paint('curtain', 'fabric', '#4a2a4f')
    live = Image.new('RGBA', (76, 10), INK)
    label(ImageDraw.Draw(live), 38, 1, 'BERARIA LIVE', 1, GOLD)
    m.material('sign', live)
    m.paint('lens', 'neon', '#fff0c4')
    c(-100, 0, -1, 200, 58, 1, 'curtain')
    # Vertical festoon strands: a dark wire with warm bulbs, shorter behind the sign.
    for x in range(-92, 93, 12):
        top = 40 if abs(x) < 46 else 54
        c(x, 4, -2, 1, top - 4, 1, 'case')
        for y in range(8 + (x // 12) % 2 * 4, top - 2, 8):
            c(x - 1, y, -4, 3, 3, 2, 'bulb')
    c(-40, 42, -3, 80, 14, 2, 'dark')
    c(-38, 44, -4, 76, 10, 1, {'north': 'sign'}, uv='fit')
    # Truss with two warm spots aimed at the singer (Beraria.SPOTS).
    c(-102, 58, -6, 204, 3, 5, 'case')
    for x in (-91, 91):
        spot = m.bone('spot' + ('l' if x < 0 else 'r'), pivot=(x, 57, -6), rotation=(-30, -12 if x < 0 else 12, 0))
        c(x - 4, 49, -10, 8, 8, 8, 'case', bone=spot)
        c(x - 3, 50, -11, 6, 6, 1, 'lens', bone=spot)
        c(x - 1, 57, -7, 2, 1, 2, 'trim', bone=spot)
    save(m)


def speaker():
    m, c = kit('beraria_speaker', '#ffb347', '#2b2838')
    cone = Image.new('RGBA', (8, 8), '#2b2838')
    d = ImageDraw.Draw(cone)
    d.ellipse((0, 0, 7, 7), '#5b5670', INK)
    d.ellipse((2, 2, 5, 5), '#1c1a26')
    d.point((3, 3), '#8d88a3')
    m.material('cone', cone)
    tw = Image.new('RGBA', (4, 4), '#2b2838')
    ImageDraw.Draw(tw).ellipse((0, 0, 3, 3), '#8d88a3', INK)
    m.material('tweeter', tw)
    c(-6, 0, 0, 12, 20, 10, 'case')
    c(-4, 3, -1, 8, 8, 1, {'north': 'cone'}, uv='fit')
    c(-2, 13, -1, 4, 4, 1, {'north': 'tweeter'}, uv='fit')
    c(-6, 0, -1, 12, 1, 1, 'hot')
    c(-6, 19, -1, 12, 1, 1, 'trim')
    c(-5, 20, 1, 10, 1, 8, 'wood')
    save(m)


def mic():
    m, c = kit('beraria_mic', '#ffb347', '#2b2838')
    c(-3, 0, -3, 6, 1, 6, 'case')
    c(-0.5, 1, -0.5, 1, 24, 1, 'trim')
    c(-1, 25, -2, 2, 2, 4, 'case')
    c(-1, 26, -4, 2, 3, 2, 'trim')
    c(-1, 23, -1, 2, 1, 2, 'hot')
    save(m)


def drums():
    m, c = kit('beraria_drums', '#ffb347', '#a8332f')
    m.paint('shell', 'painted', '#a8332f')
    m.paint('skin', 'painted', '#f3ead6')
    m.paint('cymbal', 'metal', '#e2b54a')
    head = Image.new('RGBA', (10, 10), '#f3ead6')
    d = ImageDraw.Draw(head)
    d.ellipse((1, 1, 8, 8), '#ffcc52', '#a8332f')
    d.text((3, 1), '', fill=INK)
    label(d, 5, 2, 'B', 1, INK)
    m.material('head', head)
    c(-6, 0, -4, 12, 12, 8, 'shell')
    c(-5, 1, -5, 10, 10, 1, {'north': 'head'}, uv='fit')
    c(-5, 12, -2, 10, 1, 4, 'trim')
    c(-4, 13, -3, 8, 5, 6, 'shell')
    c(-4, 18, -3, 8, 1, 6, 'skin')
    c(-12, 0, 1, 2, 10, 2, 'trim')
    c(-15, 10, -2, 8, 4, 8, 'shell')
    c(-15, 14, -2, 8, 1, 8, 'skin')
    c(8, 0, -2, 9, 12, 9, 'shell')
    c(8, 12, -2, 9, 1, 9, 'skin')
    c(-21, 0, 3, 2, 16, 2, 'trim')
    hat = m.bone('hihat', pivot=(-20, 17, 4))
    c(-24, 17, 0, 8, 1, 8, 'cymbal', bone=hat)
    c(-24, 19, 0, 8, 1, 8, 'cymbal', bone=hat)
    c(18, 0, -4, 2, 26, 2, 'trim')
    crash = m.bone('crash', pivot=(19, 26, -3))
    c(13, 26, -9, 12, 1, 12, 'cymbal', bone=crash)
    c(-20, 0, -9, 2, 22, 2, 'trim')
    ride = m.bone('ride', pivot=(-19, 22, -8))
    c(-26, 22, -14, 12, 1, 12, 'cymbal', bone=ride)
    # 120 BPM: the hi-hat closes on every beat (0.5 s), the cymbals ring on 1 and 3.
    idle = m.animation('idle', 1.0)
    idle.move(hat, {0: (0, 0, 0), .1: (0, -1, 0), .5: (0, 0, 0), .6: (0, -1, 0), 1.0: (0, 0, 0)})
    idle.rotate(crash, {0: (0, 0, 0), .1: (8, 0, -6), .35: (-3, 0, 2), .6: (2, 0, -1), 1.0: (0, 0, 0)})
    idle.rotate(ride, {0: (0, 0, 0), .5: (0, 0, 0), .6: (-6, 0, 5), .85: (2, 0, -2), 1.0: (0, 0, 0)})
    save(m)


# ------------------------------------------------------------------ garden

def arch():
    m, c = kit('beraria_arch', '#ffb347', '#3a2440')
    sign = Image.new('RGBA', (124, 16), INK)
    d = ImageDraw.Draw(sign)
    label(d, 62, 1, 'BERARIA', 2, GOLD)
    for x in (4, 118):
        d.rectangle((x, 5, x + 2, 10), '#f0a72c')
        d.rectangle((x, 3, x + 2, 4), '#fff1cf')
    m.material('sign', sign)
    c(-64, 0, -3, 128, 20, 6, 'dark')
    c(-62, 2, -4, 124, 16, 1, {'north': 'sign'}, uv='fit')
    c(-62, 2, 3, 124, 16, 1, {'south': 'sign'}, uv='fit')
    for x in range(-60, 61, 8):
        c(x - 1, 20, -1, 2, 2, 2, 'bulb')
    for x in (-66, 64):
        c(x, 0, -2, 2, 20, 4, 'edge')
        c(x, 20, -1, 2, 2, 2, 'bulb')
    for x in (-72, 66):
        c(x, 0, -3, 6, 12, 6, 'leaves')
        c(x + 1, 12, -2, 4, 5, 4, 'leaves')
    save(m)


def parasol():
    m, c = kit('beraria_parasol', '#f0a72c', '#fff4da')
    m.stripes('canvas', 'fabric', ['#f0a72c', '#fff4da'], 6)
    m.paint('canvas2', 'fabric', '#e07b39')
    c(-1, 0, -1, 2, 39, 2, 'wood')
    c(-22, 36, -22, 44, 2, 44, 'canvas')
    c(-17, 38, -17, 34, 2, 34, 'canvas2')
    c(-11, 40, -11, 22, 2, 22, 'canvas')
    c(-5, 42, -5, 10, 2, 10, 'canvas2')
    c(-1, 44, -1, 2, 2, 2, 'wood')
    c(-22, 33, -22, 44, 3, 1, 'canvas')
    c(-22, 33, 21, 44, 3, 1, 'canvas')
    c(-22, 33, -21, 1, 3, 42, 'canvas')
    c(21, 33, -21, 1, 3, 42, 'canvas')
    for x in (-19, 17):
        for z in (-19, 17):
            c(x, 31, z, 2, 2, 2, 'bulb')
    save(m)


def lineup():
    cols = 3
    sheet = Image.new('RGB', (384 * cols, 412 * ((len(saved) + cols - 1) // cols)), '#26203f')
    pen = ImageDraw.Draw(sheet)
    for i, path in enumerate(saved):
        x, y = i % cols * 384, i // cols * 412
        sheet.paste(Image.open(path).convert('RGB'), (x, y))
        label(pen, x + 192, y + 384, path.stem.split('_', 1)[1].upper().replace('_', ' '), 2, PAPER)
    OUT.mkdir(parents=True, exist_ok=True)
    sheet.save(OUT/'lineup.png')


if __name__ == '__main__':
    rows = re.findall(r'"(\w+) \| (\w+) \| (.+?) \| (\d+) lei"', (RES/'beraria.yml').read_text(encoding='utf8'))
    for _, key, _, _ in rows:
        item('drink', key, sprite(key))
    for key in ('mic', 'guitar', 'sticks'):
        item('prop', key, prop_sprite(key))
    strip = Image.new('RGBA', (16 * len(rows) + 2 * (len(rows) - 1), 16))
    for i, (_, key, _, _) in enumerate(rows):
        strip.alpha_composite(sprite(key), (18 * i, 0))
    OUT.mkdir(parents=True, exist_ok=True)
    strip.resize((strip.width * 8, 128), Image.NEAREST).save(OUT/'drinks.png')
    for key in BARS:
        bar(key, [(k, int(p)) for b, k, _, p in rows if b == key])
    backdrop()
    speaker()
    mic()
    drums()
    arch()
    parasol()
    lineup()
