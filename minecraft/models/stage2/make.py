"""Build the Arena A festival pack, then render the installed layout. Pillow + NumPy only."""
import base64
import io
import json
import math
from pathlib import Path
import sys

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from stagefx.make import Model, box, rest, export, ICE, STEEL, GRAPHITE, ZERO
from stage.make import lattice, panels

INK, DARK, UV, VIOLET, PINK1, ROSE, DEEP, SKY, ICE1, HOT = (
    "#130e2b", "#2a1548", "#5722a5", "#8a3ffc", "#e03ac8", "#ff5fb0",
    "#15458e", "#118fcb", "#43e0ff", "#fff5e3")


def start(name):
    m = Model("stage_" + name)
    b = m.bone("frame")
    rest(m, b)
    return m, b


def star(d, x, y, r, color):
    d.polygon([(x-r, y), (x-2, y-2), (x, y-r), (x+2, y-2), (x+r, y),
               (x+2, y+2), (x, y+r), (x-2, y+2)], color)
    d.rectangle((x-1, y-1, x+1, y+1), HOT)


def art(kind, w, h, t):
    image = Image.new("RGBA", (w, h), INK)
    d = ImageDraw.Draw(image)
    phase = math.tau*t/8
    if kind == "surf":
        # Sunset disk, breaking crests, wind-bent fronds.
        d.rectangle((0, 0, w, 90), UV)
        for y, col in [(23, VIOLET), (56, PINK1), (76, ROSE)]:
            d.rectangle((0, y, w, 91), col)
        d.ellipse((87, 24, 161, 98), HOT)
        for y in range(60, 92, 7):
            d.rectangle((81, y, 167, y+2), ROSE)
        for row, col in enumerate([DEEP, SKY, INK, DEEP, SKY]):
            for x in range(w):
                y = 90 + row*11 + round(5*math.sin(math.tau*x/56 + .5*math.sin(phase) + row))
                d.line((x, y, x, h), col)
                d.line((x, y, x, y+2), ICE1 if row % 2 == 0 else DEEP)
        for x, y, sign in [(53, 38, 1), (187, 56, -1)]:
            x += round(math.cos(phase)*2)
            d.polygon([(x, y), (x+5, y), (x-sign*4, 76), (x-sign*23+6, 125),
                       (x-sign*23-5, 125), (x-sign*9, 75)], INK)
            for dx, dy in [(-55, 24), (-40, -8), (-17, -26), (23, -29), (51, 2), (42, 33), (9, 42)]:
                d.polygon([(x, y), (x+dx//2, y+dy//2-13), (x+dx, y+dy),
                           (x+dx//2, y+dy//2-2)], INK)
                for k in range(2, 6):
                    a, b = x+dx*k//7, y+dy*k//7-5
                    d.polygon([(a, b), (a+dx//6, b+dy//6), (a+dx//8, b+12)], INK)
    elif kind == "stars":
        for i in range(38):
            x = (i*67 + round(4*math.sin(phase+i))) % w
            y = (17*i*i + 41*i + 9) % h
            d.rectangle((x, y, x+3, y+1), VIOLET)
        for x, y, k in [(29, 22, 0), (173, 99, 2), (191, 33, 5), (50, 109, 3)]:
            star(d, x, y, 12+round(2*math.sin(phase+k)), ICE1)
        # Comet with an angled wake.
        x = w//2 + round(4*math.sin(phase))
        for i, col in enumerate([UV, VIOLET, PINK1, ROSE]):
            y = 68 + i*6
            d.polygon([(x-11, y), (x+93-i*16, y-60+i*7), (x+12, y+8)], col)
        star(d, x, 82, 31, ROSE)
    elif kind in ("ribbon", "lip"):
        # Seamless tide. The ridges breathe vertically, with no travelling edge.
        d.rectangle((0, 0, w, h), DARK)
        for x in range(w):
            a = math.tau*x/w
            y = h*(.47 + .14*math.sin(2*a) + .08*math.cos(phase)*math.cos(a))
            for i, color in enumerate([UV, VIOLET, PINK1, ROSE, PINK1, VIOLET, UV]):
                dy = round((i-3)*h*.07 + y)
                d.line((x, dy, x, h), color)
        for x in (w//4, 3*w//4):
            y = h//2
            d.ellipse((x-19, y-15, x+19, y+15), DARK)
            d.ellipse((x-10, y-10, x+10, y+10), VIOLET)
            tilt = round(4+2*math.cos(phase))
            d.polygon([(x-24,y+tilt),(x+18,y-tilt-2),(x+24,y-tilt),(x-18,y+tilt+2)], ROSE)
            star(d, x+10, y-8, 5, ICE1)
    else:
        step = 14 if w > 100 else 4
        cell = 6 if h > 40 else 3
        for x in range(1, w-1, step):
            peak = int((.48 + .16*math.sin(x*.07) + .045*math.cos(phase)*math.cos(x*.26))*h)
            for y in range(2, peak, cell):
                col = [DEEP, SKY, ICE1, VIOLET, PINK1, ROSE][min(5, y*6//h)]
                d.rectangle((x, h-y-cell+1, x+step-3, h-y-1), col)
            d.line((x, h-peak-2, x+step-3, h-peak-2), HOT)
    return image


def animate(m, kind):
    w, h = m.materials["pixels"].size
    atlas, positions = m._atlas()
    assert atlas.width <= 512
    x, y = positions["pixels", w, h]
    strip = Image.new("RGBA", (atlas.width, atlas.height*8))
    for t in range(8):
        frame = art(kind, w, h, t)
        assert len(frame.getcolors(10) or []) in range(2, 11)
        assert frame.getchannel("A").getextrema() == (255, 255)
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


def led(kind, w, h):
    m, b = start(kind)
    a = w//2
    m.material("pixels", art(kind, w, h, 0))
    m.material("back", panels(w, h))
    box(b, (-a, 0, -3), (a, h, 4), {"*": "panel", "south": "@back", "north": None})
    box(b, (-a, 0, -4), (a, h, -3), {"north": "@pixels"}, lit=True)
    for y in [0, h-3]:
        box(b, (-a, y, -6), (a, y+3, -4), "alloy")
    if kind != "lip":
        for x in range(-a, a, 32):
            box(b, (x, 0, -7), (x+27, 3, -6), {"north": "ice"}, lit=True)
    if kind == "ribbon":
        # Lighting deck over the videowall.
        box(b, (-a, h, -12), (a, h+16, 12), {"*": "panel", "north": "vent"})
        for x in range(-a+6, a, 16):
            box(b, (x, h+4, -13), (x+8, h+12, -12), {"north": "bulb"}, lit=True)
    if kind == "lip":
        # Flush deck returns carry the uplights. The slots underneath form the pit bars.
        # Set the top rail behind the front half of the crew's last stair.
        box(b, (-a, h, 0), (a, h+16, 6), {"*": "panel", "north": "vent"})
        for x in range(-a+8, a, 16):
            box(b, (x-5, h+5, -1), (x+5, h+10, 0), {"north": "pink"}, lit=True)
        for x in range(-a, a, 64):
            box(b, (x+1, 0, -8), (x+63, 6, -6), "panel")
            box(b, (x+4, 1, -9), (x+60, 5, -8), {"north": "ice"}, lit=True)
    return m


def truss(b, x, y, z, length, vertical=False):
    key = f"mesh_{length}_{int(vertical)}"
    m = b.model
    if key not in m.materials:
        m.material(key, lattice(length, vertical))
    ends = ("up", "down") if vertical else ("east", "west")
    box(b, (x, y, z), (x+(32 if vertical else length), y+(length if vertical else 32), z+32),
        {"*": "@"+key, **{k: "alloy" for k in ends}})


def tower(wing):
    m, b = start("wing" if wing else "spire")
    height = (30 if wing else 36)*16
    for x in [-128, 96]:
        truss(b, x, 0, -16, height, True)
        truss(b, x, 0, 48, height, True)
        for y in [0, 160, 320, height-36]:
            box(b, (x-1, y, -17), (x+33, y+6, 81), "panel")
        for y in range(6, height-56, 64):
            box(b, (x+10, y, -21), (x+22, y+56, -17), "ice", lit=True)
    for y in [0, 147, height-112, height-32]:
        truss(b, -96, y, -16, 192)
    truss(b, -176, height-32, -40, 352)
    # Rails carry the recessed videowalls out to the face of each truss.
    for y in (16, 176, height-136):
        for x in (-103, 95):
            box(b, (x, y, -48), (x+8, y+7, -16), "alloy")
    for x in (-132, 124):
        box(b, (x, 0, -26), (x+8, height-32, -21), "pink", lit=True)
    for x in [-160, 144]:
        box(b, (x, height-32, -43), (x+16, height, -40), "pink", lit=True)
    box(b, (-130, height-5, -19), (130, height, 23), "panel")
    for i in range(-6, 7):
        x = i*18
        box(b, (x-6, height-23, -42), (x+6, height-11, -41), {"north": "bulb"}, lit=True)
    m.mask_seams()
    return m


def grid():
    m, b = start("grid")
    # Origin of the placement is 21 blocks below stage_truss.
    for x in [-640, 608]:
        truss(b, x, 0, -16, 288, True)
    for x in [-640, 0]:
        truss(b, x, 288, -16, 640)
        truss(b, x, 288, 144, 640)
    for x in range(-608, 609, 152):
        box(b, (x-5, 293, 16), (x+5, 310, 144), "alloy")
    for x in range(-628, 629, 32):
        box(b, (x-9, 284, -20), (x+9, 292, -17), "panel")
        box(b, (x-8, 285, -21), (x+8, 291, -20), {"north": "ice"}, lit=True)
    for x in [-576, -384, -192, 192, 384, 576]:
        box(b, (x-6, 319, -36), (x+6, 416, -12), "alloy")
    for x in [-384, -128, 0, 128, 384]:
        box(b, (x-6, 320, -6), (x+6, 368 if x == 0 else 336, 6), "alloy")
    return m


# The festival emblem: no lettering at all. A banded planet, a level orbit ring and a gold sun-burst,
# drawn as neon tubes (violet halo, cyan tube, white-hot core) on a dark LED panel.
GOLD, AMBER = "#ffcc52", "#e0902e"
EMBLEM_W, EMBLEM_H, RING_A, RING_B = 352, 80, 150, 15


def ring_point(t):
    """Point on the orbit ring in panel pixels; t in turns, 0.25 is the front (lowest) point."""
    return (EMBLEM_W/2 + RING_A*math.cos(math.tau*t), EMBLEM_H/2 + RING_B*math.sin(math.tau*t))


def emblem():
    im = Image.new("RGBA", (EMBLEM_W, EMBLEM_H), INK)
    d = ImageDraw.Draw(im)
    cx, cy = EMBLEM_W//2, EMBLEM_H//2
    # LED matrix pitch, then a double neon frame.
    for x in range(2, EMBLEM_W, 4):
        for y in range(2, EMBLEM_H, 4):
            d.point((x, y), DARK)
    d.rectangle((0, 0, EMBLEM_W-1, EMBLEM_H-1), outline=VIOLET, width=2)
    d.rectangle((3, 3, EMBLEM_W-4, EMBLEM_H-4), outline=UV)
    for x in range(10, EMBLEM_W-10, 24):
        d.line((x, 1, x+8, 1), ICE1)
        d.line((x+12, EMBLEM_H-2, x+20, EMBLEM_H-2), ROSE)
    # Sun-burst: alternating long and short wedges, stretched to the wide panel.
    for k in range(12):
        a = math.tau*k/12 + math.tau/24
        reach = 1 if k % 2 == 0 else .7
        tip = (cx + math.cos(a)*176*reach, cy + math.sin(a)*44*reach)
        base = [(cx + math.cos(a+s)*34, cy + math.sin(a+s)*34) for s in (-.2, .2)]
        d.polygon([base[0], tip, base[1]], GOLD if k % 2 == 0 else AMBER)
    d.ellipse((cx-33, cy-33, cx+33, cy+33), INK)

    def tube(points, colors=((5, UV), (3, ICE1), (1, HOT))):
        for width, color in colors:
            d.line(points, color, width, joint="curve")

    back = [ring_point(i/120) for i in range(60, 121)]
    front = [ring_point(i/120) for i in range(0, 61)]
    tube(back, ((5, DARK), (3, UV), (1, VIOLET)))
    # Planet: hue-shifted ramp lit from the top left, a cyan rim on the shadow side.
    d.ellipse((cx-28, cy-28, cx+28, cy+28), UV)
    d.ellipse((cx-27, cy-27, cx+23, cy+23), VIOLET)
    d.ellipse((cx-25, cy-25, cx+15, cy+15), PINK1)
    d.ellipse((cx-22, cy-22, cx+2, cy+2), ROSE)
    d.rectangle((cx-15, cy-17, cx-12, cy-14), HOT)
    d.arc((cx-28, cy-28, cx+28, cy+28), -40, 80, ICE1, 2)
    tube(front)
    # Fixed sparkles; the moving glints and the moon are separate bones.
    for x, y, r, color in [(28, 18, 7, ICE1), (324, 60, 7, ICE1), (70, 62, 5, ROSE), (284, 16, 5, ROSE),
                           (118, 12, 4, GOLD), (236, 68, 4, GOLD)]:
        star(d, x, y, r, color)
    return im


def moon():
    im = Image.new("RGBA", (12, 12))
    d = ImageDraw.Draw(im)
    d.ellipse((0, 0, 11, 11), AMBER)
    d.ellipse((1, 1, 9, 9), GOLD)
    d.rectangle((3, 3, 4, 4), HOT)
    return im


def portal():
    m, b = start("nova")
    for i in range(3):
        span, high, z = 300-i*37, 414-i*46, i*59
        # Square shoulders cut at 45 degrees. Nested portals recede towards the orbit screen.
        def rail(x, y, w, h, angle=0):
            pose = dict(rotation=(0, 0, angle), origin=(x, y, z))
            box(b, (x-w//2-4, y-h//2-4, z), (x+w//2+4, y+h//2+4, z+24), "panel", **pose)
            box(b, (x-w//2, y-h//2, z-4), (x+w//2, y+h//2, z),
                "pink" if i == 1 else "ice", lit=True, **pose)
            box(b, (x-w//2+4, y-h//2+4, z-5), (x+w//2-4, y+h//2-4, z-4),
                {"north": "@"+core(b, w-8, h-8)}, lit=True, **pose)
        for sign in [-1, 1]:
            rail(sign*span, (high-68)//2, 18, high-76)
            rail(sign*(span-32), high-32, 18, 84, sign*45)
        rail(0, high, (span-70)*2, 18)
    m.material("name", emblem())
    # Emblem crown hung in front of the centre ribbon. Feet connect to the portal shoulders.
    for x in (-218, 202):
        box(b, (x, 427, 1), (x+16, 526, 20), "alloy")
    truss(b, -240, 526, -20, 480)
    for x in (-156, 148):
        box(b, (x, 505, -16), (x+8, 526, -9), "alloy")
        box(b, (x+2, 505, -17), (x+6, 526, -16), "pink", lit=True)
    box(b, (-180, 417, -19), (180, 505, -7), "alloy")
    box(b, (-176, 421, -20), (176, 501, -19), {"north": "@name"}, lit=True)
    # A two-star glint sweeps across the border, hiding behind the panel on its return.
    glint = m.bone("glint")
    img = Image.new("RGBA", (18, 18))
    star(ImageDraw.Draw(img), 9, 9, 8, ICE1)
    m.material("glow", img)
    for y in (415, 487):
        box(glint, (-9, y, -22), (9, y+18, -21), {"north": "@glow"}, lit=True)
    idle = m.animation("idle", 4)
    idle.move(glint, {0: (-161,0,4), .3: (-161,0,0), 2: (161,0,0), 2.3: (161,0,4), 4: (-161,0,4)})
    # A gold moon rides the front half of the orbit ring, then slips behind the panel to start again.
    # The ring is level, so the path is symmetric whichever way an exporter mirrors X.
    orbit = m.bone("moon")
    m.material("moon", moon())
    box(orbit, (-6, 455, -23), (6, 467, -22), {"north": "@moon"}, lit=True)
    keys = {}
    for i in range(8):
        u, v = ring_point(.03 + .44*i/7)
        keys[round(.3 + 2.7*i/7, 3)] = (round(176-u), round(40-v), 0)
    first, last = keys[.3], keys[3.0]
    keys.update({0: (*first[:2], 5), 3.3: (*last[:2], 5), 4: (*first[:2], 5)})
    idle.move(orbit, dict(sorted(keys.items())))
    return m


def core(b, w, h):
    key = f"core_{w}_{h}"
    image = Image.new("RGBA", (w, h), HOT)
    ImageDraw.Draw(image).rectangle((0, 0, w-1, h-1), outline=ICE[3])
    b.model.material(key, image)
    return key


def imag():
    m, b = start("imag")
    box(b, (-112, 0, 0), (112, 144, 9), {"*": "panel", "north": "vent"})
    for x in [-111, 76]:
        box(b, (x, 0, -13), (x+35, 144, 0), "panel")
        for y in range(4, 140, 20):
            box(b, (x+6, y, -16), (x+29, y+10, -13), "pink", lit=True)
    for y in [23, 112]:
        box(b, (-76, y, -15), (76, y+9, 0), "ice", lit=True)
    return m


def desk(lighting):
    m, b = start("console" if lighting else "mixer")
    color = "pink" if lighting else "ice"
    box(b, (-25, 0, -10), (25, 2, 11), "panel")
    box(b, (-23, 2, -9), (23, 13, 10), {"*": "panel", "north": "vent"})
    box(b, (-26, 13, -12), (26, 15, 11), "alloy")
    box(b, (-25, 15, -11), (25, 16, 10), "panel")
    m.material("pixels", art("meters", 40, 10, 0))
    box(b, (-22, 13, 11), (22, 25, 14), "panel")
    box(b, (-20, 14, 10), (20, 24, 11), {"north": "@pixels"}, lit=True)
    box(b, (-22, 13, -13), (22, 15, -12), {"north": color}, lit=True)
    if lighting:
        # A cue pad matrix and four submasters, versus ten mixer channels.
        for u in range(4):
            for v in range(3):
                x, z = u*6-1, v*5-10
                box(b, (x, 16, z), (x+5, 18, z+4), {"*": "panel", "up": "ice" if u == v else "pink"}, lit=True)
    for i in [0, 1]:
        faders = b.bone("bank"+str(i))
        m.animations["idle"].move(faders, {0: ZERO, 1: (0, 0, 3-6*i), 2: ZERO})
        for x in range(-23+i*5, -4 if lighting else 23, 10):
            box(b, (x, 16, -10), (x+2, 17, 1), "boot")
            z = -8+i*5
            box(faders, (x-1, 17, z), (x+3, 19, z+3), "alloy")
            box(b, (x-1, 16, 2), (x+3, 17, 5), {"up": color}, lit=True)
    return m


def lane():
    m, b = start("lane")
    mesh = Image.new("RGBA", (256, 21))
    d = ImageDraw.Draw(mesh)
    for i in range(-24, 280, 6):
        d.line((i, 0, i+21, 21), STEEL[1])
        d.line((i, 21, i+21, 0), STEEL[3])
    for i in range(0, 256, 32):
        d.rectangle((i, 0, i+3, 20), GRAPHITE[2], STEEL[1])
    m.material("mesh", mesh)
    for x in [-32, 32]:
        box(b, (x-2, 0, -128), (x+2, 21, 128), {"west": "@mesh", "east": "@mesh"})
        box(b, (x-3, 21, -128), (x+3, 23, 128), "alloy")
        box(b, (x-2, 23, -128), (x+2, 24, 128), "ice", lit=True)
        tray = x*20//32
        box(b, (tray-4, 0, -128), (tray+4, 2, 128), "panel")
        for k in [-3, 0, 2]:
            box(b, (tray+k, 2, -128), (tray+k+1, 3, 128), "tube")
    for z in [-70, 58]:
        box(b, (-24, 0, z), (24, 4, z+12), "hazard")
        box(b, (-22, 4, z+1), (22, 5, z+11), "panel")
    m.mask_seams()
    return m


def canopy():
    m, b = start("canopy")
    for z in [-80, 48]:
        truss(b, -160, 80, z, 320)
        for x in range(-140, 141, 28):
            box(b, (x-5, 77, z-1), (x+5, 80, z+10), "ice", lit=True)
    for x in [-156, 124]:
        truss(b, x, 0, -80, 80, True)
    m.mask_seams()
    return m


def delay():
    """Plaza delay tower: two truss legs and a header on a 7 x 5 ballast plate.
    The stage plan hangs a stage_line_array under the header and stands a stage_sub_stack between the legs."""
    m, b = start("delay")
    top = 240
    box(b, (-56, 0, -40), (56, 4, 40), "boot")
    for x in (-56, 24):
        truss(b, x, 4, -16, top-4, True)
        box(b, (x-1, 4, -17), (x+33, 12, 17), "panel")
        box(b, (x+12, 16, -19), (x+20, top-8, -17), "pink", lit=True)
    truss(b, -56, top, -16, 112)
    box(b, (-24, top+10, -18), (24, top+22, -17), {"north": "ice"}, lit=True)
    return m


if __name__ == "__main__":
    desks = (lambda: desk(False), lambda: desk(True))
    factories = (portal, grid, lambda: tower(False), lambda: tower(True), imag, *desks, lane, canopy, delay)
    for factory in desks if "--screens" in sys.argv else factories:
        model = factory()
        export(model, HERE)
        if "pixels" in model.materials:
            animate(model, "meters")
    for name, width, height in [("surf", 224, 144), ("spectrum", 224, 128), ("stars", 224, 144),
                                ("ribbon", 224, 64), ("lip", 384, 48)]:
        model = led(name, width, height)
        export(model, HERE)
        animate(model, name)
    from overview import render
    render()
