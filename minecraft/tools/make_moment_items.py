#!/usr/bin/env python3
"""Props that fall on the crowd in sponsored moments: nibiru:prop/bubble, prop/coin, prop/parcel (16 px, vanilla style).
Plain shapes without a brand, so any sponsor can use them. Usage: python3 tools/make_moment_items.py"""
import json
import pathlib

from PIL import Image

A = pathlib.Path(__file__).resolve().parent.parent / "resourcepack/assets/nibiru"
BUBBLE = """
................
.....oooooo.....
...oo......oo...
..o..hh......o..
..o.hh.......o..
.o..h.........o.
.o............o.
.o............o.
.o............o.
.o..........b.o.
.o..........b.o.
..o........bb.o.
..o......bbb.o..
...oo......oo...
.....oooooo.....
................"""
COIN = """
................
.....dddddd.....
...ddyyyyyydd...
..dyhhhhhhyyod..
..dyhyyyyyyood..
.dyhyyodddyyood.
.dyhyodyyyyyood.
.dyhyodyyyyyood.
.dyhyodyyyyyood.
.dyhyodyyyyyood.
.dyhyyodddyyood.
..dyyyyyyyyood..
..dyyyyyyyoood..
...ddoooooodd...
.....dddddd.....
................"""
PALETTES = {"bubble": {"o": (126, 226, 220, 255), "h": (255, 255, 255, 255), "b": (178, 138, 255, 255)},
            "coin": {"d": (122, 74, 16, 255), "y": (247, 196, 60, 255), "h": (255, 238, 150, 255), "o": (214, 142, 30, 255)}}


def save(name, rows, palette):
    im = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows.strip("\n").split("\n")):
        for x, c in enumerate(row):
            if c != ".":
                im.putpixel((x, y), palette[c])
    im.save(A / f"textures/item/prop/{name}.png")


def put(kind, name, data):
    (A / kind / f"{name}.json").write_text(json.dumps(data, indent=2) + "\n")


def main():
    for name, rows in (("bubble", BUBBLE), ("coin", COIN)):
        save(name, rows, PALETTES[name])
        put("models/item/prop", name, {"parent": "minecraft:item/generated", "textures": {"layer0": f"nibiru:item/prop/{name}"}})
    # Cardboard: top lighter than the sides, a strip of tape over the middle, a darker edge below.
    side, top = Image.new("RGBA", (16, 16)), Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            grain = (x * 7 + y * 13) % 5 == 0
            side.putpixel((x, y), (150, 105, 62, 255) if y > 13 or x in (0, 15) else (176, 126, 78, 255) if grain else (186, 136, 86, 255))
            top.putpixel((x, y), (168, 120, 74, 255) if x in (0, 15) or y in (0, 15) else (203, 154, 103, 255) if grain else (212, 164, 112, 255))
            if 6 <= x <= 9:
                top.putpixel((x, y), (236, 214, 170, 255) if x < 9 else (214, 188, 140, 255))
                if y < 6:
                    side.putpixel((x, y), (222, 198, 152, 255))
    side.save(A / "textures/item/prop/parcel_side.png")
    top.save(A / "textures/item/prop/parcel_top.png")
    put("models/item/prop", "parcel", {
        "parent": "minecraft:block/block",
        "textures": {"side": "nibiru:item/prop/parcel_side", "top": "nibiru:item/prop/parcel_top", "particle": "nibiru:item/prop/parcel_side"},
        "elements": [{"from": [2, 2, 2], "to": [14, 12, 14], "faces": {
            **{f: {"texture": "#side", "uv": [2, 3, 14, 13]} for f in ("north", "south", "east", "west")},
            "up": {"texture": "#top", "uv": [2, 2, 14, 14]}, "down": {"texture": "#top", "uv": [2, 2, 14, 14]}}}]})
    for name in ("bubble", "coin", "parcel"):
        put("items/prop", name, {"model": {"type": "minecraft:model", "model": f"nibiru:item/prop/{name}"}})


if __name__ == "__main__":
    main()
