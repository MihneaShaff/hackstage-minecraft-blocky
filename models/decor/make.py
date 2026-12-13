"""Beach sight gags. All coordinates in sixteenths of a block."""
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "circus"))
from kit import BOTH, COLORS, ZERO, Pack, art, box, child, eyes, idle, prop, shades

pack = Pack(__file__, "Quiet beaches", "Scenery for [the resort coast](../../docs/CIRCUS-BUILD.md#quiet-beaches). "
            "Paint and catalogue helpers live in [kit.py](../circus/kit.py).")


def beach(name):
    return prop("decor_" + name)


def duck():
    m, b = beach("duck")
    box(b, "gold", 0, 0, 0, 34, 6, 40)
    box(b, "gold", 0, 6, 0, 40, 18, 46)
    box(b, "gold", 0, 24, -11, 28, 24, 26)
    box(b, "orange", 0, 27, -29, 23, 6, 10)
    box(b, "red", 0, 27, -34.5, 18, 2, 1)
    for s in BOTH:
        box(b, "sun", s*21, 10, 3, 6, 12, 27, (-15, 0, 0))
    box(b, "gold", 0, 15, 25, 16, 11, 9, (-25, 0, 0))
    eyes(b, 0, 36, -24, 8, 5)
    box(b, "milk", 0, 48, -11, 18, 4, 17)
    box(b, "sea", 0, 52, -11, 21, 3, 20)
    box(b, "lamp", 0, 49, -20.5, 3, 3, 2)
    pack.add(m)


def pond():
    m, b = beach("pond")
    box(b, "teal", 0, 0, 0, 56, 3, 37)
    box(b, "cyan", 0, 3, 0, 52, 1, 33)
    for s in BOTH:
        x = s*14
        box(b, "leaf", x, 4, 0, 16, 1, 14)
        box(b, "orange", x, 5, 0, 2, 17, 2)
        box(b, "orange", x+4*s, 12, 0, 2, 10, 3, (0, 0, 40*s))
        box(b, "pink", x, 20, 0, 13, 9, 12)
        box(b, "grape", x+s*6, 22, 0, 4, 6, 10)
        box(b, "pink", x-s*4, 29, 0, 4, 10, 5, (0, 0, 20*s))
        box(b, "pink", x-s*7, 37, 0, 9, 7, 8)
        box(b, "ink", x-s*12, 38, 0, 4, 3, 5)
        box(b, "ink", x-s*8, 40, -4.5, 2, 2, 1)
    pack.add(m, yaw=12)


def palm(b, x, height, size):
    box(b, "wood", x, 0, 0, 7, height, 7)
    for i in range(1, height-4, 10):
        box(b, "fur", x, i, 0, 8, 3, 8)
    for s in BOTH:
        box(b, "leaf", x+s*size/2, height-3, 0, size+2, 4, 10+s, (0, 0, -s*22.5))
        box(b, "teal", x, height-2, s*size/2, 10+s, 4, size+2, (s*22.5, 0, 0))
    box(b, "lime", x, height+1, 0, 10, 7, 10)


def cool_palm():
    m, b = beach("cool_palm")
    palm(b, 0, 59, 26)
    box(b, "fur", 0, 32, -2, 24, 20, 20)
    shades(b, 0, 41, -12, 10)
    box(b, "milk", 0, 35, -13, 11, 3, 2)
    for s in BOTH:
        box(b, "pink", s*13, 38, -1, 4, 11, 12)
        box(b, "gold", s*16, 40, -1, 2, 7, 8)
    pack.add(m)


def crab(b, x, y, z, color):
    box(b, color, x, y, z, 17, 9, 12)
    for s in BOTH:
        for i in BOTH:
            box(b, "orange", x+9*s, y-3, z+4*i, 3, 8, 3, (0, 0, s*35))
        box(b, "milk", x+s*5, y+9, z-3, 5, 6, 5)
        box(b, "ink", x+s*5, y+10, z-6, 3, 4, 1)
        box(b, color, x+s*11, y+5, z, 8, 3, 3, (0, 0, s*25))
        box(b, color, x+s*15, y+7, z, 6, 5, 6)
        for side in BOTH:
            box(b, color, x+s*15+side*2, y+12, z, 2, 4, 5)


def band():
    m, b = beach("crab_band")
    box(b, "wood", 0, 0, 0, 76, 5, 28)
    for s in BOTH:
        crab(b, s*19, 8.5, 2, "red" if s == 1 else "pink")
    box(b, "wave", 17, 5, -8, 15, 10, 8)
    box(b, "milk", 17, 15, -8, 16, 2, 9)
    box(b, "gold", -17, 7, -9, 17, 8, 5, (0, 0, -22.5))
    box(b, "ink", -8, 14, -9, 16, 3, 3, (0, 0, 35))
    box(b, "ink", -18, 10, -12, 4, 4, 1)
    pack.add(m, yaw=15)


def gull():
    m, b = beach("gull")
    box(b, "candy", 0, 0, -4, 16, 14, 14)
    for i in range(5):
        box(b, "gold", 3*i-6, 14, -4+i%2*4, 2, 4+i%3*2, 3)
    for s in BOTH:
        box(b, "orange", s*5, 0, 10, 6, 2, 10)
        box(b, "gold", s*5, 2, 11, 2, 12, 2)
        box(b, "metal", s*12, 14, 11, 15, 4, 12, (0, 0, s*24))
        box(b, "ink", s*20, 18, 11, 5, 4, 11, (0, 0, s*24))
    box(b, "milk", 0, 13, 11, 17, 11, 16)
    head = child(b, "thief", (0, 24, 7))
    box(head, "milk", 0, 24, 6, 14, 11, 13)
    eyes(head, 0, 28, -.5)
    box(head, "orange", 0, 24, -5, 6, 4, 9)
    box(head, "gold", 2, 24, -11, 16, 3, 3, (0, 0, 12))
    idle(head, 3, (0, 27, 0))
    pack.add(m)


def castle():
    m, b = beach("castle")
    box(b, "tan", 0, 0, 0, 40, 16, 28)
    box(b, "fur", 0, 0, -14.5, 10, 12, 1)
    for s in BOTH:
        for t in BOTH:
            box(b, "tan", s*17, .2, t*11, 11, 23, 11)
            box(b, "gold", s*17, 23.2, t*11, 13, 3, 13)
            for i in BOTH:
                box(b, "tan", s*17+4*i, 26.2, t*11, 4, 4, 12)
    box(b, "tan", 0, 16, 0, 15, 18, 13)
    eyes(b, 0, 23, -6.5)
    box(b, "red", 0, 19, -8, 6, 4, 4)
    box(b, "wood", 0, 34, 0, 2, 16, 2)
    flag = child(b, "flag", (0, 44, 0))
    box(flag, "pink", 10, 40, 0, 18, 10, 2)
    box(flag, "lamp", 10, 43, -1.5, 4, 4, 1, (0, 0, 45))
    idle(flag, 4, (0, 24, 0))
    pack.add(m)


def cocktail():
    m, b = beach("cocktail")
    box(b, "teal", 0, 0, 0, 26, 4, 26)
    box(b, "cyan", 0, 4, 0, 7, 16, 7)
    box(b, "grape", 0, 20, 0, 22, 7, 22)
    box(b, "pink", 0, 27, 0, 30, 13, 30)
    box(b, "milk", 0, 40, 0, 32, 2, 32)
    box(b, "orange", 0, 42, 0, 28, 1, 28)
    box(b, "lime", -12, 36, -16, 13, 13, 4, (0, 0, 22.5))
    box(b, "candy", -9, 42, 3, 4, 24, 4, (0, 0, 22.5))
    box(b, "wood", 8, 43, 0, 2, 19, 2)
    for s in BOTH:
        box(b, "wave", 8+s*8, 58, 0, 17, 3, 28+s, (0, 0, -s*22.5))
    box(b, "gold", 8, 63, 0, 4, 4, 4)
    pack.add(m)


def ice_cream():
    m, b = beach("melt")
    box(b, "pink", 0, 0, 0, 42, 3, 34)
    for s in BOTH:
        box(b, "pink", 14*s, .2, -12*s, 21, 2, 17)
    box(b, "pink", 0, 3, 0, 30, 19, 26)
    box(b, "mint", 0, 22, 0, 25, 15, 24)
    eyes(b, 0, 11, -13, 9, 5)
    box(b, "ink", 0, 6, -14, 4, 5, 2)
    for x, h in [(-9, 4), (5, 9), (10, 3)]:
        box(b, "mint", x, 22-h, -13.5, 4, h+2, 3)
    box(b, "tan", 0, 37, 0, 23, 6, 23)
    box(b, "wood", -3, 41, 0, 14, 17, 14, (0, 0, 22.5))
    box(b, "tan", -8, 56, 0, 7, 11, 7, (0, 0, 22.5))
    pack.add(m)


def saucer():
    m, b = beach("stranded")
    box(b, "tan", 0, 0, 0, 48, 4, 34)
    for y, w, h, c in [(7, 48, 7, "plum"), (14, 56, 5, "pink"), (19, 38, 6, "metal"),
                       (25, 24, 12, "cyan")]:
        box(b, c, 0, y, 0, w, h, w-8, (0, 0, 16), (0, 14, 0))
    for x in range(-23, 25, 9):
        box(b, "lamp", x, 15, -25, 4, 3, 2, (0, 0, 16), (0, 14, 0))
    box(b, "wave", 9, 25, -17, 13, 2, 17, (0, 0, 16), (0, 14, 0))
    box(b, "wave", 9, 5, -26, 13, 20, 2, (0, 0, 16), (0, 14, 0))
    pack.add(m)


def alien():
    m, b = beach("sunbather")
    box(b, "candy", 0, 0, 0, 31, 2, 51)
    box(b, "milk", 0, 2, 16, 26, 6, 12)
    box(b, "mint", 0, 8, 15, 19, 15, 15)
    for s in BOTH:
        box(b, "teal", s*6, 23, 15, 2, 6, 2)
        box(b, "lamp", s*6, 29, 15, 4, 4, 4)
        box(b, "mint", s*10, 3, 2, 5, 4, 15, (0, s*25, 0))
        box(b, "mint", s*5, 2, -15, 5, 6, 13)
        box(b, "teal", s*5, 2.2, -22, 6, 9, 4)
    box(b, "mint", 0, 2.25, 3, 14, 10, 16)
    box(b, "sun", 0, 2.5, -7, 16, 9, 7)
    shades(b, 0, 14, 7.5)
    box(b, "ink", 0, 11, 7, 5, 1, 1)
    pack.add(m, pitch=33)


def dolphin():
    m, b = beach("dolphin")
    box(b, "sea", 0, 0, 0, 42, 7, 42)
    box(b, "cyan", 0, 7, 0, 38, 2, 38)
    box(b, "glow", 0, 9, 4, 10, 14, 10)
    box(b, "sea", 0, 20, 4, 15, 24, 18, (-30, 0, 0))
    box(b, "cyan", 0, 34, -6, 18, 13, 18)
    box(b, "milk", 0, 33, -16, 10, 4, 15)
    box(b, "sea", 0, 37, -17, 11, 4, 15)
    eyes(b, 0, 41, -15, 6)
    for s in BOTH:
        box(b, "cyan", s*11, 28, 4, 12, 4, 10, (0, 0, s*32))
        box(b, "sea", s*7, 18, 13, 10, 4, 10, (0, s*22.5, 0))
        box(b, "glow", s*13, 9, -9, 3, 12, 3, (0, 0, -s*22))
        box(b, "cyan", s*17, 24, -9, 4, 4, 4)
    pack.add(m)


def bottle():
    m, b = beach("message")
    box(b, "tan", 0, 0, 0, 34, 5, 26)
    def glass(c, x, y, z, w, h, d):
        box(b, c, x, y, z, w, h, d, (0, 0, -22.5), (0, 4, 0))
    glass("teal", 0, 4, 0, 20, 31, 20)
    glass("mint", 0, 35, 0, 11, 10, 11)
    glass("teal", 0, 45, 0, 15, 4, 15)
    glass("wood", 0, 49, 0, 10, 6, 10)
    glass("milk", 0, 11, -10.5, 14, 16, 1)
    for y in [16, 20, 23]:
        glass("fur", 0, y, -11.5, 9 if y > 16 else 5, 1, 1)
    glass("red", -4, 10, -12, 5, 5, 2)
    pack.add(m)


def arch():
    m, b = beach("surf_arch")
    for s in BOTH:
        x = s*29
        box(b, "wood", x, 0, 0, 22, 6, 14)
        def board(c, y, w, h, z=0, depth=6):
            box(b, c, x, y, z, w, h, depth, (0, 0, s*12), (x, 5, 0))
        board("pink" if s == 1 else "cyan", 3, 14, 53)
        board("milk", 56, 10, 8)
        board("gold", 64, 5, 5)
        board("milk", 11, 3, 43, -3.5, 1)
        board("plum", 30, 11, 5, -4.5, 1)
    box(b, "sun", 0, 48, 0, 43, 7, 9)
    box(b, "gold", 0, 44, -7, 15, 15, 6, (0, 0, 45))
    shades(b, 0, 49, -10, 6)
    pack.add(m)


def donut():
    m, b = beach("donut")
    # Four inflated cushions leave a genuine hole. Frosting drips over the front.
    for s in BOTH:
        box(b, "orange", 0, 0, s*17, 34, 11, 15)
        box(b, "pink", 0, 11, s*17, 35, 6, 16)
        box(b, "orange", s*17, 0, 0, 15, 11, 19)
        box(b, "pink", s*17, 11, 0, 16, 6, 18)
        for i, c in enumerate(("cyan", "milk", "gold", "lime")):
            box(b, c, i*8-12, 17, s*17+2*(i%2), 5, 1, 2, (0, i*45, 0))
    for x, h in [(-12, 5), (1, 9), (12, 4)]:
        box(b, "pink", x, 11-h, -25, 4, h+2, 2)
    pack.add(m, pitch=42)


def charger():
    m, b = beach("charger")
    # An octopus with too many devices and one last charged phone.
    box(b, "grape", 0, 6, 0, 24, 19, 20)
    box(b, "pink", 0, 25, 0, 20, 6, 17)
    eyes(b, 0, 15, -10, 7, 5)
    box(b, "ink", 0, 10, -11, 5, 4, 2)
    for s in BOTH:
        for i in range(4):
            box(b, "grape", s*(9+3*i), 0, -14+i*9, 15, 7, 6, (0, s*(i-2)*12, 0))
        box(b, "pink", s*22, 7, 3, 6, 13, 6)
        box(b, "ink", s*22, 20, 3, 12, 19, 4)
        box(b, "sea", s*22, 22, .5, 10, 15, 1)
        box(b, "milk", s*22, 24, -.5, 6, 10, 1)
        box(b, "lime" if s == 1 else "red", s*22, 25, -1.5, 4, 8 if s == 1 else 2, 1)
    pack.add(m)


def socks():
    m, b = beach("socks")
    for s in BOTH:
        box(b, "wood", s*33, 0, 0, 4, 45, 4)
        box(b, "lamp", s*33, 45, 0, 6, 5, 6)
    box(b, "milk", 0, 39, 0, 64, 2, 2)
    for i, color in enumerate(("pink", "gold", "wave", "plum", "candy")):
        x = (i-2)*12
        h = 11+i%3*3
        box(b, color, x, 39-h, 0, 7, h, 2)
        box(b, "milk", x-2, 35-h, 0, 11, 4, 3)
        box(b, "orange", x, 36, -2, 2, 7, 2)
    pack.add(m, yaw=12)


def selfie():
    m, b = beach("selfie")
    for s in BOTH:
        box(b, "plum", s*28, 0, 0, 14, 4, 18)
        box(b, "grape", s*28, 4, 0, 6, 51, 5)
    box(b, "pink", 0, 6, 0, 50, 8, 5)
    box(b, "cyan", 0, 48, 0, 50, 7, 5)
    for x in range(-20, 21, 10):
        box(b, "lamp", x, 8, -3.5, 4, 4, 2, (0, 0, 45))
    for s in BOTH:
        box(b, "gold", s*26, 43, -5, 12, 12, 5, (0, 0, 45))
        box(b, "milk", s*26, 47, -8, 5, 5, 1)
    box(b, "plum", 0, 50, -5, 13, 13, 5)
    box(b, "gold", 0, 55, -8.5, 22, 3, 2, (0, 0, 22.5))
    pack.add(m, yaw=12)


def helmet():
    m, b = beach("diver")
    box(b, "fur", 0, 0, 0, 37, 6, 31)
    box(b, "gold", 0, 6, 0, 34, 5, 29)
    box(b, "orange", 0, 11, 0, 29, 27, 27)
    box(b, "gold", 0, 38, 0, 21, 4, 21)
    box(b, "metal", 0, 13, -15, 22, 22, 3)
    box(b, "sea", 0, 15, -17.5, 18, 18, 2)
    eyes(b, 0, 22, -18.5, 4, 4)
    for s in BOTH:
        box(b, "gold", s*16, 17, 0, 3, 15, 15)
        box(b, "sea", s*18, 19, 0, 1, 11, 11)
        for j in (-1, 0, 1):
            box(b, "metal", s*19, 19, j*4, 1, 11, 1)
        for t in BOTH:
            box(b, "lamp", s*12, 23+t*11, -14.5, 2, 2, 2)
    box(b, "red", 0, 42, 0, 9, 3, 9)
    pack.add(m)


def domino():
    m, b = beach("domino")
    box(b, "ink", 0, 0, 0, 27, 52, 10)
    box(b, "milk", 0, 25, -5.5, 25, 2, 1)
    for s in BOTH:
        for t in BOTH:
            box(b, "pink", s*7, 11+t*6, -6, 5, 5, 2)
    box(b, "pink", 0, 11, -6, 5, 5, 2)
    for x in (-7, 7):
        box(b, "glow", x, 36, -6, 6, 6, 2)
        box(b, "ink", x, 37, -7.5, 3, 4, 1)
    box(b, "milk", 0, 30, -6, 9, 2, 2)
    box(b, "gold", 0, 52, 0, 23, 3, 11)
    for x in (-9, 0, 9):
        box(b, "gold", x, 55, 0, 4, 6, 9)
    pack.add(m)


def hammock():
    m, b = beach("hammock")
    for s in BOTH:
        palm(b, 33*s, 48, 18)
        box(b, "milk", 33*s, 20.75, 0, 9, 4, 9)
        box(b, "candy", 22*s, 15, 0, 23, 3, 16, (0, 0, s*30))
    box(b, "candy", 0, 10, 0, 25, 3, 17)
    box(b, "mint", -9, 13, 0, 10, 5, 14, (0, 0, -20))
    pack.add(m, yaw=12)


def telescope():
    m, b = beach("telescope")
    box(b, "plum", 0, 0, 0, 22, 4, 22)
    box(b, "metal", 0, 4, 0, 6, 25, 6)
    box(b, "gold", 0, 29, 0, 13, 5, 9)
    tube = child(b, "scope", (0, 34, 0))
    for z, w, d, c in [(14, 7, 8, "ink"), (1, 11, 18, "wave"), (-14, 16, 12, "plum"),
                       (-22, 19, 4, "gold"), (-25, 14, 2, "glow")]:
        box(tube, c, 0, 35-w/2, z, w, w, d, (22.5, 0, 0), (0, 35, 0))
    idle(tube, 9, (0, 30, 0))
    pack.add(m, yaw=56)


def finger():
    m, b = beach("finger")
    box(b, "ink", 0, 0, 0, 28, 5, 16)
    box(b, "cyan", 0, 5, 0, 24, 6, 12)
    box(b, "pink", 0, 11, 0, 30, 23, 11)
    box(b, "pink", 10, 34, 0, 10, 24, 11)
    box(b, "pink", 18, 16, 0, 10, 16, 10, (0, 0, -28))
    for x in [-11.5, -4.5, 2.5]:
        box(b, "grape", x, 29, -6, 6, 11, 4)
    box(b, "milk", 0, 14, -6, 4, 13, 1)
    box(b, "milk", 0, 14, -7, 11, 3, 1)
    box(b, "milk", 3, 22, -7, 7, 3, 1, (0, 0, -35))
    pack.add(m)


def hermit():
    m, b = beach("hermit")
    box(b, "sea", 0, 0, 0, 23, 16, 22)
    box(b, "cyan", 0, 16, 0, 27, 4, 26)
    box(b, "tan", 0, 20, 0, 24, 2, 24)
    box(b, "sun", 0, 21, 6, 20, 18, 13)
    box(b, "gold", 0, 39, 6, 12, 6, 9)
    crab(b, 0, 22, -7, "red")
    for s in BOTH:
        box(b, "metal", s*12, 9, -6, 2, 9, 13, (35, 0, 0))
    box(b, "gold", 0, 7, -13, 25, 3, 3)
    pack.add(m)


def treasure():
    m, b = beach("treasure")
    box(b, "wood", 0, 0, 0, 36, 16, 23)
    box(b, "gold", 0, 16, 0, 37, 3, 24)
    for s in BOTH:
        box(b, "ink", s*13, .25, 0, 4, 15, 24)
    box(b, "gold", 0, 11, -13, 7, 7, 3)
    box(b, "ink", 0, 13, -15, 2, 3, 1)
    lid = child(b, "lid", (0, 19, 12), (67, 0, 0))
    # Local -Z rises when the lid opens.
    box(lid, "wood", 0, 19, 0, 36, 9, 23)
    for s in BOTH:
        box(lid, "ink", s*13, 19.25, 0, 4, 10, 24)
    for i in range(5):
        box(b, "lamp", 6*i-12, 19, -4+i%2*4, 5, 3+i%3*2, 5)
    box(b, "cyan", 8, 21, -6, 7, 7, 7, (0, 0, 45))
    idle(lid, 5, (8, 0, 0))
    pack.add(m)


if __name__ == "__main__":
    for make in (duck, pond, cool_palm, band, gull, castle, cocktail, ice_cream,
                 saucer, alien, dolphin, bottle, arch, donut, charger, socks,
                 selfie, helmet, domino, hammock, telescope, finger, hermit, treasure):
        make()
    pack.finish()
