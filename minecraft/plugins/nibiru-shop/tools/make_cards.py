"""Card pictures of the shop, /inventar and the games page: 48 x 48, hard pixels, 5 tones per colour, light from above.

    python3 plugins/nibiru-shop/tools/make_cards.py        # needs Pillow and numpy, writes plugins/nibiru-ui/art/cards/shop_*.png
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'tools'))
from bbkit import ramp  # noqa: E402

INK, GRAPE, PINK, GOLD, ICE, MILK, PEACH, LEAF, WOOD, STEEL, RED = (
    '#2a1548', '#8a3ffc', '#ff5fb0', '#f5b014', '#43e0ff', '#fff4dc', '#ff8a3d', '#7fd13b', '#b98a55', '#8d93a6', '#e8484f')
MINT, LEMON = '#68ffc4', '#ffe76b'
FONT = dict(zip("0123456789-% ABCDEFGHIJKLMNOPQRSTUVWXYZ",
                "75557 26227 71747 71717 55711 74717 74757 71122 75757 75717 00700 51245 00000 "
                "25755 65656 34443 65556 74647 74644 34553 55755 72227 11152 55655 44447 57755 65555 "
                "25552 65644 25573 65655 34216 72222 55557 55552 55775 55255 55222 71247".split()))


class Card:
    def __init__(self):
        self.im = Image.new('RGBA', (48, 48))
        self.d = ImageDraw.Draw(self.im)

    def t(self, color, tone=2):
        return (*ramp(color)[tone], 255)

    def box(self, x, y, w, h, color, deep=True):
        """A block: light top edge, dark bottom edge."""
        self.d.rectangle((x, y, x + w - 1, y + h - 1), self.t(color))
        if deep and h >= 4:
            self.d.rectangle((x, y, x + w - 1, y + (1 if h > 8 else 0)), self.t(color, 4 if h > 8 else 3))
            self.d.rectangle((x, y + h - (2 if h > 8 else 1), x + w - 1, y + h - 1), self.t(color, 1))
        return self

    def flat(self, x, y, w, h, color, tone=2):
        self.d.rectangle((x, y, x + w - 1, y + h - 1), self.t(color, tone))
        return self

    def poly(self, points, color, tone=2):
        self.d.polygon(points, self.t(color, tone))
        return self

    def disc(self, cx, cy, r, color, lit=True):
        for y in range(48):
            for x in range(48):
                dx, dy = x - cx + .5, y - cy + .5
                if dx * dx + dy * dy < r * r:
                    k = (-dx - 1.6 * dy) / r
                    self.im.putpixel((x, y), self.t(color, 2 if not lit else 3 if k > .75 else 1 if k < -.85 else 2))
        return self

    def ring(self, cx, cy, r, color, width=2, start=0, end=360):
        for i in range(720):
            a = i / 2
            if start <= a <= end:
                for k in range(width):
                    x, y = cx + (r - k) * math.cos(math.radians(a)), cy + (r - k) * math.sin(math.radians(a))
                    if 0 <= x < 48 and 0 <= y < 48:
                        self.im.putpixel((int(x), int(y)), self.t(color, 3 if y < cy else 1 if k == width - 1 else 2))
        return self

    def text(self, word, cx, cy, color, size=1, tone=2):
        x0, y0 = int(cx - (len(word) * 4 - 1) * size / 2), int(cy - 2.5 * size)
        for i, c in enumerate(word):
            for y, row in enumerate(FONT[c]):
                for x in range(3):
                    if int(row) & (4 >> x):
                        self.flat(x0 + (4 * i + x) * size, y0 + y * size, size, size, color, tone)
        return self

    def star(self, cx, cy, color, r=3):
        for i in range(-r, r + 1):
            n = r - abs(i)
            self.flat(cx - n // 2, cy + i, n // 2 * 2 + 1, 1, color, 4 if i < 0 else 2)
            self.flat(cx + i, cy - n // 2, 1, n // 2 * 2 + 1, color, 4 if i < 0 else 2)
        return self

    def save(self, name):
        ink = self.t(INK, 1)
        src = self.im.copy()
        for y in range(48):
            for x in range(48):
                if src.getpixel((x, y))[3]:
                    continue
                if any(0 <= x + a < 48 and 0 <= y + b < 48 and src.getpixel((x + a, y + b))[3] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    self.im.putpixel((x, y), ink)
        self.im.save(ROOT / f'plugins/nibiru-ui/art/cards/shop_{name}.png')


def ticket(c, color, y=12, h=24):
    c.box(2, y, 44, h, color)
    for i in range(3):
        c.d.rectangle((2, y + h // 2 - 3 + i * 2, 4 - i % 2, y + h // 2 - 2 + i * 2), (0, 0, 0, 0))
        c.d.rectangle((43 + i % 2, y + h // 2 - 3 + i * 2, 45, y + h // 2 - 2 + i * 2), (0, 0, 0, 0))
    for i in range(y + 3, y + h - 3, 4):
        c.flat(8, i, 1, 2, color, 0)
    return c


def browser(c, title):
    c.box(1, 3, 46, 42, MILK, False).box(1, 3, 46, 8, GRAPE, False).flat(1, 3, 46, 1, GRAPE, 4)
    for i, col in enumerate((RED, GOLD, LEAF)):
        c.flat(3 + i * 3, 6, 2, 2, col, 3)
    c.flat(13, 5, 32, 4, MILK, 4).flat(14, 6, 2, 2, LEAF, 1)
    for i in range(6):
        c.flat(18 + i * 4, 6, 3, 2, STEEL, 2)
    if title:
        c.text(title, 24, 16, INK)
    return c


def cards():
    for n, color in ((10, ICE), (20, PINK), (30, LEMON), (40, MINT), (50, PEACH), (80, ICE), (99, PINK)):   # the colours of their segments on the wheel
        c = ticket(Card(), color)
        dark = False
        c.text(f'-{n}%', 26, 24, MILK if dark else INK, 2, 4 if dark else 1)
        if n >= 50:
            c.star(40, 9, GOLD, 5 if n == 99 else 4)
        if n >= 80:
            c.star(8, 40, GOLD, 4)
        if n == 99:
            c.star(9, 8, GOLD, 4).star(41, 40, MILK, 4)
        c.save(f'd{n}')
    ticket(Card(), PINK).star(26, 24, MILK, 8).save('ticket')

    c = Card()
    for x, y in ((6, 36), (6, 31), (6, 26), (24, 36), (24, 31), (15, 20)):
        c.box(x, y, 18, 6, GOLD).flat(x + 4, y + 2, 10, 1, GOLD, 4)
    c.disc(33, 15, 10, GOLD).ring(33, 15, 7, GOLD, 1).text('P', 33.5, 15, GOLD, 2, 0)
    c.save('points')

    c = Card()
    c.box(6, 20, 36, 24, MINT).box(3, 14, 42, 9, MINT).box(20, 14, 8, 30, GOLD)
    c.disc(17, 9, 6, GOLD).disc(31, 9, 6, GOLD).flat(16, 8, 3, 3, GOLD, 0).flat(30, 8, 3, 3, GOLD, 0).box(21, 8, 6, 7, GOLD)
    c.save('merch')

    c = Card()
    c.ring(24, 25, 17, PEACH, 6, 0, 290)
    c.poly([(27, 2), (41, 9), (28, 17)], PEACH, 3).flat(22, 22, 4, 10, MILK, 3).flat(22, 34, 4, 4, MILK, 3).flat(22, 16, 4, 8, MILK, 4)
    c.save('again')

    c = Card()
    hues = (ICE, PINK, LEMON, MINT, PEACH)
    for y in range(48):
        for x in range(48):
            dx, dy = x - 23.5, 26 - y
            r = math.hypot(dx, dy)
            if r < 20:
                a = math.atan2(dx, dy) * 5 / math.pi + .5
                tone = 1 if min(a % 1, 1 - a % 1) * r < .9 else 2
                c.im.putpixel((x, y), c.t(GOLD, 3 if dy > 0 else 1) if r > 17.6 else c.t(hues[math.floor(a) % 5], tone))
    c.disc(24, 26, 4, GRAPE).poly([(18, 1), (29, 1), (24, 13)], RED, 3).flat(18, 1, 12, 2, RED, 4)
    c.save('wheel')

    c = Card()
    c.box(17, 6, 14, 3, GOLD).box(17, 6, 3, 8, GOLD).box(28, 6, 3, 8, GOLD)
    c.box(3, 13, 42, 29, GRAPE).flat(3, 26, 42, 2, GRAPE, 0).box(9, 13, 4, 29, GOLD).box(35, 13, 4, 29, GOLD)
    c.box(20, 23, 8, 8, GOLD).flat(23, 26, 2, 3, GOLD, 0).star(24, 18, PINK, 3)
    c.save('inventory')

    c = Card()
    c.poly([(26, 2), (8, 27), (21, 27), (16, 46), (40, 18), (26, 18), (33, 2)], GOLD, 3)
    c.poly([(26, 18), (40, 18), (16, 46), (22, 27)], GOLD, 2).poly([(27, 3), (31, 3), (24, 16), (18, 16)], GOLD, 4)
    c.star(8, 10, PINK, 4).star(41, 37, ICE, 4)
    c.save('drop')

    # ---- the tutorial
    c = browser(Card(), 'NEBUNIRU')
    c.box(6, 21, 22, 12, PINK).star(17, 27, MILK, 4).flat(31, 22, 13, 2, STEEL, 2).flat(31, 26, 10, 2, STEEL, 3).flat(31, 30, 12, 2, STEEL, 3)
    c.box(12, 36, 24, 7, LEAF).flat(16, 39, 16, 2, MILK, 4)
    cursor(c, 31, 37)
    c.save('step1')
    c = browser(Card(), None)
    for i, (col, on) in enumerate(((ICE, False), (PINK, True), (GOLD, False))):
        y = 13 + i * 10
        if on:
            c.flat(3, y - 1, 42, 10, GOLD, 3)
        c.flat(4, y, 40, 8, MILK, 4).box(5, y + 1, 9, 6, col).flat(17, y + 2, 14, 1, STEEL, 1).flat(17, y + 4, 9, 1, STEEL, 2)
        c.flat(36, y + 1, 6, 6, LEAF if on else STEEL, 2 if on else 3)
        if on:
            for x, dy in ((37, 3), (38, 4), (39, 3), (40, 2)):
                c.flat(x, y + dy, 1, 2, MILK, 4)
    cursor(c, 36, 28)
    c.save('step2')
    c = browser(Card(), 'COD')
    c.flat(4, 21, 40, 11, GRAPE, 1).flat(5, 22, 38, 9, MILK, 4).text('NBN-7K2M', 23, 27, GRAPE, 1, 1).flat(41, 24, 1, 6, INK, 1)
    c.box(12, 35, 24, 8, PINK).flat(17, 38, 14, 2, MILK, 4)
    cursor(c, 30, 37)
    c.save('step3')
    c = browser(Card(), None)
    c.text('100', 13, 17, STEEL, 1, 1).flat(5, 17, 17, 1, RED, 2).text('80', 13, 27, LEAF, 2, 1)
    for y in range(9):
        for x in range(9):
            finder = (x < 3 and y < 3 or x > 5 and y < 3 or x < 3 and y > 5) and not (x % 6 == 1 and y % 6 == 1)
            if finder or (x * 7 + y * 5 + x * y) % 3 == 0 and not (x < 4 and y < 4 or x > 4 and y < 4 or x < 4 and y > 4):
                c.flat(25 + x * 2, 14 + y * 2, 2, 2, INK, 1)
    c.box(3, 36, 42, 8, LEAF).text('GATA', 24, 40, MILK, 1, 4)
    c.save('step4')

    # ---- what points are for
    c = Card()
    c.poly([(2, 2), (10, 2), (22, 34), (2, 34)], LEMON, 4).poly([(46, 2), (38, 2), (26, 34), (46, 34)], PINK, 3)
    c.box(2, 35, 44, 9, GRAPE).flat(2, 39, 44, 1, GRAPE, 0).box(22, 20, 4, 16, STEEL).disc(24, 15, 7, STEEL).flat(17, 16, 14, 2, INK, 2)
    for i in range(4):
        c.flat(19 + i * 3, 10 + i % 2 * 2, 1, 4, INK, 3)
    c.save('show')
    c = Card()
    c.box(6, 12, 36, 11, PEACH).flat(9, 9, 30, 3, PEACH, 3).flat(13, 7, 22, 2, PEACH, 4)
    for x, y in ((14, 11), (21, 13), (29, 11), (35, 14), (18, 16)):
        c.flat(x, y, 2, 1, MILK, 4)
    c.box(4, 23, 40, 4, LEAF).flat(8, 27, 4, 2, LEAF, 1).flat(27, 27, 5, 2, LEAF, 1).box(5, 28, 38, 6, WOOD).flat(6, 27, 36, 1, GOLD, 4).flat(33, 28, 5, 3, GOLD, 3).box(6, 34, 36, 8, PEACH)
    c.save('food')


def cursor(c, x, y):
    for i in range(8):
        c.flat(x, y + i, max(1, i if i < 6 else 2), 1, MILK, 4)
        c.flat(x + max(1, i if i < 6 else 2), y + i, 1, 1, INK, 1)
    c.flat(x - 1, y, 1, 8, INK, 1)


def games():
    c = Card()
    c.box(20, 3, 8, 5, RED).box(21, 8, 6, 8, ICE).box(15, 16, 18, 28, ICE).flat(16, 24, 16, 11, PINK, 2).flat(16, 24, 16, 1, PINK, 4).text('BULB', 24, 29.5, MILK, 1, 4).flat(17, 17, 2, 6, ICE, 4)
    for x, y, r in ((8, 34, 4), (40, 25, 4), (8, 18, 3), (39, 9, 3)):
        c.disc(x, y, r, ICE).flat(x - 1, y - 2, 1, 1, MILK, 4)
    c.save('g_bubbles')
    c = Card()
    for x, y in ((3, 34), (25, 34), (14, 24)):
        c.poly([(x + 3, y), (x + 17, y), (x + 20, y + 9), (x, y + 9)], GOLD, 2).poly([(x + 3, y), (x + 17, y), (x + 15, y + 3), (x + 5, y + 3)], GOLD, 4).flat(x, y + 8, 21, 2, GOLD, 1)
    c.poly([(16, 4), (22, 4), (19, 17)], MILK, 3).poly([(28, 4), (34, 4), (31, 17)], MILK, 3).box(12, 2, 26, 4, RED)
    c.save('g_vault')
    c = Card()
    c.poly([(4, 15), (24, 6), (44, 15), (24, 24)], WOOD, 3).poly([(4, 15), (24, 24), (24, 44), (4, 35)], WOOD, 2).poly([(24, 24), (44, 15), (44, 35), (24, 44)], WOOD, 1)
    c.poly([(12, 11), (16, 9), (36, 18), (36, 26), (32, 28), (32, 20)], PINK, 3).star(14, 31, ICE, 4)
    c.save('g_parcel')
    c = Card()
    for i, (x, y, col) in enumerate(((10, 32, RED), (13, 19, LEAF), (8, 6, GOLD))):
        c.box(x, y, 26, 12, WOOD).flat(x, y + 5, 26, 1, WOOD, 0).box(x, y, 3, 12, WOOD).box(x + 23, y, 3, 12, WOOD)
        for k in range(4):
            c.disc(x + 6 + k * 5, y, 3, col)
    c.save('g_crates')
    c = Card()
    c.box(14, 8, 14, 6, GRAPE).box(4, 13, 40, 27, GRAPE).flat(4, 20, 40, 3, PINK, 2).box(34, 9, 7, 5, GOLD).disc(24, 27, 11, STEEL).disc(24, 27, 8, INK).disc(24, 27, 5, ICE).flat(21, 23, 3, 2, MILK, 4).box(37, 16, 4, 3, MILK)
    c.save('g_photo')
    c = Card()
    pts = [(24 + (21 if i % 2 == 0 else 9) * math.sin(i * math.pi / 5), 25 - (21 if i % 2 == 0 else 9) * math.cos(i * math.pi / 5)) for i in range(10)]
    c.poly(pts, GOLD, 2).poly([pts[9], pts[0], pts[1], (24, 25)], GOLD, 4).poly([pts[4], pts[5], pts[6], (24, 25)], GOLD, 1).text('5', 24.5, 26, INK, 2, 1)
    c.save('g_star')
    c = Card()
    c.disc(11, 37, 7, INK).disc(37, 37, 7, INK).disc(11, 37, 3, STEEL).disc(37, 37, 3, STEEL)
    c.box(8, 28, 22, 6, PINK).poly([(28, 34), (36, 34), (36, 12), (32, 12)], PINK, 2).box(29, 9, 9, 3, STEEL).box(5, 25, 15, 4, INK).box(4, 8, 18, 16, WOOD).flat(11, 8, 4, 16, ICE, 3).disc(37, 16, 3, LEMON)
    c.save('g_scooter')
    c = Card()
    c.box(10, 2, 28, 43, GRAPE).box(10, 2, 28, 7, PINK).text('PLAY', 24, 5.5, MILK, 1, 4).flat(13, 11, 22, 15, INK, 1).flat(16, 14, 3, 3, LEAF, 3).flat(23, 18, 4, 3, PINK, 3).flat(29, 13, 3, 3, ICE, 3).flat(20, 23, 8, 2, GOLD, 3)
    c.box(8, 28, 32, 6, STEEL).flat(14, 24, 2, 5, INK, 2).disc(15, 24, 3, RED).flat(27, 29, 3, 2, GOLD, 4).flat(33, 29, 3, 2, ICE, 4).flat(18, 37, 12, 5, INK, 2)
    c.save('g_arcade')
    c = Card()
    c.disc(24, 24, 20, PEACH).flat(23, 4, 2, 40, INK, 1).flat(4, 23, 40, 2, INK, 1)
    full = c.im.copy()
    for s in (-1, 1):
        c.ring(24 + s * 25, 24, 17, INK, 2)
    for y in range(48):
        for x in range(48):
            if not full.getpixel((x, y))[3]:
                c.im.putpixel((x, y), (0, 0, 0, 0))
    c.save('g_ball')
    c = Card()
    c.box(9, 38, 30, 7, MILK).box(13, 33, 22, 5, MILK).poly([(14, 33), (17, 20), (10, 25), (6, 20), (16, 8), (20, 3), (23, 8), (33, 14), (35, 33)], MILK, 3)
    c.poly([(26, 10), (33, 14), (35, 33), (28, 33), (30, 20)], MILK, 1).flat(17, 13, 3, 3, INK, 1).flat(9, 19, 2, 2, INK, 2)
    c.save('g_chess')
    c = Card()
    c.flat(3, 3, 42, 42, LEAF, 1)
    grid = ("11111111111", "10000010001", "10111010101", "10100000101", "10101110101", "10101000100", "10101011111", "10001010001", "11111010101", "00000000101", "11111111111")
    for y, row in enumerate(grid):
        for x, v in enumerate(row):
            if v == '0':
                c.flat(2 + x * 4, 2 + y * 4, 4, 4, MILK, 2)
            else:
                c.flat(2 + x * 4, 2 + y * 4, 4, 1, LEAF, 3)
    c.star(41, 23, GOLD, 3)
    c.save('g_maze')
    c = Card()
    c.box(12, 4, 16, 26, ICE).box(12, 20, 29, 12, ICE).box(12, 4, 16, 6, MILK).flat(29, 21, 11, 2, ICE, 4).box(10, 32, 33, 4, INK)
    for y in (13, 17, 21):
        c.flat(21, y, 7, 1, MILK, 4)
    for x in (15, 36):
        c.disc(x, 40, 5, PINK).disc(x, 40, 2, MILK)
    c.save('g_skate')
    c = Card()
    c.box(3, 26, 42, 7, PINK).flat(7, 27, 34, 3, INK, 2)
    for x in (6, 22, 38):
        c.box(x, 33, 4, 12, STEEL)
    c.poly([(24, 2), (34, 13), (28, 13), (28, 22), (20, 22), (20, 13), (14, 13)], GOLD, 3).poly([(24, 2), (34, 13), (28, 13), (28, 22), (24, 22)], GOLD, 2)
    c.save('g_spring')
    c = Card()
    c.poly([(2, 13), (8, 13), (14, 21), (34, 21), (40, 13), (46, 13), (46, 16), (42, 18), (36, 27), (12, 27), (6, 18), (2, 16)], GRAPE, 2)
    c.poly([(2, 13), (8, 13), (14, 21), (34, 21), (40, 13), (46, 13), (39, 17), (35, 23), (13, 23), (9, 17)], PINK, 3)
    for x in (15, 33):
        c.box(x - 3, 27, 6, 4, STEEL).disc(x, 35, 5, GOLD).disc(x, 35, 2, INK)
    c.save('g_board')


if __name__ == '__main__':
    cards()
    games()
