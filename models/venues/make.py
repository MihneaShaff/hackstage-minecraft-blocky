"""Small-stage LED art, ride equipment and VIP furniture. Run from the repository root."""
from pathlib import Path
import sys
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from stagefx.make import Model, box, export, rest
from stage.make import visual, woofer

GLYPHS = {
    "S": "11111 10000 10000 11111 00001 00001 11111",
    "T": "11111 00100 00100 00100 00100 00100 00100",
    "A": "01110 11011 10001 11111 10001 10001 10001",
    "R": "11110 10001 10001 11110 10100 10010 10001",
    "O": "01110 10001 10001 10001 10001 10001 01110",
    "I": "11111 00100 00100 00100 00100 00100 11111",
    "E": "11111 10000 10000 11110 10000 10000 11111",
    "V": "10001 10001 10001 10001 10001 01010 00100",
    "P": "11110 10001 10001 11110 10000 10000 10000",
}


def start(name):
    model = Model(name)
    body = model.bone("frame")
    rest(model, body)
    return model, body


def sign(name, label, colour):
    model, b = start(name)
    w, h = len(label)*12+8, 20
    art = Image.new("RGBA", (w, h), "#201338")
    pen = ImageDraw.Draw(art)
    pen.rectangle((0, 0, w-1, h-1), outline=colour, width=2)
    for n, char in enumerate(label):
        for j, row in enumerate(GLYPHS[char].split()):
            for i, bit in enumerate(row):
                x, y = 5+n*12+i*2, 3+j*2
                if bit == "1":
                    pen.rectangle((x, y, x+1, y+1), "#fff5db" if j < 5 else colour)
    model.material("letters", art)
    box(b, (-w//2, 0, -3), (w//2, h, 0), {"north": "@letters", "*": "panel"}, lit=True)
    for x in (-w//2-2, w//2):
        box(b, (x, 0, -4), (x+2, h, 1), "alloy")
    return model


def trolley():
    model, b = start("ride_trolley")
    # Cable at y=23. Two steel sheaves, axle caps, cyan spreader and orange webbing.
    box(b, (-4, 19, -10), (4, 22, 10), "hazard")
    for z in (-6, 6):
        box(b, (-3, 23, z-4), (3, 31, z+4), "boot")
        box(b, (-6, 25, z-2), (6, 29, z+2), "alloy")
    for x in (-5, 3):
        box(b, (x, 17, -9), (x+2, 28, 9), "alloy")
    box(b, (-10, 16, -2), (10, 19, 2), "ice", lit=True)
    model.paint("strap", "fabric", "#ff8a3d")
    for x in (-9, 7):
        b.cube((x, 1, -2), (x+2, 17, 2), "strap")
        box(b, (x-1, 5, -3), (x+3, 9, 3), "alloy")
    box(b, (-9, 0, -6), (9, 2, 6), "boot")
    b.cube((-7, 2, 5), (7, 7, 7), "strap")
    model.mask_seams()
    return model


def panel(sunset):
    model, b = start("venue_sunset" if sunset else "venue_orbit")
    art = visual(112, 128, 0)
    if sunset:
        pen = ImageDraw.Draw(art)
        pen.rectangle((0, 0, 111, 127), "#2a1548")
        for y, col in [(23, "#5722a5"), (43, "#8a3ffc"), (56, "#e03ac8"), (72, "#ff5fb0")]:
            pen.rectangle((0, y, 111, 127), col)
        pen.ellipse((22, 22, 90, 90), "#fff1bd")
        for y in range(50, 80, 7):
            pen.rectangle((20, y, 92, y+(y-44)//7), "#ff8a3d")
        for y, col in [(80, "#2a1548"), (84, "#15458e"), (94, "#142760")]:
            pen.rectangle((0, y, 111, 127), col)
        for i in range(7):
            x = 56+(i%3-1)*6
            pen.rectangle((x-19+i, 81+i*6, x+18-i, 83+i*6), "#ff5fb0" if i < 4 else "#8a3ffc")
    model.material("art", art)
    box(b, (-56, 0, -2), (56, 128, 0), {"north": "@art", "*": "panel"}, lit=True)
    for x in (-60, 56):
        box(b, (x, 0, -4), (x+4, 128, 0), "alloy")
        for y in range(4, 128, 16):
            box(b, (x+1, y, -5), (x+3, y+8, -4), "pink" if sunset else "ice", lit=True)
    return model


def stack():
    model, b = start("venue_stack")
    model.material("driver", woofer(44, 44, 1))
    for y in (0, 48):
        box(b, (-24, y, -4), (24, y+48, 0), "panel")
        box(b, (-22, y+2, -6), (22, y+46, -4), {"north": "@driver", "*": "boot"})
        box(b, (13, y+3, -7), (19, y+5, -6), "ice", lit=True)
    return model


def juice():
    model, b = start("venue_juice")
    box(b, (-15, 0, -6), (15, 2, 6), "boot")
    for x, style in zip((-10, 0, 10), ("pink", "ice", "bulb")):
        box(b, (x-4, 2, -4), (x+4, 6, 4), "alloy")
        box(b, (x-4, 6, -4), (x+4, 16, 4), style, lit=True)
        box(b, (x-4, 16, -4), (x+4, 18, 4), "panel")
        box(b, (x-1, 6, -7), (x+1, 8, -3), "pipe")
        box(b, (x-1, 8, -7), (x+1, 11, -5), "boot")
    return model


if __name__ == "__main__":
    (HERE/"preview").mkdir(exist_ok=True)
    for piece in (sign("ride_start", "START", "#43e0ff"), sign("ride_exit", "SOSIRE", "#ff5fb0"),
                  sign("venue_band", "VIP", "#ffcf57"), trolley(), panel(True), panel(False), stack(), juice()):
        export(piece, HERE)
