"""Menu cards of the helmet and the pads: 24x24 sprites, drawn twice as big (48x48, hard pixels). Boards have theirs from models/skate/art.py."""
from pathlib import Path
from PIL import Image

INK = {"o": "#1b0d33", "k": "#2a1548", "K": "#46306b", "m": "#22a7c4", "M": "#43e0ff", "L": "#b4f3ff", "p": "#ff5fb0", "P": "#ffa3d1",
       "g": "#c98509", "G": "#f5b014", "Y": "#ffdf7a"}
HELMET = """
........................
........................
........................
.......oooooooooo.......
.....ooLLMppppMMMoo.....
....oLLMMMPPppMMMMmo....
...oLMMMMMPPppMMMMMmo...
...oLMMoMMPPppMMoMMmo...
..oLMMMoMMPPppMMoMMMmo..
..oLMMMoMMPPppMMoMMMmo..
..oMMMMoMMPPppMMoMMMmo..
..oMMMMMMMPPppMMMMMmmo..
..oMMMMMMMPPppMMMMMmmo..
..ommmmmmmppppmmmmmmmo..
..oGGGGGGGGGGGGGGGGGgo..
..oKKKKooooooooooKKKKo..
..oKKKo..........oKKko..
..oKKKo..........oKKko..
...oKko..........oKko...
...oKko..........oKko...
....oko..........oko....
....oGGoo......ooGGo....
......oooo....oooo......
........................
"""
PADS = """
........................
........................
..ooooooo......ooooooo..
.oKKKKKKKo....oKKKKKKKo.
.oKkkkkkko....oKkkkkkko.
.oooooooooo..oooooooooo.
.oLLMMMMMmo..oLLMMMMMmo.
oLMMMMMMMMmooLMMMMMMMMmo
oLMMooooMMmooLMMooooMMmo
oMMoYGGgoMmooMMoYGGgoMmo
oMMoGGGgoMmooMMoGGGgoMmo
oMMoGGGgoMmooMMoGGGgoMmo
oMMoggggoMmooMMoggggoMmo
oMMMooooMMmooMMMooooMMmo
oMMMMMMMMmmooMMMMMMMMmmo
.ommmmmmmmo..ommmmmmmmo.
.oooooooooo..oooooooooo.
.oKKKKKKKo....oKKKKKKKo.
.oKkkkkkko....oKkkkkkko.
.oKkkkkkko....oKkkkkkko.
..ooooooo......ooooooo..
........................
........................
........................
"""
out = Path(__file__).resolve().parents[2] / "nibiru-ui/art/cards"
for name, art in (("skate_helmet", HELMET), ("skate_pads", PADS)):
    rows = art.strip("\n").split("\n")
    image = Image.new("RGBA", (24, 24))
    for y, row in enumerate(rows):
        for x, c in enumerate(row[:24]):
            if c != ".":
                image.putpixel((x, y), tuple(bytes.fromhex(INK[c][1:])) + (255,))
    image.resize((48, 48), Image.Resampling.NEAREST).save(out / (name + ".png"))
