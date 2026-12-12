"""Generate the festival cast in the 64x64 player UV layout. Run from any directory."""
from pathlib import Path
from PIL import Image, ImageDraw
from bbkit import ramp

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'resourcepack/assets/nibiru/textures/entity/npc'
PREVIEW = ROOT / 'docs/img/npc/cast.png'
# name, arm width, complexion, hair, shirt, detail, uniform
CAST = """
staff_1 4 2 0 472968 ff5fb0 badge
staff_2 3 4 3 e03ac8 43e0ff badge
waiter_1 4 3 1 eeddc4 583862 apron
waiter_2 3 1 4 f5f1ea 217574 apron
bartender_1 3 5 0 299182 f5b014 apron
security_1 4 5 0 293052 dbef55 patrol
chef_1 4 1 5 ebdacf a63343 apron
lifeguard_1 4 3 2 cd394d f5f1ea cross
coach_1 4 4 0 207681 f5b014 zip
dj_1 3 2 6 302353 43e0ff decks
artist_1 4 1 1 832f64 f5b014 zip
artist_2 3 4 2 5336a7 ff5fb0 stars
parent_1 4 2 5 3676ab e9cd84 stripe
parent_2 3 3 0 a44961 f6d686 stars
kid_1 4 5 1 f5b014 7946aa stripe
kid_2 3 1 4 4da99f ff8a3d stars
teen_1 4 0 1 447581 e58b38 zip
teen_2 3 3 6 e38577 583375 stripe
teen_3 4 4 0 7042b7 6ff3bf decks
teen_4 3 2 2 b63480 ffc46a zip
bulbuc 3 5 0 24dbbe 472464 bubbles
transilvampira 4 2 2 b28aff 392458 fangs
emagie 4 0 1 ffa25e 472464 bolt
ladita 3 3 4 b4de52 56354b basket
opa 3 4 6 ff71b6 352046 lens
"""
MARKS = dict(bubbles=['  ##','  ##','##  ','##  '], fangs=['####','#  #','#  #'],
             bolt=['  ##',' ## ','####','  # '], basket=[' ## ','#  #','####',' ## '],
             lens=[' ## ','#  #','#  #',' ## '], cross=[' ## ','####','####',' ## '],
             stars=[' #  ','### ',' # #','  ##'])


def make(i, row):
    name, width, tone, style, cloth, trim, role = row.split()
    w = int(width)
    skin = ramp('f4cbad e6ac84 d19164 b6744f 915239 673b30'.split()[int(tone)], contrast=.68)
    hair = ramp('352332 613825 dca44b 873869 ad4f2c 908897 563783'.split()[int(style)])
    shirt, accent = ramp(cloth), ramp(trim)
    pants = ramp(['313250', '364868', '63415c', '3d5260'][i % 4])
    im = Image.new('RGBA', (64, 64))
    d = ImageDraw.Draw(im)

    def rect(x, y, a, b, color):
        d.rectangle((x, y, x+a-1, y+b-1), color)

    def box(x, y, a, b, depth, colors):
        rect(x+depth, y, a, depth, colors[3])
        rect(x+depth+a, y, a, depth, colors[0])
        for length, light in [(depth, 1), (a, 2), (depth, 1), (a, 2)]:
            rect(x, y+depth, length, b, colors[light])
            rect(x, y+depth, length, 1, colors[3])
            rect(x, y+depth+b-1, length, 1, colors[0])
            x += length

    box(0, 0, 8, 8, 8, hair)
    rect(25, 13, 6, 2, hair[1])
    rect(2, 12, 2, 2, skin[1])
    rect(20, 12, 2, 2, skin[1])
    rect(8, 10, 8, 6, skin[2])
    rect(8, 10, 8, 1, skin[1])
    rect(9, 15, 6, 1, skin[1])
    rect(9, 11, 2, 1, skin[3])
    for x in (9, 13):
        rect(x, 12, 2, 1, '#fff3de')
        rect(x+(x == 9), 12, 1, 1, ['#302036', '#255158', '#493123'][i % 3])
    rect(11, 14, 2, 1, skin[0])
    # Fringe, part, and a second layer of side locks or close-cut curls.
    for x, length in enumerate([[4,3,2,2,2,2,3,4], [6,4,3,3,2,2,2,5],
                                [3,2,2,2,3,3,4,6], [5,3,2,3,3,2,3,5]][i % 4]):
        rect(40+x, 8, 1, length, hair[2 if x < 6 else 1])
    rect(41+i % 3, 8, 3, 1, hair[3])
    if w == 3 and role != 'decks':
        rect(24, 14, 8, 2, hair[1])
        rect(32, 11, 8, 5, hair[1])
        rect(48, 11, 8, 5, hair[1])
    if role in ('patrol', 'decks', 'apron') or name == 'kid_1':
        rect(40, 0, 8, 8, shirt[3])
        rect(32, 8, 32, 2, shirt[2])
        rect(41, 9, 6, 1, accent[2])
        if role == 'decks':
            for x in (2, 2+16):
                rect(32+x, 11, 4, 4, pants[0])
                rect(33+x, 12, 2, 2, accent[3])
    if name in ('artist_1', 'parent_1', 'chef_1', 'transilvampira'):
        rect(8, 15, 8, 1, hair[1])
        for x in (8, 14):
            rect(x, 14, 2, 1, hair[2])

    box(16, 16, 8, 12, 4, shirt)
    rect(22, 20, 4, 1, skin[1])
    rect(23, 21, 2, 1, skin[1])
    rect(20, 22, 1, 8, shirt[1])
    rect(25, 29, 3, 1, shirt[1])
    rect(32, 30, 8, 1, shirt[1])
    if role in MARKS:
        for dy, line in enumerate(MARKS[role]):
            for dx, char in enumerate(line):
                if char == '#':
                    rect(22+dx, 23+dy, 1, 1, accent[1])
    elif role == 'badge':
        for x in (21, 26):
            d.line((x, 20, 23+(x == 26), 25), accent[2])
        rect(23, 25, 2, 3, '#fff1cb')
        rect(23, 27, 2, 1, accent[2])
    elif role == 'apron':
        rect(21, 24, 6, 7, accent[1])
        for x in (21, 26):
            rect(x, 20, 1, 6, accent[2])
        rect(22, 27, 4, 2, accent[2])
    elif role == 'zip':
        rect(23, 22, 1, 9, accent[3])
        rect(24, 22, 1, 9, shirt[0])
        rect(25, 24, 2, 1, accent[2])
    else:
        for y in (23, 26):
            rect(16, y, 24, 1, accent[2])
    for x, y in ((40, 16), (32, 48)):
        box(x, y, w, 12, 4, skin)
        rect(x+4, y, w, 4, shirt[3])
        rect(x, y+4, 8+2*w, 4, shirt[2])
        rect(x, y+7, 8+2*w, 1, shirt[1])
        rect(x, y+13, 8+2*w, 1, accent[2] if x == 40 else skin[1])
    for x, y in ((0, 16), (16, 48)):
        box(x, y, 4, 12, 4, pants)
        rect(x+4, y+6, 2, 1, pants[3])
        rect(x+6, y+10, 2, 1, pants[1])
        rect(x, y+13, 16, 2, pants[0])
        rect(x+4, y+14, 3, 1, accent[2])
        rect(x, y+15, 16, 1, '#ebe2da')
    im.save(OUT / (name+'.png'))
    front = Image.new('RGBA', (16, 32))
    for x, y, a, b, u, v in [(8,8,8,8,4,0),(40,8,8,8,4,0),(20,20,8,12,4,8),
                              (44,20,w,12,4-w,8),(36,52,w,12,12,8),(4,20,4,12,4,20),(20,52,4,12,8,20)]:
        front.alpha_composite(im.crop((x,y,x+a,y+b)), (u,v))
    return name, front


if __name__ == '__main__':
    OUT.mkdir(parents=True, exist_ok=True)
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet = Image.new('RGB', (750, 980), '#19142e')
    for index, data in enumerate(CAST.strip().splitlines()):
        name, person = make(index, data)
        x, y = index % 5 * 150, index // 5 * 196
        piece = person.resize((80, 160), Image.Resampling.NEAREST)
        sheet.paste(piece, (x+35, y+10), piece)
        ImageDraw.Draw(sheet).text((x+75,y+180), name, '#fae9cf', anchor='mm', font_size=14)
    sheet.save(PREVIEW)
