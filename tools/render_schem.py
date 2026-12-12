#!/usr/bin/env python3
"""Render a Sponge v3 .schem (WorldEdit/FAWE) to PNG previews: front elevation and top-down plan.

Usage: python3 tools/render_schem.py <file.schem> <out_prefix> [--scale N]
Writes <out_prefix>-front.png (viewed from the north, looking south) and <out_prefix>-top.png (north up).
No third-party packages: minimal NBT reader + PNG writer.
"""
import gzip
import struct
import sys
import zlib

# Approximate block colours (RGB). Unknown blocks fall back to a hash colour.
COLORS = {
    "black_concrete": (12, 14, 20), "polished_deepslate": (72, 72, 74), "gray_concrete": (54, 57, 61),
    "light_gray_concrete": (125, 125, 115), "white_concrete": (207, 213, 214), "iron_block": (220, 220, 220),
    "iron_bars": (150, 155, 160), "iron_trapdoor": (190, 190, 190), "iron_chain": (60, 64, 72),
    "green_concrete": (73, 91, 36), "dark_prismarine": (51, 91, 75), "prismarine": (99, 156, 151),
    "red_concrete": (142, 32, 32), "blue_concrete": (44, 46, 143), "yellow_concrete": (240, 175, 21),
    "gray_concrete_powder": (76, 81, 84), "grass_block": (95, 159, 53), "smooth_stone": (160, 160, 160),
    "white_wool": (233, 236, 236), "stone_brick_stairs": (122, 121, 122), "end_rod": (240, 236, 220),
    "cyan_terracotta": (86, 91, 91), "purple_terracotta": (118, 70, 86), "glass": (190, 225, 235),
    "red_nether_bricks": (69, 7, 9), "bedrock": (85, 85, 85),
}
# FAWE writes "__reserved__" for cells that were never set.
EMPTY = {"air", "cave_air", "void_air", "structure_void", "__reserved__"}


class Reader:
    def __init__(self, data):
        self.d, self.i = data, 0

    def take(self, n):
        v = self.d[self.i:self.i + n]
        self.i += n
        return v

    def u(self, fmt):
        size = struct.calcsize(fmt)
        return struct.unpack(">" + fmt, self.take(size))[0]

    def string(self):
        return self.take(self.u("H")).decode("utf-8")

    def payload(self, tag):
        if tag == 1: return self.u("b")
        if tag == 2: return self.u("h")
        if tag == 3: return self.u("i")
        if tag == 4: return self.u("q")
        if tag == 5: return self.u("f")
        if tag == 6: return self.u("d")
        if tag == 7: return self.take(self.u("i"))
        if tag == 8: return self.string()
        if tag == 9:
            inner, n = self.u("b"), self.u("i")
            return [self.payload(inner) for _ in range(n)]
        if tag == 10:
            out = {}
            while True:
                t = self.u("b")
                if t == 0:
                    return out
                name = self.string()
                out[name] = self.payload(t)
        if tag == 11: return [self.u("i") for _ in range(self.u("i"))]
        if tag == 12: return [self.u("q") for _ in range(self.u("i"))]
        raise ValueError(f"bad tag {tag}")


def load(path):
    r = Reader(gzip.open(path).read())
    tag = r.u("b")
    r.string()
    root = r.payload(tag)
    s = root.get("Schematic", root)
    w, h, l = s["Width"] & 0xFFFF, s["Height"] & 0xFFFF, s["Length"] & 0xFFFF
    blocks = s["Blocks"]
    palette = {v: k for k, v in blocks["Palette"].items()}
    data, ids, i = blocks["Data"], [], 0
    while i < len(data):  # varints
        value, shift = 0, 0
        while True:
            b = data[i]; i += 1
            value |= (b & 0x7F) << shift
            if not b & 0x80: break
            shift += 7
        ids.append(value)
    names = [palette[v].split("[")[0].replace("minecraft:", "") for v in ids]
    return w, h, l, names


def color(name):
    if name in COLORS: return COLORS[name]
    hsh = zlib.crc32(name.encode())
    return (hsh & 0xFF, (hsh >> 8) & 0xFF, (hsh >> 16) & 0xFF)


def write_png(path, pixels, width, height):
    raw = b"".join(b"\x00" + bytes(c for px in pixels[y * width:(y + 1) * width] for c in px) for y in range(height))
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    open(path, "wb").write(png)


def scaled(pixels, w, h, s):
    out = []
    for y in range(h * s):
        row = pixels[(y // s) * w:(y // s + 1) * w]
        out.extend(px for px in row for _ in range(s))
    return out


def main():
    path, prefix = sys.argv[1], sys.argv[2]
    scale = int(sys.argv[sys.argv.index("--scale") + 1]) if "--scale" in sys.argv else 4
    w, h, l, names = load(path)
    at = lambda x, y, z: names[x + z * w + y * w * l]
    sky = (24, 26, 38)

    # Front elevation: from the north looking south, so east (+X) is on the left.
    front = []
    for y in range(h - 1, -1, -1):
        for col in range(w):
            x, px = w - 1 - col, sky
            for z in range(l):
                n = at(x, y, z)
                if n not in EMPTY:
                    c, shade = color(n), max(0.45, 1 - z / (l * 1.2))
                    px = tuple(int(v * shade) for v in c)
                    break
            front.append(px)
    write_png(prefix + "-front.png", scaled(front, w, h, scale), w * scale, h * scale)

    # Top-down plan, north up (-Z at the top), east (+X) on the right; brighter = higher.
    top = []
    for z in range(l):
        for x in range(w):
            px = sky
            for y in range(h - 1, -1, -1):
                n = at(x, y, z)
                if n not in EMPTY:
                    c, shade = color(n), 0.6 + 0.4 * y / max(1, h - 1)
                    px = tuple(min(255, int(v * shade)) for v in c)
                    break
            top.append(px)
    write_png(prefix + "-top.png", scaled(top, w, l, max(1, scale // 2)), w * max(1, scale // 2), l * max(1, scale // 2))
    print(f"{w}x{h}x{l} -> {prefix}-front.png, {prefix}-top.png")


if __name__ == "__main__":
    main()
