"""Rebuild the observation wheel and its inspection views."""
import sys
from pathlib import Path
from math import sin, cos, radians, degrees, atan2, hypot, dist
from PIL import Image, ImageDraw
import numpy as np

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
from bbkit import Model, ramp

m = Model('ferris_wheel')
colors = dict(pink='ff5fb0', berry='e03ac8', violet='8a3ffc', ink='2a1548',
              orange='ff8a3d', gold='f5b014', ice='43e0ff', milk='f5f1ea',
              steel='8d93a6', oak='b98a55')
for name, color in colors.items():
    kind = {'oak': 'planks', 'steel': 'metal', 'gold': 'metal'}.get(name, 'painted')
    m.paint(name, kind, color)
    m.paint(name+'_lit', 'neon', color)

cycle = ['pink', 'gold', 'ice', 'berry', 'orange']
white, ink, gold, violet, pink = [ramp(colors[k]) for k in ('milk', 'ink', 'gold', 'violet', 'pink')]
m.stripes('awning', 'fabric', [colors['milk'], colors['pink']], 6)
for name in cycle:
    tones = ramp(colors[name])
    m.stripes(name+'_roof', 'fabric', [colors[name], colors['milk']], 5)
    for side, w, h in [('panel', 35, 16), ('badge', 37, 11)]:
        img = Image.new('RGBA', (w, h), tones[2])
        draw = ImageDraw.Draw(img)
        draw.rectangle((0, 0, w-1, 1), white[3])
        draw.line((0, 2, w-1, 2), tones[1])
        draw.line((0, h-1, w-1, h-1), tones[0])
        for edge in (0, w-2):
            draw.rectangle((edge, 3, edge+1, h-2), tones[1])
        for x in [2, w-4]:
            draw.rectangle((x, 4, x+1, 5), tones[4])
            draw.line((x, 6, x+1, 6), tones[1])
        if side == 'panel':
            for u in range(w):
                v = 5 + min(u, w-1-u)//3
                draw.line((u, v, u, v+1), white[2])
                draw.point((u, v+2), tones[1])
            # The cabin floor already paints this last row on both sides.
            draw.rectangle((0, h-1, w-1, h-1), fill=(0, 0, 0, 0))
            draw.line((0, h-2, w-1, h-2), tones[0])
        else:
            draw.rectangle((15, 3, 21, 9), gold[0])
            draw.rectangle((16, 3, 20, 8), gold[3])
            draw.rectangle((17, 4, 19, 6), white[4])
        m.material(name+'_'+side, img)

# Draw the planet at native resolution. The orbit passes behind the glasses.
planet = Image.new('RGBA', (128, 96))
pen = ImageDraw.Draw(planet)
for inset, shade in [(0, ink[0]), (3, gold[2]), (6, violet[0]), (9, violet[2])]:
    a, b = 16+inset, 47-inset
    cut = round(b*.58)
    pen.polygon([(a+cut,inset), (127-a-cut,inset), (127-a,inset+cut),
                 (127-a,95-inset-cut), (127-a-cut,95-inset), (a+cut,95-inset),
                 (a,95-inset-cut), (a,inset+cut)], shade)
pen.ellipse((26, 10, 101, 85), violet[1])
pen.ellipse((27, 10, 99, 79), pink[0])
pen.ellipse((29, 10, 96, 73), pink[1])
pen.ellipse((35, 12, 86, 51), pink[2])
for x, y, w in [(42,23,6), (48,19,9), (57,16,13), (73,19,4)]:
    pen.rectangle((x,y,x+w,y+2), pink[4])
for y, shade in [(2, gold[0]), (0, gold[2]), (-1, gold[4])]:
    pen.line([(28,39+y),(10,42+y),(3,47+y),(3,51+y),(13,56+y),
              (38,59+y),(89,59+y),(114,56+y),(124,51+y),(124,47+y),
              (117,42+y),(99,39+y)], shade, width=2 if y<0 else 5)
pen.rectangle((24,36,103,40), ink[0])
for x in [31, 68]:
    pen.polygon([(x,33),(x+28,33),(x+28,46),(x+23,51),(x+5,51),(x,46)], ink[0])
    pen.rectangle((x+3,35,x+25,37), ink[3])
    pen.rectangle((x+5,36,x+10,40), white[3])
    pen.rectangle((x+11,41,x+13,43), white[1])
pen.polygon([(41,56),(86,56),(86,62),(73,75),(54,75),(41,62)], ink[0])
pen.rectangle((45,56,82,60), white[3])
pen.rectangle((49,61,78,62), white[1])
pen.rectangle((57,70,70,73), pink[2])
m.material('planet', planet)

base = m.bone('fw_base')
wheel = m.bone('fw_wheel', (0, 352, 0))
cars = []


def box(b, p, size, mat, glow=0, rot=(0, 0, 0)):
    if glow and isinstance(mat, str):
        mat += "_lit"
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
            beam(wheel, point(a+d*55, 39, z+d*.25), point(a, 301, z+d*.25), 2, 'steel', 2)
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

    cab(0, -3.5, 0, 43, 5, 40, color+'_roof')
    cab(0, -7, 0, 41, 2, 38, 'ink')
    cab(0, -39, 0, 39, 6, 36, {'up': 'oak', '*': 'ink'})
    cab(0, -33, 10, 33, 6, 11, 'milk')
    cab(0, -27, 15, 34, 12, 3, color)
    for d in [-1, 1]:
        outside = 'east' if d > 0 else 'west'
        cab(d*18, -29, 0, 3, 16, 35, {outside: color+'_panel', 'up': 'milk', '*': color})
        for z in [-15, 15]:
            cab(d*18, -15, z, 2, 16, 2, 'gold')
    cab(0, -31, -17, 37, 11, 3, {'north': color+'_badge', 'up': 'milk', '*': color})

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
    for k in range(4):
        box(base, (0, 352, s*(60+k*.22)), (98, 41, 12), 'ink', 0, (0, 0, k*45))
    face = 'north' if s < 0 else 'south'
    box(base, (0, 352, s*68), (128, 96, 1), {face: 'planet'}, 15)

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
box(base, (95, 47, -58), (54, 5, 44), 'awning')
sign = Image.new('RGBA', (44, 11), ink[1])
letters = {'B': [30,17,17,30,17,17,30], 'I': [31,4,4,4,4,4,31],
           'L': [16,16,16,16,16,16,31], 'E': [31,16,16,30,16,16,31],
           'T': [31,4,4,4,4,4,4]}
for i, letter in enumerate('BILETE'):
    for y, row in enumerate(letters[letter]):
        for x in range(5):
            if row & (16 >> x):
                sign.putpixel((2+7*i+x, y+2), gold[3 if y<3 else 2])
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
