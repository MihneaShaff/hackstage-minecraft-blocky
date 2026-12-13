"""Audit exported resort assets. Run from anywhere with Python, NumPy and Pillow.

Counts refer to actual UV footprints, never the atlas gutters. The last column
is for visual review only. Use --all for clean rows and --sheets DIR for proofs.
"""
import argparse
import base64
import io
import json
import math
from collections import Counter, defaultdict
from pathlib import Path
from tempfile import TemporaryDirectory

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / 'resourcepack/assets/nibiru'
AXES = {'north': (0, 1, 2), 'south': (0, 1, 2), 'up': (0, 2, 1),
        'down': (0, 2, 1), 'east': (2, 1, 0), 'west': (2, 1, 0)}
EPS = 1e-5


def pixel_checks(pixels, counts, lit=False):
    """Count each referenced rectangle once per frame. Use bbkit's noise test."""
    # Pack RGBA bytes so neighbour and pure colour comparisons are cheap.
    codes = np.ascontiguousarray(pixels).view('<u4')[..., 0]
    alpha = codes >> 24
    counts['alpha'] += np.count_nonzero((alpha > 0) & (alpha < 255))
    counts['black'] += np.count_nonzero(codes == 0xff000000)
    counts['white'] += np.count_nonzero(codes == 0xffffffff)
    if min(codes.shape) < 6:
        return
    solid = alpha == 255
    tones = len(np.unique(codes[solid]))
    if tones > 32:
        counts['palette'] += 1
    if solid.all() and tones == 1 and not lit:
        counts['flat'] += 1
    if min(codes.shape) >= 8 and solid.all():
        pad = np.pad(codes, 1)
        singles = ((codes != pad[1:-1, :-2]) & (codes != pad[1:-1, 2:]) &
                   (codes != pad[:-2, 1:-1]) & (codes != pad[2:, 1:-1]))
        counts['noise'] += int(singles.mean() > .35)
    # Seven consecutive small, monotonic steps in luminance. Short ramps,
    # painted stripes and regular dither shouldn't trigger this.
    if tones >= 8:
        y = pixels[..., :3].astype(np.int16) @ np.array([3, 6, 1], np.int16)
        for axis in (0, 1):
            delta = np.diff(y, axis=axis)
            visible = np.moveaxis(solid, axis, 0)
            delta[~np.moveaxis(visible[1:] & visible[:-1], 0, axis)] = 0
            if delta.shape[axis] < 7:
                continue
            for sign in (-1, 1):
                small = (sign * delta > 0) & (sign * delta <= 120)
                if np.lib.stride_tricks.sliding_window_view(small, 7, axis).all(-1).any():
                    counts['ramp'] += 1
                    return


def facing_groups(doc):
    """Only compare faces sharing a bone, so moving parts stay independent."""
    groups = {}

    def visit(node):
        for child in node['children']:
            if isinstance(child, dict):
                visit(child)
            else:
                groups[child] = node['uuid']

    for root in doc.get('outliner', []):
        if isinstance(root, dict):
            visit(root)
    return groups


def samples(frame, side, rect, x, y):
    """Sample a patch in model coordinates, following bbkit's face directions."""
    l, t, r, b, (u, v, s, w), lit = rect
    dx, dy = (x-l)/(r-l), (y-t)/(b-t)
    if side in ('north', 'east'):
        dx = 1-dx
    if side != 'up':
        dy = 1-dy
    return frame[(v+dy*(w-v)).astype(int), (u+dx*(s-u)).astype(int)]


def overlaps(planes, frame):
    """Same-facing, unrotated rectangles. Ignore edges and internal joins.

    Compare first-frame texels within the intersection and discard hidden
    or matching samples. Other bones, rotations and animation need review.
    """
    pairs = 0
    for (_, side), depths in planes.items():
        nearer = []
        for depth in sorted(depths, reverse=True):
            faces = depths[depth]
            for i, face in enumerate(faces):
                for other in faces[:i]:
                    left, top = max(face[0], other[0]), max(face[1], other[1])
                    right, bottom = min(face[2], other[2]), min(face[3], other[3])
                    if min(right-left, bottom-top) < 1-EPS or face == other:
                        continue
                    x, y = np.meshgrid(np.arange(left+.5, right, 1), np.arange(top+.5, bottom, 1))
                    a, b = samples(frame, side, face, x, y), samples(frame, side, other, x, y)
                    conflict = (a[..., 3] == 255) & (b[..., 3] == 255)
                    if face[-1] == other[-1]:
                        conflict &= np.any(a != b, axis=-1)
                    for cover in nearer:
                        l, t, r, s = cover[:4]
                        if r <= left or s <= top or l >= right or t >= bottom:
                            continue
                        hit = conflict & (x > l) & (x < r) & (y > t) & (y < s)
                        if hit.any():
                            conflict[hit] &= samples(frame, side, cover, x[hit], y[hit])[:, 3] != 255
                    pairs += int(conflict.any())
            nearer.extend(faces)
    return pairs


def geometry(doc, frames, scale, counts):
    """bbkit saves UVs in atlas units. Vanilla item models use a 0..16 UV grid."""
    groups = facing_groups(doc)
    planes = defaultdict(lambda: defaultdict(list))
    regions = {}
    for e in doc['elements']:
        inset = e.get('inflate', 0)
        low = [v-inset for v in e['from']]
        high = [v+inset for v in e['to']]
        size = [abs(b-a) for a, b in zip(low, high)]
        counts['thin'] += int(any(EPS < n < 1-EPS for n in size))
        rotation = e.get('rotation', [])
        rotated = rotation.get('angle') if isinstance(rotation, dict) else any(rotation)
        for side, face in e['faces'].items():
            if face.get('texture') is None:
                continue
            i, j, k = AXES[side]
            if min(size[i], size[j]) < EPS:
                continue
            counts['faces'] += 1
            x, y, u, v = [a*b for a, b in zip(face['uv'], scale*2)]
            w, h = abs(u-x), abs(v-y)
            if face.get('rotation', 0) % 180:
                w, h = h, w
            if max(abs(w-size[i]), abs(h-size[j])) > EPS:
                counts['uv'] += 1
            l, t = math.floor(min(x, u)+EPS), math.floor(min(y, v)+EPS)
            r, b = math.ceil(max(x, u)-EPS), math.ceil(max(y, v)-EPS)
            if l < 0 or t < 0 or r > frames.shape[2] or b > frames.shape[1] or r <= l or b <= t:
                counts['bounds'] += 1
                continue
            lit = bool(e.get('light_emission'))
            key = l, t, r, b
            regions[key] = regions.get(key, True) and lit
            if not rotated and not face.get('rotation'):
                depth = high[k] if side in ('up', 'east', 'south') else -low[k]
                planes[groups.get(e.get('uuid')), side][round(depth, 5)].append(
                    (low[i], low[j], high[i], high[j], (x, y, u, v), lit))
    for (l, t, r, b), lit in regions.items():
        for frame in frames:
            pixel_checks(frame[t:b, l:r], counts, lit)
    counts['pairs'] = overlaps(planes, frames[0])


def audit(path):
    counts = Counter()
    if path.suffix == '.bbmodel':
        doc = json.loads(path.read_bytes())
        tex, = doc['textures']  # bbkit exports one embedded atlas per model
        data = base64.b64decode(tex['source'].split(',', 1)[1])
        im = Image.open(io.BytesIO(data)).convert('RGBA')
        h = tex['uv_height']
        frames = np.asarray(im).reshape(-1, h, im.width, 4)
        counts['frames'] = len(frames)
        geometry(doc, frames, (im.width/tex['uv_width'], 1), counts)
        return 'model', counts

    rel = path.relative_to(PACK/'textures')
    im = Image.open(path).convert('RGBA')
    px = np.asarray(im)
    model = (PACK/'models'/rel).with_suffix('.json')
    doc = json.loads(model.read_bytes()) if model.exists() else {}
    light = rel.parts[:2] == ('item', 'fx') and (
        rel.stem.startswith('burst_') or rel.stem in {
            'beam', 'beam_glow', 'co2', 'flame', 'flame_core', 'glow', 'gobo',
            'light_cone', 'mist', 'smoke', 'water'})
    if light or rel.parts[:2] == ('font', 'cine') or str(rel) == 'font/flash.png':
        # Light masks, particles and screen overlays intentionally use alpha.
        pixel_checks(px, counts)
        return 'effect', counts
    if doc.get('elements'):
        geometry(doc, px[None], (im.width/16, im.height/16), counts)
        return 'atlas', counts
    if rel.parts[0] == 'item':
        meta = path.with_suffix('.png.mcmeta')
        animated = meta.exists() and 'animation' in json.loads(meta.read_bytes())
        strip = animated and im.width == 16 and im.height % 16 == 0
        counts['size'] = int((im.size != (16, 16) and not strip) or px[..., 3].min() != 0)
        if strip:
            for frame in px.reshape(-1, 16, 16, 4):
                pixel_checks(frame, counts)
            return 'sprite', counts
    pixel_checks(px, counts)
    return rel.parts[0], counts


def sheets(paths, out, models):
    """Temporary proof renders. The stock bbkit guide is 32 units, use 28.8."""
    import bbkit
    out.mkdir(parents=True, exist_ok=True)
    for n in range(0, len(paths), 80):
        page = Image.new('RGB', (1400, 8*156), '#8b8b8b')
        draw = ImageDraw.Draw(page)
        for i, path in enumerate(paths[n:n+80]):
            x, y = i%10*140, i//10*156
            if models:
                m = bbkit.load(path)
                left = min(q[0][:, 0].min() for q in m._quads(m._atlas()[1], None, 0))-13
                body = m.bone('audit_scale')
                for w, lo, hi, color in [(7, 0, 11, '365394'), (14, 11, 21.6, '227c80'), (7, 21.6, 28.8, 'cb9677')]:
                    body.cube((left-w/2, lo, -2), (left+w/2, hi, 2), m.material(color, bbkit.tile(color)))
                with TemporaryDirectory() as temp:
                    file = Path(temp)/'proof.png'
                    m.render(file, yaw=15, pitch=14, size=139, player=False)
                    page.paste(Image.open(file), (x, y))
            else:
                im = Image.open(path).convert('RGBA')
                if im.height > 3*im.width:
                    im = im.crop((0, 0, im.width, im.width))
                im = im.resize(tuple(max(1, round(v*128/max(im.size))) for v in im.size), Image.Resampling.NEAREST)
                page.paste(im, (x, y), im)
            draw.text((x+1, y+139), path.stem[:26], fill='white')
        page.save(out / (('models' if models else 'textures') + f'-{n//80+1}.png'))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--all', action='store_true', help='also show clean assets and effects')
    parser.add_argument('--sheets', type=Path, help='optional directory for model and texture contact sheets')
    args = parser.parse_args()
    models = sorted((ROOT/'models').rglob('*.bbmodel'))
    pngs = sorted(PACK.rglob('*.png'))
    fields = 'faces uv bounds thin size alpha black white flat noise palette ramp pairs'.split()
    rows = []
    total = Counter()
    for path in models + pngs:
        kind, counts = audit(path)
        key = path.relative_to(ROOT/'models' if kind == 'model' else PACK/'textures').with_suffix('')
        if kind != 'effect':
            total.update(counts)
        score = sum(counts[k] for k in fields[1:-1])
        if args.all or kind != 'effect' and (score or counts['pairs']):
            rows.append((kind == 'effect', -score, -counts['pairs'], str(key), kind, counts))
    print('| Asset | Kind | ' + ' | '.join(fields) + ' |')
    print('|---|---|' + '---:|'*len(fields))
    for _, _, _, key, kind, counts in sorted(rows) + [(0, 0, 0, f'{len(models)} models + {len(pngs)} PNGs', 'excl. effects', total)]:
        print(f'| {key} | {kind} | ' + ' | '.join(str(counts[k]) for k in fields) + ' |')
    if args.sheets:
        sheets(models, args.sheets, True)
        sheets(pngs, args.sheets, False)


if __name__ == '__main__':
    main()
