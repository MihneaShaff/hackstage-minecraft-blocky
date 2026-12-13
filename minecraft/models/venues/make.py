"""Small-stage LED art, ride equipment and VIP furniture. Run from the repository root."""
from pathlib import Path
import sys
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from stagefx.make import Model, box, export, rest
from stage.make import visual, woofer

CABLE = 31  # units from the rider's hips up to the cable, see trolley()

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
    """Carriage and harness. The origin is the rider's hips (the seat entity), the cable runs at y = CABLE.

    Measures of a seated player from there, in units: thighs -0.3..3.5 and 11 forward, hands at y 3.4 and 5.5 forward,
    shoulders 13, eyes 16.3, top of the hat 21. ZipRides hangs the seat at Cable.DROP = CABLE / 16 under the cable.
    """
    model = Model("ride_trolley")
    harness = model.bone("frame", pivot=(0, CABLE, 0))
    rest(model, harness)
    for name, kind, colour in (("strap", "fabric", "#ff8a3d"), ("belt", "fabric", "#e03ac8"), ("seat", "fabric", "#8a3ffc"),
                               ("steel", "metal", "#8d93a6"), ("grip", "painted", "#2a1548"), ("shell", "painted", "#ff5fb0")):
        model.paint(name, kind, colour)
    # Above the rider: the spreader bar over the hat. Beside the head there are only the two straps.
    box(harness, (-11, 23, -2), (11, 26, 2), "ice", lit=True)
    harness.cube((-2, 26, -2), (2, 28, 2), "steel")
    for x in (-11, 9):
        harness.cube((x, 0, -1), (x+2, 23, 1), "strap")
        harness.cube((x-.5, 9, -1.5), (x+2.5, 12, 1.5), "steel")
        harness.cube((x, 3.5, -7), (x+2, 5.5, -1), "steel")      # side arm out to the grab bar
        harness.cube((x, -2.5, -5), (x+2, 0, 4), "belt")         # edge of the seat
        harness.cube((x, 4, 1), (x+2, 7, 4), "strap")            # sling to the back rest
    # The grab bar is where the hands of a seated player end, with two grips.
    harness.cube((-9, 3.75, -7), (9, 5.25, -5.5), "steel")
    for x in (-7.5, 3.5):
        harness.cube((x, 3.5, -7.25), (x+4, 5.5, -5.25), "grip")
    harness.cube((-9, -2.25, -5), (9, -.5, 4), "seat")
    harness.cube((-9, 3, 2.5), (9, 10, 4), "seat")
    harness.cube((-9, 5, 4), (9, 7, 5), "belt")

    # The carriage follows the cable: 6 degrees nose down, the middle of our slopes (5.0 to 6.6).
    wheels = model.bone("trolley", pivot=(0, CABLE, 0), rotation=(-6, 0, 0))
    box(wheels, (-3, 27, -9), (3, 29, 9), "hazard")
    for z in (-5, 5):
        wheels.cube((-1, 31.7, z-3), (1, 37.7, z+3), "grip")
        wheels.cube((-4, 33.7, z-1), (4, 35.7, z+1), "steel")
    for x in (-3, 1):
        wheels.cube((x, 29, -8), (x+2, 36, 8), "shell")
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
