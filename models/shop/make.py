"""Generate the NEBUNIRU shop, from the repository root or this directory."""
import json
import math
from pathlib import Path
import sys

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
from bbkit import Model, texture

INK, GRAPE, PINK, GOLD, ICE, MILK, PEACH = (
    '#2a1548', '#8a3ffc', '#ff5fb0', '#f5b014', '#43e0ff', '#fff4dc', '#ff8a3d')
GLYPHS = dict(zip("0123456789-% ABCDEFGHIJKLMNOPQRSTUVWXYZ",
                  "75557 26227 71747 71717 55711 74717 74757 71122 75757 75717 00700 51245 00000 "
                  "25755 65656 34443 65556 74647 74644 34553 55755 72227 11152 55655 44447 57755 57555 "
                  "25552 65644 25573 65655 34216 72222 55557 55552 55775 55255 55222 71247".split()))


def lettering(draw, word, cx, cy, color, size=1):
    for i, char in enumerate(word):
        for y, row in enumerate(GLYPHS[char]):
            for x in range(3):
                if int(row) & (4 >> x):
                    u = int(cx - (len(word)*4 - 1)*size/2) + (4*i+x)*size
                    v = int(cy - 2.5*size) + y*size
                    draw.rectangle((u, v, u+size-1, v+size-1), color)


def prop(name):
    m = Model('shop_' + name)
    for k, color in zip('ink grape pink gold ice milk peach'.split(), (INK, GRAPE, PINK, GOLD, ICE, MILK, PEACH)):
        m.paint(k, 'metal' if k in ('gold', 'ink') else 'painted', color)
        m.paint(k+'cloth', 'fabric', color)
    m.paint('light', 'neon', GOLD)
    return m, m.bone('frame')


def save(m, yaw=22, pitch=12):
    assert not m.save(HERE / (m.name+'.bbmodel'))
    m.render(HERE / 'preview' / (m.name+'.png'), yaw=yaw, pitch=pitch, size=600)


def wheel():
    m, b = prop('wheel')
    b.cube((-22, 0, -9), (22, 3, 10), 'ink')
    b.cube((-20, 3, -8), (20, 5, 9), 'gold')
    b.cube((-6, 5, 4), (6, 87, 8), 'ink')
    for s in (-1, 1):
        b.cube((s*12-2, 4, 2), (s*12+2, 37, 6), 'gold', rotation=(0, 0, s*22.5))
    # Front is -Z. UVs run right-to-left in local X. Positive image angles run clockwise.
    face = Image.new('RGBA', (80, 80))
    hues = (ICE, PINK, '#ffe76b', '#68ffc4', '#ff9668')
    for x in range(80):
        for y in range(80):
            r = math.hypot(x-39.5, 39.5-y)
            a = math.atan2(x-39.5, 39.5-y) * 5/math.pi + .5
            if r < 40:
                col = hues[math.floor(a) % 5]
                if r > 38 or min(a%1, 1-a%1)*r < 1.15:
                    col = INK
                elif r > 37:
                    col = MILK
                face.putpixel((x, y), (*bytes.fromhex(col[1:]), 255))
    for i, label in enumerate(['-10%', '-20%', '-30%', '-40%', '-50%', '-80%', '-99%', 'PUNCTE', 'MERCH', 'INCA O DATA']):
        layer = Image.new('RGBA', face.size)
        d = ImageDraw.Draw(layer)
        lines = ['INCA', 'O', 'DATA'] if i == 9 else [label]
        if i in (7, 8):
            # One radial line along the sector.
            lettering(d, label, 16, 40, INK)
            layer = layer.rotate(-90)
        else:
            for j, line in enumerate(lines):
                lettering(d, line, 40, 11 if i != 9 else 8+j*6, INK)
        face.alpha_composite(layer.rotate(-36*i))
    disc = b.bone('disc', (0, 46, 0))
    disc.cube((-40, 6, -2), (40, 86, 0), {'north': m.material('segments', face)}, light=15, uv='fit')
    rim = Image.new('RGBA', (88, 88))
    d = ImageDraw.Draw(rim)
    for i, color in enumerate([INK, '#be5016', GOLD, '#ffe97d', INK, GRAPE]):
        d.ellipse((i, i, 87-i, 87-i), color)
    for i in range(30):
        a = i*math.pi/15
        x, y = round(43+41*math.sin(a)), round(43+41*math.cos(a))
        d.rectangle((x, y, x+1, y+1), MILK)
    b.cube((-44, 2, 0), (44, 90, 2), {'north': m.material('marquee', rim), 'south': 'marquee'}, uv='fit', light=15)
    for radius, z, col in [(7,-4,'ink'), (6,-5,'gold'), (4,-6,'pink')]:
        b.cube((-radius, 46-radius, z), (radius, 46+radius, z+1), col, light=15)
    b.cube((-1, 43, -7), (1, 49, -6), 'light', light=15)
    b.cube((-3, 45, -7.2), (3, 47, -6.2), 'light', light=15)
    pointer = b.bone('pointer', (0, 88, -5))
    pointer.cube((-5, 84, -5), (5, 91, 4), 'ink')
    pointer.cube((-4, 82, -6), (4, 90, -5), 'peach', rotation=(0,0,45), light=15)
    pointer.cube((-2, 85, -7), (2, 89, -6), 'light', light=15)
    save(m, 0, 2)


def layout():
    points, models = {}, []

    def add(name, x, y, z, yaw=180):
        models.append(dict(id='shop_'+name, at=[x, y, z], yaw=yaw))

    def point(name, x, y, z, yaw=180):
        points['shop.'+name] = [x, y, z, yaw]

    point('door', 137.5, 80, 247.5, 0)
    point('reception', 128.5, 80, 258.5)
    point('rewards', 133.5, 80, 284.5, -155)
    point('wheel', 137.5, 80, 288.5)
    add('wheel', 137.5, 80, 288.5)
    add('reception', 128.5, 80, 257)
    add('neon', 137.5, 87, 245.8)
    for i, (x, y, z, yaw, style) in enumerate([
            (120,80,256,-90,'shoes'), (155,80,256,90,'shelves'),
            (146,80,258,180,'rail'), (127,80,264,180,'hats'),
            (147,80,269,180,'rail'), (124,80,278,180,'rail'),
            (151,80,282,180,'hats'), (120,87,255,-90,'shelves'),
            (154,87,255,90,'shoes'), (127,87,261,180,'rail'),
            (146,87,261,180,'hats'), (120,87,279,-90,'shoes'),
            (154,87,280,90,'shelves'), (128,87,279,180,'rail')], 1):
        add('rack_'+style, x+.5, y, z+.5, yaw)
        point(f'rack.{i}', x+.5-round(2*math.sin(math.radians(yaw))), y,
              z+.5+round(2*math.cos(math.radians(yaw))), (yaw+360)%360-180)
    for i, x in enumerate([121,125,129,145,149,153], 1):
        point(f'mannequin.{i}', x+.5, 81, 249.5)
        add('mannequin', x+.5, 81, 249.5)
    for i, x in enumerate([123,137,151], 1):
        point(f'mirror.{i}', x+.5, 87, 289.5, 0)
    for i, (x, y, z, yaw) in enumerate([(141,80,253,180),(129,80,273,0),(145,87,277,90)], 1):
        point(f'staff.{i}', x+.5, y, z+.5, yaw)
    doc = dict(models=models, points=points, boxes={
        'shop.inside':[118,80,248,156,94,292], 'shop.upstairs':[118,87,248,156,94,292]})
    (ROOT / 'layouts').mkdir(exist_ok=True)
    (ROOT / 'layouts/shop.json').write_text(json.dumps(doc, indent=2)+'\n')


if __name__ == '__main__':
    layout()
    wheel()
