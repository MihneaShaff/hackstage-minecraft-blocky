"""Build the changeover kit with bbkit. Dimensions in sixteenths."""
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / 'tools'))
from bbkit import Model


def build(name, parts):
    model = Model(name)
    frame = model.bone('frame')
    model.animation('idle', 2).move(frame, {0: (0, 0, 0), 2: (0, 0, 0)})
    for x, y, z, w, h, d, rgb, *options in parts:
        light, angle = (options + [0, 0])[:2]
        material = model.paint(rgb, 'neon' if light else 'metal', '#' + rgb)
        frame.cube((x+.1, y+.1, z+.1), (x+w-.1, y+h-.1, z+d-.1),
                   material, rotation=(angle, 0, 0), uv='fit', light=light)
    errors = model.save(HERE / (name + '.bbmodel'), repaint=True)
    if errors:
        raise ValueError(errors)


if __name__ == '__main__':
    for key, geometry in json.loads((HERE / 'wings.json').read_text()).items():
        build(key, geometry)
