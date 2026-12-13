#!/usr/bin/env python3
"""Draws every NibiruUI screen to PNG, so layouts can be checked without starting the game.

    ./gradlew test                                   # writes build/ui-dump.json
    python3 tools/render_ui.py --client <client.jar>  # writes build/ui-preview/*.png

The dump is the plugin's real output and the layout numbers are the client's own (DialogScreen,
HeaderAndFooterLayout, FocusableTextWidget). The vanilla font comes from your own client jar and is never
copied into this repo. It is still a drawing, not the game: look at it in the client before an event.
"""
import argparse, io, json, sys, zipfile
from pathlib import Path
from PIL import Image, ImageEnhance, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
PACK = ROOT / "src/main/resources/pack/assets"
HEADER = FOOTER = 33                # HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT
CONTENT_TOP = 30                    # HeaderAndFooterLayout.DEFAULT_CONTENT_MARGIN_TOP
KEYS = {"key.quickActions": "G"}
SPACING, GRID_GAP, PAD, LINE = 10, 2, 4, 9
NAMED = dict(black=0x000000, dark_blue=0x0000AA, dark_green=0x00AA00, dark_aqua=0x00AAAA, dark_red=0xAA0000,
             dark_purple=0xAA00AA, gold=0xFFAA00, gray=0xAAAAAA, dark_gray=0x555555, blue=0x5555FF, green=0x55FF55,
             aqua=0x55FFFF, red=0xFF5555, light_purple=0xFF55FF, yellow=0xFFFF55, white=0xFFFFFF)


class Fonts:
    def __init__(self, jar):
        self.zip = zipfile.ZipFile(jar)
        self.glyphs = {"minecraft:default": {" ": (None, 0, 4)}, "ui:ui": {}}
        self.missing = set()
        inc = json.loads(self.zip.read("assets/minecraft/font/include/default.json"))
        self._load("minecraft:default", inc["providers"], lambda f: self.zip.read(f"assets/minecraft/textures/{f.split(':')[1]}"))
        ours = json.loads((PACK / "ui/font/ui.json").read_text())
        self._load("ui:ui", ours["providers"], lambda f: (PACK / "ui/textures" / f.split(":")[1]).read_bytes())

    def _load(self, font, providers, read):
        table = self.glyphs[font]
        for p in providers:
            if p["type"] == "space":
                for c, a in p["advances"].items():
                    table.setdefault(c, (None, 0, a))
                continue
            if p["type"] != "bitmap":
                continue
            sheet = Image.open(io.BytesIO(read(p["file"]))).convert("RGBA")
            rows = p["chars"]
            cw, ch = sheet.width // len(rows[0]), sheet.height // len(rows)
            height = p.get("height", 8)
            scale = height / ch
            for y, row in enumerate(rows):
                for x, c in enumerate(row):
                    if c in "\0 " or c in table:
                        continue
                    cell = sheet.crop((x * cw, y * ch, (x + 1) * cw, (y + 1) * ch))
                    box = cell.getchannel("A").getbbox()
                    wide = box[2] if box else 0
                    if scale != 1:
                        cell = cell.resize((max(1, round(cw * scale)), height), Image.NEAREST)
                    table[c] = (cell, 7 - p["ascent"], int(0.5 + wide * scale) + 1)

    def glyph(self, c, font):
        g = self.glyphs.get(font, {}).get(c)
        if g:
            return g
        self.missing.add((font, c))     # the game falls back to Unifont here
        return None, 0, 9 if ord(c) > 0x2E80 else 5


def color(v):
    if v is None:
        return 0xFFFFFF
    return int(v[1:], 16) if v.startswith("#") else NAMED[v]


def flatten(node, style=None):
    """Adventure JSON to [(char, style)]."""
    style = dict(style or {})
    if isinstance(node, str):
        return [(c, style) for c in node]
    if isinstance(node, list):
        return [x for n in node for x in flatten(n, style)]
    for k in ("color", "bold", "italic", "font", "shadow_color", "underlined", "strikethrough"):
        if k in node:
            style[k] = node[k]
    out = [(c, style) for c in node.get("text", KEYS.get(node.get("keybind"), ""))]
    for child in node.get("extra", []):
        out += flatten(child, style)
    return out


class Painter:
    def __init__(self, fonts, img):
        self.f, self.img = fonts, img

    def advance(self, c, s):
        return self.f.glyph(c, s.get("font", "minecraft:default"))[2] + (1 if s.get("bold") else 0)

    def width(self, chars):
        return sum(self.advance(c, s) for c, s in chars)

    def wrap(self, chars, limit):
        """StringSplitter: hard breaks at newlines, soft breaks at the last space that fits."""
        lines, cur, w, space = [], [], 0, -1
        for c, s in chars:
            if c == "\n":
                lines.append(cur)
                cur, w, space = [], 0, -1
                continue
            a = self.advance(c, s)
            if c == " ":
                space = len(cur)
            cur.append((c, s))
            w += a
            if w > limit and c != " " and len(cur) > 1:
                if space >= 0:
                    lines.append(cur[:space])
                    cur = cur[space + 1:]
                else:
                    lines.append(cur[:-1])
                    cur = cur[-1:]
                w, space = self.width(cur), -1
        lines.append(cur)
        return lines

    def line(self, chars, x, y):
        if self.img is None:
            return
        # Shadows first, per string, like the game.
        for shadow in (True, False):
            cx = x
            for c, s in chars:
                g, dy, adv = self.f.glyph(c, s.get("font", "minecraft:default"))
                bold = 1 if s.get("bold") else 0
                if g is not None and not (shadow and s.get("shadow_color") == 0):
                    rgb = color(s.get("color"))
                    if shadow:
                        rgb = (rgb & 0xFCFCFC) >> 2
                    for off in range(bold + 1):
                        self.tint(g, cx + off + shadow, y + dy + shadow, rgb)
                elif g is None and c != " " and adv > 1 and ord(c) < 0xE000 and not shadow:
                    self.img.paste(color_tuple(color(s.get("color"))), (cx, y, cx + adv - 1, y + 8))
                cx += adv + bold

    def tint(self, g, x, y, rgb):
        r, gr, b = color_tuple(rgb)[:3]
        if (r, gr, b) != (255, 255, 255):
            R, G, B, A = g.split()
            g = Image.merge("RGBA", (R.point(lambda v: v * r // 255), G.point(lambda v: v * gr // 255), B.point(lambda v: v * b // 255), A))
        layer = Image.new("RGBA", self.img.size)
        layer.paste(g, (x, y))
        self.img.alpha_composite(layer)


def color_tuple(rgb):
    return rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255


def nine(sprite, w, h, b=3):
    out = Image.new("RGBA", (w, h))
    sw, sh = sprite.size
    xs, ys = [(0, b, 0, b), (b, sw - b, b, w - b), (sw - b, sw, w - b, w)], [(0, b, 0, b), (b, sh - b, b, h - b), (sh - b, sh, h - b, h)]
    for x0, x1, dx0, dx1 in xs:
        for y0, y1, dy0, dy1 in ys:
            part = sprite.crop((x0, y0, x1, y1))
            for x in range(dx0, dx1, x1 - x0):
                for y in range(dy0, dy1, y1 - y0):
                    out.paste(part.crop((0, 0, min(x1 - x0, dx1 - x), min(y1 - y0, dy1 - y))), (x, y))
    return out


def render(screen, fonts, size, bg, problems):
    """One screen at a GUI size in scaled pixels. Returns the picture."""
    W, H = size
    name = f"{screen['id']}.{screen['lang']}"
    ruler = Painter(fonts, None)
    sprites = PACK / "minecraft/textures/gui/sprites"
    button_img = Image.open(sprites / "widget/button.png").convert("RGBA")
    if screen["id"] == "hud":
        img = bg.resize((W, H)).convert("RGBA")
        p = Painter(fonts, img)
        x = W // 2 - 91
        for part, w in (("background", 182), ("progress", 120)):
            img.alpha_composite(Image.open(sprites / f"boss_bar/pink_{part}.png").convert("RGBA").crop((0, 0, w, 5)), (x, 12))
        chars = flatten(screen["title"])
        p.line(chars, W // 2 - p.width(chars) // 2, 3)
        return img.crop((0, 0, W, 40))

    items = []                          # (width, height, draw(painter, x, y))
    for body in screen["body"]:
        limit = body["width"] - PAD * 2
        lines = ruler.wrap(flatten(body["text"]), limit)
        wide = max(ruler.width(l) for l in lines)
        if wide > limit:
            problems.append(f"{name}: text is {wide} px wide, the window allows {limit}")

        def draw(p, x, y, lines=lines, wide=wide):
            for i, l in enumerate(lines):
                p.line(l, x + PAD + (wide - p.width(l)) // 2, y + PAD + i * LINE)
        items.append((wide + PAD * 2, len(lines) * LINE + PAD * 2, draw))

    def button(p, b, x, y):
        p.img.alpha_composite(nine(button_img, b["width"], 20), (x, y))
        chars = flatten(b["text"])
        w = p.width(chars)
        p.line(chars, x + (b["width"] - w) // 2, y + 6)

    def check(b):
        w = ruler.width(flatten(b["text"]))
        if w > b["width"] - 4:
            problems.append(f"{name}: button text is {w} px, the button shows {b['width'] - 4}")

    for field in screen.get("inputs", []):
        label = flatten(field["text"])
        if field["kind"] == "toggle":
            def draw(p, x, y, label=label):
                box = Image.new("RGBA", (17, 17), (160, 160, 160, 255))
                box.paste((0, 0, 0, 255), (1, 1, 16, 16))
                box.paste((224, 224, 224, 255), (5, 5, 12, 12))
                p.img.alpha_composite(box, (x, y))
                p.line(label, x + 21, y + 5)
            items.append((21 + ruler.width(label), 17, draw))
        elif field["kind"] == "choice":
            items.append((200, 20, lambda p, x, y, f=field: button(p, {"width": 200, "text": [f["text"], ": …"]}, x, y)))
        else:
            def draw(p, x, y, label=label):
                p.line(label, x, y)
                p.img.paste((160, 160, 160, 255), (x, y + 13, x + 200, y + 33))
                p.img.paste((0, 0, 0, 255), (x + 1, y + 14, x + 199, y + 32))
            items.append((200, 33, draw))

    rows = [screen["buttons"][i:i + screen["columns"]] for i in range(0, len(screen["buttons"]), screen["columns"])]
    for b in screen["buttons"] + [screen["exit"]]:
        check(b)
    # GridLayout.packControlsIntoColumns: full rows share a grid, a short last row is centred under it.
    col = max(b["width"] for b in screen["buttons"])
    grid_w = screen["columns"] * col + (screen["columns"] - 1) * GRID_GAP
    if grid_w > W:
        problems.append(f"{name}: buttons need {grid_w} px, the screen has {W}")

    def grid(p, x, y):
        for r, row in enumerate(rows):
            w = len(row) * col + (len(row) - 1) * GRID_GAP
            for i, b in enumerate(row):
                button(p, b, x + (grid_w - w) // 2 + i * (col + GRID_GAP), y + r * (20 + GRID_GAP))
    items.append((grid_w, len(rows) * (20 + GRID_GAP) - GRID_GAP, grid))

    total = sum(h for _, h, _ in items) + SPACING * (len(items) - 1)
    room = H - HEADER - FOOTER
    shown = min(total, room)
    inner = Image.new("RGBA", (W, max(total, 1)))
    p, y = Painter(fonts, inner), 0
    for w, h, draw in items:
        draw(p, (W - w) // 2, y)
        y += h + SPACING

    img = ImageEnhance.Brightness(bg.resize((W, H)).filter(ImageFilter.GaussianBlur(4))).enhance(0.38).convert("RGBA")
    img.alpha_composite(inner.crop((0, 0, W, shown)), (0, min(HEADER + CONTENT_TOP, H - FOOTER - shown)))
    p = Painter(fonts, img)
    title = flatten(screen["title"])
    p.line(title, (W - p.width(title)) // 2, (HEADER - LINE) // 2)
    button(p, screen["exit"], (W - screen["exit"]["width"]) // 2, H - FOOTER + (FOOTER - 20) // 2)
    print(f"{name:16} content {total:3} px of {room}{'  scrolls by ' + str(total - room) if total > room else ''}")
    return img


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--client", required=True, help="Minecraft client .jar (for the vanilla font)")
    a.add_argument("--dump", default=ROOT / "build/ui-dump.json", type=Path)
    a.add_argument("--out", default=ROOT / "build/ui-preview", type=Path)
    a.add_argument("--size", default="480x270", help="screen in GUI pixels; 480x270 is 1080p at GUI scale 4, the tightest common case")
    a.add_argument("--zoom", type=int, default=3)
    a.add_argument("--lang", default="")
    o = a.parse_args()
    size = tuple(int(v) for v in o.size.split("x"))
    fonts, problems = Fonts(o.client), []
    bg = Image.open(ROOT / "art/site-top.jpg").convert("RGB")
    o.out.mkdir(parents=True, exist_ok=True)
    for s in json.loads(o.dump.read_text()):
        if o.lang and s["lang"] != o.lang:
            continue
        img = render(s, fonts, size, bg, problems)
        img.convert("RGB").resize((img.width * o.zoom, img.height * o.zoom), Image.NEAREST).save(o.out / f"{s['id']}.{s['lang']}.png")
    for font, c in sorted(fonts.missing):
        print(f"note: U+{ord(c):04X} {c} is not in {font}; the game draws it with Unifont")
    for p in problems:
        print("problem:", p)
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
