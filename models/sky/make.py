"""One bone per flight. The nose is -Z, dimensions in sixteenths of a metre."""
from pathlib import Path
import sys
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / 'tools'))
from bbkit import Model


def ship(name):
    m = Model('sky_' + name)
    bone = m.bone(m.name)
    for i, (key, colour) in enumerate(dict(
            porcelain='#f5f1ea', iris='#8a3ffc', ink='#2a1548', ocean='#126598',
            pink='#ff5fb0', coral='#ff633d', gold='#f5b014', mint='#22d3bd',
            glass='#194581', ice='#43e0ff', sun='#ffea84', lamp='#fff6ed').items()):
        kind = 'neon' if key in ('ice', 'sun', 'lamp') else 'metal' if key in ('glass', 'ink', 'ocean') else 'painted'
        m.paint(key, kind, colour, i)

    def box(x, y, z, w, h, d, colour, roll=0):
        bone.cube((x-w/2, y, z-d/2), (x+w/2, y+h, z+d/2), colour,
                  rotation=(0, 0, roll), light=15 if colour in ('ice', 'sun', 'lamp') else 0)

    return m, box


def face(b, z, y, width):
    b(0, y, z, width, 20, 6, 'glass')
    for s in (-1, 1):
        b(s*10, y+7, z-4, 4, 9, 2, 'lamp')
        b(s*15, y+4, z-4, 5, 2, 2, 'pink')
    b(0, y+3, z-4, 8, 2, 2, 'ice')
    for s in (-1, 1):
        b(s*5, y+5, z-4, 2, 2, 2, 'ice')


def save(m):
    assert not m.save(HERE / (m.name+'.bbmodel'))
    m.render(HERE / 'preview' / (m.name+'.png'), yaw=34, pitch=14, size=640, background='#edac9c')
    print(m.name, m.cube_count())


def saucer():
    m, b = ship('saucer')
    b(0, 0, 0, 34, 4, 34, 'ice')
    b(0, 4, 0, 64, 10, 64, 'ink')
    # Octagonal rim with a luminous equator and a second set of lights underneath.
    for y, h, colour in [(14, 7, 'iris'), (21, 4, 'ice'), (25, 8, 'pink')]:
        b(0, y, 0, 132, h, 70, colour)
        for s in (-1, 1):
            b(0, y, s*43, 112, h, 16, colour)
            b(0, y, s*58, 76, h, 14, colour)
    for s in (-1, 1):
        for x in (-40, 0, 40):
            b(x, 10, s*40, 14, 4, 10, 'sun')
            b(s*48, 10, x/2, 10, 4, 12, 'lamp')
    b(0, 33, 0, 78, 6, 74, 'porcelain')
    b(0, 39, 0, 60, 19, 54, 'ocean')
    b(0, 58, 0, 46, 7, 42, 'mint')
    face(b, -30, 39, 48)
    b(0, 65, 0, 4, 10, 4, 'ink')
    b(0, 75, 0, 10, 8, 10, 'sun')
    save(m)


def bus():
    m, b = ship('bus')
    b(0, 6, 0, 48, 12, 144, 'iris')
    b(0, 18, 0, 54, 14, 154, 'coral')
    b(0, 32, 0, 48, 22, 142, 'gold')
    b(0, 54, 0, 52, 6, 150, 'porcelain')
    b(0, 60, 0, 34, 5, 106, 'pink')
    face(b, -74, 33, 46)
    for s in (-1, 1):
        for z in range(-54, 56, 22):
            b(s*25, 35, z, 2, 16, 18, 'glass')
            b(s*27, 46, z, 2, 3, 14, 'ice')
        b(s*18, 22, -79, 10, 6, 4, 'sun')
        b(s*35, 10, 42, 16, 20, 70, 'porcelain')
        b(s*35, 13, 80, 14, 14, 6, 'ink')
        b(s*35, 15, 87, 10, 10, 8, 'ice')
        b(s*39, 30, 59, 6, 18, 22, 'pink', -22.5*s)
        b(s*14, 0, -40, 12, 6, 36, 'ice')
    save(m)


def cargo():
    m, b = ship('cargo')
    b(0, 4, 8, 64, 12, 158, 'ink')
    b(0, 16, 4, 76, 8, 178, 'mint')
    b(0, 24, -60, 62, 33, 46, 'porcelain')
    b(0, 57, -56, 52, 8, 34, 'gold')
    face(b, -86, 33, 52)
    for s in (-1, 1):
        b(s*40, 0, 22, 16, 16, 120, 'ocean')
        b(s*40, 2, 86, 12, 12, 8, 'ice')
        for i, colour in enumerate(('pink', 'gold', 'iris')):
            z = -16 + i*42
            b(s*18, 24, z, 34, 32, 38, colour)
            for k in (-14, 14):
                b(s*18, 24, z+k, 36, 34, 4, 'ocean')
        for z in (-48, 0, 48):
            b(s*16, 0, z, 6, 4, 28, 'sun')
    save(m)


def taxi():
    m, b = ship('taxi')
    b(0, 3, 0, 38, 9, 70, 'ink')
    b(0, 12, 0, 44, 13, 82, 'gold')
    b(0, 25, 6, 38, 20, 44, 'ocean')
    face(b, -19, 25, 38)
    b(0, 45, 6, 40, 4, 46, 'gold')
    b(0, 49, 6, 22, 8, 8, 'sun')
    for s in (-1, 1):
        for i in range(8):
            for j in range(2):
                b(s*23, 14+4*j, i*8-28, 2, 4, 8, 'ink' if (i+j)%2 else 'porcelain')
        b(s*13, 0, 0, 6, 3, 54, 'ice')
        b(s*14, 15, -43, 10, 6, 4, 'lamp')
        b(s*24, 6, 26, 10, 8, 34, 'pink')
        b(s*24, 7, 46, 8, 6, 6, 'ice')
    save(m)


if __name__ == '__main__':
    saucer()
    bus()
    cargo()
    taxi()
