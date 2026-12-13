"""Rebuild the one-bone backstage kit from 1/16-block parts and pixel prints."""
import json
import sys
from pathlib import Path
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / 'tools'))
from bbkit import Model


def build(name, parts):
    model = Model(name)
    frame = model.bone('frame')
    for x, y, z, w, h, d, rgb, light, printed in parts:
        surface = model.paint(rgb, 'neon' if light else 'metal', rgb)
        if printed:
            with Image.open(HERE / (name + '.png')) as image:
                assert image.size == (w, h)
                model.material('print', image)
            surface = {'north': 'print', 'south': 'print', '*': surface}
        # Match the shipped clearances on the fruit and flight case bodies.
        inset = .1 if rgb == '#e74155' or (name == 'bs_cases' and w == 22) else 0
        frame.cube((x, y+inset, z), (x+w, y+h-inset, z+d), surface,
                   uv='fit' if printed else 'tile', light=light)
    if model.save(HERE / (name + '.bbmodel'), repaint=True):
        raise ValueError(name)


if __name__ == '__main__':
    for key, geometry in json.loads((HERE / 'parts.json').read_text()).items():
        if len(sys.argv) == 1 or key in sys.argv[1:]:
            build(key, geometry)

