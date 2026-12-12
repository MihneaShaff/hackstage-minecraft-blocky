"""Plan view from the bundled station and anchor coordinates (run with Pillow)."""
from pathlib import Path
import re
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT/'plugins/nibiru-events/plugin/src/main/resources'
OUT = ROOT/'docs/img/hypeplay/layout.png'


def rows(name):
    for key, fields in re.findall(r'^  (\w+): \{([^}]+)\}', (RES/name).read_text(), re.M):
        yield key, dict(pair.split(': ', 1) for pair in fields.split(', '))


anchors = dict(rows('zones.yml'))
img = Image.new('RGB',(1016,842),'#151328')
d = ImageDraw.Draw(img)
pink, cyan, white, gold = '#ff71b6','#43e0ff','#f5f1ea','#ffd05a'


def text(x,y,value,color=white,size=14,anchor='lm'):
    d.text((x,y),value,color,font=ImageFont.load_default(size),anchor=anchor)


def loc(x,z,upper):
    return 32+(x-108)*12+upper*435, 139+(z-56)*12


def box(x,z,x2,z2,color,upper):
    a,b = loc(x,z,upper)
    u,v = loc(x2,z2,upper)
    d.rectangle((a-5,b-5,u+5,v+5),color)


text(32,38,'HYPE PLAY    /    FLOOR GUIDE',white,28)
text(980,40,'NORTH  ^      1 square = 1 block',cyan,14,'rm')
for up in (0,1):
    text(32 if not up else 556,94,'01   COURT + ARCADE    /    Y 80' if not up else '02   LOUNGE    /    Y 84',pink,18)
    box(116,56,142,104,pink,up)
    box(117,57,141,103,'#242440',up)
    for x in range(117,142):
        for z in range(57,104):
            box(x,z,x,z,'#332c50' if x not in [127,131] else '#734675',up)
    if not up:
        box(128,56,130,56,cyan,up)
        box(116,67,116,69,cyan,up)
        text(*loc(129,58,up),'Entry',cyan,12,'mm')
        text(*loc(112,68,up),'Entry >',cyan,12,'mm')
    else:
        for x in [123,135]:
            box(x-2,74,x+2,75,'#ad6093',up)
            text(*loc(x,74.5,up),'Sofa',white,12,'mm')
    box(120,87,122,90,gold,up)
    text(*loc(121,89,up),'UP' if not up else 'DN','#191933',14,'mm')
    for z in [56,64,80,96,104]:
        text(*loc(143,z,up),str(z),cyan,12)
    for x in [116,129,142]:
        text(*loc(x,106,up),str(x),cyan,12,'mm')
for key, data in rows('hypeplay.yml'):
    a = anchors[data['anchor']]
    x,z = (int(float(a[k]))+int(data[k]) for k in ('x','z'))
    u,v = loc(x,z,int(a['y']=='84'))
    name = data['label']
    if key=='board':
        name='Daily top 3'
    half = max(18, int(d.textlength(name, font=ImageFont.load_default(11))/2)+2)
    d.rounded_rectangle((u-half,v-12,u+half,v+12),4,cyan if key!='shootout' else gold)
    text(u,v,name,'#18112d',11,'mm')
    text(u,v+22,f'{x}, {z}',white,12,'mm')
text(32,794,'Coordinates show X, Z at the centre of each station. The gold stair joins both levels.',white,16)
OUT.parent.mkdir(exist_ok=True,parents=True)
img.save(OUT)
