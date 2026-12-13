"""Draw the NEBUNIRU server icons and list mock on an integer pixel grid."""
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
INK, PLUM, VIOLET = "#190f39", "#402077", "#7837db"
BERRY, PINK, CORAL = "#bb32c9", "#ff4fd8", "#ff637d"
ORANGE, GOLD, CREAM = "#ff8a3d", "#ffda57", "#fff6cb"
BLUE, SEA, CYAN = "#3531a1", "#246bd7", "#43e0ff"


def bars(draw, color, *rectangles):
    for rect in rectangles:
        draw.rectangle(rect, color)


def star(draw, x, y, color=CREAM):
    bars(draw, color, (x-2, y, x+2, y), (x, y-3, x, y+3))


def coast(horizon, center):
    """Stepped cloud banks, then broken bands of reflected sunlight."""
    image = Image.new("RGB", (64, 64), PLUM)
    d = ImageDraw.Draw(image)
    for y, color in [(7, VIOLET), (17, BERRY), (26, PINK), (33, CORAL),
                     (38, ORANGE), (horizon, CYAN), (horizon+2, SEA),
                     (horizon+7, BLUE), (horizon+13, PLUM)]:
        bars(d, color, (0, y, 63, 63))
    bars(d, PLUM, (0, 7, 11, 8), (16, 7, 24, 7), (47, 7, 63, 9))
    bars(d, BERRY, (0, 13, 6, 16), (0, 15, 11, 16), (14, 15, 18, 15),
         (40, 16, 63, 17), (49, 14, 63, 16), (54, 12, 59, 14))
    bars(d, PINK, (0, 22, 16, 25), (0, 20, 7, 21), (11, 24, 25, 25),
         (49, 23, 63, 25), (57, 20, 63, 22), (40, 23, 45, 23))
    bars(d, CORAL, (0, 31, 14, 32), (3, 29, 10, 30), (18, 31, 23, 31),
         (47, 32, 63, 32), (53, 30, 63, 31), (60, 28, 63, 29))
    bars(d, ORANGE, (0, 36, 20, 37), (47, 37, 63, 37), (57, 35, 63, 36))
    # Ripples on the water get wider towards the viewer.
    y = horizon
    bars(d, CYAN, (0, y+3, 5, y+3), (10, y+4, 17, y+4),
         (53, y+3, 59, y+3), (58, y+6, 63, y+7), (1, y+8, 12, y+8),
         (16, y+10, 22, y+10), (48, y+11, 57, y+11), (4, y+15, 13, y+15))
    bars(d, SEA, (6, y+7, 18, y+7), (23, y+7, 42, y+8),
         (43, y+9, 55, y+9), (50, y+10, 61, y+10), (0, y+11, 10, y+12),
         (10, y+13, 26, y+13), (55, y+14, 63, y+15), (30, y+16, 47, y+16))
    bars(d, BLUE, (0, y+13, 15, y+14), (44, y+13, 63, y+13),
         (26, y+14, 50, y+15), (5, y+17, 33, y+18), (53, y+19, 63, y+19))
    x = center
    bars(d, CREAM, (x-13, y, x+12, y), (x-9, y+1, x+8, y+1),
         (x-11, y+3, x+5, y+3), (x+9, y+3, x+12, y+3))
    bars(d, GOLD, (x-5, y+4, x+8, y+4), (x-8, y+6, x+10, y+6),
         (x-5, y+7, x+4, y+7))
    bars(d, CORAL, (x-12, y+9, x-9, y+9), (x-6, y+9, x+6, y+10),
         (x-2, y+12, x+10, y+12))
    bars(d, PINK, (x-8, y+14, x+3, y+14), (x-3, y+17, x+4, y+17))
    return image


def sun(image, x, y, radius, horizon):
    sky = image.crop((0, 0, 64, horizon))
    d = ImageDraw.Draw(sky)
    d.ellipse((x-radius, y-radius, x+radius, y+radius), GOLD)
    d.chord((x-radius, y-radius, x+radius, y+radius), 205, 335, CREAM)
    bars(d, CORAL, (x-radius, y+1, x+radius, y+1))
    bars(d, ORANGE, (x-radius, y+5, x+radius, y+6))
    image.paste(sky)


def palm():
    image = coast(44, 41)
    d = ImageDraw.Draw(image)
    sun(image, 41, 34, 16, 44)
    star(d, 43, 9)
    star(d, 57, 16, GOLD)
    bars(d, PINK, (36, 4, 37, 5), (53, 5, 54, 6))
    # The trunk bends out over the water. Notches split the seven fronds.
    d.polygon([(3, 57), (6, 43), (10, 32), (17, 20), (20, 20), (15, 32),
               (12, 44), (12, 57)], INK)
    for leaf in [
        [(19, 21), (15, 13), (10, 10), (4, 9), (0, 11), (7, 12), (9, 15),
         (10, 13), (13, 17), (14, 16)],
        [(18, 20), (18, 10), (22, 6), (28, 4), (33, 5), (27, 7), (25, 11),
         (24, 9), (23, 14), (22, 13), (20, 20)],
        [(19, 19), (27, 13), (34, 13), (40, 16), (34, 16), (32, 18),
         (31, 16), (28, 19), (27, 17), (23, 20)],
        [(18, 20), (24, 19), (31, 22), (34, 26), (35, 31), (31, 27),
         (29, 27), (29, 24), (27, 25), (24, 22), (20, 22)],
        [(18, 20), (23, 22), (26, 28), (25, 36), (23, 32), (21, 29),
         (23, 29), (20, 26), (21, 25)],
        [(19, 21), (10, 20), (7, 23), (7, 21), (2, 26), (2, 24), (0, 29),
         (0, 21), (5, 17), (12, 16), (18, 19)],
        [(17, 20), (9, 22), (5, 27), (4, 34), (8, 29), (9, 27), (10, 28)],
    ]:
        d.polygon(leaf, INK)
    bars(d, PLUM, (8, 36, 10, 37), (6, 43, 9, 44), (5, 49, 8, 50))
    bars(d, INK, (0, 53, 16, 63), (0, 55, 22, 63), (0, 57, 26, 63),
         (0, 60, 35, 63), (0, 62, 47, 63), (50, 63, 56, 63))
    d.polygon([(13, 55), (13, 48), (17, 53), (21, 49), (19, 54), (25, 52),
               (21, 56)], INK)
    bars(d, PLUM, (0, 56, 9, 57), (4, 58, 15, 58), (19, 60, 24, 60))
    return image


def monogram():
    image = coast(45, 32)
    d = ImageDraw.Draw(image)
    sun(image, 32, 51, 26, 45)
    star(d, 7, 15)
    star(d, 56, 8, GOLD)
    bars(d, PINK, (11, 3, 12, 4), (60, 20, 61, 21))
    # Block lettering from the entry arch, with a lowered purple extrusion.
    blocks = [(14, 10, 23, 42), (40, 10, 49, 42)]
    for i in range(5):
        blocks.append((22+4*i, 10+5*i, 25+4*i, 22+5*i))
    for pad, offset, color in [(2, 4, INK), (2, 0, INK), (0, 4, VIOLET),
                               (0, 2, PINK), (0, 0, CREAM)]:
        for x, y, right, bottom in blocks:
            d.rectangle((x-pad, y-pad+offset, right+pad, bottom+pad+offset), color)
    bars(d, GOLD, (14, 40, 23, 42), (40, 40, 49, 42), (36, 40, 40, 42))

    star(d, 32, 8)
    return image


def orbit():
    image = coast(48, 32)
    d = ImageDraw.Draw(image)
    star(d, 9, 10)
    star(d, 54, 7, GOLD)
    star(d, 58, 42)
    bars(d, PINK, (18, 4, 19, 5), (5, 19, 6, 20), (47, 12, 48, 13))
    # The resort mascot doubles as a rising sun. Back half of the gold ring.
    d.ellipse((1, 23, 62, 43), outline=INK, width=5)
    d.ellipse((3, 25, 60, 41), outline=GOLD, width=2)
    d.ellipse((10, 5, 53, 47), INK)
    d.ellipse((12, 7, 51, 46), PLUM)
    d.ellipse((12, 7, 51, 43), VIOLET)
    d.ellipse((13, 7, 50, 37), BERRY)
    d.ellipse((15, 7, 48, 27), PINK)
    bars(d, CORAL, (20, 13, 23, 14), (23, 11, 29, 12), (30, 10, 34, 11))
    bars(d, CREAM, (23, 11, 27, 12), (20, 13, 22, 14))
    # Front arc and the smile crossing it.
    d.arc((1, 23, 62, 43), 0, 180, INK, width=5)
    d.arc((3, 25, 60, 41), 0, 180, ORANGE, width=3)
    d.arc((3, 25, 60, 41), 0, 180, GOLD, width=2)
    bars(d, CREAM, (8, 36, 11, 36), (12, 37, 15, 37), (47, 37, 51, 37))
    bars(d, INK, (21, 30, 42, 33), (23, 34, 40, 35), (25, 36, 38, 37), (28, 38, 35, 38))
    bars(d, CREAM, (23, 31, 40, 31), (24, 32, 39, 32), (26, 33, 37, 33))
    bars(d, CORAL, (28, 36, 35, 37), (30, 35, 33, 35))
    # Wide shades with two reflected flashes on each lens.
    bars(d, INK, (10, 17, 53, 20), (29, 20, 34, 22))
    for x in (13, 34):
        bars(d, INK, (x, 20, x+16, 24), (x+2, 25, x+14, 26), (x+4, 27, x+12, 27))
        for i in range(3):
            bars(d, CYAN, (x+5-i, 19+i, x+7-i, 19+i))
            bars(d, CREAM, (x+10-i, 19+i, x+11-i, 19+i))
    return image


# Original 5x7 lettering. Each integer encodes one row, high bit on the left.
FONT = {
    "L": (16, 16, 16, 16, 16, 16, 31),
    "N": (17, 25, 25, 21, 19, 19, 17),
    "E": (31, 16, 16, 30, 16, 16, 31),
    "B": (30, 17, 17, 30, 17, 17, 30),
    "U": (17, 17, 17, 17, 17, 17, 14),
    "I": (14, 4, 4, 4, 4, 4, 14),
    "R": (30, 17, 17, 30, 20, 18, 17),
    "a": (0, 0, 14, 1, 15, 17, 15),
    "e": (0, 0, 14, 17, 31, 16, 15),
    "i": (4, 0, 4, 4, 4, 4, 4),
    "m": (0, 0, 26, 21, 21, 17, 17),
    "n": (0, 0, 30, 17, 17, 17, 17),
    "r": (0, 0, 22, 25, 16, 16, 16),
    "s": (0, 0, 15, 16, 14, 1, 30),
    "t": (4, 4, 31, 4, 4, 4, 3),
    "u": (0, 0, 17, 17, 17, 17, 15),
    "0": (14, 17, 19, 21, 25, 17, 14),
    "1": (4, 12, 4, 4, 4, 4, 14),
    "8": (14, 17, 17, 14, 17, 17, 14),
    "/": (1, 1, 2, 4, 8, 16, 16),
    " ": (0,) * 7,
}


def label(draw, x, y, text, color):
    for char in text:
        if char in "iI":
            x -= 1
        for row, bits in enumerate(FONT[char]):
            for col in range(5):
                if bits & (16 >> col):
                    draw.point((x+col+1, y+row+1), "#100f17")
                    draw.point((x+col, y+row), color)
        x += 5 if char in "iI " else 6
    return x


def enlarge(image, scale):
    return image.resize((image.width*scale, image.height*scale), Image.Resampling.NEAREST)


def mock(icon):
    # Draw interface text at two icon pixels per glyph pixel. Paste the
    # native icon afterwards to preserve all 64 rows of the artwork.
    row = Image.new("RGB", (178, 38), "#242329")
    d = ImageDraw.Draw(row)
    bars(d, "#46434b", (0, 0, 177, 0))
    bars(d, "#100f17", (0, 37, 177, 37))
    label(d, 39, 5, "La mare", "#ffffff")
    label(d, 125, 5, "18/100", "#aaaaaa")
    x = label(d, 39, 16, "NEBUNIRU ", PINK)
    label(d, x, 16, "statiune", CYAN)
    for i in range(5):
        x = 164 + i*2
        bars(d, "#100f17", (x, 12-i*2, x+1, 13))
        bars(d, "#62ee56", (x, 11-i*2, x, 12))
    row = enlarge(row, 2)
    row.paste(icon, (6, 6))
    result = Image.new("RGB", (row.width*2+32, row.height*3+48), "#141318")
    result.paste(row, (16 + row.width//2, 16))
    result.paste(enlarge(row, 2), (16, row.height+32))
    return result


if __name__ == "__main__":
    variants = {"palm": palm(), "monogram": monogram(), "orbit": orbit()}
    for name, icon in variants.items():
        icon.save(HERE / f"variant-{name}.png")
        enlarge(icon, 4).save(HERE / f"preview-{name}.png")
    final = variants["orbit"]
    final.save(HERE / "server-icon.png")
    mock(final).save(HERE / "serverlist-mock.png")
