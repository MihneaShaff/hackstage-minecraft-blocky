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


def save(b, origin, motion, seats='—', limit=150, view=(31, 16)):
    m = b.model
    assert len(m.bones) == 1 and 0 < m.cube_count() <= limit, (m.name, m.cube_count())
    issues = m.save(HERE / (m.name + '.bbmodel'))
    if issues:
        raise ValueError(issues)
    corners = []
    for c in b.cubes:
        pts = np.array(list(product(*zip(c['frm'], c['to']))))
        corners.extend((pts-c['origin']) @ _rot(c['rotation']).T + c['origin'])
    dims = ' × '.join(f'{v:.3f}' for v in np.ptp(corners, axis=0)/16)
    rows.append(f'| [{m.name}](preview/{m.name}.png) | {origin} | {motion} | {seats} | {dims} | {m.cube_count()} |')
    if '--fast' not in sys.argv:
        # Ground the preview figure beside the lowest point of hanging pieces.
        lift = max(0, -min(v[1] for v in corners))
        for c in b.cubes:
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
    box(b, (23, 21, -22), (6, 42, 75), 'ocean')
    box(b, (30, 43, -22), (21, 4, 75), 'gold')
    box(b, (42, 42, -22), (4, 3, 75), 'ice', 15)
    save(b, 'A + (26,0,0)', 'fixed', view=(64, 18))



def catalogue():
    path = HERE / 'README.md'
    intro = path.read_text().split('<!-- catalogue -->')[0]
    path.write_text(intro + '''<!-- catalogue -->
| ID and preview | Origin | Axis / animation | Seat offsets (blocks) | X × Y × Z (blocks) | Cubes |
|---|---|---|---|---|---:|
''' + '\n'.join(rows) + '\n')


if __name__ == '__main__':
    wheel()
    coaster()
    catalogue()
