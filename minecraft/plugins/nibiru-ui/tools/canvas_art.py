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


SKY = [(0, "#1f9fb8"), (.2, "#4cc8cc"), (.38, "#a6e4d6"), (.47, "#ffeed4"), (.56, "#ffd0c4"), (.66, "#ff9fb8"), (.78, "#ff8a7a"), (.9, "#ffb058"), (1, "#ffe08a")]


def sunrise():
    """One pixel wide, stretched over the whole window: turquoise above, pink, orange at the horizon (row 66 of 90)."""
    im = new(1, 90)
    for y in range(90):
        t = min(1, y // 2 * 2 / 66)                                  # two rows a tone: bands, not a smooth gradient
        for (a, ca), (b, cb) in zip(SKY, SKY[1:]):
            if t <= b:
                im.putpixel((0, y), mix(ca, cb, (t - a) / (b - a)))
                break
    return im


def sun():
    """Half out of the sea: disc in four tones with a halo of blocks."""
    w, h = 148, 84                                                  # the last 8 rows are behind the sea, which moves a little
    im, cx, cy = new(w, h), w / 2 - .5, h - 2
    for y in range(h):
        for x in range(w):
            r = math.hypot(x // 2 * 2 + .5 - cx, y // 2 * 2 + .5 - cy)        # 2 x 2 blocks
            c = "#fffbe0" if r < 38 else "#fff0a0" if r < 47 else "#ffdc6a" if r < 54 else None
            if c is None and r < 66: c = "#ffcf7a" if r < 60 or (x // 2 + y // 2) % 2 else None
            elif c is None and r < 78 and (x // 2) % 2 == 0 and (y // 2) % 2 == 0: c = "#ffc08a"
            if c: im.putpixel((x, y), rgb(c))
    return im


def cloud(seed, w, h):
    """Flat Minecraft clouds made of blocks, lit from below by the sun."""
    r, im = random.Random(seed), new(w, h)
    d, x = ImageDraw.Draw(im), 0
    d.rectangle((4, h - 10, w - 5, h - 5), fill=rgb("#fff4ee"))
    while x < w - 20:
        n, top = r.randrange(3, 7) * 4, r.randrange(0, max(1, (h - 10) // 4 + 1)) * 4
        d.rectangle((x + 4, top, min(w - 5, x + n + 8), h - 6), fill=rgb("#fff4ee")); x += n
    px = im.load()
    for x in range(w):                                              # pink belly
        low = max((y for y in range(h) if px[x, y][3]), default=-1)
        for k, c in ((0, "#ff9fb8"), (1, "#ff9fb8"), (2, "#ffc4c8"), (3, "#ffc4c8")):
            if low - k >= 0 and px[x, low - k][3]: px[x, low - k] = rgb(c)
    return im


SHIPS = {
    "saucer": ("............gggg............", "..........ggwwcccg..........", ".........gwwccccccg.........", "........gwccccccccbg........",
               ".....llllllllllllllllll.....", "...llllvvvvvvvvvvvvvvvvvv...", ".lllvvvvvvvvvvvvvvvvvvvvddd.", "lvvyyvvvyyvvvyyvvvyyvvvyyddd",
               ".dddddddddddddddddddddddddd.", "...kkkkkkkkkkkkkkkkkkkkkk...", "........kkooookkooookk......", ".........fyyf..fyyf........."),
    "shuttle": ("..pp........................", "..ppp.......................", "..mppp......................", "..mmppp.....................",
                "yo.wwwwwwwwwwwwwww..........", "yyowwwwwwwwwwwwwwwww........", "fyyosssbbwwbbwwbbwwwgcc.....", "yyoosssbbssbbssbbsswgccss...",
                "yo.ssssssssssssssssssssssss.", "...kkmmmmmmmmkkkkkkkkkkkk...", "....mmmmmm..................", "...mmmm....................."),
    "pod": ("......kkkk......", "....kmmmmppk....", "...kmmmwwmppk...", "..kmmgccccgppk..", "..kmgcwwcccgpk..", "..kmgcwccccgpk..", "..kmmgccccgppk..",
            "..kkmmggggppkk..", ".koo.kkkkkk.ook.", ".ky..........yk.", "..f..........f.."),
}


def ship(rows):
    tones = {"l": "#e0d4ff", "v": "#a98ae8", "d": "#6a48b8", "k": "#3d2070", "g": "#2a7fa0", "c": "#7ae8ff", "w": "#ffffff", "y": SUN, "o": ORANGE, "f": "#fff6c8",
             "p": "#c42a8a", "m": PINK, "s": "#c8cce0", "b": "#2f7bff"}
    im = new(max(map(len, rows)) + 2, len(rows) + 2)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": im.putpixel((x + 1, y + 1), rgb(tones[c]))
    px, src = im.load(), im.copy().load()
    for y in range(im.height):
        for x in range(im.width):
            if not src[x, y][3] and any(0 <= x + a < im.width and 0 <= y + b < im.height and src[x + a, y + b][3] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = rgb("#4a2a6a")
    return im


def sea():
    """Morning sea and sand at the bottom: two tiles side by side, 512 px."""
    im, d, r = new(512, 74), None, random.Random(4)
    d = ImageDraw.Draw(im)
    for y in range(0, 40, 2): d.rectangle((0, y, 511, y + 1), fill=mix("#ff9f8a", "#2aa8c0", min(1, y / 12)) if y < 12 else mix("#2aa8c0", "#1a86a8", (y - 12) / 28))
    for _ in range(210):
        y = r.randrange(1, 36); x, n = r.randrange(512), 2 + y // 4 + r.randrange(5)
        d.line((x, y, x + n, y), fill=rgb(r.choice(["#ffe6a8", "#ffd0c4", "#7ae0e0", "#7ae0e0", "#4cc8cc", "#167a9c"])))
    shore = [36 + round(3 * math.sin(x / 512 * math.tau * 2) + 2 * math.sin(x / 512 * math.tau * 6)) for x in range(512)]
    for x, y in enumerate(shore):
        d.line((x, y - 4, x, y - 3), fill=rgb("#7ae8e0")); d.line((x, y - 2, x, y - 1), fill=rgb(WHITE))
        d.line((x, y, x, 73), fill=rgb("#f4d8a0")); d.line((x, y, x, y + 2), fill=rgb("#d8b074"))
    for _ in range(190):
        x, y = r.randrange(511), r.randrange(44, 73)
        d.line((x, y, x + r.randrange(1, 4), y), fill=rgb(r.choice(["#ffe8bc", "#e2c084", "#e2c084"])))
    return im


def glitter():
    """The road of light from the sun to the beach."""
    im, r = new(90, 34), random.Random(9)
    d = ImageDraw.Draw(im)
    for y in range(0, 34, 2):
        half = 12 + y
        for _ in range(5):
            x = 45 + r.randrange(-half, half) // 2 * 2
            d.line((max(0, x - r.randrange(2, 7)), y, min(89, x + r.randrange(2, 7)), y), fill=rgb(r.choice(["#fff6c8", "#ffe27a", "#ffcf7a"])))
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


def tile(look):
    """A destination. The normal one is grey, because the colour of the neighbourhood tints it."""
    w, h, im = 56, 62, new(56, 62)
    d = ImageDraw.Draw(im)
    body, shine, foot, low = ("#8a8a8a", "#ffffff", "#4a4a4a", "#2a2a2a") if look == "normal" else ("#8f3fd0", SUN, BERRY, "#7a1458")
    d.rectangle((1, 0, w - 2, h - 2), fill=rgb(INK if look == "normal" else GOLD)); d.rectangle((2, 1, w - 3, h - 3), fill=rgb(body))
    for y in range(1, 42, 2): d.rectangle((2, y, w - 3, y + 1), fill=mix(body, "#c8c8c8" if look == "normal" else "#c86ae0", y / 42))
    d.rectangle((2, 42, w - 3, h - 4), fill=rgb(foot)); d.line((2, h - 3, w - 3, h - 3), fill=rgb(low)); d.line((2, 1, w - 3, 1), fill=rgb(shine))
    for x, y in ((1, 0), (w - 2, 0), (1, h - 2), (w - 2, h - 2)): im.putpixel((x, y), (0, 0, 0, 0))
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
    art = {"sky": sunrise(), "sun": sun(), "glitter": glitter(), "cloud0": cloud(3, 96, 26), "cloud1": cloud(8, 72, 22), "cloud2": cloud(15, 120, 30), "sea": sea(),
           "cursor": cursor(), "logo": logo(wordmark), "pixel": new(1, 1, WHITE), "site": site(300, 203),
           "you": you(), "pin": pin("normal"), "pin.hover": pin("hover"), "toggle.on": toggle(True), "toggle.off": toggle(False),
           "tile": tile("normal"), "tile.hover": tile("hover"), "card_warp": Image.open(ART / "cards/arrows.png").convert("RGBA"), "card_map": map_card(), "card_passport": pass_card()}
    for name, size in {"page": (440, 222), "side": (124, 206), "tag": (248, 22), "note": (214, 78),
                       "head": (326, 50), "coin": (98, 22), "part": (50, 22), "keys": (140, 20), "greet": (222, 38), "name": (236, 24), "warp": (438, 30)}.items():
        art[f"panel.{name}"] = panel(*size, head=24 if name == "page" else 0)
    for name, (w, h) in {"big": (200, 26), "mid": (134, 22), "small": (100, 22), "row": (248, 20), "wide": (248, 22), "chip": (60, 20), "five": (88, 22), "key": (22, 22), "back": (25, 50)}.items():
        looks = ("row", "hover") if name == "row" else ("normal", "main", "hover")
        for look in looks: art[f"button.{name}.{look}"] = button(w, h, look)
    for look in ("normal", "hover"):
        art[f"card.{look}"] = card(104, 84, look)
        art[f"card.small.{look}"] = card(84, 84, look)
    for look in ("empty", "full", "hover"): art[f"slot.{look}"] = slot(64, 48, look)
    for name, rows in SHIPS.items(): art[f"ship.{name}"] = ship(rows); art[f"ship.{name}.left"] = ship([row.ljust(max(map(len, rows)), ".")[::-1] for row in rows])
    for i in range(4): art[f"eq{i}"] = equalizer(i)
    for f in sorted((ART / "sprites").glob("*.png")): art[f"sprite.{f.stem}"] = Image.open(f).convert("RGBA")
    return art
