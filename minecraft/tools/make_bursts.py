"""Generate the festival's full-bright, dyeable sky sprites. Requires Pillow and NumPy."""
import json
import math
import random
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "resourcepack/assets/nibiru"
N = 128
SHELLS = ("peony", "chrysanthemum", "willow", "crossette", "ring", "heart")


def frame(kind, tick):
    rng = random.Random(418)
    img = Image.new("L", (N*2, N*2))
    pen = ImageDraw.Draw(img)

    def flare(x, y, level, r=2):
        x, y = round(N+x*2), round(N+y*2)
        pen.ellipse((x-r, y-r, x+r, y+r), level)

    def trail(fn, level, steps=32):
        for k in range(steps):
            t = (k+1)/steps
            flare(*fn(t), int(level*t**.75), 1 if k < steps-4 else 2)
        flare(*fn(1), 255, 3)

    for i in range(90):
        a = i * 2.39996323
        c, s = math.cos(a), math.sin(a)
        r = 57*math.sqrt(1-(i/90)**2)
        light = round(208+47*math.cos(math.tau*tick/8+i))
        if kind == "peony":
            trail(lambda t: (r*c*(.81+.19*t), r*s*(.81+.19*t)), light, 7)
        elif kind == "chrysanthemum":
            trail(lambda t: (r*c*t, r*s*t+4*t*t), light)
        elif kind == "willow" and i < 50:
            x, y = 55*c, 18*s-34
            fall = rng.uniform(40, 70)
            trail(lambda t: (x*math.sin(1.45*t), y*math.sin(2.4*t)+fall*t*t), light, 56)
        elif kind == "crossette" and i < 10:
            b = i*math.tau/10
            x, y = 41*math.cos(b), 41*math.sin(b)
            trail(lambda t: (x*t, y*t), light)
            for k in range(4):
                d = k*math.pi/2+b+.6
                trail(lambda t: (x+t*16*math.cos(d), y+t*16*math.sin(d)), light, 12)
        elif kind in ("ring", "heart"):
            b = i*math.tau/90
            u, v = math.sin(b), math.cos(b)
            if kind == "heart":
                x = 56*u**3
                y = 3.35*(2-13*v+5*math.cos(2*b)+2*math.cos(3*b)+math.cos(4*b))
            else:
                x, y = 55*u, 55*v
            flare(x, y, light, 4)
            flare(x*.9, y*.9, light-40)
            flare(x+rng.uniform(-6, 6), y+rng.uniform(-6, 6), light-65)
        elif kind == "comet":
            x = rng.gauss(0, 3)
            y = rng.uniform(-25, 16)
            trail(lambda t: (x*(1.3-t), y-(y+48)*t), light)
        elif kind == "flash" and i < 14:
            trail(lambda t: (c*t*t*51, s*t*t*51), light)
    if kind == "flash":
        flare(0, 0, 255, 25)
    # The atlas clock is global. Only the sparkle cycles, the driver controls the envelope.
    mask = img.resize((N, N), Image.Resampling.LANCZOS)
    alpha = sum(np.asarray(mask.filter(ImageFilter.GaussianBlur(radius)), float)*gain
                for radius, gain in [(0, 1.1), (1.3, .84), (4, .58)])
    result = Image.new("RGBA", (N, N), "white")
    result.putalpha(Image.fromarray(np.minimum(255, alpha).astype("uint8")))
    return result


def generate(kind):
    key = "burst_" + kind
    strip = Image.new("RGBA", (N, 8*N))
    for tick in range(8):
        strip.paste(frame(kind, tick), (0, tick*N))
    tex = ASSETS / "textures/item/fx" / (key+".png")
    strip.save(tex)
    Path(str(tex)+".mcmeta").write_text('{"animation":{"frametime":2,"interpolate":true}}\n')
    ref = "nibiru:item/fx/"+key
    faces = {side: {"uv": uv, "texture": "#glow", "tintindex": 0}
             for side, uv in (("north", [16, 0, 0, 16]), ("south", [0, 0, 16, 16]))}
    model = {"textures": {"particle": ref, "glow": ref},
             "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "faces": faces}]}
    item = {"model": {"type": "minecraft:model", "model": ref,
                      "tints": [{"type": "minecraft:dye", "default": -1}]}}
    for folder, data in [("models/item", model), ("items", item)]:
        (ASSETS/folder/"fx"/(key+".json")).write_text(json.dumps(data, indent=2)+"\n")
    return strip.crop((0, 0, N, N))


if __name__ == "__main__":
    sheet = Image.new("RGB", (900, 464), "#100e29")
    for idx, (kind, tint) in enumerate(zip(SHELLS, ["#ff72c6", "#61e3ff", "#ffcb55", "#be97ff", "#67f6ed", "#ff65a8"])):
        sprite = generate(kind).resize((210, 210))
        x, y = (idx%3)*300, (idx//3)*232
        sheet.paste(tint, (x+45, y, x+255, y+210), sprite.getchannel("A"))
        ImageDraw.Draw(sheet).text((x+150, y+212), kind.upper(), "#ffeaba", anchor="mm", font_size=16)
    sheet.save(ROOT/"docs/img/fx/bursts.png")
    for kind in ("flash", "comet"):
        generate(kind)
