"""Art of the full-screen menus (480 x 270 canvas), used by make_ui_pack.py. Everything is drawn 1:1 and fully opaque."""
import math, random
from pathlib import Path
from PIL import Image, ImageDraw

ART = Path(__file__).resolve().parent.parent / "art"
INK, NIGHT, DEEP, PLUM, VIOLET, LILAC = "#12081f", "#1a0e30", "#26144a", "#3d2070", "#7a3bd0", "#b68cff"
PINK, BERRY, GOLD, SUN, ORANGE, CYAN, WHITE = "#ff5fb0", "#c42a8a", "#f5b014", "#ffe27a", "#ff8a3d", "#43e0ff", "#ffffff"


def rgb(h, a=255):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(rgb(a), rgb(b)))


def new(w, h, c=None):
    return Image.new("RGBA", (w, h), rgb(c) if c else (0, 0, 0, 0))


def notch(im, n=3):
    """Cuts stepped corners, the usual pixel-art rounding."""
    for i in range(n):
        for j in range(n - i):
            for x, y in ((i, j), (im.width - 1 - i, j), (i, im.height - 1 - j), (im.width - 1 - i, im.height - 1 - j)):
                im.putpixel((x, y), (0, 0, 0, 0))
    return im


def sky():
    """One pixel wide, stretched over the whole window: a band every two or three rows."""
    stops = [(0, "#0d0620"), (.35, "#2a1260"), (.6, "#6a1f8a"), (.78, "#c93a8f"), (.9, "#ff7a4a"), (1, "#ffb04a")]
    im = new(1, 90)
    for y in range(90):
        t = y / 89
        for (a, ca), (b, cb) in zip(stops, stops[1:]):
            if t <= b:
                im.putpixel((0, y), mix(ca, cb, (t - a) / (b - a)))
                break
    return im


def dusk():
    """Calmer sky behind pages with a lot of text."""
    im = new(1, 90)
    for y in range(90):
        im.putpixel((0, y), mix("#0d0620", "#3a1a6e", (y / 89) ** 1.4))
    return im


def stars(seed, w=250, h=130):
    r, im = random.Random(seed), new(w, h)
    for _ in range(46):
        x, y, c = r.randrange(2, w - 2), r.randrange(2, h - 2), rgb(r.choice([WHITE, WHITE, LILAC, SUN, CYAN]))
        im.putpixel((x, y), c)
        if r.random() < .18:
            for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): im.putpixel((x + a, y + b), mix("#6a1f8a", WHITE, .45))
    return im


def sea():
    """Sea and beach at the bottom: two tiles side by side, 512 px."""
    im, d, r = new(512, 74), None, random.Random(4)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 511, 73), fill=rgb("#2b1763"))
    for y in range(0, 34):
        d.line((0, y, 511, y), fill=mix("#4a2a9a", "#22115a", y / 33))
    for _ in range(150):
        y = r.randrange(1, 33); x, n = r.randrange(512), 2 + y // 4 + r.randrange(4)
        d.line((x, y, x + n, y), fill=rgb(r.choice(["#ff8a5a", "#e0609a", "#7a4ad0", "#7a4ad0", "#43a0e0"])))
    shore = [34 + round(3 * math.sin(x / 37) + 2 * math.sin(x / 13)) for x in range(512)]
    for x, y in enumerate(shore):
        d.line((x, y - 2, x, y - 1), fill=rgb("#e8d8ff"))
        d.line((x, y, x, 73), fill=rgb("#7a4a78"))
        d.line((x, y, x, y + 2), fill=rgb("#b87a8a"))
    for _ in range(170):
        x, y = r.randrange(511), r.randrange(42, 73)
        d.line((x, y, x + r.randrange(1, 4), y), fill=rgb(r.choice(["#8a5a84", "#693e6c", "#693e6c"])))
    return im


def crowd():
    """People from behind at the very front, hands up. 512 px."""
    im, r = new(512, 44), random.Random(11)
    d = ImageDraw.Draw(im)
    x = -4
    while x < 512:
        h, c = r.randrange(16, 27), rgb(r.choice([INK, "#1a0c2c", "#170a28"]))
        top = 44 - h
        d.rectangle((x + 2, top, x + 9, top + 7), fill=c)
        d.rectangle((x, top + 9, x + 11, 43), fill=c)
        d.line((x + 2, top, x + 9, top), fill=rgb(r.choice([PINK, VIOLET, ORANGE, BERRY])))
        pose = r.random()
        for side, ax in ((0, x - 2), (1, x + 11)):
            if pose < .3 or pose < .55 and side:
                lift = r.randrange(8, 13)
                d.rectangle((ax, top - lift + 8, ax + 2, top + 12), fill=c)
                if r.random() < .3:
                    d.rectangle((ax, top - lift + 2, ax + 3, top - lift + 7), fill=rgb(INK)); d.rectangle((ax + 1, top - lift + 3, ax + 2, top - lift + 6), fill=rgb(CYAN))
        x += r.randrange(12, 17)
    return im


def panel(w, h, head=0):
    """Dark plate with a violet frame; `head` px on top are the coloured title strip."""
    im = new(w, h, INK)
    d = ImageDraw.Draw(im)
    d.rectangle((1, 1, w - 2, h - 4), fill=rgb(VIOLET))
    d.line((2, 1, w - 3, 1), fill=rgb(LILAC))
    d.rectangle((3, 3, w - 4, h - 6), fill=rgb(NIGHT))
    for y in range(3, h - 5, 4):                                   # quiet weave so big plates are not flat
        for x in range(3 + (y // 4 % 2) * 4, w - 4, 8): d.line((x, y, min(x + 1, w - 4), y), fill=rgb("#20123a"))
    d.line((1, h - 3, w - 2, h - 3), fill=rgb(PLUM))
    if head:
        for y in range(3, head):
            d.line((3, y, w - 4, y), fill=mix("#5a2aa0", "#3d2070", (y - 3) / (head - 3)))
        for x in range(3, w - 3):
            c = mix(PINK, GOLD, x / w)
            d.line((x, head, x, head + 1), fill=c)
        for i in range(0, 26, 5):                                   # slanted light on the right end of the strip
            d.line((w - 14 - i, 4, w - 14 - i - (head - 6) // 2, head - 2), fill=rgb("#7a4ac0"))
    return notch(im)


def button(w, h, look):
    """A thick key: `normal`, `hover`, or `main` (the one the page wants pressed)."""
    top, body, low, edge, shine = {
        "normal": ("#5a2ea0", "#4a2488", "#2c1458", "#7a4ac8", "#9a6ae8"), "main": ("#e0409a", "#c42a8a", "#7a1458", "#ff7ac0", "#ffb0da"),
        "hover": ("#8f3fd0", "#7a2cb4", "#a8620a", "#f5b014", "#ffe27a"), "row": ("#2c1850", "#2c1850", "#1a0c34", "#3d2470", "#4a2e86"),
    }[look]
    im = new(w, h, INK)
    d = ImageDraw.Draw(im)
    d.rectangle((1, 1, w - 2, h - 2), fill=rgb(low))
    d.rectangle((1, 1, w - 2, h - 5), fill=rgb(edge))
    d.rectangle((2, 2, w - 3, h - 6), fill=rgb(body))
    d.rectangle((2, 2, w - 3, 2 + (h - 8) // 2), fill=rgb(top))
    d.line((3, 1, w - 4, 1), fill=rgb(shine))
    return notch(im, 2)


def card(w, h, look):
    edge, fill, foot, shine = {"normal": (VIOLET, "#2a1652", "#3d2070", LILAC), "hover": (GOLD, "#5a1f7a", "#c42a8a", SUN)}[look]
    im = new(w, h, INK)
    d = ImageDraw.Draw(im)
    d.rectangle((1, 1, w - 2, h - 4), fill=rgb(edge))
    d.rectangle((3, 3, w - 4, h - 6), fill=rgb(fill))
    for i in range(5):                                              # floodlight behind the picture
        x = w // 2 - 26 + i * 13
        d.polygon([(w // 2 - 3 + i, 3), (w // 2 - 1 + i, 3), (x + 4, h - 22), (x - 4, h - 22)], fill=mix(fill, edge, .16))
    d.rectangle((3, h - 22, w - 4, h - 6), fill=rgb(foot))
    d.line((3, h - 23, w - 4, h - 23), fill=rgb(edge))
    d.line((3, 1, w - 4, 1), fill=rgb(shine))
    d.line((1, h - 3, w - 2, h - 3), fill=mix(edge, INK, .5))
    return notch(im)


def cursor():
    rows = ["#..........", "##.........", "#p#........", "#pp#.......", "#ppp#......", "#pppp#.....", "#ppppp#....", "#pppppp#...", "#ppppppp#..",
            "#wppppppp#.", "#wpppp#####", "#wpp#pp#...", "#wp#.#pp#..", "#w#..#pp#..", "##....#pp#.", "......#pp#.", ".......##.."]
    im = new(13, 19)
    for y, row in enumerate(rows):                                  # shadow first
        for x, c in enumerate(row):
            if c != ".": im.putpixel((x + 2, y + 2), rgb(INK))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": im.putpixel((x, y), rgb({"#": INK, "p": SUN if y < 9 else GOLD, "w": WHITE}[c]))
    return im


def logo(scale_word):
    """The site's wordmark with a thick shadow."""
    word = scale_word
    im = new(word.width + 6, word.height + 6)
    def ghost(c, dx, dy):
        im.paste(Image.new("RGBA", word.size, rgb(c)), (dx, dy), word.getchannel("A"))
    for dx in range(5):
        for dy in range(5): ghost(INK, dx, dy)
    for dx, dy in ((2, 4), (3, 4), (2, 3), (3, 3)): ghost(BERRY, dx, dy)
    im.alpha_composite(word, (1, 1))
    return im


def slot(w, h, look):
    im = new(w, h, INK)
    d = ImageDraw.Draw(im)
    d.rectangle((1, 1, w - 2, h - 2), fill=rgb({"empty": "#24143f", "full": "#43217a", "hover": "#6a1f7a"}[look]))
    d.rectangle((1, 1, w - 2, h - 2), outline=rgb({"empty": "#38205f", "full": VIOLET, "hover": GOLD}[look]))
    return notch(im, 2)


def site(w, h):
    im = Image.open(ART / "site-top.jpg").convert("RGB").resize((w, h), Image.BOX)
    im = im.quantize(48, method=Image.MEDIANCUT, dither=Image.NONE).convert("RGBA")
    frame = new(w + 6, h + 8, INK)
    d = ImageDraw.Draw(frame)
    d.rectangle((1, 1, w + 4, h + 5), fill=rgb(GOLD))
    d.line((1, h + 5, w + 4, h + 5), fill=rgb("#a8620a"))
    d.rectangle((2, 2, w + 3, h + 3), fill=rgb(INK))
    frame.paste(im, (3, 3))
    return notch(frame)


def pin(look):
    """White so the colour of the place tints it; the dark part stays dark."""
    rows = ["..#####..", ".#wwwww#.", "#wwwwwww#", "#ww###ww#", "#ww###ww#", "#wwwwwww#", ".#wwwww#.", "..#www#..", "...#w#...", "....#...."]
    im = new(9, 10)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": im.putpixel((x, y), rgb(INK if c == "#" else WHITE if look == "normal" else SUN))
    return im


def you():
    im = new(13, 13)
    d = ImageDraw.Draw(im)
    d.ellipse((0, 0, 12, 12), fill=rgb(INK)); d.ellipse((1, 1, 11, 11), fill=rgb(WHITE)); d.ellipse((2, 2, 10, 10), fill=rgb(BERRY)); d.ellipse((4, 4, 8, 8), fill=rgb(SUN))
    return im


def toggle(on):
    im = new(30, 16, INK)
    d = ImageDraw.Draw(im)
    d.rectangle((1, 1, 28, 14), fill=rgb("#3fae4a" if on else "#4a3a5f"))
    d.line((2, 1, 27, 1), fill=rgb("#7fe08a" if on else "#6a567f"))
    x = 16 if on else 2
    d.rectangle((x, 2, x + 11, 13), fill=rgb(INK)); d.rectangle((x + 1, 2, x + 10, 12), fill=rgb("#e8e0f5")); d.line((x + 1, 2, x + 10, 2), fill=rgb(WHITE))
    d.line((x + 1, 12, x + 10, 12), fill=rgb("#a89ac0"))
    return notch(im, 2)


def map_card():
    """Folded map for the main menu."""
    im = new(44, 36)
    d = ImageDraw.Draw(im)
    for i in range(3):
        x, o = 2 + i * 13, (0, 3, 0)[i]
        d.polygon([(x, 3 + o), (x + 13, 6 - o), (x + 13, 33 - o), (x, 30 + o)], fill=rgb(["#f0d8a0", "#d8b878", "#f0d8a0"][i]), outline=rgb(INK))
    d.line([(6, 24), (13, 17), (20, 21), (28, 12), (36, 15)], fill=rgb(BERRY), width=2)
    d.rectangle((7, 8, 12, 12), fill=rgb("#5ea818")); d.rectangle((19, 10, 24, 14), fill=rgb("#4fa0e0")); d.rectangle((30, 22, 36, 26), fill=rgb("#5ea818"))
    im.alpha_composite(tint(pin("normal"), PINK), (31, 4))
    return im


def pass_card():
    im = new(38, 40)
    d = ImageDraw.Draw(im)
    d.rectangle((3, 1, 34, 38), fill=rgb(INK)); d.rectangle((4, 2, 33, 37), fill=rgb(BERRY)); d.rectangle((4, 2, 7, 37), fill=rgb("#8a1a60"))
    d.line((8, 2, 33, 2), fill=rgb(PINK))
    d.ellipse((13, 9, 28, 24), outline=rgb(SUN)); d.ellipse((16, 12, 25, 21), fill=rgb(GOLD)); d.line((11, 18, 30, 14), fill=rgb(SUN))
    d.line((13, 29, 28, 29), fill=rgb(GOLD)); d.line((15, 32, 26, 32), fill=rgb(GOLD))
    return im


def tint(im, c):
    """What the game does with the text colour."""
    k, out = rgb(c), im.copy()
    px = out.load()
    for y in range(im.height):
        for x in range(im.width):
            p = px[x, y]
            px[x, y] = tuple(p[i] * k[i] // 255 for i in range(3)) + (p[3],)
    return out


def equalizer(frame):
    r = random.Random(frame * 7 + 1)
    im = new(19, 11)
    d = ImageDraw.Draw(im)
    for i in range(5):
        h = r.randrange(3, 11)
        for y in range(h):
            d.line((i * 4, 10 - y, i * 4 + 2, 10 - y), fill=rgb(PINK if y < 4 else ORANGE if y < 8 else SUN))
    return im


def everything(wordmark):
    """name -> picture. Pictures wider or taller than a font glyph (256) are split by the caller."""
    art = {"sky": sky(), "dusk": dusk(), "stars0": stars(1), "stars1": stars(2), "stars2": stars(3), "sea": sea(), "crowd": crowd(),
           "cursor": cursor(), "logo": logo(wordmark), "pixel": new(1, 1, WHITE), "site": site(300, 203),
           "you": you(), "pin": pin("normal"), "pin.hover": pin("hover"), "toggle.on": toggle(True), "toggle.off": toggle(False),
           "card_map": map_card(), "card_passport": pass_card()}
    for name, size in {"page": (440, 222), "side": (124, 206), "tag": (248, 22), "note": (214, 78)}.items():
        art[f"panel.{name}"] = panel(*size, head=24 if name == "page" else 0)
    for name, (w, h) in {"big": (200, 26), "mid": (134, 22), "small": (100, 22), "row": (248, 20), "wide": (248, 22), "chip": (60, 20)}.items():
        looks = ("row", "hover") if name == "row" else ("normal", "main", "hover")
        for look in looks: art[f"button.{name}.{look}"] = button(w, h, look)
    for look in ("normal", "hover"): art[f"card.{look}"] = card(104, 84, look)
    for look in ("empty", "full", "hover"): art[f"slot.{look}"] = slot(64, 48, look)
    for i in range(4): art[f"eq{i}"] = equalizer(i)
    for f in sorted((ART / "sprites").glob("*.png")): art[f"sprite.{f.stem}"] = Image.open(f).convert("RGBA")
    return art
