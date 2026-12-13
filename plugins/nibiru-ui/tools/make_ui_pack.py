#!/usr/bin/env python3
"""Draws every NEBUNIRU UI texture and writes the module's resource-pack folder.

    python3 plugins/nibiru-ui/tools/make_ui_pack.py        (needs Pillow)

Output: src/main/resources/pack/... (font, textures, index.txt) and src/main/resources/glyphs.properties, the
name -> character + advance table the plugin reads. Edit icons.txt or the palette here, run, rebuild. Nothing in
pack/ is hand-made.
"""
import json, math, re, shutil
from pathlib import Path
from PIL import Image, ImageDraw
import canvas_art

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "art"
RES = ROOT / "src/main/resources"
PACK = RES / "pack"
TEX = PACK / "assets/ui/textures/font"
SPRITES = PACK / "assets/minecraft/textures/gui/sprites"

PALETTE = {
    "k": "#1a1026", "w": "#ffffff", "p": "#a9309f", "m": "#ff5fb0", "y": "#f5b014", "g": "#5ea818", "c": "#43e0ff",
    "r": "#e8484f", "o": "#ff8a3d", "b": "#2f7bff", "s": "#b8bcc8", "d": "#5c6070", "n": "#8a5a33",
}
# World rectangle drawn by art/site-top.jpg (SiteMap bounds).
WORLD = (-343, -285, 421, 231)

def rgb(h, a=255):
    h = h.lstrip("#"); return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)

def mix(a, b, t): return tuple(round(x + (y - x) * t) for x, y in zip(a, b))

def icons():
    out, name, rows = {}, None, []
    for line in (ROOT / "tools/icons.txt").read_text().splitlines() + ["[end]"]:
        if line.startswith("#") or not line.strip(): continue
        if line.startswith("["):
            if name:
                assert len(rows) == 11 and all(len(r) == 11 for r in rows), f"{name}: {[len(r) for r in rows]}"
                im = Image.new("RGBA", (11, 11))
                for y, r in enumerate(rows):
                    for x, c in enumerate(r):
                        if c != ".": im.putpixel((x, y), rgb(PALETTE[c]))
                out[name] = im
            name, rows = line[1:-1], []
        else: rows.append(line)
    return out

# ------------------------------------------------------------------ font bookkeeping

providers, table, next_char = [], {}, 0xE000

def advance(im):
    """Vanilla rule: opaque width + 1."""
    box = im.getchannel("A").getbbox()
    return (box[2] if box else 0) + 1

def glyph(name, im, ascent, file=None):
    global next_char
    c = chr(next_char); next_char += 1
    file = file or name.replace(".", "_")
    path = TEX / f"{file}.png"
    if not path.exists():
        path.parent.mkdir(parents=True, exist_ok=True); im.save(path)
    assert im.width <= 256 and im.height <= 256 and ascent <= im.height
    providers.append({"type": "bitmap", "file": f"ui:font/{file}.png", "height": im.height, "ascent": ascent, "chars": [c]})
    table[name] = (c, advance(im))

# ------------------------------------------------------------------ art

def gradient(w, h, stops):
    im = Image.new("RGBA", (w, h))
    bayer = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]
    steps = 14
    for y in range(h):
        for x in range(w):
            t = y / (h - 1) * steps
            t = min(steps, math.floor(t) + (1 if (t % 1) > (bayer[y % 4][x % 4] + .5) / 16 else 0)) / steps
            for (a, ca), (b, cb) in zip(stops, stops[1:]):
                if t <= b:
                    im.putpixel((x, y), mix(rgb(ca), rgb(cb), (t - a) / (b - a))); break
    return im

def round_corners(im, r=4):
    inset = [r, 2, 1, 1][:r]
    for y, n in enumerate(inset):
        for x in range(n):
            for px, py in ((x, y), (im.width - 1 - x, y), (x, im.height - 1 - y), (im.width - 1 - x, im.height - 1 - y)):
                im.putpixel((px, py), (0, 0, 0, 0))
    return im

def wordmark():
    """The billboard's letters (ink pixels right of the mascot), white with the purple drip."""
    src = Image.open(ART / "wordmark.png").convert("RGBA")
    out = Image.new("RGBA", src.size)
    for y in range(src.height):
        for x in range(45, src.width - 4):
            p = src.getpixel((x, y))
            if p[3] and p[:3] == (8, 10, 15): out.putpixel((x, y), rgb("#ffffff"))
            elif p[3] and p[:3] == (169, 48, 159): out.putpixel((x, y), rgb(PALETTE["m"]))
    return out.crop(out.getbbox())

def tint(im, color):
    out = Image.new("RGBA", im.size)
    out.paste(Image.new("RGBA", im.size, rgb(color)), (0, 0), im.getchannel("A")); return out

TINY = {  # 5x5 letters for the WORLD ribbon
    "W": ["#...#", "#...#", "#.#.#", "##.##", "#...#"], "O": [".###.", "#...#", "#...#", "#...#", ".###."],
    "R": ["####.", "#...#", "####.", "#..#.", "#...#"], "L": ["#....", "#....", "#....", "#....", "#####"],
    "D": ["####.", "#...#", "#...#", "#...#", "####."],
}

def banner():
    W, H, sea = 240, 78, 60
    im = gradient(W, H, [(0, "#1d0f3d"), (.3, "#6a1f8a"), (.55, "#d8408f"), (.75, "#ff8a3d"), (1, "#ffd05a")])
    d = ImageDraw.Draw(im)
    for x, y in ((9, 6), (31, 13), (70, 5), (96, 11), (121, 4), (148, 9), (171, 5), (199, 12), (223, 6), (233, 17)):
        im.putpixel((x, y), rgb("#ffffff"))
    ink = rgb("#2a1040")
    # skyline: ferris wheel, big top, stage truss, palms
    cx, cy = 211, 47
    d.ellipse((cx - 13, cy - 13, cx + 13, cy + 13), outline=ink)
    for a in range(0, 180, 30):
        dx, dy = 13 * math.cos(math.radians(a)), 13 * math.sin(math.radians(a))
        d.line((cx - dx, cy - dy, cx + dx, cy + dy), fill=ink)
        for s in (1, -1): d.rectangle((cx + s * dx - 1, cy + s * dy - 1, cx + s * dx, cy + s * dy), fill=rgb(PALETTE["y"]))
    d.line((cx, cy, cx - 6, sea), fill=ink); d.line((cx, cy, cx + 6, sea), fill=ink)
    d.rectangle((120, 50, 160, sea), fill=ink); d.rectangle((124, 53, 156, sea - 2), fill=rgb("#ff5fb0"))
    for x in range(126, 156, 5): d.line((x, 53, 140, sea - 2), fill=rgb("#ffd05a"))
    d.polygon(((168, sea), (181, 49), (194, sea)), fill=ink)
    for x, h in ((92, 14), (100, 10), (231, 15)):
        d.line((x, sea, x + 1, sea - h), fill=ink)
        for dx, dy in ((-5, 2), (-4, -2), (0, -4), (5, -1), (5, 3)): d.line((x + 1, sea - h, x + 1 + dx, sea - h + dy), fill=ink)
    d.rectangle((0, sea, W, H), fill=rgb("#3a1a6e"))
    for y in range(sea, H):
        for x in range((y * 7) % 11, W, 11 + (y % 3) * 4):
            d.line((x, y, x + 3 + y % 4, y), fill=rgb("#ff8a3d" if 12 < x < 80 and y % 2 else "#7a3bb0"))
    mascot = Image.open(ART / "mascot.png").convert("RGBA").resize((64, 48), Image.NEAREST)
    edge = tint(mascot, "#1a1026")
    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)): im.alpha_composite(edge, (14 + dx, 17 + dy))
    im.alpha_composite(mascot, (14, 17))
    word = wordmark()
    x, y = 90, 8
    for dx, dy, c in ((2, 3, "#1a1026"), (1, 2, "#1a1026"), (1, 1, "#a9309f")): im.alpha_composite(tint(word, c), (x + dx, y + dy))
    im.alpha_composite(word, (x, y))
    d.rectangle((118, 64, 206, 74), fill=rgb("#1a1026")); d.rectangle((119, 65, 205, 73), fill=rgb(PALETTE["y"]))
    x = 135
    for ch in "WORLD":
        for ry, row in enumerate(TINY[ch]):
            for rx, v in enumerate(row):
                if v == "#": im.putpixel((x + rx, 67 + ry), rgb("#1a1026"))
        x += 12
    return round_corners(im)

def site_map():
    w, h = 240, 162
    im = Image.open(ART / "site-top.jpg").convert("RGB").resize((w, h), Image.BOX).convert("RGBA")
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, w - 1, h - 1), outline=rgb("#ff5fb0")); d.rectangle((1, 1, w - 2, h - 2), outline=rgb("#1a1026"))
    return round_corners(im)

def stamp(icon):
    """White-on-clear rubber stamp, tinted by the text colour in game."""
    s = 25; im = Image.new("RGBA", (s, s)); c = 12
    for y in range(s):
        for x in range(s):
            r = math.hypot(x - c, y - c); a = math.atan2(y - c, x - c)
            edge = 11.7 + .6 * math.cos(a * 16)
            if edge - 1.7 < r < edge: im.putpixel((x, y), rgb("#ffffff"))
            elif r <= edge - 1.7: im.putpixel((x, y), rgb("#ffffff", 46))
    if icon:
        for y in range(11):
            for x in range(11):
                p = icon.getpixel((x, y))
                if p[3]:
                    lum = (p[0] * 3 + p[1] * 6 + p[2]) / 2550
                    v = round(255 * (.35 + .65 * lum)); im.putpixel((x + 7, y + 7), (v, v, v, 255))
    else:
        for x, y in ((11, 7), (12, 7), (13, 7), (10, 8), (14, 8), (14, 9), (13, 10), (12, 11), (12, 12), (12, 13), (12, 15), (12, 16)):
            im.putpixel((x, y), rgb("#ffffff"))
    return im

def marker_you():
    im = Image.new("RGBA", (11, 11)); d = ImageDraw.Draw(im)
    d.ellipse((0, 0, 10, 10), fill=rgb("#ffffff")); d.ellipse((1, 1, 9, 9), fill=rgb("#1a1026")); d.ellipse((2, 2, 8, 8), fill=rgb("#ffd21f"))
    for x, y in ((3, 4), (4, 4), (6, 4), (7, 4), (4, 6), (5, 7), (6, 6)): im.putpixel((x, y), rgb("#1a1026"))
    return im

def marker_dot():
    """White so the place colour tints it; the dark rim keeps it readable on grass and paving."""
    im = Image.new("RGBA", (7, 7)); d = ImageDraw.Draw(im)
    d.ellipse((0, 0, 6, 6), fill=rgb("#101010")); d.ellipse((1, 1, 5, 5), fill=rgb("#ffffff")); return im

def button(fill_top, fill_bottom, border, shine, name):
    w, h = 200, 20; im = Image.new("RGBA", (w, h)); d = ImageDraw.Draw(im)
    for y in range(h): d.line((0, y, w, y), fill=mix(rgb(fill_top), rgb(fill_bottom), y / (h - 1)))
    d.rectangle((0, 0, w - 1, h - 1), outline=rgb("#12081f")); d.rectangle((1, 1, w - 2, h - 2), outline=rgb(border))
    d.line((2, 2, w - 3, 2), fill=rgb(shine))
    d.line((2, h - 3, w - 3, h - 3), fill=mix(rgb(fill_bottom), rgb("#000000"), .35))
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)): im.putpixel((x, y), (0, 0, 0, 0))
    for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)): im.putpixel((x, y), rgb("#12081f"))
    p = SPRITES / "widget" / f"{name}.png"; p.parent.mkdir(parents=True, exist_ok=True); im.save(p)
    p.with_suffix(".png.mcmeta").write_text(json.dumps(
        {"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": 3}}}, indent=2) + "\n")

def boss_bar():
    p = SPRITES / "boss_bar"; p.mkdir(parents=True, exist_ok=True)
    bg = Image.new("RGBA", (182, 5), rgb("#12081f")); ImageDraw.Draw(bg).line((1, 2, 180, 2), fill=rgb("#3a1a56"), width=3)
    fg = Image.new("RGBA", (182, 5))
    for x in range(182):
        t = x / 181; c = mix(rgb("#a9309f"), rgb("#ff5fb0"), t * 2) if t < .5 else mix(rgb("#ff5fb0"), rgb("#f5b014"), t * 2 - 1)
        for y in range(1, 4): fg.putpixel((x, y), mix(c, rgb("#ffffff"), .35) if y == 1 else c)
    for im in (bg, fg):
        for y in (0, 4):
            for x in (0, 181): im.putpixel((x, y), (0, 0, 0, 0))
    bg.save(p / "pink_background.png"); fg.save(p / "pink_progress.png")

TILE = 250      # a font glyph can be 256 px at most; stay under it
WORLD_TEXT = {"26.4": "defined(AFFECTED_BY_FOG_AND_LIGHT)", "26.3": "!defined(IS_GUI) && !defined(IS_SEE_THROUGH)"}
FINAL = {
    "26.4": """#ifdef AFFECTED_BY_FOG_AND_LIGHT
    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
#endif
#ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
#endif""",
    "26.3": """#ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
#endif
#if !defined(IS_SEE_THROUGH) && !defined(IS_GUI)
#ifdef OIT_ACCUMULATE
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
#else
    vec4 fogColor = FogColor;
#endif
    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fogColor);
#endif"""}

def shaders():
    """The game's own text shader plus the canvas. 26.3 (format 97) names its switches differently, so it gets an overlay."""
    src = ROOT / "tools/shaders"
    for version, folder in (("26.4", PACK), ("26.3", PACK / "overlay_26_3")):
        out = folder / "assets/minecraft/shaders/core"; out.mkdir(parents=True)
        for f in ("text.vsh", "text.fsh"):
            text = (src / f).read_text().replace("@CANVAS@", (src / "canvas.glsl").read_text())
            (out / f).write_text(text.replace("@WORLD@", WORLD_TEXT[version]).replace("@FINAL@", FINAL[version]))
    (PACK / "pack.mcmeta").write_text(json.dumps({"overlays": {"entries": [
        {"directory": "overlay_26_3", "min_format": 97, "max_format": 98}]}}, indent=2) + "\n")

def canvas():
    """Font ui:canvas: every picture of the menus, cut into tiles. Lines for canvas.properties."""
    out, lines, code = [], ["# Generated by tools/make_ui_pack.py. picture=width,height;codepoint,x,y,ascent,advance;..."], 0xE000
    folder = PACK / "assets/ui/textures/canvas"; folder.mkdir(parents=True)
    for name, im in canvas_art.everything(wordmark()).items():
        parts = [f"{im.width},{im.height}"]
        for y in range(0, im.height, TILE):
            for x in range(0, im.width, TILE):
                tile = im.crop((x, y, min(im.width, x + TILE), min(im.height, y + TILE)))
                if not tile.getbbox(): continue
                file = name.replace(".", "_") + (f"_{x // TILE}{y // TILE}" if im.width > TILE or im.height > TILE else "")
                tile.save(folder / f"{file}.png")
                ascent = min(7, tile.height)
                out.append({"type": "bitmap", "file": f"ui:canvas/{file}.png", "height": tile.height, "ascent": ascent, "chars": [chr(code)]})
                parts.append(f"{code:04x},{x},{y},{ascent},{advance(tile)}"); code += 1
        lines.append(f"{name}=" + ";".join(parts))
    (PACK / "assets/ui/font/canvas.json").write_text(json.dumps({"providers": out}, indent=1) + "\n")
    (RES / "canvas.properties").write_text("\n".join(lines) + "\n")
    return len(out)

def cards():
    """art/cards/*.png as they are. The plugin writes a font for each one (Cards.java), also for those of other modules."""
    out = PACK / "assets/ui/textures/cards"; out.mkdir(parents=True)
    files = sorted((ART / "cards").glob("*.png"))
    for f in files:
        im = Image.open(f)
        assert im.width <= 48 and im.height <= 48, f"{f.name} is {im.size}, at most 48 x 48"
        assert re.fullmatch(r"[a-z0-9_-]+", f.stem), f"{f.name}: names use a-z 0-9 - _"
        shutil.copyfile(f, out / f.name)
    return len(files)

def main():
    shutil.rmtree(PACK, ignore_errors=True); TEX.mkdir(parents=True)
    ico = icons()
    for n, im in ico.items(): glyph(f"icon.{n}", im, 9)
    glyph("banner.welcome", banner(), 7)
    m = site_map(); glyph("map.site", m, 7)
    you, dot = marker_you(), marker_dot()
    for y in range(4, m.height, 2):     # one character per 2 px row (ascent <= height, so from 4); x = space font
        glyph(f"you.{y}", you, 7 - y + 5, "marker_you"); glyph(f"dot.{y}", dot, 7 - y + 3, "marker_dot")
    for n in ("stage", "food", "beer", "wheel", "games", "planet", "ball", "star", "gate", "dome", "wave", "sun"):
        glyph(f"stamp.{n}", stamp(ico[n]), 7)
    glyph("stamp.empty", stamp(None), 7)
    button("#4a2270", "#2b1247", "#7d3bb0", "#8d4fc0", "button")
    button("#e0469a", "#a9309f", "#f5b014", "#ff9fd0", "button_highlighted")
    button("#2a2433", "#1d1826", "#3a3446", "#3a3446", "button_disabled")
    boss_bar()
    spaces = {}
    for i in range(10):
        for sign, base in ((-1, 0xF000), (1, 0xF010)):
            spaces[chr(base + i)] = sign * (1 << i); table[f"space.{sign * (1 << i)}"] = (chr(base + i), sign * (1 << i))
    font = PACK / "assets/ui/font/ui.json"; font.parent.mkdir(parents=True)
    font.write_text(json.dumps({"providers": [{"type": "space", "advances": spaces}] + providers}, indent=1) + "\n")
    tiles = canvas()
    pictures = cards()
    shaders()
    quick = {"ro_ro": ("Meniul principal", "Destinatii", "Program", "Harta", "Pasaport", "Inchide"), "en_us": ("Main menu", "Destinations", "Programme", "Map", "Passport", "Close")}
    for code, words in quick.items():       # the launcher on the Quick Actions key (UiBootstrap)
        f = PACK / f"assets/ui/lang/{code}.json"; f.parent.mkdir(exist_ok=True)
        f.write_text(json.dumps(dict(zip([f"ui.quick.{k}" for k in ("menu", "warp", "programme", "map", "passport", "close")], words)), ensure_ascii=False, indent=2) + "\n")
    lines = ["# Generated by tools/make_ui_pack.py. name=codepoint,advance",
             f"map.size={m.width},{m.height}", "map.world=" + ",".join(map(str, WORLD))]
    lines += [f"{n}={ord(c):04x},{a}" for n, (c, a) in table.items()]
    (RES / "glyphs.properties").write_text("\n".join(lines) + "\n")
    files = sorted(str(p.relative_to(PACK)) for p in PACK.rglob("*") if p.is_file())
    (PACK / "index.txt").write_text("\n".join(files) + "\n")
    print(f"{len(ico)} icons, {len(providers)} glyphs, {tiles} canvas tiles, {pictures} cards, {len(files)} files")

if __name__ == "__main__": main()
