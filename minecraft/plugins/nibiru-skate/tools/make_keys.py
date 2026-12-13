"""Draws the key pictures of the skate controls panel and the push item, in the game's own pixel style.
Run from the repo root: python3 minecraft/plugins/nibiru-skate/tools/make_keys.py (needs Pillow)."""
import json, os
from PIL import Image

ROOT = "minecraft/resourcepack/assets/nibiru"
INK, FACE, LIGHT, SIDE, EDGE = (60, 60, 60), (198, 198, 198), (236, 236, 236), (122, 122, 122), (30, 30, 30)
GOLD, GOLD_DARK = (245, 176, 20), (178, 112, 8)

LETTERS = {
    "w": ["X...X", "X...X", "X.X.X", "X.X.X", ".X.X."],
    "a": [".XXX.", "X...X", "XXXXX", "X...X", "X...X"],
    "d": ["XXXX.", "X...X", "X...X", "X...X", "XXXX."],
    "s": [".XXXX", "X....", ".XXX.", "....X", "XXXX."],
}
SYMBOLS = {  # drawn on wide keys
    "space": ["X...........X", "X...........X", "XXXXXXXXXXXXX"],
    "shift": ["...X...", "..X.X..", ".X...X.", "XX...XX", ".X...X.", ".XXXXX."],
}


def cap(width, mark, top):
    """A key cap 9 pixels tall: dark edge, light face with a highlight, a darker front side."""
    img = Image.new("RGBA", (width, 9), (0, 0, 0, 0))
    px = img.load()
    for x in range(1, width - 1):
        px[x, 0] = px[x, 8] = EDGE + (255,)
    for y in range(1, 8):
        px[0, y] = px[width - 1, y] = EDGE + (255,)
        for x in range(1, width - 1):
            px[x, y] = (SIDE if y == 7 else LIGHT if y == 1 else FACE) + (255,)
    left = (width - len(mark[0])) // 2
    for r, row in enumerate(mark):
        for c, ch in enumerate(row):
            if ch == "X":
                px[left + c, top + r] = INK + (255,)
    return img


def mouse(scale_rows):
    rows = scale_rows
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    colours = {"o": EDGE, "L": GOLD, "R": GOLD, "g": GOLD_DARK, "B": FACE, "h": LIGHT, "s": SIDE}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in colours:
                img.putpixel((x, y), colours[ch] + (255,))
    return img


SMALL_MOUSE = ["..ooooo..", ".oLLoRRo.", ".oggoggo.", ".ooooooo.", ".ohBBBBo.", ".oBBBBBo.", ".oBBBBso.", "..oBBso..", "...ooo..."]
ITEM_MOUSE = [
    "................",
    ".....oooooo.....",
    "....oLLLoRRRo...",
    "...oLLLLoRRRRo..",
    "...oLLLLoRRRRo..",
    "...ogggLoRggRo..",
    "...ooooooooooo..",
    "...ohhBBBBBBBo..",
    "...ohBBBBBBBBo..",
    "...oBBBBBBBBBo..",
    "...oBBBBBBBBso..",
    "...oBBBBBBBBso..",
    "....oBBBBBBso...",
    ".....oBBBBso....",
    "......oooo......",
    "................",
]

os.makedirs(f"{ROOT}/textures/font/skate", exist_ok=True)
glyphs = {}
for name, mark in LETTERS.items():
    cap(9, mark, 2).save(f"{ROOT}/textures/font/skate/{name}.png"); glyphs[name] = None
cap(17, SYMBOLS["space"], 3).save(f"{ROOT}/textures/font/skate/space.png")
cap(11, SYMBOLS["shift"], 1).save(f"{ROOT}/textures/font/skate/shift.png")
mouse(SMALL_MOUSE).save(f"{ROOT}/textures/font/skate/mouse.png")
chars = {"w": "", "a": "", "d": "", "s": "", "space": "", "shift": "", "mouse": ""}
font = {"providers": [{"type": "bitmap", "file": f"nibiru:font/skate/{n}.png", "ascent": 7, "height": 9, "chars": [c]} for n, c in chars.items()]}
os.makedirs(f"{ROOT}/font", exist_ok=True)
json.dump(font, open(f"{ROOT}/font/skate_keys.json", "w"), indent=2)

mouse(ITEM_MOUSE).save(f"{ROOT}/textures/item/skate/push.png")
json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "nibiru:item/skate/push"}},
          open(f"{ROOT}/models/item/skate/push.json", "w"), indent=2)
# Seen only in the hotbar and inventory: in the hand and on the body there is nothing, the board is under the feet.
json.dump({"model": {"type": "minecraft:select", "property": "minecraft:display_context",
                     "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": "nibiru:item/skate/push"}}],
                     "fallback": {"type": "minecraft:empty"}}},
          open(f"{ROOT}/items/skate/push.json", "w"), indent=2)
print("ok")
