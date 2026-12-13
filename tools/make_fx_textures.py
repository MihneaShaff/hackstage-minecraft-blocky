"""Rebuild Nibiru stage sprites, tintable models and preview sheets with Pillow."""
import json
from math import cos, sin, tau
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "resourcepack/assets/nibiru"
PREVIEW = ROOT / "docs/img/fx"
PREVIEW.mkdir(parents=True, exist_ok=True)
FRAMES = {}
# Near-neutral dye bases. Cool lilac shade, steel midtone and warm ivory rim.
PEARL = ["#79699f", "#a9acd2", "#dce6fa", "#fff9e8", "#fffdf6"]
BRAND = ["#ff8a3d", "#43e0ff", "#61fc86", "#8a3ffc", "#ff5fb0", "#fff9e8"]


def blank():
    return Image.new("RGBA", (16, 16))


def flame(phase):
    # A forked silhouette with two side licks and a rising channel in the middle.
    rows = [
        "........11......",
        ".......122......",
        ".......1221.....",
        "......12221.....",
        "...11.12231.....",
        "...12.123321.11.",
        "...121233321.11.",
        "...122334321121.",
        "..1223344322221.",
        "..1233344333221.",
        "..123344443321..",
        "..123444443321..",
        "..12344444321...",
        "...1234443321...",
        "....12333321....",
        ".....122221.....",
    ]
    ramp = ["#7366a6", "#a299cf", "#d4d8ff", "#fff4d8", "#ffffff"]
    im = blank()
    for y, row in enumerate(rows):
        wave = sin(phase + y * 0.53)
        offset = round(wave * (15 - y) / 8)
        for x, pixel in enumerate(row):
            if pixel == ".":
                continue
            xx = max(0, min(15, x + offset))
            tone = int(pixel)
            if tone == 1 and (y >= 12 or x >= 10):
                tone = 0
            elif tone == 3 and wave > 0.45 and 5 <= x <= 9:
                tone = 4
            im.putpixel((xx, y), tuple(bytes.fromhex(ramp[tone][1:])) + (255,))
    return im


def cloud(phase, kind):
    ramp = ["#8881a9", "#a8b2d8", "#dceaff", "#fff9ed"]
    opacity = {"smoke": [42, 84, 121, 145], "co2": [114, 198, 235, 255], "mist": [26, 40, 56, 68]}[kind]
    colors = [bytes.fromhex(c[1:]) + bytes([a]) for c, a in zip(ramp, opacity)]
    im = blank()
    draw = ImageDraw.Draw(im)
    for i, (x, y, r) in enumerate([(10, 10, 4), (4, 10, 4), (11, 7, 3), (6, 6, 4), (7, 10, 3)]):
        x += round(sin(phase + 1.7 * i))
        y += round(cos(phase + 2 * i))
        for dx, dy, size, tone in [(0, 0, r, 0), (0, -1, r-1, 1), (-1, -1, r-2, 2)]:
            draw.ellipse((x+dx-size, y+dy-size, x+dx+size, y+dy+size), tuple(colors[tone]))
        draw.line((x-2, y-r+1, x, y-r+1), tuple(colors[3]))
    return im


def streamer(phase):
    im = blank()
    draw = ImageDraw.Draw(im)
    for y in range(16):
        turn = y * 0.62 + phase
        x = round(6 + 3 * sin(turn))
        front = cos(turn) > 0
        draw.line((x, y, x + 3, y), PEARL[3 if front else 1])
        draw.line((x, y, x + 1, y), PEARL[4 if front else 2])
    return im


def confetti():
    im = blank()
    d = ImageDraw.Draw(im)
    d.polygon([(4, 5), (10, 4), (12, 10), (6, 12)], PEARL[0])
    d.polygon([(4, 5), (10, 4), (10, 7), (5, 9)], PEARL[3])
    d.polygon([(5, 9), (10, 7), (11, 10), (6, 11)], PEARL[2])
    d.line((4, 5, 10, 4), PEARL[4])
    return im


def water(frame):
    im = blank()
    d = ImageDraw.Draw(im)
    for x1, x2, color in [(1, 14, "#5463cc55"), (2, 12, "#409de999"), (4, 8, "#43e0ffbb")]:
        d.rectangle((x1, 0, x2, 15), color)
    for x, y, h in [(3, 5, 6), (6, 13, 3), (10, 9, 4), (12, 0, 2)]:
        for i in range(h):
            yy = (y + i - frame * 2) % 16
            d.line((x, yy, x + 1, yy), "#fffcead9" if x < 6 else "#b1f5ff99")
    return im


def light(kind):
    im = blank()
    d = ImageDraw.Draw(im)
    if kind == "glow":
        for box, color in [((0, 1, 15, 15), "#9382d130"), ((2, 2, 13, 13), "#b6c8ee72"),
                           ((3, 3, 11, 11), "#f6f7ffc8"), ((5, 5, 10, 10), "#fffbedff")]:
            d.ellipse(box, color)
        d.line((2, 7, 13, 7), "#fffbefff")
        return im
    if kind == "beam":
        for y1, y2, c in [(0, 15, "#bab9eeef"), (1, 12, "#dde7faff"), (3, 6, "#fffceeff")]:
            d.rectangle((0, y1, 15, y2), c)
        return im
    # Native 8 x 16 UV on each 8-unit longitudinal half-plane.
    for x in range(8):
        half = 8 if kind == "beam_glow" else x + 1
        for y in range(8 - half, 8 + half):
            v = abs(y - 7.5) / half
            if kind == "gobo" and (0.24 < v < 0.49 or 0.68 < v < 0.82):
                continue
            tone = 0 if v > 0.78 else 1 if v > 0.5 else 2 if v > 0.24 else 3
            if kind != "beam_glow" and x > 4:
                tone = max(0, tone - 1)
            im.putpixel((x, y), tuple(bytes.fromhex(PEARL[tone][1:])) + ([28, 44, 64, 98][tone],))
    return im


def planes(name):
    if name == "water":
        axes = [([0, 0, 8], [16, 16, 8], "north", "south"),
                ([8, 0, 0], [8, 16, 16], "east", "west")]
    else:
        axes = [([8, 0, 8], [8, 16, 16], "east", "west"),
                ([0, 8, 8], [16, 8, 16], "up", "down")]
    elements = []
    for low, high, a, b in axes:
        for angle in ([0] if name == "water" else [0, 45]):
            w = 16 if name == "water" else 8
            faces = {}
            for side in [a, b]:
                uv = [w, 0, 0, 16] if side in ("east", "down") else [0, 0, w, 16]
                face = {"texture": "#fx", "tintindex": 0, "uv": uv}
                if side in ("up", "down"):
                    face["rotation"] = 90
                faces[side] = face
            element = {"from": low, "to": high, "shade": False, "faces": faces}
            if angle:
                element["rotation"] = {"angle": angle, "axis": "z", "origin": [8, 8, 8]}
            elements.append(element)
    path = "nibiru:item/fx/" + name
    return {"textures": {"fx": path, "particle": path}, "elements": elements}


def save_json(path, content):
    path.write_text(json.dumps(content, indent=2) + "\n", encoding="utf-8", newline="\n")


def export(name, frames, speed=2):
    FRAMES[name] = frames
    strip = Image.new("RGBA", (16, len(frames) * 16))
    for i, frame in enumerate(frames):
        strip.paste(frame, (0, 16 * i))
    texture = PACK / f"textures/item/fx/{name}.png"
    strip.save(texture)
    if len(frames) > 1:
        save_json(texture.with_suffix(".png.mcmeta"), {"animation": {"frametime": speed}})
    path = "nibiru:item/fx/" + name
    if name == "beam":
        # The core is a solid half cube, with an eight-unit longitudinal axis.
        faces = {}
        for side in ("east", "west", "up", "down", "south"):
            uv = [0, 0, 16, 16] if side == "south" else [0, 0, 8, 16]
            faces[side] = {"texture": "#beam", "tintindex": 0, "uv": uv}
            if side in ("up", "down"):
                faces[side]["rotation"] = 90
        model = {"textures": {"beam": path, "particle": path}, "elements": [
            {"from": [0, 0, 8], "to": [16, 16, 16], "shade": False, "faces": faces}]}
    else:
        model = planes(name) if name in ("beam_glow", "gobo", "light_cone", "water") else {
            "parent": "minecraft:item/generated", "textures": {"layer0": path}}
    save_json(PACK / f"models/item/fx/{name}.json", model)
    save_json(PACK / f"items/fx/{name}.json", {"model": {
        "type": "minecraft:model", "model": path, "tints": [{"type": "minecraft:dye", "default": -1}]}})


def sheet(file, rows, columns):
    image = Image.new("RGBA", (40 + 112 * columns, 72 + 140 * len(rows)), "#100f20")
    draw = ImageDraw.Draw(image)
    draw.text((24, 21), "NEBUNIRU   /   " + file.upper(), "#ff5fb0", font=ImageFont.load_default(20))
    for row, (title, names, tints) in enumerate(rows):
        y = 60 + row * 140
        draw.text((24, y), title, "#eef4ff", font=ImageFont.load_default(16))
        for i in range(columns):
            bank = FRAMES[names[i % len(names)]]
            sprite = bank[i % len(bank)]
            if tints:
                sprite = ImageChops.multiply(sprite, Image.new("RGBA", sprite.size, tints[i % len(tints)]))
            x = 20 + i * 112
            draw.rectangle((x, y + 26, x + 103, y + 129), "#8b8b8b" if i % 2 else "#24233b")
            image.alpha_composite(sprite.resize((96, 96), Image.Resampling.NEAREST), (x + 4, y + 30))
    image.convert("RGB").save(PREVIEW / (file + ".png"))


def main():
    phases = [tau * i / 8 for i in range(8)]
    export("flame", [flame(p) for p in phases], 1)
    for name in ("smoke", "co2", "mist"):
        export(name, [cloud(p, name) for p in phases], 2 if name == "co2" else 4)
    export("confetti", [confetti()])
    export("streamer", [streamer(p) for p in phases])
    export("water", [water(i) for i in range(8)], 1)
    for name in ("beam", "beam_glow", "light_cone", "gobo", "glow"):
        export(name, [light(name)])
    sheet("flipbooks", [(name.upper(), [name], None) for name in ("flame", "co2", "smoke", "mist", "water")], 8)
    sheet("tints", [(name.upper(), [name], BRAND) for name in ("flame", "confetti", "streamer", "glow")], 6)
    sheet("optics", [(name.upper(), [name], BRAND) for name in ("beam", "beam_glow", "light_cone", "gobo")], 6)


if __name__ == "__main__":
    main()
