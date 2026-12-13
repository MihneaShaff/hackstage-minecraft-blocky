"""Menu pictures of the four delivery tours, 48 x 48 with hard pixels, for plugins/nibiru-ui/art/cards.

    python models/courier/cards.py
"""
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / "plugins/nibiru-ui/art/cards"
INK = "#12081f"
TOP, LEFT, RIGHT, EDGE = "#e0a66c", "#c98a52", "#a66a34", "#f0c08a"


class Card:
    def __init__(self):
        self.im = Image.new("RGBA", (48, 48))
        self.d = ImageDraw.Draw(self.im)

    def box(self, x, y, w, h, tape="#f08a3c", dark="#c9601c"):
        """A parcel seen from a corner: (x, y) is the top corner, w half its width, h its height."""
        d, s = self.d, w // 2
        d.polygon([(x - w, y + s), (x, y + 2 * s), (x, y + 2 * s + h), (x - w, y + s + h)], fill=LEFT)
        d.polygon([(x + w, y + s), (x, y + 2 * s), (x, y + 2 * s + h), (x + w, y + s + h)], fill=RIGHT)
        d.polygon([(x, y), (x + w, y + s), (x, y + 2 * s), (x - w, y + s)], fill=TOP)
        d.line([(x - w, y + s), (x, y), (x + w, y + s)], fill=EDGE)
        t = max(2, w // 4)                                     # tape over the top and down the right side
        d.polygon([(x - w // 2 - t // 2, y + s // 2 + t // 4), (x - w // 2 + t, y + s // 2 - t // 2),
                   (x + w // 2 + t, y + s + s // 2 - t // 2), (x + w // 2 - t // 2, y + s + s // 2 + t // 4)], fill=tape)
        d.polygon([(x + w // 2 - t // 2, y + s + s // 2 + t // 4), (x + w // 2 + t, y + s + s // 2 - t // 2),
                   (x + w // 2 + t, y + s + s // 2 + h // 3), (x + w // 2 - t // 2, y + s + s // 2 + h // 3 + t // 2)], fill=dark)
        return self

    def star(self, x, y, r=4):
        d = self.d
        d.polygon([(x, y - r), (x + 1, y - 1), (x + r, y), (x + 1, y + 1), (x, y + r), (x - 1, y + 1), (x - r, y), (x - 1, y - 1)], fill="#ffd84a")
        d.line([(x - 1, y), (x + 1, y)], fill="#fffbe0")
        d.line([(x, y - 1), (x, y + 1)], fill="#fffbe0")
        return self

    def save(self, name):
        src, w = self.im.copy().load(), 48
        for y in range(w):
            for x in range(w):
                if src[x, y][3] == 0 and any(0 <= x + a < w and 0 <= y + b < w and src[x + a, y + b][3]
                                             for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    self.im.putpixel((x, y), tuple(int(INK[i:i + 2], 16) for i in (1, 3, 5)) + (255,))
        OUT.mkdir(parents=True, exist_ok=True)
        self.im.save(OUT / f"courier_{name}.png")


def easy():
    Card().box(23, 8, 18, 18).star(14, 28, 5).star(40, 8, 4).save("easy")


def normal():
    c = Card().box(13, 22, 11, 11).box(34, 22, 11, 11)
    c.box(23, 3, 12, 12).star(17, 17, 3).save("normal")


def express():
    c = Card().box(30, 14, 15, 14)
    d = c.d
    for x, y, n in ((2, 24, 9), (5, 30, 8), (1, 36, 11)):      # wind
        d.rectangle((x, y, x + n, y + 1), fill="#ffd84a")
    d.rectangle((15, 2, 18, 5), fill="#aab4c8")                # stopwatch
    d.ellipse((7, 5, 26, 24), fill="#e5484d")
    d.ellipse((9, 7, 24, 22), fill="#fff1d6")
    d.polygon([(16, 14), (16, 8), (19, 8), (23, 11), (23, 14)], fill="#ffa25e")
    d.line((16, 14, 16, 9), fill="#2a2250")
    d.line((16, 14, 21, 12), fill="#2a2250")
    c.save("express")


def fragile():
    c = Card().box(23, 12, 18, 16, "#e5484d", "#a82c34")
    d = c.d
    d.polygon([(8, 27), (18, 32), (18, 43), (8, 38)], fill="#fff1d6")          # label with a wine glass
    d.polygon([(10, 30), (16, 33), (15, 36), (13, 36), (11, 34)], fill="#e5484d")
    d.line((13, 35, 13, 38), fill="#e5484d")
    d.line((11, 37, 15, 39), fill="#e5484d")
    for a, b in (((31, 3), (28, 8)), ((36, 5), (34, 10)), ((24, 3), (24, 8))):  # careful!
        d.line((*a, *b), fill="#ffd84a", width=2)
    c.save("fragile")


if __name__ == "__main__":
    for draw in (easy, normal, express, fragile):
        draw()
