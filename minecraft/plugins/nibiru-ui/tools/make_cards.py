#!/usr/bin/env python3
"""Card pictures of the menus, art/cards/*.png, 48 x 48 with hard pixels.

    python3 plugins/nibiru-ui/tools/make_cards.py [name ...]     (needs Pillow; numpy too for the ones made from models)

Two kinds: MODELS are photos of our Blockbench models (make_sprites.py), the functions below draw the rest. The result is
committed. Other people add their own PNGs to art/cards/ by hand or with their own script: this one only writes its names.
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent.parent / "art/cards"
SIZE, INK = 48, "#12081f"
MODELS = {  # name: model, size, yaw, pitch
    "stall": ("furniture/fur_stall", 46, 28, 18), "arcade": ("festival/hp_arcade", 46, 28, 16), "zipline": ("venues/ride_trolley", 46, 28, 14),
    "brands": ("festival/stand_bulbuc", 46, 28, 16), "prizes": ("festival/hp_prizes", 46, 28, 18), "wheel": ("ferris_wheel/ferris_wheel", 48, 16, 3),
    "gate": ("entrance/nebuniru_entrance", 46, -18, 5), "beach": ("furniture/fur_parasol", 46, 28, 16), "flamingo": ("furniture/fur_flamingo", 46, 28, 18),
    "trampoline": ("trampoline/tramp_pink", 46, 28, 26), "disco": ("festival/hp_dance", 46, 28, 16), "beer": ("beraria/beraria_bar_halba", 46, 28, 16),
    "sports": ("festival/hp_hoop", 46, 28, 12), "photo": ("festival/hp_photo", 46, 28, 16), "stage": ("stage/stage_dj_booth", 46, 28, 18),
    "arrows": ("furniture/fur_arrows", 46, 20, 8), "palm": ("vegetation/veg_palm_festival", 46, 200, 4), "cabinet": ("whack/whack_cabinet", 46, 30, 26),
    "speakers": ("furniture/fur_speakers", 46, 28, 14), "planet": ("furniture/fur_planet", 46, 28, 14),
    "lounger": ("furniture/fur_lounger", 46, 30, 22), "nebun": ("vegetation/veg_nebun", 46, 25, 14),
}


def rgb(h):
    return tuple(int(h.lstrip("#")[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


class Pen:
    """Draws with hex colours; `done` puts one dark pixel around the shape, as on the sprites."""
    def __init__(self):
        self.im = Image.new("RGBA", (SIZE, SIZE)); self.d = ImageDraw.Draw(self.im)
    def box(self, x0, y0, x1, y1, c): self.d.rectangle((x0, y0, x1, y1), fill=rgb(c)); return self
    def poly(self, c, *pts): self.d.polygon(pts, fill=rgb(c)); return self
    def oval(self, x0, y0, x1, y1, c): self.d.ellipse((x0, y0, x1, y1), fill=rgb(c)); return self
    def ring(self, x0, y0, x1, y1, c, w=2): self.d.ellipse((x0, y0, x1, y1), outline=rgb(c), width=w); return self
    def line(self, c, *pts, w=1): self.d.line(pts, fill=rgb(c), width=w); return self
    def dots(self, c, *pts, s=1):
        for x, y in pts: self.box(x, y, x + s - 1, y + s - 1, c)
        return self
    def done(self):
        src, out = self.im.copy().load(), self.im
        for y in range(SIZE):
            for x in range(SIZE):
                if src[x, y][3] == 0 and any(0 <= x + a < SIZE and 0 <= y + b < SIZE and src[x + a, y + b][3] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    out.putpixel((x, y), rgb(INK))
        return out


def burger(p):
    p.oval(6, 7, 41, 31, "#d98a34").box(6, 19, 41, 23, "#c4752a").oval(9, 8, 36, 20, "#efae52").box(5, 24, 42, 27, "#6fc13a").dots("#4e9a26", (7, 28), (14, 28), (22, 28), (30, 28), (38, 28), s=3)
    p.box(6, 28, 41, 29, "#ffd24a").poly("#ffd24a", (12, 29), (22, 29), (17, 34)).poly("#ffd24a", (28, 29), (38, 29), (33, 34))
    p.box(6, 31, 41, 35, "#7a3f22").box(6, 31, 41, 32, "#94512e").poly("#ffd24a", (12, 30), (22, 30), (17, 34)).poly("#f2b92e", (28, 30), (38, 30), (33, 34))
    p.box(7, 36, 40, 41, "#d98a34").box(7, 40, 40, 41, "#b5671f").dots("#fff1c4", (14, 12), (20, 10), (27, 12), (33, 15), (17, 16), (25, 16), s=2)


def pizza(p):
    p.poly("#e6a24a", (4, 10), (43, 10), (24, 44)).poly("#ffd24a", (7, 13), (40, 13), (24, 41)).box(4, 7, 43, 12, "#c97a2c").box(4, 7, 43, 9, "#e6a24a")
    for x, y in ((12, 15), (26, 14), (19, 24), (28, 25), (21, 33)): p.oval(x, y, x + 7, y + 7, "#b8322e").oval(x + 1, y + 1, x + 4, y + 4, "#dc5046")
    p.dots("#4e9a26", (22, 19), (35, 18), (17, 33), (27, 34), (11, 25), s=2)


def shaorma(p):
    p.poly("#e3b877", (12, 18), (35, 18), (31, 44), (16, 44)).poly("#f2d49a", (12, 18), (22, 18), (21, 44), (16, 44)).poly("#c8ccd6", (13, 28), (34, 28), (31, 44), (16, 44)).poly("#e8ebf2", (13, 28), (21, 28), (21, 44), (16, 44))
    p.oval(12, 8, 35, 22, "#8a4a26").dots("#6fc13a", (13, 12), (20, 8), (30, 11), s=4).dots("#e8484f", (17, 13), (26, 9), (31, 16), s=3).dots("#fff1dc", (22, 14), (27, 15), (15, 17), s=3).dots("#b26a3a", (20, 18), (25, 12), s=3)
    p.box(16, 33, 30, 35, "#a9309f")


def fries(p):
    for i, (x, t) in enumerate(((11, 14), (15, 8), (19, 11), (23, 5), (27, 9), (31, 7), (34, 13))): p.box(x, t, x + 3, 28, "#ffd24a" if i % 2 else "#f2b92e").box(x, t, x + 1, 28, "#ffe68a")
    p.poly("#c42a38", (8, 22), (39, 22), (35, 44), (12, 44)).poly("#e8484f", (8, 22), (24, 22), (23, 44), (12, 44)).oval(13, 15, 34, 27, "#f2b92e")
    for x in range(14, 34, 4): p.box(x, 17, x + 2, 25, "#ffd24a")
    p.poly("#e8484f", (8, 22), (14, 27), (24, 29), (34, 27), (39, 22), (36, 38), (12, 38)).oval(19, 31, 28, 40, "#ffd24a")


def icecream(p):
    p.poly("#d98a34", (14, 26), (33, 26), (24, 46)).line("#b5671f", 17, 27, 26, 43).line("#b5671f", 23, 27, 29, 37).line("#b5671f", 30, 27, 21, 42).line("#b5671f", 24, 27, 18, 35)
    for x, y, c, l in ((8, 13, "#ff8ac4", "#ffb8dc"), (23, 13, "#7ad8e8", "#b4f0f7"), (15, 3, "#fff1c4", "#ffffff")): p.oval(x, y, x + 16, y + 16, c).oval(x + 3, y + 2, x + 9, y + 7, l)
    p.box(12, 26, 35, 28, "#efae52").oval(21, 1, 26, 6, "#e8484f")


def drink(p):
    p.line("#ff5fb0", 27, 18, 35, 2, w=3).poly("#bff2f7", (11, 12), (36, 12), (32, 45), (15, 45)).poly("#ffe27a", (12, 19), (35, 19), (32, 44), (15, 44)).poly("#f5b014", (27, 19), (35, 19), (32, 44), (26, 44))
    p.dots("#fffbe0", (16, 21), (24, 25), (18, 31), s=5).dots("#6fc13a", (20, 16), (24, 14), (28, 17), s=3).oval(5, 5, 19, 19, "#f2c81e").oval(7, 7, 17, 17, "#fff08a").line("#f2c81e", 12, 7, 12, 17).line("#f2c81e", 7, 12, 17, 12).box(15, 22, 16, 40, "#ffffff")


def cap(p):
    p.oval(8, 9, 37, 38, "#7a3bd0"); p.im.paste((0, 0, 0, 0), (0, 26, 48, 48))
    p.oval(12, 11, 25, 24, "#9a6ae8").poly("#5a2ea0", (28, 12), (36, 20), (37, 25), (29, 25)).poly("#f5b014", (8, 26), (38, 26), (46, 31), (44, 33), (10, 31)).box(9, 30, 43, 31, "#c9860c").box(21, 7, 25, 9, "#f5b014").oval(17, 15, 25, 23, "#ff5fb0").dots("#ffffff", (19, 17), (22, 17), s=2)


def tshirt(p):
    p.poly("#7a3bd0", (15, 6), (32, 6), (45, 15), (39, 24), (34, 21), (34, 43), (13, 43), (13, 21), (8, 24), (2, 15)).poly("#9a6ae8", (15, 6), (19, 6), (19, 43), (13, 43), (13, 21), (8, 24), (2, 15)).poly("#5a2ea0", (30, 12), (34, 21), (34, 43), (29, 43)); p.im.paste((0, 0, 0, 0), (20, 5, 28, 8)); p.im.paste((0, 0, 0, 0), (22, 8, 26, 10))
    p.oval(18, 18, 30, 30, "#f5b014").oval(20, 20, 28, 28, "#ff5fb0").line("#ffe27a", 14, 27, 33, 20, w=2)


def sunglasses(p):
    p.box(4, 16, 43, 20, "#f5b014").box(4, 16, 43, 17, "#ffe27a").poly("#1a1026", (4, 18), (22, 18), (20, 32), (8, 32)).poly("#1a1026", (25, 18), (43, 18), (39, 32), (27, 32))
    p.poly("#7a3bd0", (6, 20), (20, 20), (19, 24), (7, 24)).poly("#c42a8a", (7, 25), (19, 25), (18, 28), (8, 28)).poly("#ff8a3d", (8, 28), (18, 28), (18, 30), (9, 30))
    p.poly("#7a3bd0", (27, 20), (41, 20), (40, 24), (28, 24)).poly("#c42a8a", (28, 25), (40, 25), (39, 28), (29, 28)).poly("#ff8a3d", (29, 28), (39, 28), (38, 30), (29, 30)).line("#ffffff", 10, 26, 15, 20, w=2).line("#ffffff", 31, 26, 36, 20, w=2)


def skate(p):
    p.poly("#e0409a", (2, 22), (8, 26), (39, 18), (44, 11), (46, 13), (42, 21), (9, 30), (2, 25)).poly("#ff8ac4", (2, 22), (8, 26), (39, 18), (44, 11), (44, 13), (39, 20), (8, 28)).poly("#43e0ff", (16, 25), (21, 24), (19, 27), (14, 28)).poly("#f5b014", (24, 23), (29, 21), (27, 25), (22, 26))
    for x, y in ((10, 30), (33, 24)): p.box(x + 1, y - 2, x + 5, y + 1, "#8a90a0").oval(x, y, x + 8, y + 8, "#ffe27a").oval(x + 3, y + 3, x + 5, y + 5, "#a8620a")


def parcel(p):
    p.poly("#e0a860", (4, 15), (24, 6), (43, 15), (24, 24)).poly("#c98a42", (4, 15), (24, 24), (24, 45), (4, 35)).poly("#a86c2c", (43, 15), (24, 24), (24, 45), (43, 35))
    p.poly("#f5b014", (12, 11), (16, 9), (35, 19), (31, 21)).poly("#d98e08", (31, 21), (35, 19), (35, 27), (31, 29)).box(8, 26, 15, 33, "#fff1dc").line("#8a5a33", 9, 28, 14, 30).line("#8a5a33", 9, 31, 14, 33)


def gift(p):
    p.box(7, 20, 40, 44, "#c42a8a").box(7, 20, 18, 44, "#e0409a").box(5, 14, 42, 21, "#ff5fb0").box(5, 14, 42, 15, "#ffa8d4").box(5, 20, 42, 21, "#a81e74").box(20, 14, 27, 44, "#f5b014").box(20, 14, 22, 44, "#ffe27a")
    for x in (9, 25): p.ring(x, 3, x + 13, 14, "#f5b014", 4)
    p.box(21, 9, 26, 15, "#ffe27a")


def ticket(p):
    p.poly("#f5b014", (3, 19), (36, 8), (44, 28), (11, 40)).poly("#ffe27a", (3, 19), (36, 8), (37, 11), (4, 22)).poly("#c9860c", (10, 37), (43, 25), (44, 28), (11, 40))
    for x, y in ((28, 13), (30, 18), (32, 23), (34, 28)): p.dots("#a8620a", (x, y), s=2)
    p.oval(12, 19, 23, 30, "#e0409a").oval(15, 22, 20, 27, "#ffe27a").line("#a8620a", 35, 16, 39, 26, w=2)


def key(p):
    p.oval(3, 5, 23, 25, "#f5b014").oval(5, 6, 17, 16, "#ffe27a").oval(9, 11, 17, 19, "#000000"); p.im.paste((0, 0, 0, 0), (10, 12, 17, 19))
    p.poly("#f5b014", (17, 22), (21, 18), (43, 40), (39, 44)).line("#ffe27a", 21, 20, 41, 40).poly("#c9860c", (31, 36), (35, 40), (30, 45), (26, 41)).poly("#c9860c", (25, 30), (28, 33), (24, 37), (21, 34))


def bigtop(p):
    p.box(8, 24, 39, 43, "#f4ecff")
    for x in range(8, 40, 8): p.box(x, 24, x + 3, 43, "#d63a48")
    p.poly("#1a1026", (24, 27), (30, 43), (18, 43)).poly("#f5b014", (24, 27), (26, 32), (19, 43), (16, 43)).poly("#f5b014", (24, 27), (22, 32), (29, 43), (32, 43))
    p.poly("#e8484f", (24, 6), (45, 24), (3, 24)).poly("#fff6f0", (24, 6), (12, 24), (19, 24)).poly("#fff6f0", (24, 6), (29, 24), (36, 24)).poly("#b82a38", (24, 6), (45, 24), (40, 24))
    for x in range(3, 45, 6): p.oval(x, 22, x + 5, 28, "#f5b014" if x % 12 == 3 else "#7a3bd0")
    p.line("#8a90a0", 24, 1, 24, 7).poly("#43e0ff", (25, 1), (34, 3), (25, 6))


def dome(p):
    p.oval(4, 8, 43, 47, "#2f6fd0"); p.im.paste((0, 0, 0, 0), (0, 36, 48, 48))
    p.oval(9, 11, 29, 31, "#4f9ae8").oval(13, 13, 22, 21, "#a8e4ff")
    p.line("#1d3f8a", 24, 8, 13, 35).line("#1d3f8a", 24, 8, 35, 35).line("#1d3f8a", 5, 24, 42, 24).line("#1d3f8a", 11, 14, 24, 24, 36, 14)
    p.box(2, 36, 45, 41, "#d8dcf0").box(2, 40, 45, 41, "#9aa0c0").box(19, 28, 28, 41, "#1a1026").box(20, 29, 27, 41, "#ff5fb0").dots("#ffffff", (31, 18), (12, 28), (36, 29), s=2).dots("#ffe27a", (28, 13), s=2)


def coaster(p):
    for x in (6, 16, 32, 42): p.box(x, 24 if x != 16 else 30, x + 1, 45, "#b8bcc8")
    p.ring(13, 4, 36, 34, "#e8484f", 4).line("#e8484f", 1, 38, 12, 37, 24, 33, w=4).line("#e8484f", 24, 33, 36, 30, 46, 18, w=4).ring(14, 5, 35, 33, "#ff9aa0", 1).line("#b8bcc8", 13, 18, 8, 45).line("#b8bcc8", 36, 18, 40, 45)
    p.poly("#43e0ff", (3, 29), (14, 28), (15, 35), (4, 36)).poly("#b4f0f7", (3, 29), (14, 28), (14, 30), (3, 31)).dots("#f0b088", (5, 25), (10, 24), s=4).box(5, 24, 8, 25, "#5a3a20").box(10, 23, 13, 24, "#7a3bd0")


def chess(p):
    p.box(12, 38, 35, 43, "#d8ccf0").box(12, 42, 35, 43, "#9a8cc0").box(15, 34, 32, 37, "#f4ecff").poly("#f4ecff", (17, 34), (18, 24), (14, 23), (9, 25), (7, 20), (15, 11), (18, 5), (21, 9), (28, 12), (31, 20), (30, 34))
    p.poly("#c4b6e4", (28, 12), (31, 20), (30, 34), (25, 34), (27, 22)).dots("#1a1026", (16, 15), s=3).line("#9a8cc0", 23, 9, 27, 14).line("#9a8cc0", 24, 14, 28, 19).line("#9a8cc0", 25, 19, 29, 25).dots("#c4b6e4", (9, 21), s=2)


def maze(p):
    p.poly("#e6cf94", (24, 4), (46, 19), (24, 42), (2, 19)).poly("#c8ae6c", (2, 19), (24, 42), (24, 45), (2, 22)).poly("#a88e50", (46, 19), (24, 42), (24, 45), (46, 22))
    def hedge(x0, y0, x1, y1):
        p.poly("#3f7a1a", (x0, y0), (x1, y1), (x1, y1 + 6), (x0, y0 + 6)).line("#7fd13b", x0, y0 - 1, x1, y1 - 1, w=3)
    for h in ((24, 5, 43, 18), (24, 5, 5, 18), (25, 13, 33, 18), (16, 19, 24, 13), (33, 18, 26, 25), (12, 22, 20, 28), (5, 18, 12, 25), (43, 18, 33, 28), (17, 31, 24, 37), (24, 37, 30, 31)): hedge(*h)


DRAWN = {f.__name__: f for f in (burger, pizza, shaorma, fries, icecream, drink, cap, tshirt, sunglasses, skate, parcel, gift, ticket, key, bigtop, dome, coaster, chess, maze)}

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or [*DRAWN, *MODELS]:
        if name in DRAWN:
            pen = Pen(); DRAWN[name](pen); pen.done().save(OUT / f"{name}.png")
            continue
        from make_sprites import sprite
        photo, im = sprite(*MODELS[name]), Image.new("RGBA", (SIZE, SIZE))
        im.paste(photo, ((SIZE - photo.width) // 2, (SIZE - photo.height) // 2)); im.save(OUT / f"{name}.png")
