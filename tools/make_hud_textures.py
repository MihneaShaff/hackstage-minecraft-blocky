"""Generates the points HUD assets (docs/POINTS.md): the coin glyph and the transparent WHITE boss bar sprites.
Run: python tools/make_hud_textures.py  (from the repo root)."""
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

font = {"providers": [
    {"type": "space", "advances": {chr(0xE000 + i): 1 << i for i in range(10)}},
    {"type": "bitmap", "file": "nibiru:font/hud/coin.png", "ascent": 8, "height": 9, "chars": ["\ue020"]},
]}
os.makedirs(os.path.join(ROOT, "nibiru", "font"), exist_ok=True)
with open(os.path.join(ROOT, "nibiru", "font", "hud.json"), "w", encoding="utf-8") as f:
    json.dump(font, f, indent=2, ensure_ascii=True)
    f.write("\n")

# WHITE boss bar = the points HUD only (other bars of the project are PINK): make its bar invisible.
bars = os.path.join(ROOT, "minecraft", "textures", "gui", "sprites", "boss_bar")
os.makedirs(bars, exist_ok=True)
for name in ("white_background.png", "white_progress.png"):
    Image.new("RGBA", (182, 5), (0, 0, 0, 0)).save(os.path.join(bars, name))
print("HUD assets written")