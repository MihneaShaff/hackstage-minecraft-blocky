"""Trampoline park (Hype Play, zone E) models and previews. Run: python models/trampoline/make.py

Models (flat into plugins/BetterModel/models on the server):
  tramp_<colour>       round trampoline, 5.3 blocks across: black mat at 1 block (the barrier bed), padded rim, steel legs
  tramp_ring_<colour>  glowing horizontal hoop, 2.5 blocks inside, spins slowly (idle); placed over its trampoline
  tramp_sign           rules board on two posts
Colours: pink, cyan, gold, lime, orange, purple (easiest ring to highest). Front = -Z, 16 px = 1 block.
The overlay that places them is TrampolinePlan.java; docs/TRAMPOLINES.md.
"""
import math
import sys
from pathlib import Path
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT/'tools'))
from bbkit import Model
from make_brand_art import label, INK, PAPER, GOLD

OUT = ROOT/'docs/img/trampoline'
COLOURS = {'pink': '#ff5fb0', 'cyan': '#43e0ff', 'gold': '#f5b014', 'lime': '#7ee04a', 'orange': '#ff8a3d',
           'purple': '#8a3ffc'}
saved = []


def polygon(bone, radius, length, width, y0, y1, material, n=16, light=0, phase=0.0):
    """n boxes on a circle (tangent length x radial width), each turned by a multiple of 360/n."""
    for k in range(n):
        a = 360.0 * k / n + phase
        # Turn by at most 45 degrees: a quarter turn is the same box with length and width swapped.
        q = round(a / 90.0)
        r = a - 90.0 * q
        cx, cz = radius * math.sin(math.radians(a)), radius * math.cos(math.radians(a))
        lx, lz = (length, width) if q % 2 == 0 else (width, length)
        bone.cube((cx - lx / 2, y0, cz - lz / 2), (cx + lx / 2, y1, cz + lz / 2), material,
                  rotation=(0, r, 0), light=light)


def save(m, anim=None, player=False):
    problems = m.save(HERE/(m.name + '.bbmodel'))
    assert not problems, problems
    path = HERE/'preview'/(m.name + '.png')
    path.parent.mkdir(parents=True, exist_ok=True)
    m.render(path, yaw=28, pitch=30, size=384, background='#26203f', player=player, anim=anim)
    saved.append(path)


def trampoline(name, colour):
    m = Model('tramp_' + name)
    m.paint('mat', 'fabric', '#25222e')
    m.paint('pad', 'fabric', colour)
    m.paint('pad2', 'fabric', '#f5f1ea')
    m.paint('steel', 'metal', '#8d93a6')
    m.paint('mark', 'painted', colour)
    b = m.bone('frame')
    # Mat: four squares turned 0 / 22.5 / 45 / -22.5 make a 16-sided disc; tops 0.1 apart so none z-fight.
    # A 16-sided ring of strips (tops alternate 0.1 so the joints never z-fight) around a turned centre square.
    for k in range(16):
        a = 22.5 * k
        q = round(a / 90.0)
        r = a - 90.0 * q
        cx, cz = 26 * math.sin(math.radians(a)), 26 * math.cos(math.radians(a))
        lx, lz = (13.6, 16) if q % 2 == 0 else (16, 13.6)
        top = 16 - .1 * (k % 2)
        b.cube((cx - lx / 2, top - 1, cz - lz / 2), (cx + lx / 2, top, cz + lz / 2), 'mat', rotation=(0, r, 0))
    b.cube((-19, 14.7, -19), (19, 15.7, 19), 'mat', rotation=(0, 22.5, 0))
    b.cube((-5, 16, -5), (5, 17, 5), 'mark', rotation=(0, 45, 0))
    # Padded rim in two colours over the springs, then the steel legs under it.
    for k in range(16):
        a = 22.5 * k
        q = round(a / 90.0)
        r = a - 90.0 * q
        cx, cz = 38 * math.sin(math.radians(a)), 38 * math.cos(math.radians(a))
        lx, lz = (16.2, 8) if q % 2 == 0 else (8, 16.2)
        b.cube((cx - lx / 2, 13.5, cz - lz / 2), (cx + lx / 2, 17.5 + .1 * (k % 2), cz + lz / 2),
               'pad' if k % 2 == 0 else 'pad2', rotation=(0, r, 0))
    for k in range(8):
        a = math.radians(22.5 + 45 * k)
        x, z = 38 * math.sin(a), 38 * math.cos(a)
        b.cube((x - 1, 0, z - 1), (x + 1, 13.4, z + 1), 'steel')
        b.cube((x * .82 - 1, 0, z * .82 - 1), (x * .82 + 1, 1, z * .82 + 1), 'steel')
    save(m, player=name == 'pink')


def ring(name, colour):
    m = Model('tramp_ring_' + name)
    m.paint('neon', 'neon', colour)
    m.paint('core', 'neon', '#f5f1ea')
    spin = m.bone('spin', pivot=(0, 1.5, 0))
    polygon(spin, 21.5, 9.6, 3, 0, 3, 'neon', light=15)
    for k in range(4):
        a = math.radians(90 * k + 45)
        x, z = 21.5 * math.sin(a), 21.5 * math.cos(a)
        spin.cube((x - 1, 3, z - 1), (x + 1, 4, z + 1), 'core', light=15)
    idle = m.animation('idle', 8)
    idle.rotate(spin, {0: (0, 0, 0), 2: (0, 90, 0), 4: (0, 180, 0), 6: (0, 270, 0), 8: (0, 360, 0)})
    idle.move(spin, {0: (0, 0, 0), 2: (0, 2, 0), 4: (0, 0, 0), 6: (0, -2, 0), 8: (0, 0, 0)}, 'catmullrom')
    save(m, anim='idle')


def sign():
    m = Model('tramp_sign')
    m.paint('steel', 'metal', '#8d93a6')
    art = Image.new('RGBA', (64, 48), INK)
    d = ImageDraw.Draw(art)
    d.rectangle((0, 0, 63, 47), None, '#43e0ff')
    label(d, 32, 3, 'TRAMBULINE', 1, GOLD)
    label(d, 32, 14, 'SARI SUS', 1, PAPER)
    label(d, 32, 23, 'PRIN INELE', 1, '#ff5fb0')
    label(d, 32, 32, 'SHIFT STOP', 1, PAPER)
    label(d, 32, 40, '6 INELE', 1, '#7ee04a')
    m.material('board', art)
    back = Image.new('RGBA', (64, 48), '#2a1548')
    m.material('back', back)
    m.paint('edge', 'painted', '#43e0ff')
    b = m.bone('frame')
    b.cube((-32, 14, -1), (32, 62, 1), {'north': 'board', 'south': 'back', '*': 'edge'}, uv='fit', light=15)
    for x in (-30, 26):
        b.cube((x, 0, 1.1), (x + 4, 60, 3.1), 'steel')
    save(m, player=True)


def lineup():
    cols = 4
    sheet = Image.new('RGB', (384 * cols, 412 * ((len(saved) + cols - 1) // cols)), '#26203f')
    pen = ImageDraw.Draw(sheet)
    for i, path in enumerate(saved):
        x, y = i % cols * 384, i // cols * 412
        sheet.paste(Image.open(path).convert('RGB'), (x, y))
        label(pen, x + 192, y + 384, path.stem.upper().replace('_', ' '), 2, PAPER)
    OUT.mkdir(parents=True, exist_ok=True)
    sheet.save(OUT/'lineup.png')


if __name__ == '__main__':
    for key, colour in COLOURS.items():
        trampoline(key, colour)
    for key, colour in COLOURS.items():
        ring(key, colour)
    sign()
    lineup()
