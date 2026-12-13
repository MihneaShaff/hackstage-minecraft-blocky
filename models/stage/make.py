"""Stage landmarks. Run from anywhere with the sibling stagefx pack present."""
import base64
import io
import json
import math
from pathlib import Path
import sys

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from stagefx.make import GRAPHITE, RUBBER, STEEL, Model, box, export, paint, rest


def start(name):
    m = Model("stage_" + name)
    b = m.bone("structure")
    rest(m, b)
    return m, b


def panels(w, h, top=False):
    """Flush plates with recessed corner locks, staggered edge wear and lift slots."""
    img = Image.new("RGBA", (w, h))
    p = RUBBER if top else GRAPHITE
    pen = ImageDraw.Draw(img)
    for y in range(0, h, 32):
        for x in range(0, w, 32):
            pen.rectangle((x, y, x+31, y+31), fill=p[2], outline=p[0])
            pen.line((x+1, y+28, x+1, y+1, x+30, y+1), fill=p[3])
            pen.line((x+5, y+1, x+11, y+1), fill=p[4])
            pen.line((x+2, y+30, x+30, y+30, x+30, y+2), fill=p[1])
            for i in (3, 27):
                for j in (3, 27):
                    pen.rectangle((x+i, y+j, x+i+1, y+j+1), fill=p[1])
                    pen.line((x+i, y+j, x+i+1, y+j), fill=p[4])
            if not top:
                pen.rectangle((x+7, y+10, x+24, y+21), fill=p[1], outline=p[3])
                for j in range(12, 21, 3):
                    pen.line((x+9, y+j, x+22, y+j), fill=p[0])
                    pen.line((x+9, y+j+1, x+22, y+j+1), fill=p[2])
    return img


def deck():
    m, b = start("deck")
    m.material("skirt", panels(128, 32))
    for d in (64, 127, 128):
        m.material("floor"+str(d), panels(128, d, True))
        m.material("edge"+str(d), panels(d, 32))
    for x in range(-384, 384, 128):
        for z, d in ((-159, 127), (-32, 64), (32, 128)):
            if z == -32 and x in (-384, 256):
                continue
            box(b, (x, 0, z), (x+128, 32, z+d),
                {"up": "@floor"+str(d), "down": "boot", "north": "@skirt", "south": "@skirt",
                 "west": "@edge"+str(d), "east": "@edge"+str(d)})
        box(b, (x, 23, -160), (x+128, 28, -159), {"north": "pink"}, lit=True)
        for k in (6, 106):
            box(b, (x+k, 6, -160), (x+k+16, 9, -159), {"north": "ice"}, lit=True)
    return m


def lattice(length, vertical):
    # The long axis is horizontal until the final quarter turn.
    im = Image.new("RGBA", (length, 32))
    pen = ImageDraw.Draw(im)
    for x in range(0, length, 32):
        a, b = (3, 28) if x % 64 == 0 else (28, 3)
        for shift, tone in ((2, 0), (1, 1), (0, 3), (-1, 4), (-2, 1)):
            pen.line((x, a+shift, x+32, b+shift), fill=STEEL[tone])
        pen.rectangle((x, a-2, x+3, a+2), fill=STEEL[2], outline=STEEL[0])
    for y, tone in enumerate((1, 4, 3, 0, 1, 3, 2, 0)):
        pen.line((0, y if y < 4 else y+24, length-1, y if y < 4 else y+24), fill=STEEL[tone])
    return im.transpose(Image.Transpose.ROTATE_90) if vertical else im


def truss():
    m, b = start("truss_arch")
    m.material("tower", lattice(256, True))
    m.material("bridge", lattice(832, False))
    for x in (-416, 384):
        box(b, (x, 0, -16), (x+32, 256, 16), {k: "@tower" for k in ("north", "south", "east", "west")})
        for y in (0, 124, 248):
            box(b, (x-1, y, -17), (x+33, y+8, 17), "alloy")
    box(b, (-416, 256, -16), (416, 288, 16),
        {"*": "@bridge", "west": "alloy", "east": "alloy"})
    for x in (-400, -208, 0, 208, 400):
        box(b, (x-5, 256, -17), (x+5, 289, 17), "alloy")
        box(b, (x-3, 262, -18), (x+3, 282, -17), {"north": "ice"}, lit=True)
    # Keep the laser pedestals cosmetic so the beam ray trace can leave the anchor.
    for x in (-384, -128, 0, 128, 384):
        y = 336 if x == 0 else 304
        box(b, (x-6, 288, -6), (x+6, y-2, 6), {"*": "panel", "north": "vent"})
        box(b, (x-9, y-2, -8), (x+9, y, 8), "alloy")
    m.mask_seams()
    return m


def visual(w, h, frame):
    """An eclipsed planet, tilted orbital rings and a gently drifting star field."""
    night, violet, purple, magenta, rose = "#180f34", "#2a1548", "#8a3ffc", "#e03ac8", "#ff5fb0"
    teal, blue, cyan, hot = "#183375", "#147fb9", "#43e0ff", "#fff4db"
    im = Image.new("RGBA", (w, h), night)
    pen = ImageDraw.Draw(im)
    cx, cy = w//2, h//2
    radius = min(h//3, w//3)
    sway = math.sin(frame*math.tau/8)
    for y in range(h):
        v = y-cy
        for x in range(w):
            u = x-cx
            r = math.hypot(u, v)
            orbit = math.hypot(u*.56, (v+u*.32)*2.5)
            color = violet if r < radius*1.35 else night
            if abs(u) > radius+8 and (x+13*(y//31)+round(3*sway))%47 < 3 and y%31 < 3:
                color = purple
            if radius+7 < r < radius+12:
                color = magenta if r < radius+10 else rose
            if r < radius:
                band = (v+radius+round(2*sway)) % 16
                color = rose if v < -radius*.4 else magenta if v < 0 else purple
                if band < 3 or math.hypot(u-radius*.28, v+radius*.16) < radius*.83:
                    color = night
            if (v+u*.32 >= 0 or r >= radius) and abs(orbit-radius) < 6:
                color = (teal, blue, cyan, hot, cyan, blue)[int(abs(orbit-radius))]
            if y % 8 == 7 and color != hot:
                color = {cyan: blue, rose: magenta, magenta: purple, purple: violet}.get(color, color)
            pen.point((x, y), fill=color)
    for i, j in ((.13, .27), (.83, .67), (.73, .13), (.26, .79)):
        x, y = int(w*i), int(h*j)
        s = 6+round(sway)
        pen.polygon([(x-s, y), (x-1, y-1), (x, y-s), (x+1, y-1), (x+s, y),
                     (x+1, y+1), (x, y+s), (x-1, y+1)], fill=cyan)
        pen.rectangle((x-1, y-1, x+1, y+1), fill=hot)
    return im


def screen(side):
    m, b = start("side_screen" if side else "led_wall")
    w, h = (152 if side else 504), 216
    a = w//2
    m.material("pixels", visual(w, h, 0))
    m.material("rear", panels(w, h))
    box(b, (-a, 4, -3), (a, 220, 4), {"south": "@rear"})
    box(b, (-a, 4, -4), (a, 220, -3), {"north": "@pixels"}, lit=True)
    # Short replaceable frame rails let the complete wall fit a 512px square atlas.
    for x in (-a-4, a):
        for y in range(0, 224, 28):
            box(b, (x, y, -5), (x+4, y+28, 5), "panel")
    for y in (0, 220):
        box(b, (-a, y, -5), (a, y+4, 5), "panel")
    return m


def animate_screen(m):
    # Repeat the complete atlas so the steelwork stays put. UV dimensions stay at ONE frame.
    w, h = m.materials["pixels"].size
    atlas, positions = m._atlas()
    strip = Image.new("RGBA", (atlas.width, atlas.height*8))
    for t in range(8):
        x, y = positions["pixels", w, h]
        frame = visual(w, h, t)
        for u, v in ((-1, 0), (1, 0), (0, 1), (0, -1), (0, 0)):
            atlas.paste(frame, (x+u, y+v))
        strip.paste(atlas, (0, t*atlas.height))
    buf = io.BytesIO()
    strip.save(buf, "PNG")
    path = HERE / (m.name + ".bbmodel")
    doc = json.loads(path.read_text())
    doc["textures"][0].update(height=strip.height, frame_time=14,
                              source="data:image/png;base64," + base64.b64encode(buf.getvalue()).decode())
    path.write_text(json.dumps(doc, separators=(",", ":")))
    (HERE / (m.name + ".png")).write_bytes(buf.getvalue())
    (HERE / (m.name + ".png.mcmeta")).write_text('{"animation":{"frametime":14,"interpolate":false}}\n')


def woofer(w, h, count):
    im = paint(w, h, "grille", "side")
    pen = ImageDraw.Draw(im)
    for i in range(count):
        cx, cy = (2*i+1)*w//(count*2), h//2
        r = min(w//count, h)//2-2
        pen.ellipse((cx-r, cy-r, cx+r-1, cy+r-1), outline=GRAPHITE[0], width=2)
        pen.arc((cx-r, cy-r, cx+r-1, cy+r-1), 200, 320, fill=GRAPHITE[3])
        pen.ellipse((cx-r//2, cy-r//2, cx+r//2, cy+r//2), fill=RUBBER[1], outline=RUBBER[0])
    return im


def speakers():
    m, b = start("line_array")
    m.material("cones", woofer(32, 18, 2))
    for i, angle in enumerate((-22.5, -17.5, -12.5, -8, -5, -2.5, 0, 0)):
        z = (-13, -6, -1, 3, 5, 6, 6, 6)[i]
        y = 10 + i*20
        pose = dict(rotation=(angle, 0, 0), origin=(0, y, z))
        box(b, (-16, y-9, z-11), (16, y+9, z+11),
            {"*": "panel", "north": "@cones", "south": "vent"}, **pose)
        for x in (-17, 15):
            box(b, (x, y-10, z-6), (x+2, y+10, z+6), "alloy", **pose)
        box(b, (-3, y-7, z-12), (3, y-5, z-11), {"north": "ice"}, lit=True, **pose)
    box(b, (-16, 159, -5), (16, 161, 17), "alloy")
    # The bottom corner of the curved cabinet projects below its unrotated box.
    lift = -min(pts[:, 1].min() for pts, _, _ in m._quads(m._atlas()[1], None, 0))
    for cube in b.cubes:
        for key in ("frm", "to", "origin"):
            x, y, z = cube[key]
            cube[key] = (x, float(y+lift), z)
    return m


def subs():
    m, b = start("sub_stack")
    m.material("cones", woofer(22, 24, 1))
    box(b, (-24, 0, -16), (24, 3, 16), "boot")
    for x in (-24, 0):
        box(b, (x, 3, -15), (x+24, 31, 16), {"*": "panel", "south": "vent"})
        box(b, (x+1, 5, -16), (x+23, 29, -15), {"north": "@cones"})
    m.material("lid", panels(48, 32, True))
    box(b, (-24, 31, -16), (24, 32, 16), {"*": "panel", "up": "@lid"})
    box(b, (-3, 3, -16), (3, 5, -15), {"north": "pink"}, lit=True)
    return m


def booth():
    m, b = start("dj_booth")
    m.material("orb", visual(88, 24, 0))
    box(b, (-46, 0, -22), (46, 3, 22), "boot")
    box(b, (-45, 3, -22), (45, 27, 21), {"*": "panel", "south": "vent"})
    box(b, (-44, 3, -23), (44, 27, -22), {"north": "@orb"}, lit=True)
    for x in (-47, 44):
        box(b, (x, 3, -23), (x+3, 27, 22), {"*": "alloy", "east": "vent", "west": "vent"})
    box(b, (-48, 27, -24), (48, 29, 24), "panel")
    for x in (-29, 29):
        box(b, (x-14, 29, -9), (x+14, 31, 19), "boot")
        box(b, (x-11, 31, -6), (x+11, 32, 16), {"up": "pipe"})
    box(b, (-13, 29, -10), (13, 31, 20), {"*": "panel", "up": "vent"})
    for x in (-8, 2):
        box(b, (x, 31, -6), (x+6, 32, 1), {"up": "ice"}, lit=True)
    return m


if __name__ == "__main__":
    screens = (lambda: screen(False), lambda: screen(True))
    for create in screens if "--screens" in sys.argv else (deck, truss, *screens, speakers, subs, booth):
        model = create()
        export(model, HERE)
        if "pixels" in model.materials:
            animate_screen(model)
