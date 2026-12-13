#!/usr/bin/env python3
"""Draws the 16 x 16 sprites of every dish in food.yml, the tray and the table locator (docs/FOOD-BOULEVARD.md).

A drawing is a grid of at most 14 x 14 regions: a b c d are the colours of the dish, upper case is the same colour one
tone darker, digits 1 2 3 4 are highlights of a b c d. Light (top left), shadow and the outline are added here.
Output: everything the plugin adds to the server pack, in src/main/resources/pack: item textures, models and definitions in
assets/nibiru/*/food10/, menu cards (3x) in assets/food10/textures/cards/. Run from anywhere: python3 plugins/nibiru-food/tools/icons.py [--sheet out.png]
"""
import colorsys, json, pathlib, sys
import yaml
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[1]
PACK = ROOT / 'src/main/resources/pack/assets/nibiru'
CARDS = ROOT / 'src/main/resources/pack/assets/food10/textures/cards'

ART = {
'burger': '''
....aaaaaa....
..aa1aaa1aaa..
.aa1aaaaaa1aa.
aaaaaa1aaaaaaa
aaaaaaaaaaaaaa
dddddddddddddd
bbdbbbddbbbdbb
BbbbBbbbBbbbbB
bBbbbbBbbbbBbb
cccccccccccccc
.CccCcccCccCc.
aaaaaaaaaaaaaa
.AAaaaaaaaaAA.''',
'tower': '''
...aaaaaaaa...
..aa1aaa1aaa..
.aaaaaaaaaaaa.
.bbbbbbbbbbbb.
.dddddddddddd.
.cccCccccCccc.
.aaaaaaaaaaaa.
.bbBbbbbBbbbb.
.ddddbbddddbb.
.cCcccCccccCc.
.aaaaaaaaaaaa.
.aaaaaaaaaaaa.
..AAaaaaaaAA..''',
'nuggets': '''
...aaaa.......
..aa1aaa......
.aa1aaaaa.aaa.
.aaAaaaaaaa1aa
.aaaaaAaaa1aaa
..aaaaaaaaaAaa
...aaaaAaaaaa.
....aa1aaaaaa.
...aa1aaaAa...
..aaaaAaaaa...
..aaaaaaaaA...
...aaaaaaa....
.....bb.......
....bbbb......''',
'fries': '''
..a..aa...a...
..a.aaa.a.aa..
.aa.aaa.a.aa..
.aaaaaaaaaaaa.
.aaaaaaaaaaaa.
.aAaaAaaAaaAa.
.bbaAaaAaaAbb.
.bbbbaaaabbbb.
.bbbbbbbbbbbb.
.bbbbccccbbbb.
..bbccccccbb..
..bbbccccbbb..
..bbbbbbbbbb..
..BBbbbbbbBB..''',
'sundae': '''
......aa......
.....a1aa.....
....a1aaaa....
...aaaaaaca...
...a1aaacca...
..aaaaaaaaaa..
..a1acaaaaaa..
.aaacaaaaaaaa.
.bbbbbbbbbbbb.
..b2bbbbbbbb..
..b2bbbbbbbb..
...b2bbbbbb...
...bbbbbbbb...
....BBBBBB....''',
'cup': '''
........cc....
.......cc.....
.......c......
..aaaaacaaaa..
.aaaaaaaaaaaa.
..bbbbbbbbbb..
..bb2bbbbbbb..
..b2bddddbbb..
..b2ddddddbb..
..b2ddddddbb..
..b2bddddbbb..
...b2bbbbbb...
...bbbbbbbb...
...BBBBBBBB...''',
'bucket': '''
...aa..aaa....
..aaaaaa1aaa..
.aa1aaaaaaaaa.
.aaaaAaaaaAaa.
bbbbbbbbbbbbbb
bbbbbbbbbbbbbb
.cccbbbcccbbb.
.cccbbbcccbbb.
.cccbbbcccbbb.
..ccbbbcccbb..
..ccbbbcccbb..
..ccbbbcccbb..
..ccbbbcccbb..
...CBBBCCCB...''',
'wing': '''
.........bb...
........bb....
...aaaaab.....
..aa1aaaaa....
.aa1aaaaaaa...
.a1aaaaaAaa...
.aaaaaaAaaa...
..aaaaaaaaaa..
...aaaaaaaaaa.
.....AaaaAaaa.
.......aaaaaa.
........aaaab.
..........bbbb
...........bb.''',
'strips': '''
..........aa..
.........a1aa.
........a1aaa.
..aa...a1aaa..
.a1aa.a1aAa...
.a1aaa1aaa....
.aaAaaaaa.....
.aaaaaAa..aa..
..aAaaa..a1aa.
..aaaaaaa1aaa.
...aaaaa1aAa..
....aaaaaaa...
.....aaaaa....
......AAa.....''',
'corn': '''
......aaa.....
.....a1aaa....
....aa1aAaa...
....a1aaaaa...
....aaAa1aa...
...baa1aaaab..
...ba1aaAaab..
...bbaaaaabb..
..bbbaA1aabbb.
..bbbbaaabbbb.
..bbBbbabbBbb.
...bbbBbbBbb..
....bbbbbbb...
.....BBbBB....''',
'rings': '''
...aaaaaa.....
..a1aaaaaa....
.a1aa..aaaa...
.aaa....aaa...
.aaa....aaaaa.
.aaaa..aaa1aaa
..aaaaaaa1aaaa
...aaaaaaa..aa
......aaa....a
......aaa....a
......aaaa..aa
.......aaaaaaa
........AAaaA.''',
'coconut': '''
.........cc...
...dd...cc....
..dddd.cc.....
..ddd.cc......
.bbbbbbbbbbb..
.bbb2bbbbbbb..
aaaaaaaaaaaaa.
aa1aaaaaaaaaa.
a1aaaaAaaaaaa.
a1aaaaaaaAaaa.
.aaaAaaaaaaa..
.aaaaaaaAaaa..
..aaaaaaaaa...
....AAAAA.....''',
'pizza': '''
..aaaaaaaaaa..
.aa1aa1aa1aaa.
.aaaaaaaaaaaa.
..bbbbbbbbbb..
..bbccbbbbbb..
..b2ccbbccbb..
...bbbbbccb...
...b2bbbbbb...
....bdbbbb....
....bbbccb....
.....bbcc.....
.....b2bb.....
......bb......
......bb......''',
'calzone': '''
..............
.....aaaaa....
...aa1a1aaaa..
..a1aaaaaaaaa.
.a1aaAaaAaaaa.
.aaaaAaaAaaaaa
aaaaaaaaaaaaaa
aaaaAAAAAaaaaa
aaaaAaaaAaaaaa
.abaabaabaaba.
..bbbbbbbbbb..
..............''',
'loaf': '''
..........aaa.
........aa1aaa
.......a1aabaa
......aabaa2aa
.....a1aabaaa.
....aabaa2aa..
...a1aabaaa...
..aabaa2aa....
.a1aabaaa.....
.aaaa2aa......
.aaaaaa.......
..AAAa........''',
'sub': '''
..........aaa.
........aa1aaa
.......a1aaaaa
......a1aaaabd
.....a1aaaabdc
....a1aaaabdcA
...a1aaaabdcAa
..a1aaaabdcAa.
.a1aaaabdcAa..
.aaaaabdcAa...
.aaaabdcAa....
..aabdcAa.....
...bdcAa......
....cAa.......''',
'cookie': '''
....aaaaaa....
..aa1aaaaaaa..
.aa1aabbaaaaa.
.a1aaabbaaaaa.
aa1aaaaaaabbaa
aaabbaaaaabbaa
aaabbaabbaaaaa
aaaaaaabbaaaaa
aaaaaaaaaaaaAa
.aabbaaaabbaa.
.aabbaaaabbaa.
..aaaaaaaaaA..
....AAaaAA....''',
'taco': '''
....dbdcbb....
...bbcbbdcbb..
..dbaaaaaabcb.
..baa1aaaaabd.
.ca1aaaaaaaab.
.ba1aaAaaaaaac
ba1aaaaaaaaaab
baaaaaaaaAaaad
aa1aaaaaaaaaaa
aaaaAaaaaaaaaa
aaaaaaaaAaaaaa
.AaaaaaaaaaaA.''',
'burrito': '''
..........bb..
........bbcdb.
.......aabdcb.
......a1aabbaa
.....a1aaaaaaa
....a1aaaAaaa.
...ddaaaAaaa..
..d4dddaaaa...
.d4ddddda.....
.dddddddd.....
.ddddddd......
..DDdddd......
....DDD.......''',
'nachos': '''
......a.......
.....a1a..a...
..a..aaaaa1a..
.a1a.aAaaaaaa.
.aaaaaaaabbaa.
a1aaabbbbbbba.
aabbbbb2bbbcaa
.bbcb2bbbbbbb.
.bbbbbbbcbbbb.
dddddddddddddd
.dd4ddddddddd.
.ddddddddddDd.
..DDddddddDD..''',
'quesadilla': '''
.............a
...........aaa
.........a1aaa
.......a1aaAaa
.....a1aaaaaaa
...a1aaAaaaaaa
.a1aaaaaaaAaaa
aaaaAaaaaaaaaa
bbbbbbbbbbbbbb
cbbdbbcbbbdbbc
bbbbbbbbbbbbbb
aaaaaaaaaaaaaa
AAaaAAaaAAaaAA''',
'churros': '''
...aa..aa.....
..a1a.a1a..aa.
..a1a.a1a.a1a.
..aAa.aAa.a1a.
..a1a.a1a.aAa.
..aAa.aAa.a1a.
..a1a.a1a.aAa.
.bbbbbbbbbbbb.
.b2bbbbbbbbbb.
.bb2bbccbbbbb.
..bbbccccbbb..
..bbbbccbbbb..
..bbbbbbbbbb..
...BBBBBBBB...''',
'mug': '''
...1...1......
....1...1.....
...1...1......
..............
.bbbbbbbbb....
.bcccccccbaaa.
.baaaaaaabaaa.
.a1aaaaaaa..a.
.a1addddaa..a.
.a1addddaa..a.
.a1aaaaaaaaaa.
.a1aaaaaaaaa..
..aaaaaaaa....
..AAAAAAAA....''',
'frappe': '''
........cc....
......bbc.....
....bb2bbb....
...b2bbbcbb...
..bbbbbbbbbb..
.dddddddddddd.
..aaaaaaaaaa..
..a1aaaaaaaa..
..a1bbbbaaaa..
..a1bbbbaaaa..
...a1aaaaaa...
...a1aaaaaa...
...aaaaaaaa...
....AAAAAA....''',
'croissant': '''
.....aaaa.....
...aa1aaaaa...
..a1aAaaAaaa..
.a1aaAaaAaaaa.
.aaaaAaaaAaaa.
aaaAaaaaaAaAaa
aaaAaaaaaaaAaa
aaAaa....aaaAa
aaAa......aaaa
aaaa......aaaa
.aaa......aaa.
..aa......aA..''',
'muffin': '''
.....aaaa.....
...aa1aaaaa...
..a1aaacaaaa..
.a1acaaaaacaa.
.aaaaaaaaaaaa.
.aaacaaacaaaa.
.AAaaaaaaaaAA.
..b2bBbbBbbB..
..b2bBbbBbbB..
..b2bBbbBbbB..
...bbBbbBbb...
...bbBbbBbb...
...BBBBBBBB...''',
'donut': '''
....bbbbbb....
..bb2bbcbbbb..
.b2bcbbbbbdbb.
.b2bbbbdbbbbb.
bb2bb....bbcbb
bcbb......bbbb
bbbb......bdbb
bbbbb....bbbbb
abbbbbcbbbbbba
aabbdbbbbcbbaa
.aaabbbbbbaaa.
.aaaaaaaaaaaa.
..AaaaaaaaaA..
....AAAAAA....''',
'bun': '''
....bbbbbb....
..bb2bbbbbbb..
.b2bbbbbbbbbb.
.b2bbbbbbbbbb.
bb2bbbbbbbbbbb
bbbbbabbbbabbb
abbaaaabbaaaba
aaaaaaaaaaaaaa
a1aaaaaaaaaccc
aaaaaaaaaaaccc
.aaaaaaaaaaac.
..AAaaaaaaAA..''',
'box': '''
.aaaaaaaaaaaa.
a1aaaaaaaaaaaa
a1bbb1ccc1dddA
abb2b1c3c1d4dA
abb.b1c.c1d.dA
abbbb1ccc1dddA
a111111111111A
accc1ddd1bbb.A
ac.c1d.d1b.b.A
accc1ddd1bbb.A
aaaaaaaaaaaaaA
a1aaaaaaaaaaaa
aaaaaaaaaaaaaA
.AAAAAAAAAAAA.''',
'salad': '''
...bb..bbb....
..b2bbbb2bcc..
.bbcc.bbbbccb.
.b2ccbb2bbbbbb
bbbbbbbbccb2bb
b2bbccbbccbbbb
aaaaaaaaaaaaaa
a1aaaaaaaaaaaa
.a1aaaaaaaaaa.
.a1aaaddaaaaa.
..aaaaddaaaa..
...aaaaaaaa...
....AAAAAA....''',
'balls': '''
.....aaa......
....a1aaa.....
....aaaAa.....
....aAaaa.....
..aaaaaaaaa...
.a1aaa.a1aaa..
.aaaAa.aaaAa..
.aAaaa.aAaaa..
ccaaacccaaaccc
.bbbbbbbbbbbb.
.b2bbbbbbbbbb.
..bbbbbbbbbb..
...BBBBBBBB...''',
'soup': '''
....1...1.....
...1...1......
....1...1.....
..............
.aaaaaaaaaaaa.
abbbbbcbbbbbba
abb2bbbbbcbbba
aabbbcbbbbbbaa
a1aaaaaaaaaaaa
.a1aaaaaaaaaa.
.a1aaddddaaaa.
..aaaaaaaaaa..
...AAAAAAAA...''',
'saorma': '''
...bb.cb......
..bbcbbbdc....
..cbdbbcbba...
..aabcbbaaa...
..a1aaaaaaa...
..a1aaAaaaa...
...aaaaaaaa...
...a1aAaaaa...
..dddddddddd..
..d4ddddddd...
...d4ddcddd...
...dd4ddddd...
....ddddddd...
....DDDDDD....''',
'baclava': '''
......cc......
.....cc3c.....
....aaaaaa....
..aa1aaccaaa..
aa1aaaaaaaaaaa
bbaaaaaaaaaabb
aabbbaaaabbbaa
bbaaabbbbaaabb
aabbbaaaabbbaa
.BaaabbbbaaaB.
...bbaaaabb...
.....bbbb.....''',
'tray': '''
..............
..............
..............
..............
aaaaaaaaaaaaaa
a1bbbbbbbbbbaa
a1b2bbbbbbbbaa
.a1bbbbbbbbaa.
.aaaaaaaaaaaa.
..AAAAAAAAAA..''',
'locator': '''
...aaaaaaaa...
..a1aaaaaaaa..
..abbbbbbbba..
..ab2bbbbbba..
..abbccccbba..
..abbccccbba..
..abbbbbbbba..
..aaaaaaaaaa..
....a1aaaa....
.....aaaa.....
.....aaaa.....
...dddddddd...
..dd4ddddddd..
..DDDDDDDDDD..''',
}

BUN, MEAT, LEAF, CHEESE, RED = '#d98f3c', '#74402a', '#6fb53a', '#ffc93c', '#d13a2c'
CRUST, CREAM, CHOC, PAPER, WOOD = '#d08a3c', '#f6ead2', '#6a3d26', '#f4efe6', '#9a6a3c'
ART |= {
'cheese': '''
..............
..........aa..
........a1aaa.
......aaaaaaa.
....a1aabbaaa.
..aaaaaabbaaaa
.aaaaaaaaaaaaa
bbbbbbbbbbbbbb
aaaBBaaaaaaBBa
aaaBBaaaBaaBBa
aaaaaaaaaaaaaa
aaaaBBaaaaBaaa
aaaaaaaaaaaaaa''',
'bottle': '''
......bb......
......bb......
.....bbbb.....
......cc......
.....aaaa.....
....a1aaaa....
....a1aaaa....
....cccccc....
....cbbbbc....
....ccbbcc....
....cccccc....
....aaaaaa....
....AAAAAA....''',
'ice': '''
..............
...aaaaaa.....
..a11aaaab....
..a1aaaaab....
..aaaaaaab....
..aaaaaaaaaaaa
..AAAAAa11aaab
....bbba1aaaab
.......aaaaaab
.......aaaaaab
.......AAAAAAb
........bbbbb.''',
'cream': '''
.......c......
......cc......
......aa......
.....a1aa.....
.....aaaa.....
....aAAAaa....
...a11aaaaa...
...aaaaaaaa...
..aaAAAAAaaa..
..a11aaaaaaa..
.aaaaaaaaaaaa.
.AAaaaaaaaaAA.''',
'bar': '''
..aaaaaaaaaa..
..a1aBa1aBaa..
..aaaBaaaBaa..
..BBBBBBBBBB..
..a1aBa1aBaa..
..aaaBaaaBaa..
..bbbbbbbbbb..
..b2bbbbbbbb..
..bbccccccbb..
..bbccccccbb..
..bbbbbbbbbb..
..BBBBBBBBBB..''',
}
TOPPING = {   # extra: the same
'branza': ('cheese', '#ffcf3a', '#e0a020'), 'sos_iute': ('bottle', '#d8342b', '#4d8f3a', '#fff2d8'), 'dublu': ('tower', BUN, LEAF, MEAT, CHEESE),
'cartofi': ('fries', '#ffc94a', '#c8202a', CHEESE), 'gheata': ('ice', '#bfe8ff', '#7cb8e0'), 'frisca': ('cream', '#fffaf0', '#e8dcc8', '#d8342b'),
'ciocolata': ('bar', CHOC, '#c8202a', '#ffe9b0'),
}
DISH = {   # dish: drawing, then its colours a b c d
'mac_cub': ('burger', BUN, LEAF, MEAT, CHEESE), 'creeper_nuggets': ('nuggets', '#7dbb4a', RED),
'mcpickaxe': ('burger', '#c97a34', LEAF, '#d9a04a', PAPER), 'cartofi_lava': ('fries', '#ff9a2e', '#c8202a', CHEESE),
'mcfulg': ('sundae', '#eef6ff', '#c8202a', CHOC), 'cola_redstone': ('cup', PAPER, '#c8202a', '#f2f2f2', CHEESE),
'galeata_cub': ('bucket', '#c97a2c', '#e4002b', PAPER), 'aripi_phantom': ('wing', '#b8662c', CREAM),
'strips_crocant': ('strips', '#dc9a3c'), 'sandvis_gaina': ('burger', '#e0a050', LEAF, '#c97a2c', PAPER),
'porumb_pixel': ('corn', '#ffcf3a', LEAF), 'ceai_colonel': ('cup', PAPER, '#d98a34', '#e4002b', '#fff4e0'),
'uapar_kong': ('tower', BUN, LEAF, MEAT, RED), 'banana_burger': ('burger', '#ffd84a', '#f6e7a8', MEAT, LEAF),
'inele_liana': ('rings', '#d9983a'), 'cartofi_jungla': ('fries', '#f2c14a', '#4d8f3a', '#f28c28'),
'coroana_dubla': ('tower', '#e8b03a', RED, MEAT, CHEESE), 'cocos_king': ('coconut', '#7a4a2c', CREAM, '#f28c28', LEAF),
'pizza_palarie': ('pizza', CRUST, CHEESE, RED, LEAF), 'quattro_slime': ('pizza', CRUST, '#b6dc6a', '#7dbb4a', CHEESE),
'pizza_ghast': ('pizza', CRUST, '#ffe2a0', '#d8342b', '#f2f2f2'), 'calzone_creeper': ('calzone', '#8fbf54', '#5f9a3c'),
'paine_usturoi': ('loaf', '#dca24c', '#7fae4a'), 'limonada_joben': ('cup', PAPER, '#ffe04a', '#2f6b3a', '#fff7c0'),
'sub_30': ('sub', BUN, LEAF, RED, CHEESE), 'metrou_ton': ('sub', '#e0b060', LEAF, '#f2b0a0', '#f0e6d0'),
'vagon_veggie': ('sub', '#b98a4a', '#5fae3a', '#f08a2c', '#9fd65a'), 'chiftele_express': ('sub', BUN, RED, MEAT, CHEESE),
'fursec_peron': ('cookie', '#d39a54', CHOC), 'ceai_abonament': ('cup', PAPER, '#2f9e44', '#ffd43b', '#ffd43b'),
'taco_bloc_clasic': ('taco', '#f0b840', LEAF, RED, CHEESE), 'burrito_obsidian': ('burrito', '#e8d0a0', LEAF, RED, '#4a3a78'),
'nachos_lava': ('nachos', '#f0c04a', '#ff8a1f', RED, '#8e3fd1'), 'quesadilla_patrata': ('quesadilla', '#e6bc74', CHEESE, RED, LEAF),
'churros_pixel': ('churros', '#c9823a', '#8e3fd1', '#ff6fb5'), 'apa_jamaica': ('cup', PAPER, '#b03a8e', '#8e3fd1', '#f0a0d8'),
'latte_latrat': ('mug', '#f3e9d8', '#f7f2e8', '#b9814c', '#0b7a4b'), 'frappuham': ('frappe', '#b9814c', '#f7f2e8', '#0b7a4b', '#e6efe8'),
'espresso_os': ('mug', '#0b7a4b', '#0f9a5e', '#4a2a1a', '#f3e9d8'), 'croissant_cuminte': ('croissant', '#dc9a44'),
'briosa_labuta': ('muffin', '#d9a05a', '#0b7a4b', '#4a5ab8'), 'ciocolata_catel': ('mug', '#c8703a', '#f7f2e8', CHOC, '#f7f2e8'),
'gogoasa_magar': ('donut', '#d9a05a', '#ff7ab8', '#ffffff', '#ffd43b'), 'gogoasa_galaxie': ('donut', '#8a5a3c', '#4a3fb0', '#25d6c8', '#ff8ad0'),
'boston_bloc': ('bun', '#dca050', CHOC, '#ffe9a0'), 'cutie_gogosi': ('box', '#ffa5cb', '#ff5fa2', CHOC, '#ff8a1f'),
'cafea_ihaa': ('cup', PAPER, '#8a5a3c', '#ff5fa2', '#ff8a1f'), 'shake_copita': ('frappe', '#ff9ac2', '#fff2f6', '#ff5fa2', '#ffe0ec'),
'sandvis_timid': ('sub', '#d9a860', '#7ccf3a', '#f7a8c4', '#fff2d0'), 'salata_rosie': ('salad', PAPER, '#7ccf3a', '#e0483a', '#f7a8c4'),
'wrap_sfios': ('burrito', '#f0dcae', '#7ccf3a', '#e0483a', '#f7a8c4'), 'falafel_soptit': ('balls', '#a8783a', '#7ccf3a', '#9be05a'),
'supa_discreta': ('soup', '#f3e9d8', '#f08a3c', '#7ccf3a', '#f7a8c4'), 'limonada_menta': ('cup', PAPER, '#a8e06a', '#f7a8c4', '#4fae4a'),
'saorma_mare': ('saorma', '#e8c488', '#b5693a', LEAF, '#5b4bdb'), 'saorma_gaura': ('saorma', '#5a4a6a', '#25d6c8', '#ff8ad0', '#2c2450'),
'falafel_meteorit': ('balls', '#8a5230', '#5b4bdb', '#ff8a1f'), 'cartofi_saturn': ('fries', '#ffc94a', '#5b4bdb', '#25d6c8'),
'baclava_nebuloasa': ('baclava', '#e0a040', '#b06a2c', '#8fd04a'), 'iaurt_lactee': ('cup', '#e6ecff', '#5b4bdb', '#25d6c8', '#f4f6ff'),
}
EXTRA = {'tray': ('tray', '#b8452f', '#d8683c'), 'locator': ('locator', '#3a3f58', '#12c8b0', '#eafff8', '#6a708c')}


def tone(hexa, step):
    """-2 outline, -1 shadow, 0 midtone, 1 highlight. Shadows lean to blue, highlights to yellow."""
    r, g, b = (int(hexa[i:i + 2], 16) / 255 for i in (1, 3, 5))
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    target, pull = ((1 / 6, .04) if step > 0 else (2 / 3, .05 * -step))
    if s > .08:
        d = (target - h + .5) % 1 - .5
        h = (h + max(-pull, min(pull, d))) % 1
    v = {1: min(1, v * 1.12 + .07), 0: v, -1: v * .76, -2: v * .42 + .04}[step]
    s = {1: s * .78, 0: s, -1: min(1, s * 1.06 + .03), -2: min(1, s * .95 + .08)}[step]
    return tuple(round(c * 255) for c in colorsys.hsv_to_rgb(h, s, v)) + (255,)


def draw(shape, *colors):
    rows = ART[shape].strip('\n').split('\n')
    assert len(rows) <= 14 and all(len(r) == 14 for r in rows), (shape, [len(r) for r in rows])
    top = (14 - len(rows) + 1) // 2 + 1
    grid = {(x + 1, y + top): c for y, r in enumerate(rows) for x, c in enumerate(r) if c != '.'}
    img = Image.new('RGBA', (16, 16))
    col = lambda c: '1234'.index(c) if c in '1234' else 'abcd'.index(c.lower())
    for (x, y), c in grid.items():
        i = col(c)
        if c in '1234': step = 1
        elif c.isupper(): step = -1
        else:
            up, left = grid.get((x, y - 1)), grid.get((x - 1, y))
            down, right = grid.get((x, y + 1)), grid.get((x + 1, y))
            same = lambda o: o is not None and col(o) == i
            step = 1 if not same(up) and same(down) else -1 if not same(down) and same(up) or right is None else 0
        img.putpixel((x, y), tone(colors[i], step))
    for x in range(16):
        for y in range(16):
            if (x, y) in grid: continue
            near = [grid[p] for p in ((x, y + 1), (x + 1, y), (x - 1, y), (x, y - 1)) if p in grid]
            if near: img.putpixel((x, y), tone(colors[col(near[0])], -2))
    return img


def main():
    menu = yaml.safe_load((ROOT / 'src/main/resources/food.yml').read_text('utf8'))
    ids = [d for r in menu['restaurants'].values() for d in r['dishes']]
    assert len(ids) == len(set(ids)), 'dish ids must be unique over all restaurants'
    missing = [d for d in ids if d not in DISH] + [e for e in menu['extras'] if e not in TOPPING]
    if missing: sys.exit('no drawing for: ' + ', '.join(missing))
    for kind in ('items', 'models/item', 'textures/item'): (PACK / kind / 'food10').mkdir(parents=True, exist_ok=True)
    CARDS.mkdir(parents=True, exist_ok=True)
    sheet = Image.new('RGBA', (12 * 18, 6 * 18), '#8b8b8b')
    for name, spec in TOPPING.items(): draw(*spec).resize((48, 48), Image.NEAREST).save(CARDS / f'food_{name}.png')
    for n, (name, spec) in enumerate([(d, DISH[d]) for d in ids] + list(EXTRA.items()) + list(TOPPING.items())):
        img = draw(*spec)
        if n < 72: sheet.alpha_composite(img, (n % 12 * 18 + 1, n // 12 * 18 + 1))
        if name in TOPPING: continue
        img.save(PACK / f'textures/item/food10/{name}.png')
        (PACK / f'models/item/food10/{name}.json').write_text(json.dumps(
            {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'nibiru:item/food10/{name}'}}) + '\n')
        (PACK / f'items/food10/{name}.json').write_text(json.dumps(
            {'model': {'type': 'minecraft:model', 'model': f'nibiru:item/food10/{name}'}}) + '\n')
        if name in DISH: img.resize((48, 48), Image.NEAREST).save(CARDS / f'food_{name}.png')
    if '--sheet' in sys.argv:
        sheet.resize((sheet.width * 6, sheet.height * 6), Image.NEAREST).save(sys.argv[sys.argv.index('--sheet') + 1])
    print(len(ids), 'dishes')


main()
