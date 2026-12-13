"""High-resolution, natural-looking FX flipbooks for NibiruEvents (docs/STAGE-FX.md, "Natural FX textures").

Original procedural art, made from scratch here: no third-party assets.
- flame: 64x64 x 32 frames. Turbulent fire from tileable fractal noise that scrolls upward exactly one noise period
  per loop, so it loops seamlessly. Two layers:
    - flame.png: the tinted body, greyscale; the server tints it per colour style;
    - flame_core.png: the untinted white-hot core.
  Both sit on a flat two-sided model.
- co2, smoke, mist: 64x64 x 32 frames of soft, churning cloud puffs.

Run after tools/make_fx_textures.py (this one overwrites flame, co2, smoke, mist and their models):
    python tools/make_fx_hires.py
"""
import json
import os

import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(ROOT, "resourcepack", "assets", "nibiru")
TEX = os.path.join(ASSETS, "textures", "item", "fx")
PREVIEW = os.path.join(ROOT, "docs", "img", "fx")
SIZE = 64
FRAMES = 32


class TileNoise:
    """Value noise that tiles with period (py, px) grid cells; fbm of several octaves."""

    def __init__(self, seed, py, px):
        rng = np.random.default_rng(seed)
        self.grids = [rng.random((py * 2 ** o, px * 2 ** o)) for o in range(5)]

    @staticmethod
    def _sample(grid, y, x):
        gy, gx = grid.shape
        y0 = np.floor(y).astype(int)
        x0 = np.floor(x).astype(int)
        fy = y - y0
        fx = x - x0
        fy = fy * fy * (3 - 2 * fy)
        fx = fx * fx * (3 - 2 * fx)
        y0 %= gy
        x0 %= gx
        y1 = (y0 + 1) % gy
        x1 = (x0 + 1) % gx
        top = grid[y0, x0] * (1 - fx) + grid[y0, x1] * fx
        bottom = grid[y1, x0] * (1 - fx) + grid[y1, x1] * fx
        return top * (1 - fy) + bottom * fy

    def fbm(self, y, x, octaves=5, gain=0.5):
        """y, x in base-period units (one period = grids[0].shape)."""
        total = np.zeros_like(y)
        amp = 1.0
        norm = 0.0
        for o in range(octaves):
            total += amp * self._sample(self.grids[o], y * 2 ** o, x * 2 ** o)
            norm += amp
            amp *= gain
        return total / norm


def smoothstep(a, b, v):
    t = np.clip((v - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def grid():
    # u: 0..1 left to right, v: 0 at the bottom, 1 at the top (pixel centres).
    c = (np.arange(SIZE) + 0.5) / SIZE
    u, v = np.meshgrid(c, c[::-1])
    return u, v


def flame_frames():
    u, v = grid()
    shape_noise = TileNoise(7, 4, 4)
    warp_noise = TileNoise(11, 4, 4)
    tongue_noise = TileNoise(13, 4, 8)
    body, core = [], []
    for f in range(FRAMES):
        phase = f / FRAMES
        # Every noise scrolls up by whole periods per loop, so the flipbook loops seamlessly.
        ny = (1 - v) * 2.0 + phase * 4.0
        # Domain warp: the fire sways and curls, more at the top.
        wx = (warp_noise.fbm(ny * 0.75, u * 1.5, octaves=3) - 0.5) * (0.08 + 0.32 * v)
        uu = u + wx
        # Teardrop: round base, narrowing to a tip.
        width = 0.40 * np.power(np.clip(1.0 - v, 0, 1), 0.75) * np.power(smoothstep(-0.12, 0.28, v), 0.5)
        dist = np.abs(uu - 0.5) / np.maximum(width, 1e-3)
        silhouette = np.clip(1 - dist ** 2.0, 0, 1)
        turb = shape_noise.fbm(ny * 1.25, uu * 2.5)
        tongues = tongue_noise.fbm(ny * 1.5, uu * 2.0, octaves=3)
        heat = silhouette * np.power(np.clip(1.0 - v, 0, 1), 0.25)
        heat = heat - (turb - 0.42) * (0.55 + 1.3 * v) - np.clip(tongues - 0.5, 0, 1) * 1.4 * v
        heat = np.clip((heat - 0.04) * 1.7, 0, 1)
        heat *= smoothstep(0.0, 0.05, v)
        # Fade near the texture edges so detached licks never get cut off by the quad.
        heat *= smoothstep(0.0, 0.1, u) * smoothstep(1.0, 0.9, u) * smoothstep(1.0, 0.92, v)

        # Tinted body: greyscale, darker at the edges so the colour shows; alpha follows the heat.
        lum = 0.42 + 0.58 * smoothstep(0.02, 0.85, heat)
        alpha = smoothstep(0.02, 0.28, heat)
        body.append(np.stack([lum, lum, lum, alpha], -1))

        # White-hot core: only the hottest part of the lower flame.
        hot = smoothstep(0.72, 0.98, heat) * smoothstep(0.0, 0.1, v) * smoothstep(0.62, 0.2, v)
        warm = np.stack([np.ones_like(hot), 0.97 - 0.07 * (1 - hot), 0.88 - 0.2 * (1 - hot)], -1)
        core.append(np.concatenate([warm, (hot * 0.95)[..., None]], -1))
    return body, core


def cloud_frames(seed, density, softness, flat=1.0, swirl=0.6, base=0.97):
    u, v = grid()
    noise = TileNoise(seed, 4, 4)
    detail = TileNoise(seed + 1, 4, 4)
    warp = TileNoise(seed + 2, 4, 4)

    def mass_at(uu, vv, phase):
        dx = (uu - 0.5) * 2
        dy = (vv - 0.5) * 2 * flat
        ny = (1 - vv) * 1.5 + phase * 4.0
        w = (warp.fbm(ny, uu * 1.5, octaves=3) - 0.5) * swirl
        n = noise.fbm(ny + w, uu * 2.0 + w)
        d = detail.fbm(ny * 2.0 + 1.3, uu * 3.0 - w)
        r = np.sqrt(dx * dx + dy * dy) * (0.85 + 0.35 * (1 - n))
        # Billowy lobes: the noise eats into the puff.
        return np.clip(1 - r ** 1.8, 0, 1) * 1.15 - (1 - n) * 0.55 - (1 - d) * 0.22

    frames = []
    for f in range(FRAMES):
        phase = f / FRAMES
        mass = mass_at(u, v, phase)
        alpha = smoothstep(0.0, softness, mass) * density
        # Light from above: brighter where the mass falls off above the pixel.
        above = mass_at(u, np.clip(v + 3.0 / SIZE, 0, 1), phase)
        light = np.clip(0.5 + (mass - above) * 3.0, 0, 1)
        shade = np.clip(base - 0.28 + 0.34 * light + 0.06 * smoothstep(0.2, 0.9, mass), 0, 1)
        frames.append(np.stack([shade, shade, np.clip(shade * 1.03, 0, 1), alpha], -1))
    return frames

def strip(frames):
    data = np.concatenate(frames, 0)
    return Image.fromarray(np.round(np.clip(data, 0, 1) * 255).astype(np.uint8), "RGBA")


def save(name, frames, frametime, interpolate=True):
    strip(frames).save(os.path.join(TEX, name + ".png"))
    with open(os.path.join(TEX, name + ".png.mcmeta"), "w", encoding="utf-8") as fh:
        json.dump({"animation": {"frametime": frametime, "interpolate": interpolate}}, fh, indent=2)
        fh.write("\n")


def write_json(path, content):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(content, fh, indent=2)
        fh.write("\n")


def face(texture, tinted, flip=False):
    out = {"uv": [16, 0, 0, 16] if flip else [0, 0, 16, 16], "texture": texture}
    if tinted:
        out["tintindex"] = 0
    return out


def plane_model(layers):
    """A flat two-sided quad per layer (cheaper than item/generated's per-pixel extrusion at 64 px).
    Later layers sit a hair in front on each side, so the core draws over the body from both directions."""
    elements = []
    textures = {"particle": "nibiru:item/fx/" + layers[0][0]}
    for i, (tex, tinted) in enumerate(layers):
        key = "l%d" % i
        textures[key] = "nibiru:item/fx/" + tex
        off = 0.06 * i
        elements.append({"from": [0, 0, 8 + off], "to": [16, 16, 8 + off],
                         "faces": {"south": face("#" + key, tinted)}})
        elements.append({"from": [0, 0, 8 - off], "to": [16, 16, 8 - off],
                         "faces": {"north": face("#" + key, tinted, flip=True)}})
    return {"textures": textures, "elements": elements}


def preview(rows):
    cell = 96
    sheet = Image.new("RGBA", (cell * 8 + 40, (cell + 28) * len(rows) + 50), (16, 14, 28, 255))
    from PIL import ImageDraw
    draw = ImageDraw.Draw(sheet)
    draw.text((20, 14), "NEBUNIRU / NATURAL FX (64 px, 32 frames, every 4th frame shown)", fill=(255, 95, 176, 255))
    for r, (label, layers) in enumerate(rows):
        y = 44 + r * (cell + 28)
        draw.text((20, y), label, fill=(230, 230, 240, 255))
        for i in range(8):
            frame = i * 4
            bg = Image.new("RGBA", (cell, cell), (30, 26, 48, 255) if i % 2 == 0 else (12, 10, 20, 255))
            for frames, tint in layers:
                img = strip([frames[frame]]).resize((cell, cell), Image.NEAREST)
                if tint is not None:
                    arr = np.asarray(img).astype(float)
                    arr[..., :3] *= np.array(tint) / 255.0
                    img = Image.fromarray(arr.astype(np.uint8), "RGBA")
                bg = Image.alpha_composite(bg, img)
            sheet.paste(bg, (20 + i * cell, y + 18))
    os.makedirs(PREVIEW, exist_ok=True)
    sheet.save(os.path.join(PREVIEW, "natural.png"))


def main():
    body, core = flame_frames()
    save("flame", body, 1)
    save("flame_core", core, 1)
    write_json(os.path.join(ASSETS, "models", "item", "fx", "flame.json"),
               plane_model([("flame", True), ("flame_core", False)]))

    co2 = cloud_frames(21, density=0.95, softness=0.35, base=1.0)
    smoke = cloud_frames(31, density=0.8, softness=0.5, swirl=0.9, base=0.88)
    mist = cloud_frames(41, density=0.55, softness=0.6, flat=2.2, swirl=0.3, base=0.95)
    save("co2", co2, 1)
    save("smoke", smoke, 2)
    save("mist", mist, 3)
    for name in ("co2", "smoke", "mist"):
        write_json(os.path.join(ASSETS, "models", "item", "fx", name + ".json"), plane_model([(name, True)]))

    preview([
        ("FLAME (orange)", [(body, (255, 120, 30)), (core, None)]),
        ("FLAME (blue)", [(body, (60, 140, 255)), (core, None)]),
        ("FLAME (purple)", [(body, (170, 70, 255)), (core, None)]),
        ("CO2", [(co2, None)]),
        ("SMOKE", [(smoke, None)]),
        ("MIST", [(mist, None)]),
    ])
    print("natural FX textures written")


if __name__ == "__main__":
    main()
