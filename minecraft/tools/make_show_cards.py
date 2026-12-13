#!/usr/bin/env python3
"""Menu pictures (48 x 48, hard pixels) for "your show": three instruments and the act behind every song.

Usage: python3 tools/make_show_cards.py      needs Pillow. Writes plugins/nibiru-ui/art/cards/{show-*,act-*}.png
"""
import pathlib

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "plugins/nibiru-ui/art/cards"
PROPS = ROOT / "resourcepack/assets/nibiru/textures/item/prop"
ACTS = ROOT / "plugins/nibiru-events/plugin/src/main/resources/screens/acts"

INK, NIGHT, VIOLET, PINK, CYAN, GOLD = "#120a1f", "#211637", "#3a2463", "#ff5fb0", "#43e0ff", "#ffd05a"


def stage():
    """A dark stage with two beams, drawn on a 16 x 16 grid like the props."""
    card = Image.new("RGB", (16, 16), NIGHT)
    px = card.load()
    for y in range(16):
        for x in range(16):
            if abs(x - 2 - y * 0.45) < 1.6:
                px[x, y] = tuple(bytes.fromhex(VIOLET[1:]))
            if abs(x - 13 + y * 0.45) < 1.6:
                px[x, y] = tuple(bytes.fromhex("2b4470"))
    card.paste(INK, (0, 14, 16, 16))
    for x in range(1, 16, 3):
        card.paste(GOLD, (x, 14, x + 1, 15))
    return card


def deck():
    card = stage()
    card.paste("#0c0714", (1, 8, 15, 14))
    card.paste("#4b3a73", (1, 8, 15, 9))
    for x, light in ((2, PINK), (9, CYAN)):
        card.paste("#f5f1ea", (x, 9, x + 5, 13))
        card.paste(INK, (x + 1, 9, x + 4, 13))
        card.paste(INK, (x, 10, x + 5, 12))
        card.paste(light, (x + 2, 10, x + 3, 12))
    card.paste(GOLD, (7, 10, 9, 11))
    return card


def big(card):
    return card.resize((48, 48), Image.NEAREST)


OUT.mkdir(parents=True, exist_ok=True)
for name in ("guitar", "mic"):
    prop = Image.open(PROPS / f"{name}.png").convert("RGBA")
    card = stage()
    card.paste(prop, (0, -1), prop)
    big(card).save(OUT / f"show-{name}.png")
big(deck()).save(OUT / "show-deck.png")
for file in sorted(ACTS.glob("*.png")):
    if file.stem != "gazda":
        Image.open(file).convert("RGB").crop((140, 8, 284, 152)).resize((48, 48), Image.NEAREST).save(OUT / f"act-{file.stem}.png")
