"""Generates the top-left HUD assets (docs/HUD.md): coin, NEBUNIRU wordmark, separator, online dot, the plate pieces,
the meter pieces of the boss bar lines, the space glyphs of the nibiru:hud font and the transparent WHITE boss bar sprites.
Run: python tools/make_hud_textures.py  (from the repo root). Prints the advances PointsHud.java must use."""
import json, os, sys
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "resourcepack", "assets")

# Coin, 9x9. Hue-shifted gold ramp (docs/TEXTURE-STYLE.md): dark amber-red -> gold -> warm cream highlight.
RAMP = {"o": (110, 52, 28), "d": (178, 98, 24), "m": (232, 160, 34), "l": (255, 208, 90), "h": (255, 244, 196)}
COIN = [
    "..oooo...",
    ".odmmmdo.",
    "odmlhlmdo",
    "omlhhhldo",
    "omhhlhhdo",
    "omlhhhldo",
    "odmlllmdo",
    ".oddddoo.",
    "..oooo...",
]
img = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
for y, row in enumerate(COIN):
    for x, c in enumerate(row):
        if c in RAMP:
            img.putpixel((x, y), RAMP[c] + (255,))
out = os.path.join(ROOT, "nibiru", "textures", "font", "hud")
os.makedirs(out, exist_ok=True)
img.save(os.path.join(out, "coin.png"))

def paint(rows, colors):
    im = Image.new("RGBA", (max(len(r) for r in rows), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c in colors:
                im.putpixel((x, y), colors[c])
    return im

# NEBUNIRU wordmark: 7 px capitals (the height of the game's own capitals), 2 px stems, white with the resort pink in
# the bottom rows and a 1 px purple shadow down-right, like the game's text shadow.
LETTERS = {
    "N": ["##..##", "###.##", "######", "##.###", "##..##", "##..##", "##..##"],
    "E": ["#####", "##...", "##...", "####.", "##...", "##...", "#####"],
    "B": ["####.", "##.##", "##.##", "####.", "##.##", "##.##", "####."],
    "U": ["##.##", "##.##", "##.##", "##.##", "##.##", "##.##", ".###."],
    "I": ["##", "##", "##", "##", "##", "##", "##"],
    "R": ["####.", "##.##", "##.##", "####.", "##.#.", "##.##", "##.##"],
}
word = [""] * 7
for i, ch in enumerate("NEBUNIRU"):
    for y in range(7):
        word[y] += ("." if i else "") + LETTERS[ch][y]
w = len(word[0])
logo = Image.new("RGBA", (w + 1, 8), (0, 0, 0, 0))
SHADOW, WHITE, PINK_LIGHT, PINK = (169, 48, 159, 255), (255, 255, 255, 255), (255, 214, 236, 255), (255, 143, 200, 255)
for y in range(7):
    for x in range(w):
        if word[y][x] == "#":
            logo.putpixel((x + 1, y + 1), SHADOW)
for y in range(7):
    for x in range(w):
        if word[y][x] == "#":
            logo.putpixel((x, y), WHITE if y < 4 else PINK_LIGHT if y == 4 else PINK)
logo.save(os.path.join(out, "logo.png"))

# Separator: 1 px, faint white.
paint(["s"] * 9, {"s": (255, 255, 255, 80)}).save(os.path.join(out, "bar.png"))
# Online dot: green, 5x5, light from the top left. Two empty rows below: the game refuses an ascent above the height,
# and the dot must sit 6 px above the baseline to be level with the text.
paint([".ggg.", "glhmg", "gmmmd", "gmmdd", ".ddd.", ".....", "....."],
      {"g": (63, 122, 18, 255), "d": (47, 96, 14, 255), "m": (94, 168, 24, 255), "l": (200, 245, 154, 255),
       "h": (123, 209, 58, 255)}).save(os.path.join(out, "dot.png"))

# Plate behind the panel, 13 rows: dark see-through fill, a pink line at the bottom, rounded corners. Built from a left
# end, middle pieces 2^k px wide (k = 0..7) and a right end, so the server can make it exactly as wide as the text.
FILL, LINE = (26, 16, 38, 150), (255, 95, 176, 220)
def plate(wide, left=False, right=False):
    im = Image.new("RGBA", (wide, 13), (0, 0, 0, 0))
    for x in range(wide):
        edge = (left and x == 0) or (right and x == wide - 1)
        for y in range(13):
            if edge and y in (0, 12):
                continue
            im.putpixel((x, y), LINE if y == 12 else FILL)
    return im
plate(2, left=True).save(os.path.join(out, "plate_left.png"))
plate(2, right=True).save(os.path.join(out, "plate_right.png"))
for k in range(8):
    plate(1 << k).save(os.path.join(out, f"plate_{1 << k}.png"))

# Meter of the boss bar lines (docs/HUD.md), 3 px tall level with the middle of the capitals: pink fill with a light
# top row, a dim track for the rest. Pieces 2^k px wide (k = 0..5), two empty rows below (ascent 5 <= height 5).
ON_TOP, ON, OFF = (255, 159, 208, 255), (255, 95, 176, 255), (255, 255, 255, 70)
def meter(wide, on):
    im = Image.new("RGBA", (wide, 5), (0, 0, 0, 0))
    for x in range(wide):
        for y in range(3):
            im.putpixel((x, y), (ON_TOP if y == 0 else ON) if on else OFF)
    return im
for k in range(6):
    meter(1 << k, True).save(os.path.join(out, f"meter_on_{1 << k}.png"))
    meter(1 << k, False).save(os.path.join(out, f"meter_off_{1 << k}.png"))

advances = {chr(0xE000 + i): 1 << i for i in range(10)}
advances.update({chr(0xE010 + i): -(1 << i) for i in range(10)})
def bitmap(name, ascent, height, char):
    return {"type": "bitmap", "file": f"nibiru:font/hud/{name}.png", "ascent": ascent, "height": height, "chars": [char]}
font = {"providers": [
    {"type": "space", "advances": advances},
    bitmap("coin", 8, 9, "\ue020"),
    bitmap("logo", 7, 8, "\ue030"),
    bitmap("bar", 8, 9, "\ue031"),
    bitmap("dot", 6, 7, "\ue032"),
    bitmap("plate_left", 10, 13, "\ue040"),
    bitmap("plate_right", 10, 13, "\ue041"),
] + [bitmap(f"plate_{1 << k}", 10, 13, chr(0xE042 + k)) for k in range(8)]
  + [bitmap(f"meter_on_{1 << k}", 5, 5, chr(0xE050 + k)) for k in range(6)]
  + [bitmap(f"meter_off_{1 << k}", 5, 5, chr(0xE058 + k)) for k in range(6)]}
os.makedirs(os.path.join(ROOT, "nibiru", "font"), exist_ok=True)
with open(os.path.join(ROOT, "nibiru", "font", "hud.json"), "w", encoding="utf-8") as f:
    json.dump(font, f, indent=2, ensure_ascii=True)
    f.write("\n")
print(f"PointsHud advances: LOGO_W={logo.width + 1} BAR_W=2 DOT_W=6 COIN_W=10 CAP_W=3")

# WHITE boss bar = the points HUD only (other bars of the project are PINK): make its bar invisible.
bars = os.path.join(ROOT, "minecraft", "textures", "gui", "sprites", "boss_bar")
os.makedirs(bars, exist_ok=True)
for name in ("white_background.png", "white_progress.png"):
    Image.new("RGBA", (182, 5), (0, 0, 0, 0)).save(os.path.join(bars, name))
print("HUD assets written")