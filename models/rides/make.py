"""One BetterModel body per independently placed piece. Dimensions below are sixteenths."""
import sys
from itertools import product
from math import atan2, cos, degrees, dist, hypot, pi, radians, sin, sqrt, tan
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / 'tools'))
from bbkit import Model, load, ramp, texture, _rot

COL = dict(ink='2a1548', violet='8a3ffc', berry='e03ac8', pink='ff5fb0',
           ice='43e0ff', milk='f5f1ea', gold='f5b014', orange='ff8a3d',
           mint='45edae', ocean='1264b9', coral='ff4161', oak='b98a55')
SIDES = (-1, 1)
CYCLE = ('pink', 'gold', 'ice', 'violet')
rows = []


def model(key):
    m = Model('rides_' + key)
    for k, c in COL.items():
        kind = 'planks' if k == 'oak' else 'metal' if k in ('gold', 'milk', 'ocean') else 'painted'
        m.paint(k, kind, c)
        m.paint(k + '_lit', 'neon', c)
    return m.bone(m.name)


def box(b, p, size, mat, glow=0, rot=(0, 0, 0), origin=None):
    if glow and isinstance(mat, str) and mat in COL:
        mat += '_lit'
    b.cube(tuple(v-w/2 for v, w in zip(p, size)), tuple(v+w/2 for v, w in zip(p, size)),
           mat, rotation=rot, origin=origin, uv='fit', light=glow)


def beam(b, p, q, width, mat, depth=None, glow=0, extra=0):
    x, y, z = np.subtract(q, p)
    rot = (0, -degrees(atan2(z, hypot(x, y))), degrees(atan2(y, x)))
    box(b, np.mean([p, q], axis=0), (dist(p, q)+extra, width, depth or width), mat, glow, rot)


def save(b, origin, motion, seats='—', limit=150, view=(31, 16), bones=1):
    m = b.model
    assert len(m.bones) == bones and 0 < m.cube_count() <= limit, (m.name, m.cube_count())
    assert not any(any(part.rotation) for part in m.bones.values())  # rest bounds use cube rotations
    m.mask_seams()
    issues = m.save(HERE / (m.name + '.bbmodel'))
    if issues:
        raise ValueError(issues)
    corners = []
    cubes = [c for part in m.bones.values() for c in part.cubes]
    for c in cubes:
        pts = np.array(list(product(*zip(c['frm'], c['to']))))
        corners.extend((pts-c['origin']) @ _rot(c['rotation']).T + c['origin'])
    dims = ' × '.join(f'{v:.3f}' for v in np.ptp(corners, axis=0)/16)
    rows.append(f'| [{m.name}](preview/{m.name}.png) | {origin} | {motion} | {seats} | {dims} | {m.cube_count()} |')
    if '--fast' not in sys.argv:
        # Ground the preview figure beside the lowest point of hanging pieces.
        lift = max(0, -min(v[1] for v in corners))
        for c in cubes:
            for field in ('frm', 'to', 'origin'):
                c[field] = np.add(c[field], (0, lift, 0))
        m.render(HERE / 'preview' / (m.name+'.png'), yaw=view[0], pitch=view[1],
                 size=960 if m.cube_count() > 150 else 640, background='#282349')


def wheel():
    # Keep the original open truss and planet artwork, now on separate trackers.
    old = load(HERE.parent / 'ferris_wheel/ferris_wheel.bbmodel')
    base, rim = model('wheel_base'), model('wheel_rim')
    face = next(c for c in old.bones['fw_base'].cubes if c['light'] and
                c['to'][0]-c['frm'][0] == 128 and 'north' in c['material'])
    base.model.material('planet', old.materials[face['material']['north']])

    def point(a, r, z):
        return r*sin(radians(a)), -r*cos(radians(a)), z

    for i in range(20):
        a, c = 18*i, CYCLE[i % 4]
        for s in SIDES:
            z = s*(25 + .25*(i % 2))
            beam(rim, point(a, 304, z), point(a+18, 304, z), 9, 'milk', 7)
            beam(rim, point(a-9, 274, z), point(a+9, 274, z), 5, 'violet')
            for d in SIDES:
                beam(rim, point(a, 304, z+d*.45), point(a+d*9, 274, z+d*.45), 3, c, 4)
                beam(rim, point(a+d*55, 39, z+d*.25), point(a, 301, z+d*.25), 2, 'ice', 2)
            for j in (-1, 0, 1):
                p = np.mean([point(a, 304, z), point(a+18, 304, z)], axis=0)
                p += np.array([cos(radians(a+9)), sin(radians(a+9)), 0])*31*j
                p[2] += s*5
                box(rim, p, (10, 10, 6), c if j else 'milk', 15, (0, 0, a+9))
            box(rim, point(a, 304, 23*s), (7, 7, 14), 'gold')
    box(base, (0, 360, 0), (36, 36, 110), 'ink')
    for s in SIDES:
        for d in SIDES:
            for dz, w, mat, depth, glow in [(0, 19, 'ink', 18, 0), (9, 12, 'violet', 4, 0),
                                             (12, 3, 'ice', 2, 15)]:
                beam(base, (192*d, 12, s*(96+dz)), (0, 360, s*(42+dz)), w, mat, depth, glow)
            box(base, (192*d, 8, 96*s), (40, 16, 38), 'ocean')
            box(base, (192*d, 17, 96*s), (34, 6, 32), 'gold')
        box(base, (0, 125, 78*s), (274, 10, 12), 'ink')
        box(base, (0, 125, 85*s), (252, 4, 3), 'pink', 15)
        for k in range(4):
            beam(rim, point(90*k, 0, 25*s), point(90*k, 44, 25*s), 8, 'ocean', 7)
            box(base, (0, 360, s*(60+k*.22)), (98, 41, 12), 'ink', 0, (0, 0, k*45))
        for k in range(12):
            z = 25*s+.25*(k % 2)
            beam(rim, point(30*k, 44, z), point(30*k+30, 44, z), 6, 'gold')
        box(base, (0, 360, s*68), (128, 96, 1), {'north' if s < 0 else 'south': 'planet'}, 15)
        # Recessed platform trim with illuminated railings and space for the exit.
        box(base, (s*106, 1, -28), (60, 2, 108), 'oak')
        for x in (80, 105, 130):
            box(base, (s*x, 10, -78), (3, 16, 3), 'ink')
            box(base, (s*x, 20, -78), (5, 5, 5), 'gold', 15)
        for y, mat in [(8, 'violet'), (16, 'milk')]:
            box(base, (s*105, y, -78), (54, 2, 2), mat)
    box(base, (0, .5, 0), (150, 1, 50), 'oak')
    box(base, (0, 7, 0), (62, 12, 42), 'violet')
    box(base, (0, 14.5, 0), (66, 3, 46), 'gold')
    box(base, (0, 9, -22), (54, 3, 2), 'ice', 15)
    save(base, 'A', 'fixed', view=(14, 6))
    save(rim, 'H', 'Z, −18° × steps', limit=900, view=(16, 5))

    for i, c in enumerate(CYCLE):
        b = model('wheel_gondola' + ('_'+c if i else ''))
        b.model.stripes('awning', 'fabric', [COL[c], COL['milk']], 5)
        box(b, (0, 2, 0), (40, 4, 36), 'awning')
        box(b, (0, 4.5, 0), (30, 2, 30), c)
        box(b, (0, -34, 0), (36, 5, 32), {'up': 'oak', '*': 'ink'})
        box(b, (0, -37, 0), (30, 2, 27), c, 15)
        box(b, (0, -28, 0), (11, 8, 26), 'violet')
        box(b, (0, -23.4, 0), (12, 2, 25), 'milk')
        box(b, (-6.5, -19, 0), (3, 15, 25), c)
        box(b, (16, -27, 0), (3, 12, 29), c)
        box(b, (15, -20, 0), (3, 2, 28), 'gold')
        for s in SIDES:
            for x in (-15, 15):
                box(b, (x, -12, s*14), (2, 25, 2), 'gold')
            box(b, (0, -26, s*15), (35, 14, 3), c)
            box(b, (0, -18, s*15), (36, 2, 4), 'milk')
            box(b, (0, -25, s*17), (9, 9, 2), 'gold', rot=(0, 0, 45))
            box(b, (0, -25, s*18.5), (5, 5, 2), 'milk', 15, (0, 0, 45))
            box(b, (0, 0, s*17), (10, 10, 4), 'ink', rot=(0, 0, 45))
        save(b, 'hanger', 'upright, yaw 180', '(0, −1.4, ±0.3) east', 60, (42, 9))


def lens(b, name, color, lit):
    # A five-pixel glass dome with a glint. The dark socket stays on the housing.
    tones = ramp(color)
    im = Image.new('RGBA', (5, 5))
    d = ImageDraw.Draw(im)
    d.ellipse((0, 0, 4, 4), tones[2 if lit else 0])
    d.ellipse((1, 0, 3, 3), tones[3 if lit else 1])
    d.line((1, 1, 2, 1), '#fff4d4' if lit else tones[2])
    if lit:
        d.point((2, 2), '#fffbea')
    return b.model.material(name, im)


def wheel_panel():
    b = model('wheel_panel')
    m = b.model
    m.paint('steel', 'metal', '8d93a6')
    m.paint('button', 'metal', 'e62836')
    m.stripes('awning', 'fabric', [COL['pink'], COL['milk']], 4)
    # Sunset over the water on the enamel access hatch.
    im = texture('metal', COL['ocean'], 18, 10)
    d = ImageDraw.Draw(im)
    d.ellipse((5, 1, 12, 8), '#ff9b40')
    d.rectangle((2, 6, 15, 8), '#2651a5')
    for x, y, w in [(2, 5, 5), (10, 5, 6), (5, 7, 5), (13, 7, 3)]:
        d.line((x, y, x+w-1, y), '#67ebfa')
    d.line((6, 3, 11, 3), '#ffda65')
    m.material('sunset', im)
    box(b, (0, 1, 0), (22, 2, 14), 'ink')
    box(b, (0, 2.5, 0), (20, 1, 12), 'gold')
    box(b, (0, 8, 0), (18, 10, 10), {'north': 'sunset', '*': 'ocean'})
    box(b, (0, 13, 3), (21, 5, 7), 'violet')
    box(b, (0, 19, 6), (24, 8, 3), 'ink')
    # All parts on the tilted deck share its pivot, including the switch row.
    def deck(x, y, z, size, mat):
        box(b, (x, 16+y, z), size, mat, rot=(-22.5, 0, 0), origin=(0, 16, 0))

    deck(0, -1.5, 0, (24.5, 3, 14), 'ocean')
    deck(0, .5, -2, (22, 1, 9), 'steel')
    deck(-7, 1.5, -3, (7, 1, 6), 'gold')
    deck(-7, 2.5, -3, (3, 1, 3), 'ink')
    deck(-7, 4, -3, (5, 2, 5), 'button')
    for i, x in enumerate((-2, 0, 2)):
        deck(x, 1.5, -3, (1, 1, 5), 'ink')
        deck(x, 2.5, -2 if i == 1 else -4, (1, 1, 2), 'milk')

    deck(7, 1.5, -2, (5, 1, 8), 'ink')
    pivot = (7, 17, -3)
    lever = b.bone('lever', pivot)
    for y, size, mat in [(21, (2, 9, 2), 'gold'), (26, (7, 3, 3), 'ink'),
                         (26, (5, 3.5, 3.5), 'pink')]:
        box(lever, (7, y, -3), size, mat, rot=(-30, 0, 0), origin=pivot)
    for name, start, end in [('run', 0, 60), ('stop', 60, 0)]:
        m.animation(name, .3, 'hold').rotate(lever, {0: (start, 0, 0), .3: (end, 0, 0)})

    for x, name, color in [(9, 'green', '36e68b'), (3.5, 'amber', 'ffb421'), (-2, 'red', 'ff394b')]:
        key = 'lamp_' + name
        dim = lens(b, name, color, False)
        bright = lens(b, name+'_lit', color, True)
        box(b, (x, 20.25, 4.75), (5, 5, 1), {'north': dim})
        lamp = b.bone(key, (x, 20.25, 4))
        box(lamp, (x, 20.25, 4.5), (5, 5, 1), {'north': bright}, 15)

    im = Image.new('RGBA', (7, 7))
    d = ImageDraw.Draw(im)
    d.ellipse((0, 0, 6, 6), '#ffedca', '#9eaacc')
    for x, y in [(0, 3), (1, 1), (3, 0), (5, 1), (6, 3)]:
        d.point((x, y), '#304673' if x < 5 else '#ed3549')
    m.material('dial', im)
    box(b, (-8.5, 20, 4), (7, 7, 1), {'north': 'dial', '*': 'ink'})
    needle = b.bone('needle', (-8.5, 20, 3.25))
    box(needle, (-7.5, 20, 3.75), (3, 1, 1), {'north': 'button'})
    # Talkback mic and a short striped sunshade above the operator's sight line.
    box(b, (-10, 24.5, 6), (1, 4, 1), 'steel')
    beam(b, (-10, 26, 6), (-7, 27, 2), 1, 'steel')
    grille = texture('metal', '78889e', 4, 4)
    d = ImageDraw.Draw(grille)
    for y in (1, 3):
        d.line((1, y, 3, y), '#272142')
    m.material('grille', grille)
    box(b, (-7, 27, 1), (3, 3, 4), 'ink', rot=(22.5, 0, 0))
    box(b, (-7, 27.9, -1), (4, 4, 2), {'north': 'grille', '*': 'steel'}, rot=(22.5, 0, 0))
    for s in SIDES:
        box(b, (s*10, 28.5, 8), (2, 13, 2), 'gold')
    box(b, (0, 34, 3), (26, 2, 14), 'awning')
    box(b, (0, 32.5, -3), (26, 1, 2), 'gold')
    save(b, 'desk foot', 'run / stop, 0.3 s', limit=60, view=(-32, 18), bones=6)


def wheel_cabinet():
    b = model('wheel_cabinet')
    m = b.model
    sage = '79958b'
    m.paint('sage', 'metal', sage)
    m.paint('rubber', 'painted', '343650')
    m.paint('copper', 'metal', 'da7131')
    # Two armoured feeds with brass collars, above-ground bends and buried ends.
    for s in SIDES:
        box(b, (s*6, 2.5, 3.5), (2, 5, 2), 'sage')
        box(b, (s*6, .5, 3.5), (3, 1, 3), 'rubber')
        box(b, (s*4, 4, 0), (4, 2, 4), 'rubber')
        box(b, (s*4, 2.75, 0), (3, 1, 3), 'gold')
        beam(b, (s*4, 3, 0), (s*6, 1.5, -5), 2, 'rubber')
        box(b, (s*6, 1, -5), (3, 2, 3), 'rubber')
    box(b, (0, 18, 2), (16, 26, 6), 'sage')
    for s in SIDES:
        box(b, (s*7.5, 18, -2.5), (1, 26, 3), 'sage')
        box(b, (0, 18+s*12, -2.5), (14, 2, 3), 'sage')
    box(b, (0, 31.5, 0), (17, 1, 11), 'sage')

    # Wiring looms on the recessed backplate, porcelain fuses and copper windings.
    im = texture('painted', '32354b', 14, 22)
    d = ImageDraw.Draw(im)
    for i, c in enumerate(('#ff4855', '#ffc649', '#4ceaff')):
        x = i*2+8
        d.line([(x, 0), (x, 7), (x-2, 9), (x-2, 17), (x, 19), (x, 21)], c)
        d.line([(i+1, 1), (i+1, 8+i), (x-3, 8+i), (x-3, 21)], c)
    m.material('looms', im)
    box(b, (0, 18, -1), (14, 22, 1), {'north': 'looms'})
    for x in (-5.5, -2.5, .5, 3.5):
        box(b, (x, 24, -2.5), (2.5, 6, 2), 'rubber')
        box(b, (x, 24, -3), (2, 4, 2), 'milk')
    coil = b.bone('cabinet_coil', (-4, 13, -3))
    box(b, (-4, 13, -2.5), (3, 9, 2), 'rubber')
    for y in (10, 12, 14, 16):
        box(coil, (-4, y, -3), (5, 1, 2), 'copper')

    # Folded metal door. The warning triangle and fried mascot are painted at 1:1.
    im = texture('metal', sage, 16, 26)
    d = ImageDraw.Draw(im)
    dark, yellow = '#25213b', '#ffcf32'
    d.polygon([(7, 1), (14, 11), (1, 11)], yellow, dark)
    d.polygon([(8, 3), (6, 7), (8, 7), (7, 10), (10, 6), (8, 6)], dark)
    for y in (13, 15, 17):
        d.line((1, y, 3, y), dark)
    # Tiny ringed planet wearing shades, with a second bolt in its hair.
    d.ellipse((4, 15, 12, 23), '#9052e6', '#ffecd2')
    d.line([(2, 22), (4, 22), (10, 20), (14, 18)], yellow)
    d.rectangle((5, 17, 7, 18), dark)
    d.rectangle((9, 17, 11, 18), dark)
    d.point((8, 17), dark)
    d.line((7, 20, 9, 20), '#ffecd2')
    d.line([(11, 12), (9, 14), (11, 14), (10, 16)], yellow)
    m.material('door', im)
    hinge = (8, 18, -5)
    box(b, (0, 18, -5), (16, 26, 1), {'north': 'door', '*': 'sage'},
        rot=(0, -37.5, 0), origin=hinge)
    box(b, (-6.5, 17, -6), (1, 5, 1), 'rubber', rot=(0, -37.5, 0), origin=hinge)
    for y in (9, 27):
        box(b, (8, y, -4.5), (2, 4, 2), 'rubber')

    lamp = b.bone('cabinet_lamp', (-5, 30, -4.5))
    box(b, (-5, 30, -4.5), (3, 2, 1), 'rubber')
    box(lamp, (-5, 30, -5), (2, 1, 1), {'north': 'mint_lit'}, 15)
    im = Image.new('RGBA', (5, 5))
    d = ImageDraw.Draw(im)
    d.line([(3, 0), (1, 2), (3, 2), (1, 4)], '#64edff')
    d.line((2, 1, 2, 3), '#fff4cc')
    m.material('flash', im)
    spark = b.bone('cabinet_spark', (-4, 19, -4.5))
    box(spark, (-4, 19, -4), (5, 5, 1), {'north': 'flash'}, 15)
    # Park each lit face inside opaque metal between pulses.
    idle = m.animation('idle', 6)
    idle.move(coil, {i/10: (0, .15*(i%2), 0) for i in range(61)})
    on, off = (0, 0, 0), (0, 0, 4)
    idle.move(lamp, {0: on, 1: on, 1.05: off, 1.35: off, 1.4: on,
                     4: on, 4.05: off, 4.35: off, 4.4: on, 6: on})
    idle.move(spark, {0: off, 4: off, 4.05: on, 4.15: on, 4.2: off, 6: off})
    save(b, 'cabinet foot', 'idle, 6 s', limit=60, view=(-23, 9), bones=4)


def wheel_counter():
    b = model('wheel_counter')
    m = b.model
    box(b, (0, 1, 0), (16, 2, 12), 'ink')
    box(b, (0, 3, 0), (13, 2, 10), 'violet')
    box(b, (0, 5, 0), (10, 2, 8), 'gold')
    box(b, (0, 16.5, 0), (6, 21, 6), 'ocean')
    box(b, (0, 16.5, -3.5), (2, 19, 1), 'ice', 15)
    for s in SIDES:
        beam(b, (s*2, 20, 0), (s*12, 28, 0), 2, 'violet')
    box(b, (0, 26, 0), (11, 2, 8), 'gold')
    # The glass occupies the entire 32 x 18 inset. Leave all artwork outside it.
    box(b, (0, 40, 0), (40, 26, 4), 'violet')
    box(b, (0, 40, -2.25), (34, 20, 1), 'gold')
    glass = Image.new('RGBA', (32, 18), '#17152f')
    d = ImageDraw.Draw(glass)
    d.line([(0, 17), (0, 0), (31, 0)], '#121028')
    d.line([(1, 17), (31, 17), (31, 1)], '#302653')
    m.material('glass', glass)
    box(b, (0, 40, -2.5), (32, 18, 1), {'north': 'glass'})
    for c in ('ice', 'gold', 'pink'):
        im = Image.new('RGBA', (3, 3))
        d = ImageDraw.Draw(im)
        d.ellipse((0, 0, 2, 2), ramp(COL[c])[3])
        d.point((1, 1), '#fff9da')
        m.material('bulb_'+c, im)
    for s in SIDES:
        for i in range(-4, 5):
            if s > 0 and i == 0:
                continue
            mat = 'bulb_gold' if i%2 else 'bulb_pink'
            box(b, (i*4.5, 40+s*11.5, -2.5), (3, 3, 1), {'north': mat}, 15)
        for i in range(-1, 2):
            box(b, (18.5*s, 40+i*6, -2.5), (3, 3, 1), {'north': 'bulb_ice'}, 15)
    box(b, (0, 53, 0), (4, 4, 5), 'gold', rot=(0, 0, 45))
    box(b, (0, 53, -3), (2, 2, 2), 'pink', 15, (0, 0, 45))
    save(b, 'post foot', 'fixed', limit=60, view=(13, 7))


def car(front):
    b = model('coaster_car_front' if front else 'coaster_car')
    paint = 'coral' if front else 'ocean'
    box(b, (0, 5, 0), (22, 3, 21), 'ink')
    box(b, (0, 6.6, 0), (19, 2, 11), 'violet')
    box(b, (0, 9.5, 6), (19, 9, 3), 'ink')
    for s in SIDES:
        x = 4.48*s
        box(b, (x, 7.8, 0), (8, 2, 9), 'milk')
        box(b, (x, 15, 6), (8, 11, 4), paint)
        box(b, (x, 20, 6), (7, 4, 5), 'gold')
        box(b, (s*11, 9, 0), (3, 9, 21), paint)
        box(b, (s*11, 13, 0), (4, 2, 19), 'milk')
        box(b, (s*13, 9, 0), (2, 3, 16), 'gold', 15, (-12, 0, 0))
        box(b, (s*10, 11, -7), (2, 7, 2), 'ink')
        for z in (-6, 6):
            box(b, (s*8, 2, z), (4, 4, 4), 'ink')
            box(b, (s*10.5, 2, z), (2, 3, 3), 'gold')
    box(b, (0, 14, -7), (21, 2, 2), 'ink')
    box(b, (0, 8, -10), (20, 6, 4), paint)
    if front:
        box(b, (0, 8, -12), (16, 5, 5), 'coral', rot=(-22.5, 0, 0))
        box(b, (0, 9, -15), (5, 5, 2), 'gold', rot=(0, 0, 45))
        for s in SIDES:
            box(b, (s*7, 9, -15), (4, 3, 2), 'ice', 15)
            box(b, (s*11, 15, 6), (3, 9, 5), 'orange', rot=(22.5, 0, 0))
    save(b, 'P', 'track frame', '(±0.28, 0.55, 0)', 60)


def support(b, p):
    x, y, z = p
    box(b, (x, (y-7)/2, z), (8, y-7, 8), 'ocean')
    box(b, (x, 4, z), (18, 8, 18), 'violet')
    box(b, (x, 9, z), (13, 3, 13), 'gold')
    box(b, (x, y-9, z), (12, 5, 12), 'pink')
    for s in SIDES:
        box(b, (x, (y-2)/2, z+s*4), (3, y-22, 2), 'ice', 15)


def track_beam(b, p, q, size, mat, glow=0, overlap=0):
    dx, dy, dz = q-p
    rot = (degrees(atan2(dy, hypot(dx, dz))), degrees(atan2(-dx, -dz)), 0)
    box(b, (p+q)/2, (*size, dist(p, q)+overlap), mat, glow, rot)


def section(b, p, q, right, right2, lift, index, module=False):
    # Offset both ends independently so even the outer rail meets its neighbour on turns.
    for sign in SIDES:
        u, v = p+8*sign*right, q+8*sign*right2
        track_beam(b, u-[0, 1.5, 0], v-[0, 1.5, 0], (3, 3), 'milk',
                   overlap=0 if module else .7)
    track_beam(b, p-[0, 8, 0], q-[0, 8, 0], (5, 5), 'coral',
               overlap=0 if module else 1.5)
    if index % 2 == 0:
        ang = degrees(atan2(-right[2], right[0]))
        box(b, p-[0, 4.5, 0], (23, 4, 3), 'ocean', rot=(0, ang, 0))
        box(b, p-[0, 5, 0], (25, 2, 2), CYCLE[index//2 % 4], 15, (0, ang, 0))
    if lift:
        track_beam(b, p-[0, 3, 0], q-[0, 3, 0], (3, 2), 'gold')
        box(b, (p+q)/2-[0, 2.5, 0], (4, 2, 3), 'ink')


def coaster():
    car(True)
    car(False)
    b = model('track_segment')
    unit = np.array([1., 0, 0])
    section(b, np.array([0., 0, 8]), np.array([0., 0, -8]), unit, unit, False, 1, True)
    box(b, (0, -4.5, 0), (23, 4, 3), 'ocean')
    box(b, (0, -5, 0), (25, 2, 2), 'ice', 15)
    save(b, 'rail midpoint', '−Z along chord', limit=60)
    b = model('track_support')
    support(b, (0, 64, 0))
    save(b, 'foot at Y 80', 'fixed, nominal rail +4', limit=60)

    data = np.loadtxt(HERE / 'track.txt')
    pts = data[:, 1:4]*16
    assert len(pts) == 272 and np.max(np.linalg.norm(np.roll(pts, -1, 0)-pts, axis=1)) < 8.01
    yaw = np.radians(data[:, 4])
    sides = np.column_stack((-np.cos(yaw), yaw*0, -np.sin(yaw)))
    for k in range(4):
        b = model('track_arc_' + str(k))
        for i in range(68*k, 68*(k+1)):
            j = (i+1) % len(pts)
            section(b, pts[i], pts[j], sides[i], sides[j], data[i, 6], i)
            if i % 16 == 0:
                support(b, pts[i])
        save(b, 'A', 'fixed, yaw 180', limit=900, view=(26, 22))

    # Off-track departure building. Leave the incline and the returning train open overhead.
    b = model('coaster_station')
    b.model.stripes('awning', 'fabric', [COL['coral'], COL['milk']], 8)
    for s in SIDES:
        for x in (23, 66):
            box(b, (x, 44, s*66), (6, 88, 6), 'ocean')
            box(b, (x, 7, s*66), (10, 14, 10), 'violet')
            box(b, (x, 76, s*66), (9, 6, 9), 'gold')
        box(b, (45, 86, s*69), (56, 6, 5), 'ice', 15)
    box(b, (45, 89, 0), (56, 6, 150), 'awning')
    box(b, (45, 94, 0), (40, 4, 137), 'coral')
    box(b, (74, 87, 0), (5, 8, 148), 'ink')
    for i in range(-6, 7):
        box(b, (77, 87, i*11), (3, 5, 5), 'gold' if i % 2 else 'ice', 15)
    # The platform ends short of the gate, or it covers the last letter of the entrance label.
    box(b, (23, 21, -26), (6, 42, 67), 'ocean')
    box(b, (30, 43, -26), (21, 4, 67), 'gold')
    box(b, (42, 42, -26), (4, 3, 67), 'ice', 15)
    save(b, 'A + (26,0,0)', 'fixed', view=(64, 18))



def radial(b, a, p, size, mat, glow=0, tilt=0):
    # Local -Z points out. Y rotation around the ride axis follows the local X slope.
    box(b, _rot((0, a, 0)) @ p, size, mat, glow, (tilt, a, 0))


def star(draw, x, y, r, color):
    draw.polygon([(x, y-r), (x+2, y-2), (x+r, y), (x+2, y+2),
                  (x, y+r), (x-2, y+2), (x-r, y), (x-2, y-2)], color)


def panel(b, key, w, h, color, theme):
    bg, trim, shine = [ramp(COL[c]) for c in (color, 'gold', 'milk')]
    im = texture('painted', COL[color], w, h)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, w-1, h-1), outline=trim[3], width=2)
    d.line((2, h-3, w-3, h-3), fill=bg[0])
    x, y = w//2, h//2
    for s in SIDES:
        star(d, x+s*(x-9), y, 5, shine[3])
    if theme == 'sun':
        d.ellipse((x-8, y-8, x+8, y+8), trim[1])
        d.ellipse((x-7, y-8, x+7, y+5), trim[3])
        for j in range(3):
            d.line((4, y+2+2*j, w-5, y+2+2*j), bg[3-j])
        d.line((x-5, y+2, x+5, y+2), shine[3])
    elif theme == 'moon':
        d.ellipse((x-8, y-8, x+8, y+8), trim[3])
        d.ellipse((x-3, y-8, x+9, y+4), bg[2])
        star(d, x+6, y-2, 4, shine[3])
    else:
        for s in SIDES:
            d.arc((x-27, -10, x+27, h-5), 20, 160, trim[2], 2)
            d.line((x+s*14, 5, x+s*20, 5), shine[3], 2)
        star(d, x, y, 9, trim[2])
        star(d, x, y, 5, shine[4])
    return b.model.material(key, im)


def roof(b, n, radius, y, rise, colors):
    # Taper the woven gores in the texture. Underfaces use the opposite V direction.
    length = round(hypot(radius, rise))
    w = round(2*radius*tan(pi/n))+2
    for c in colors:
        im = texture('fabric', COL[c], w, length)
        d = ImageDraw.Draw(im)
        for v in range(length):
            edge = int((w-2)*v/(2*length))
            if edge:
                for x in (0, w-edge):
                    d.line((x, v, x+edge-1, v), (0, 0, 0, 0))
            if v < length-10:
                for x in (edge, w-edge-2):
                    d.line((x, v, x+1, v), ramp(COL['gold'])[3])
        b.model.material('gore_'+c, im)
        b.model.material('lining_'+c, im.transpose(Image.Transpose.FLIP_TOP_BOTTOM))
    for i in range(n):
        c = colors[i % len(colors)]
        radial(b, 360*i/n, (0, y+rise/2+(i%2)*.16, -radius/2), (w, 2, length),
               {'up': 'gore_'+c, 'down': 'lining_'+c}, tilt=-degrees(atan2(rise, radius)))


def horse(index):
    coat, mane, saddle = [('milk', 'pink', 'violet'), ('ocean', 'ice', 'gold'),
                          ('orange', 'coral', 'ocean'), ('violet', 'mint', 'pink'),
                          ('pink', 'coral', 'ice')][index]
    names = ('horse', 'horse_wave', 'horse_sun', 'horse_star', 'flamingo')
    b = model('carousel_' + names[index])
    b.pivot = (0, 28, 0)
    # Rear sliding brass pole. A clear forward sight line for the seated player.
    box(b, (0, 57, 9), (2, 124, 2), 'gold')
    for y in (16, 36, 90):
        box(b, (0, y, 9), (4, 3, 4), 'gold')
    box(b, (0, 21, 0), (10, 10, 21), coat)
    box(b, (0, 24, 0), (12, 6, 12), saddle)
    box(b, (0, 27, 0), (11, 2, 10), 'ink')
    for s in SIDES:
        box(b, (s*6, 22, 0), (2, 4, 4), 'gold', rot=(45, 0, 0))
        box(b, (s*7, 17, 0), (2, 2, 5), 'gold')
    if index == 4:
        box(b, (0, 28, -10), (4, 14, 4), coat, rot=(-22.5, 0, 0))
        box(b, (0, 35, -11), (4, 10, 4), coat, rot=(22.5, 0, 0))
        box(b, (0, 39, -11), (7, 6, 8), coat)
        box(b, (0, 38, -16), (5, 4, 5), 'milk')
        box(b, (0, 36, -19), (4, 5, 3), 'ink', rot=(-22.5, 0, 0))
        for s in SIDES:
            box(b, (s*4, 40, -12), (1, 2, 2), 'ink')
            box(b, (s*5, 21, 8), (3, 6, 12), mane, rot=(-22.5, 0, 0))
            box(b, (s*3, 11, 3), (2, 13, 2), 'orange')
            box(b, (s*3, 5, 1), (3, 2, 5), 'coral')
    else:
        box(b, (0, 28, -10), (7, 14, 8), coat, rot=(-22.5, 0, 0))
        box(b, (0, 31, -7), (4, 14, 4), mane, rot=(-22.5, 0, 0))
        box(b, (0, 35, -14), (9, 9, 10), coat)
        box(b, (0, 33, -19), (8, 6, 6), 'milk')
        box(b, (0, 33, -18), (9, 7, 2), saddle)
        box(b, (0, 18, 14), (5, 16, 5), mane, rot=(-22.5, 0, 0))
        box(b, (0, 11, 17), (4, 5, 4), 'gold')
        for s in SIDES:
            box(b, (s*3, 40, -12), (2, 5, 3), coat, rot=(12, 0, -s*10))
            box(b, (s*4.5, 36, -15), (2, 3, 3), 'ink')
            box(b, (s*5.5, 37, -16), (1, 1, 2), 'milk')
            box(b, (s*2, 34, -22), (2, 1, 1), 'ink')
            for end in SIDES:
                z = end*7
                lean = 22.5*end if s > 0 else -12*end
                box(b, (s*3, 13, z), (3, 12, 4), coat, rot=(lean, 0, 0))
                box(b, (s*3, 7, z-6*sin(radians(lean))), (4, 3, 5), 'ink')
        if index == 1:  # seahorse crest
            for j in range(3):
                box(b, (0, 37-j*3, -8+j), (3, 4, 5), 'ice', rot=(-30, 0, 0))
        if index == 2:
            box(b, (0, 39, -14), (5, 2, 6), 'gold')
            box(b, (0, 42, -15), (3, 4, 3), 'coral', 15)
        if index == 3:
            box(b, (0, 42, -17), (2, 9, 2), 'gold', rot=(-22.5, 0, 0))
            for s in SIDES:
                box(b, (s*6, 25, 7), (3, 4, 10), 'mint', rot=(-30, 0, 0))
    b.model.animation('idle', 1.2).rotate(b, {0: (0, 0, 0), .3: (2, 0, 0),
                                               .9: (-2, 0, 0), 1.2: (0, 0, 0)})
    save(b, 'foot + bob', 'tangent yaw, idle X 1.2 s', '(0, 1.75, 0)', 60, (-52, 9))


def carousel():
    b = model('carousel_top')
    roof(b, 16, 142, 100, 72, ['pink', 'milk', 'berry', 'milk'])
    for j, c in enumerate(('violet', 'coral')):
        panel(b, 'jewel'+str(j), 56, 23, c, 'star')
    for j in range(16):
        a = 22.5*j
        radial(b, a, (0, 96+j%2*.2, -142), (56, 23, 5),
               {'north': 'jewel'+str(j % 2), '*': 'violet'})
        radial(b, a, (0, 108, -142-j%2*.2), (57, 3, 7), 'gold')
        radial(b, a, (0, 83, -142-j%2*.2), (57, 3, 6), 'pink', 15)
        for x in (-19, 0, 19):
            radial(b, a, (x, 81 if x else 78, -142), (5, 6, 5), 'gold', 15)
        radial(b, a, (0, 111, -71), (3, 5, 145), 'gold', tilt=-12)
    box(b, (0, 171, 0), (25, 8, 25), 'gold')
    box(b, (0, 181, 0), (13, 14, 13), 'pink', 15, (0, 0, 45))
    box(b, (0, 191, 0), (3, 11, 3), 'gold')
    box(b, (10, 194, 0), (18, 8, 2), 'ice')
    save(b, 'A', '−Y spin', view=(14, 13))
    b = model('carousel_floor')
    disc = texture('planks', COL['oak'], 278, 278)
    d = ImageDraw.Draw(disc)
    for k, c, w in [(0, 'violet', 12), (10, 'gold', 3), (34, 'pink', 6), (40, 'milk', 2)]:
        d.ellipse((k, k, 277-k, 277-k), outline=ramp(COL[c])[2], width=w)
    for j in range(24):
        star(d, round(139+87*cos(j*pi/12)), round(139+87*sin(j*pi/12)), 7, ramp(COL['milk'])[2])
    mask = Image.new('L', disc.size)
    ImageDraw.Draw(mask).ellipse((0, 0, 277, 277), 255)
    disc.putalpha(mask)
    b.model.material('parquet', disc)
    box(b, (0, 2, 0), (278, 4, 278), {'up': 'parquet'})
    for j in range(24):
        radial(b, 15*j, (0, 2, -137-j%2*.2), (37, 4.5, 4), 'violet')
        radial(b, 15*j, (0, 2, -139.5), (25, 2, 2), 'gold', 15)
    box(b, (0, 65, 0), (30, 124, 30), 'violet')
    for j in range(8):
        radial(b, j*45, (0, 60, -21-j%2*.2), (18, 100, 3), 'pink' if j%2 else 'ocean')
        radial(b, j*45, (0, 60, -23), (3, 84, 2), 'gold', 15)
        for y in (10, 107):
            radial(b, j*45, (0, y, -21), (20, 9+j%2*.4, 6), 'gold')
    save(b, 'A', '−Y spin', view=(30, 25))
    for i in range(5):
        horse(i)



def swing():
    b = model('swing_top')
    # Centre column, crown and cap are one body. Tie eyes index the chair pivots.
    box(b, (0, 105, 0), (19, 210, 19), 'violet')
    for j in range(8):
        radial(b, 45*j, (0, 104, -14-j%2*.2), (12, 193, 5), 'ice' if j%2 else 'ocean')
        radial(b, 45*j, (0, 104, -17), (3, 172, 2), 'milk', 15)
    for y, w, h, c in [(6, 48, 12, 'violet'), (15, 41, 6, 'gold'), (21, 37, 6, 'pink'),
                       (194, 40, 8, 'gold'), (203, 54, 10, 'violet')]:
        box(b, (0, y, 0), (w, h, w), c)
    roof(b, 12, 72, 235, 21, ['ice', 'violet'])
    for j, (theme, color) in enumerate([('sun', 'coral'), ('moon', 'ocean')]):
        panel(b, 'sky'+str(j), 39, 25, color, theme)
    for j in range(12):
        a = j*30
        radial(b, a, (0, 223+j%2*.2, -72), (39, 25, 4), {'north': 'sky'+str(j%2), '*': 'violet'})
        radial(b, a, (0, 236, -72-j%2*.2), (40, 3, 6), 'gold')
        radial(b, a, (0, 209, -72-j%2*.2), (39, 3, 6), 'pink', 15)
        radial(b, a, (0, 215+j%2*.2, -44), (6, 8, 56), 'violet')
        radial(b, a, (0, 210, -64), (7, 7, 7), 'gold')
        radial(b, a, (0, 242, -72), (6, 9, 6), 'ice' if j%2 else 'gold', 15)
    box(b, (0, 256, 0), (21, 8, 21), 'gold')
    box(b, (0, 267, 0), (16, 16, 16), 'pink', 15, (0, 0, 45))
    save(b, 'A', '−Y spin', view=(25, 10))

    b = model('swing_chair')
    length = sqrt(53)*16
    img = Image.new('RGBA', (4, 113))
    d = ImageDraw.Draw(img)
    shades = ramp(COL['gold'])
    for y in range(0, 113, 8):
        d.rectangle((0, y, 3, y+5), outline=shades[1])
        d.line((0, y, 2, y), shades[4])
        d.line((1, y+4, 1, y+9), shades[3])
        d.line((2, y+4, 2, y+9), shades[2])
    b.model.material('links', img)
    box(b, (0, -2, 0), (16, 3, 4), 'gold')
    for s in SIDES:
        for a in (0, 90):
            box(b, (s*7, -58, 0), (4, 113, 1), {'north': 'links', 'south': 'links'}, rot=(0, a, 0))
        box(b, (s*7, -length+4, 0), (3, 12, 3), 'gold')
        box(b, (s*7, -length+6, 0), (3, 3, 14), 'pink')
    box(b, (0, -length-2, 0), (16, 4, 14), 'ice')
    box(b, (0, -length-5, 0), (13, 2, 11), 'violet')
    box(b, (0, -length+5, 6), (14, 14, 3), 'ocean')
    box(b, (0, -length+12, 6), (16, 3, 4), 'ice', 15)
    box(b, (0, -length+6, -7), (15, 2, 2), 'gold')
    save(b, 'pivotAt', 'local −Z roll, tangent yaw', '(0, −√53, 0) + 0.05 world Y', 60, (17, 7))



def drop():
    b = model('drop_tower_gondola')
    for i in range(8):
        a, c = -90-45*i, CYCLE[i % 4]
        r = 4.3*16
        radial(b, a, (0, 9+i%2*.2, -43), (39, 17, 15), 'violet')
        radial(b, a, (0, 17+i%2*.2, -43), (41, 5, 17), 'gold')
        radial(b, a, (0, 5, -52), (36, 3, 5), 'ice', 15)
        radial(b, a, (0, 5, -61), (16, 5, 27), 'ink')
        radial(b, a, (0, 8.1, -r), (16, 3, 13), c)
        radial(b, a, (0, 17, -r+7), (15, 23, 4), c)
        radial(b, a, (0, 25, -r+5), (11, 6, 3), 'ink')
        radial(b, a, (0, 30, -r+7), (16, 3, 5), c, 15)
        for s in SIDES:
            radial(b, a, (s*7, 13, -r), (3, 10, 4), 'gold')
            radial(b, a, (s*7, 17, -r), (3, 3, 14), 'ink')
        radial(b, a, (0, 17, -r-7), (16, 2, 2), 'milk')
    save(b, 'D + lift', '+Y, no yaw change', '8 × (4.3 cos a, 0.6, 4.3 sin a)', view=(18, 30))

    b = model('drop_tower_crown')
    box(b, (0, 320, 0), (27, 640, 27), 'violet')
    for i in range(4):
        a = i*90
        radial(b, a, (0, 318, -15), (22, 636, 5), 'ocean')
        radial(b, a, (0, 318, -18), (4, 630, 2), 'pink', 15)
        radial(b, a, (15, 316, -15), (5, 632, 5), 'gold')
        for y in range(44, 625, 72):
            radial(b, a, (0, y, -20), (12, 12, 3), 'ice', 15)
    for y, h, width, c in [(6, 12, 46, 'ocean'), (624, 11, 57, 'gold'),
                            (637, 16, 78, 'violet'), (646, 4, 80, 'pink'), (653, 11, 53, 'gold')]:
        box(b, (0, y, 0), (width, h, width), c, 15 if c == 'pink' else 0)
    for j in range(8):
        radial(b, j*45, (0, 657, -32), (9, 24, 9), CYCLE[j%4])
        radial(b, j*45, (0, 671, -32), (8, 8, 8), 'gold', 15)
    box(b, (0, 675, 0), (29, 29, 29), 'ice', 15, (0, 0, 45))
    save(b, 'D', 'fixed', view=(22, 5))



def bumper():
    for i, c in enumerate(('coral', 'ice', 'gold', 'mint', 'pink')):
        b = model('bumper_car'+('_'+c if i else ''))
        # Rubber skirt centred on the collision circle. Round off all four corners.
        for j in range(8):
            radial(b, j*45, (0, 3+j%2*.2, -9.5), (9, 5, 3), 'ink')
            radial(b, j*45, (0, 3, -11), (8, 1, 1), c, 15)
        box(b, (0, 3, 0), (15, 6, 15), c)
        box(b, (0, 7, 0), (11, 2, 10), 'ink')
        box(b, (0, 12, 6), (12, 11, 3), c)
        box(b, (0, 15, 5), (10, 5, 3), 'violet')
        box(b, (0, 7, -7), (15, 5, 6), c, rot=(-12, 0, 0))
        box(b, (0, 11, -7), (2, 6, 2), 'gold', rot=(22.5, 0, 0))
        box(b, (0, 14, -6), (8, 2, 3), 'ink')
        box(b, (0, 14.5, -6), (3, 2, 4), c)
        for s in SIDES:
            box(b, (s*7, 7, 0), (4, 6, 12), c)
            box(b, (s*7, 10, 0), (3, 2, 11), 'milk')
            box(b, (s*5, 7, -10), (4, 2, 2), 'milk', 15)
            box(b, (s*4, 9, 8), (3, 3, 2), 'coral', 15)
        box(b, (0, 42, 9), (1, 74, 1), 'gold')
        box(b, (0, 17, 9), (3, 13, 3), 'ink')
        box(b, (0, 76, 9), (3, 7, 3), 'gold')
        box(b, (0, 70, 9), (4, 4, 4), c, 15)
        box(b, (4, 65, 9), (8, 5, 2), c)
        save(b, 'car floor', 'driver yaw', '(0, 0.5, 0)', 60, (28, 12))



def rink():
    b = model('rink_disco')
    # Mirrored tiles and hard specular crosses, a tilted gold orbit and opposing satellites.
    for i, c in enumerate(('ice', 'pink', 'violet', 'mint')):
        for w, h in ((14, 18), (14, 10), (18, 18)):
            t = ramp(COL[c])
            im = Image.new('RGBA', (w, h), t[0])
            d = ImageDraw.Draw(im)
            for x in range(0, w, 4):
                for y in range(0, h, 4):
                    v = 1+((x//4+y//4+i)%3)
                    d.rectangle((x, y, x+2, y+2), t[v])
                    d.line((x, y, x+2, y), t[v+1])
            star(d, 5+i, 5, 4, ramp(COL['milk'])[4])
            b.model.material(c+str(h)+str(w), im)
    for i in range(8):
        a = i*45
        c = ('ice', 'pink', 'violet', 'mint')[i%4]
        radial(b, a, (0, i%2*.2, -15), (14, 18, 4),
               {'north': c+'1814', '*': 'ocean'}, 15)
        for s in SIDES:
            radial(b, a, (0, s*11.5, -12-i%2*.2), (14, 10, 4),
                   {'north': c+'1014', '*': 'violet'}, 15, s*45)
    box(b, (0, 0, 0), (18, 31, 18), {'up': 'ice1818', 'down': 'pink1818', '*': 'violet'}, 15)
    for j in range(12):
        def orbit(k):
            a = k*pi/6
            return 25*cos(a), 8*cos(a), 25*sin(a)
        beam(b, orbit(j), orbit(j+1), 2, 'gold', 2, 15, .55)
        if j in (0, 6):
            box(b, orbit(j), (6, 6, 6), 'pink' if j else 'ice', 15, (0, 0, 45))
    save(b, 'A + (0,10,0)', 'Y, yaw 45°/s', limit=60)



FONT = dict(A='25755', B='65656', C='34443', D='65556', E='74647', I='72227', K='55655',
            L='44447', O='75557', P='75744', R='65655', S='74217',
            T='72222', U='55557')
SIGNS = dict(wheel=('ROATA PANORAMICA', 'pink'), coaster=('ROLLER COASTER', 'coral'),
             carousel=('CARUSEL', 'berry'), swing=('LANTISOARE', 'ice'),
             drop=('TURNUL DE CADERE', 'orange'), bumper=('MASINUTE', 'mint'),
             rink=('ROLLER RINK', 'violet'))


def sign_width(label):
    return sum(12 if ch in 'NM' else 8 for ch in label)


def lettering(b, label, w, c):
    milk, accent = [ramp(COL[k]) for k in ('milk', c)]
    im = texture('painted', COL['ink'], w, 20)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, w-1, 19), outline=accent[3], width=2)
    x = (w-sign_width(label)+2)//2
    for ch in label:
        wide = {'N': [17, 25, 21, 19, 17], 'M': [17, 27, 21, 17, 17]}
        width = 5 if ch in wide else 3
        for j, bits in enumerate(wide.get(ch, FONT.get(ch, '00000'))):
            for k in range(width):
                if int(bits) & (1 << (width-1-k)):
                    u, v = x+k*2, 5+j*2
                    d.rectangle((u, v+1, u+1, v+2), accent[1])
                    d.rectangle((u, v, u+1, v+1), milk[4 if j < 3 else 2])
        x += 2*width+2
    return b.model.material('sign', im)


def entrances():
    for key, (title, c) in SIGNS.items():
        b = model('arch_'+key)
        w = max(88, sign_width(title)+12)
        sign = lettering(b, title, w, c)
        box(b, (0, 62, 0), (w, 20, 7), {'north': sign, 'south': sign, '*': 'ink'}, 15)
        for s in SIDES:
            x = s*40
            box(b, (x, 26, 0), (8, 52, 8), c)
            box(b, (x, 6, 0), (13, 12, 13), 'ink')
            box(b, (x, 14, 0), (11, 4, 11), 'gold')
            box(b, (x, 31, -4), (3, 25, 2), 'milk', 15)
            box(b, (x, 49, 0), (10, 7, 10), 'violet')
            beam(b, (x, 38, 0), (s*24, 54, 0), 5, 'gold', 6)
            beam(b, (s*w/2, 73, 0), (0, 80, 0), 3, c, 5)
            for i in range(4):
                box(b, (s*w*(i+1)/8, 80-1.75*(i+1), -3), (4, 4, 4), 'gold', 15)
        box(b, (0, 79, 0), (12, 12, 7), 'gold', rot=(0, 0, 45))
        box(b, (0, 79, -4), (7, 7, 3), c, 15, (0, 0, 45))
        save(b, 'gate '+key, 'fixed', limit=60, view=(12, 6))

    b = model('ticket_booth')
    sign = lettering(b, 'BILETE', 58, 'gold')
    b.model.stripes('awning', 'fabric', [COL['pink'], COL['milk']], 6)
    box(b, (0, 9, 0), (48, 18, 30), 'violet')
    box(b, (0, 10, -16), (39, 12, 3), 'pink')
    for s in SIDES:
        box(b, (s*21, 29, -12), (4, 23, 4), 'gold')
        box(b, (s*15, 10, -18), (6, 6, 2), 'gold', 15, (0, 0, 45))
    box(b, (0, 29, 13), (47, 22, 3), 'ocean')
    box(b, (0, 19, -4), (51, 3, 34), 'gold')
    box(b, (9, 23, -10), (12, 5, 8), 'ink')
    box(b, (9, 24, -15), (9, 2, 2), 'ice', 15)
    for i, c in enumerate(CYCLE):
        box(b, (-10, 21+i, -14), (9, 1, 5), c)
    box(b, (0, 41, -2), (60, 6, 42), 'awning')
    box(b, (0, 54, -13), (58, 20, 5), {'north': sign, 'south': sign, '*': 'ink'}, 15)
    save(b, 'booth foot', 'fixed', limit=60)

    b = model('queue_rails')
    for s in SIDES:
        for z in (-24, 0, 24):
            box(b, (s*19, 8, z), (3, 16, 3), 'violet')
            box(b, (s*19, 2, z), (6, 4, 6), 'ink')
            box(b, (s*19, 17, z), (4, 3, 4), 'gold', 15)
        for y, c in ((7, 'pink'), (14, 'ice')):
            box(b, (s*19, y, 0), (2, 2, 48), c)
    save(b, 'lane centre', 'fixed', limit=60)



def catalogue():
    path = HERE / 'README.md'
    intro = path.read_text().split('<!-- catalogue -->')[0]
    path.write_text(intro + '''<!-- catalogue -->
| ID and preview | Origin | Axis / animation | Seat offsets (blocks) | X × Y × Z (blocks) | Cubes |
|---|---|---|---|---|---:|
''' + '\n'.join(rows) + '\n')


if __name__ == '__main__':
    wheel()
    wheel_panel()
    wheel_cabinet()
    wheel_counter()
    coaster()
    carousel()
    swing()
    drop()
    bumper()
    rink()
    entrances()
    catalogue()
