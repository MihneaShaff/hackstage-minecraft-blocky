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
        frame.cube((x, y, z), (x+w, y+h, z+d), surface, uv='fit', light=light)
    assert not model.save(HERE / (name + '.bbmodel'))


if __name__ == '__main__':
    for key, geometry in json.loads((HERE / 'parts.json').read_text()).items():
        build(key, geometry)

