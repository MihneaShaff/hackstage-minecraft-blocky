"""Rebuild the observation wheel and its inspection views."""
import sys
from pathlib import Path
from math import sin, cos, radians, degrees, atan2, hypot, dist
from PIL import Image, ImageDraw
import numpy as np

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
from bbkit import Model, noise, rgb

m = Model('ferris_wheel')
colors = dict(pink='ff5fb0', berry='e03ac8', violet='8a3ffc', ink='2a1548',
              orange='ff8a3d', gold='f5b014', ice='43e0ff', milk='f5f1ea',
              steel='8d93a6', oak='b98a55')
for name, color in colors.items():
    img = noise(color, 6, 48, 24)
    draw = ImageDraw.Draw(img)
    for y, gain in [(0, 38), (1, 16), (19, -20), (22, -35), (23, -52)]:
        draw.rectangle((0, y, 47, 23), tuple(min(255, max(0, c+gain)) for c in rgb(color)))
    if name == 'oak':
        for y in range(5, 24, 6):
            draw.line((0, y, 47, y), '#754433')
    m.material(name, img)
    if name in ['pink', 'gold', 'ice', 'berry', 'orange']:
        panel = img.copy()
        stripe = ImageDraw.Draw(panel)
        for u in range(48):
            v = 5 + min(u, 47-u)//3
            stripe.line((u, v, u, v+3), '#f5f1ea')
            stripe.point((u, v+4), '#2a1548')
        m.material(name+'_panel', panel)
        roof = img.copy()
        for u in range(4, 48, 12):
            ImageDraw.Draw(roof).rectangle((u, 0, u+4, 23), '#f5f1ea')
        m.material(name+'_roof', roof)
m.material('planet', Image.open(ROOT / 'plugins/nibiru-ui/art/mascot.png').convert('RGBA'))

base = m.bone('fw_base')
wheel = m.bone('fw_wheel', (0, 352, 0))
cars = []
cycle = ['pink', 'gold', 'ice', 'berry', 'orange']


def box(b, p, size, mat, glow=0, rot=(0, 0, 0)):
    lo = [a-d/2 for a, d in zip(p, size)]
    hi = [a+d/2 for a, d in zip(p, size)]
    b.cube(lo, hi, mat, rotation=rot, uv='fit', light=glow)


def beam(b, p, q, width, mat, depth=None, glow=0):
    x, y, z = np.subtract(q, p)
    rot = (0, -degrees(atan2(z, hypot(x, y))), degrees(atan2(y, x)))
    box(b, np.mean([p, q], axis=0), (dist(p, q), width, depth or width), mat, glow, rot)


def point(angle, r, z):
    return r*sin(radians(angle)), 352-r*cos(radians(angle)), z


for i in range(20):
    a = 18*i
    color = cycle[i % 5]
    for s in [-1, 1]:
        z = s*(25 + .25*(i%2))
        beam(wheel, point(a, 304, z), point(a+18, 304, z), 9, 'milk', 7)
        beam(wheel, point(a-9, 274, z), point(a+9, 274, z), 5, 'violet')
        for d in [-1, 1]:
            beam(wheel, point(a, 304, z+d*.45), point(a+d*9, 274, z+d*.45), 3, color, 4)
            beam(wheel, point(a+d*55, 39, z+d*.25), point(a, 301, z+d*.25), 2.2, 'steel', 2)
        for j in range(3):
            p = np.mean([point(a, 304, z), point(a+18, 304, z)], axis=0)
            p += np.array([cos(radians(a+9)), sin(radians(a+9)), 0])*31*(j-1)
            p[2] += s*5
            box(wheel, p, (10, 10, 6), color if j != 1 else 'milk', 15, (0, 0, a+9))
    x, y, _ = pivot = point(a, 304, 0)
    box(wheel, pivot, (7, 7, 60), 'ink')
    car = wheel.bone(f'fw_car_{i:02}', pivot)
    cars.append(car)

    def cab(dx, dy, z, w, h, depth, mat, light=0):
        box(car, (x+dx, y+dy, z), (w, h, depth), mat, light)

    cab(0, -4, 0, 43, 4, 40, color)
    cab(0, -1.5, 0, 33, 2, 31, color+'_roof')
    cab(0, -7, 0, 41, 2, 38, 'ink')
    cab(0, -40, 0, 39, 4, 36, 'ink')
    cab(0, -37, 0, 38, 2, 35, 'oak')
    cab(0, -33, 10, 33, 6, 11, 'milk')
    cab(0, -27, 15, 34, 12, 3, color)
    for d in [-1, 1]:
        cab(d*18, -30, 0, 3, 14, 35, {'east': color+'_panel', 'west': color+'_panel', '*': color})
        cab(d*18, -22, 0, 3.5, 2, 36, 'milk')
        for z in [-15, 15]:
            cab(d*18, -15, z, 2, 16, 2, 'gold')
    cab(0, -32, -17, 37, 9, 3, color)
    cab(0, -26.5, -17, 38, 2, 3.5, 'milk')
    cab(0, -32, -19, 6, 6, 2, 'gold', 15)
    cab(0, -32, -20.5, 3, 3, 1, 'milk', 15)

# Fixed axle and illuminated medallions on both sides.
box(base, (0, 352, 0), (36, 36, 110), 'steel')
for s in [-1, 1]:
    for d in [-1, 1]:
        foot = (d*192, 12, s*96)
        top = (0, 352, s*42)
        beam(base, foot, top, 19, 'ink', 18)
        beam(base, (192*d, 12, s*105), (0, 352, s*51), 12, 'violet', 4)
        beam(base, (192*d, 12, s*108), (0, 352, s*54), 3, 'ice', 2, 15)
        box(base, (192*d, 8, 96*s), (40, 16, 38), 'steel')
        box(base, (192*d, 17, 96*s), (34, 6, 32), 'gold')
    beam(base, (-130, 125, 78*s), (130, 125, 78*s), 10, 'ink', 12)
    box(base, (0, 125, 85*s), (252, 4, 3), 'pink', 15)
    for k in range(4):
        beam(wheel, point(90*k, 0, 25*s), point(90*k, 44, 25*s), 8, 'steel', 7)
    for k in range(12):
        beam(wheel, point(30*k, 44, 25*s+.25*(k%2)), point(30*k+30, 44, 25*s+.25*(k%2)), 6, 'gold')
    for radius, z, mat in [(49, 56, 'ink'), (45, 59, 'gold'), (42, 62, 'violet')]:
        for k in range(4):
            box(base, (0, 352, s*(z+k*.22)), (2*radius, radius*.83, 5), mat, 15, (0, 0, k*45))
    face = 'north' if s < 0 else 'south'
    box(base, (0, 352, s*67), (128, 96, 1), {face: 'planet'}, 15)

# Deck, open entry, rails and ticket kiosk.
box(base, (0, 2.5, -34), (288, 5, 122), 'oak')
for i in range(2):
    box(base, (0, 2-i, -101-12*i), (72, 4-2*i, 12), 'steel')
for s in [-1, 1]:
    for j in range(5):
        box(base, (s*(39+25*j), 13, -92), (3, 16, 3), 'ink')
        box(base, (s*(39+25*j), 22, -92), (4, 3, 4), 'gold', 15)
    box(base, (s*89, 19, -92), (103, 2, 2), 'milk')
    box(base, (s*89, 11, -92), (103, 2, 2), 'violet')
box(base, (95, 14, -58), (44, 18, 34), 'violet')
box(base, (95, 24, -60), (48, 2, 40), 'gold')
box(base, (95, 35, -42), (43, 21, 2), 'ink')
for x in [75, 115]:
    box(base, (x, 35, -73), (3, 20, 3), 'pink')
for i in range(9):
    box(base, (71+6*i, 47, -58), (6, 5, 44), 'pink' if i%2 else 'milk')
sign = Image.new('RGBA', (48, 12), '#2a1548')
ImageDraw.Draw(sign).text((3, -1), 'BILETE', fill='#f5b014')
m.material('tickets', sign)
box(base, (95, 54, -74), (44, 11, 4), {'north': 'tickets', '*': 'ink'}, 15)

for name, seconds in [('idle', 60), ('fast', 20)]:
    anim = m.animation(name, seconds)
    for b in [wheel, *cars]:
        sign = 1 if b is wheel else -1
        anim.rotate(b, {seconds*k/8: (0, 0, sign*45*k) for k in range(9)})
    for t in np.linspace(0, seconds, 121):
        for car in cars:
            assert np.allclose(np.add(anim.at(car.name, 'rotation', t),
                                      anim.at(wheel.name, 'rotation', t)), 0)

print(m.cube_count(), len(m.bones), flush=True)
assert m.cube_count() <= 900
m.save(HERE / 'ferris_wheel.bbmodel')
out = HERE / 'preview'
out.mkdir(exist_ok=True)


def view(name, yaw, pitch, size=1200, **kwargs):
    m.render(out / (name+'.png'), yaw=yaw, pitch=pitch, size=size, background='#222041', **kwargs)


view('front', 0, 0)
view('angle', 35, 10)
view('side', 90, 0)
for t in [0, 11, 27, 43]:
    view(f'idle_{t:02}', 12, 4, 900, anim='idle', time=t)
view('hub', 0, 0, 800, zoom=4.2, player=False)
m.roots = [cars[0]]
view('gondola', 28, 12, 800, player=False)
