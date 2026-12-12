"""Original 24-pixel badges, logo files and 3:2 LED artwork. No system fonts."""
from pathlib import Path
import re
from PIL import Image, ImageDraw
from bbkit import ramp

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'plugins/nibiru-events/plugin/src/main'
OUT = MAIN / 'resources/screens/brands'
FONT = dict(re.findall(r"""def\('(.)', "([.#]+)"\)""", (MAIN/'java/ro/nibiru/events/screen/PixelFont.java').read_text()))
BRANDS = {
    'bulbuc': ('BULBUC COLA', '#24dbbe', '#7341ab', 'PRINDE STICLA'),
    'transilvampira': ('TRANSILVAMPIRA', '#b28aff', '#37578c', 'SALVEAZA AURUL'),
    'emagie': ('EMAGIE', '#ffa25e', '#285768', 'SORTEAZA COLETE'),
    'ladita': ('LADITA', '#b4de52', '#6d3556', 'RIDICA TURNUL'),
    'opa': ('OPA!', '#ff71b6', '#503a92', 'TINE POZA')}
INK, PAPER, GOLD = '#201632', '#fff4da', '#ffcc52'


def label(d, x, y, text, size, c):
    x -= (6*len(text)-1)*size//2
    for ch in text:
        for i, pixel in enumerate(FONT.get(ch, '')):
            if pixel == '#':
                u, v = x + i%5*size, y + i//5*size
                d.rectangle((u,v,u+size-1,v+size-1), c)
        x += 6*size


def mark(key):
    _, a, b, _ = BRANDS[key]
    im = Image.new('RGBA', (24,24))
    d = ImageDraw.Draw(im)
    dark = ramp(a)[0]
    if key == 'bulbuc':  # tilted soda flask with a bubble plume
        d.polygon([(3,14),(10,9),(12,9),(16,5),(19,8),(15,12),(15,15),(8,21),(5,21),(2,18)], a, INK)
        d.line([(4,15),(10,11)], PAPER)
        d.line([(15,5),(19,9)], GOLD, 2)
        d.polygon([(7,12),(10,10),(15,15),(11,18)], b)
        d.ellipse((9,12,12,15), PAPER)
        for x,y,r in [(17,1,1),(20,4,1),(9,2,2),(4,7,1)]:
            d.ellipse((x,y,x+2*r,y+2*r),a)
            d.point((x+1,y),PAPER)
    elif key == 'transilvampira':  # winged vault
        for x in (0,15):
            d.polygon([(x,4),(x+8,8),(x+7,17),(x+4,13),(x+2,14)],a,INK)
        d.rounded_rectangle((5,5,18,18),3,dark,INK)
        d.ellipse((6,6,17,17),a)
        d.ellipse((8,8,15,15),INK)
        d.line((11,9,11,14),GOLD,2)
        d.line((9,11,14,11),GOLD,2)
        for x in (7,14):
            d.polygon([(x,17),(x+2,17),(x+1,21)],PAPER)
    elif key == 'emagie':
        d.polygon([(2,9),(11,6),(21,9),(21,18),(11,22),(2,18)],a,INK)
        d.polygon([(12,12),(20,10),(20,17),(12,21)],dark)
        d.line([(3,9),(11,12),(20,9)],INK)
        d.line((6,11,6,17),PAPER,2)
        d.polygon([(13,0),(14,4),(18,5),(14,6),(12,11),(11,6),(6,5),(11,4)],GOLD)
        d.line((2,4,5,6),PAPER)
        d.line((18,5,21,2),PAPER)
    elif key == 'ladita':
        for x,y in [(3,6),(12,6),(8,4)]:
            d.ellipse((x,y,x+8,y+8),a,INK)
            d.line((x+3,y,x+5,y-2),PAPER)
            d.line((x+2,y+3,x+3,y+2),PAPER)
        d.rectangle((2,11,21,20),GOLD,INK)
        d.line((3,15,20,15),b,2)
        for x in (4,18):
            d.line((x,12,x,19),PAPER,2)
    else:
        d.rounded_rectangle((2,5,20,19),3,a,INK)
        d.rectangle((3,9,19,12),dark)
        d.ellipse((6,7,16,17),PAPER,INK)
        d.ellipse((8,9,14,15),b)
        d.rectangle((9,10,10,11),PAPER)
        d.polygon([(19,0),(20,4),(23,5),(20,6),(19,10),(18,6),(14,5),(18,4)],GOLD)
    return im


def card(key, phase):
    name, a, b, slogan = BRANDS[key]
    im = Image.new('RGB',(192,128),INK)
    d = ImageDraw.Draw(im)
    tones = ramp(b)
    for i in range(-4,14):
        x = i*20
        d.polygon([(x,0),(x+20,0),(x-44,128),(x-64,128)],tones[min(3,max(0,i//3))])
        d.line((x,0,x-64,128),tones[max(0,min(3,i//3-1))])
    for i in range(10):
        x,y = (i*37+phase*13)%186, (i*27+phase*8)%86+5
        d.line((x-2,y,x+2,y),a)
        d.line((x,y-2,x,y+2),a)
    # A scalloped medallion and a ticket footer.
    x = [96,54,46,96][phase]
    d.ellipse((x-41,6,x+41,88),INK,a,2)
    icon = mark(key).resize((72,72),Image.Resampling.NEAREST)
    im.paste(icon,(x-36,10),icon)
    if phase in (1,2):
        lines = slogan.split() if phase == 1 else ['JOACA','PENTRU','PUNCTE']
        for k,line in enumerate(lines):
            u,v = 141 if phase == 1 else 132, 42-11*(len(lines)-1)+k*22
            s = 2 if len(line)<=7 else 1
            label(d,u+1,v+2,line,s,INK)
            label(d,u,v,line,s,GOLD if k==len(lines)-1 else PAPER)
    d.rectangle((0,92,191,127),INK)
    d.rectangle((0,92,191,94),a)
    caption = 'BRAVO!' if phase == 3 else name
    label(d,96,103,caption,min(3,180//(6*len(caption))), GOLD if phase==3 else a)
    if phase==2:  # decorative arcade tile, no encoded data
        for y in range(9):
            for x in range(9):
                if (x*x+y*5+x*y)%7<3:
                    d.rectangle((169+2*x,69+2*y,170+2*x,70+2*y),PAPER)
    return im


if __name__ == '__main__':
    OUT.mkdir(parents=True,exist_ok=True)
    sheet = Image.new('RGB',(4*192,5*128))
    for row,key in enumerate(BRANDS):
        mark(key).resize((192,192),Image.Resampling.NEAREST).save(OUT/f'demo-{key}.png')
        for phase in range(4):
            art = card(key,phase)
            art.save(OUT/f'{key}-{phase}.png')
            sheet.paste(art,(192*phase,128*row))
    sheet.save(ROOT/'docs/img/brand-loops.png')
