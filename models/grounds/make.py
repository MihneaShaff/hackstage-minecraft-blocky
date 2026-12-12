"""Generate all field props, street food counters, item sprites and review sheets."""
import json
import re
import sys
from pathlib import Path
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE.parent))
from festival.make import model, BRANDS, mark, label, INK, PAPER, GOLD
from bbkit import tile, ramp

PACK = ROOT/'resourcepack/assets/nibiru'
OUT = ROOT/'docs/img'
PINK, CYAN, STEEL = '#ff5fb0', '#43e0ff', '#8d93a6'
groups = {'food': [], 'brands': [], 'sports': []}


def save(m, group):
    assert not m.save(HERE/(m.name+'.bbmodel'))
    path = HERE/'preview'/(m.name+'.png')
    m.render(path, yaw=23, pitch=12, size=384, background='#26203f', player=False)
    groups[group].append(path)


def sheet(group, cols):
    paths = groups[group]
    result = Image.new('RGB', (384*cols, 412*((len(paths)+cols-1)//cols)), '#26203f')
    pen = ImageDraw.Draw(result)
    for i, path in enumerate(paths):
        x, y = i%cols*384, i//cols*412
        result.paste(Image.open(path), (x,y))
        label(pen, x+192, y+382, path.stem.split('_',1)[1].upper(), 2, PAPER)
        pen.line((x+44,y+407,x+340,y+407), CYAN if i%2 else PINK, 2)
    (OUT/group).mkdir(parents=True, exist_ok=True)
    result.save(OUT/group/'lineup.png')


def sign(key):
    _, accent, secondary, _ = BRANDS[key]
    m, c = model('route_'+key, accent, secondary)
    badge = tile(INK, 24, 24)
    badge.alpha_composite(mark(key))
    m.material('sign', badge)
    c(-6,0,-5,12,3,10,'case')
    c(-2,3,-2,4,43,4,'trim')
    c(-14,21,-4,28,28,8,'edge')
    c(-12,23,-5,24,24,10,{'north':'sign','south':'sign'},uv='fit')
    c(-12,19,-3,24,2,6,'hot')
    save(m,'brands')


def sprite(key, accent):
    im = Image.new('RGBA',(16,16))
    d = ImageDraw.Draw(im)
    crust, toast, shade, red, leaf = '#f2a448','#ffda7c','#9e5238','#e7444f','#82c64a'
    if key=='burger':
        d.rounded_rectangle((1,2,14,14),4,crust,INK)
        d.line((4,4,10,4),toast,2)
        d.rectangle((1,7,14,11),shade,INK)
        d.line((2,8,13,8),red)
        d.polygon([(1,8),(10,9),(6,11)],GOLD)
        d.line([(1,7),(4,6),(7,7),(11,6),(14,7)],leaf,2)
    elif key=='pizza':
        d.polygon([(1,4),(10,1),(14,6),(4,15)],crust,INK)
        d.polygon([(3,5),(11,4),(12,6),(4,13)],toast)
        d.line([(2,4),(9,2),(13,5)],shade,2)
        for x,y in [(4,5),(8,6),(5,9)]:
            d.ellipse((x,y,x+2,y+2),red)
    elif key=='langos':
        d.ellipse((0,3,15,14),shade,INK)
        d.ellipse((1,3,14,12),crust)
        d.polygon([(2,8),(6,4),(11,5),(13,8),(8,11),(4,10)],toast)
        for x,y in [(5,6),(9,8),(4,9)]:
            d.line((x,y,x+2,y-1),PAPER,2)
            d.line((x,y+1,x+1,y+1),leaf)
    elif key=='kurtos':
        d.rounded_rectangle((3,1,12,14),3,crust,INK)
        d.line((5,3,5,12),toast,2)
        for y in (6,9,12):
            d.line((4,y,11,y-2),shade,2)
        d.ellipse((4,1,11,4),shade,toast)
    elif key=='gelato':
        d.polygon([(3,7),(12,7),(8,15)],crust,INK)
        d.line((5,9,9,11),toast)
        for x,y,color in [(6,3,PINK),(2,3,PAPER),(4,0,accent)]:
            d.ellipse((x,y,x+7,y+6),color,INK)
            d.line((x+2,y+2,x+4,y+1),PAPER)
    else:
        coffee = key=='coffee'
        d.polygon([(2,4),(13,4),(11,14),(4,14)],shade if coffee else accent,INK)
        d.line((4,5,5,12),toast if coffee else PAPER)
        d.rectangle((3,7,12,10),crust if coffee else ramp(accent)[1])
        d.line((5,8,8,8),PAPER)
        d.rectangle((2,3,13,5),PAPER,INK)
        if coffee:
            d.line((4,2,11,2),shade,2)
        else:
            d.line([(8,3),(10,0),(13,0)],PINK,2)
            d.ellipse((1,1,6,6),toast if key=='lemonade' else red,INK)
            d.line((3,2,3,4),PAPER)
    return im


def food(i,key,name,price):
    accent = ['#ff9142','#f95759','#ebac37','#b86a4a','#5cd9bc','#f9d947','#e769b4','#bd7244'][i]
    im = sprite(key,accent)
    def asset(path, data):
        p = PACK/path
        p.parent.mkdir(parents=True,exist_ok=True)
        p.write_text(json.dumps(data,indent=2)+'\n')
    path = 'item/food/'+key
    asset('items/food/'+key+'.json',{'model':{'type':'minecraft:model','model':'nibiru:'+path}})
    asset('models/'+path+'.json',{'parent':'minecraft:item/generated','textures':{'layer0':'nibiru:'+path}})
    tex = PACK/('textures/'+path+'.png')
    tex.parent.mkdir(exist_ok=True,parents=True)
    im.save(tex)
    m,c = model('food_'+key,accent,'#47325c')
    board = tile(INK,64,21)
    d = ImageDraw.Draw(board)
    label(d,32,2,name.upper(),1,PAPER)
    label(d,32,12,price.upper(),1,GOLD)
    m.material('sign',board)
    m.material('snack',im)
    truck = i in (0,1,5,7)
    if truck:
        c(-35,3,-10,70,10,32,'edge')
        for x in (-26,14):
            c(x,0,-13,12,12,7,'case')
            c(x+3,3,-14,6,6,1,'trim')
        c(18,13,-10,17,20,31,'edge')
        c(19,18,-11,14,12,1,'case')
        c(19,25,-12,8,4,1,'trim')
        c(30,12,-12,5,4,2,'bulb')
        c(-35,13,18,53,22,4,'trim')
    else:
        c(-34,0,18,68,35,3,'wood')
        c(-33,0,-13,66,14,8,'edge')
        c(-31,3,-14,62,7,1,'wood')
    for x in (-34,14 if truck else 30):
        c(x,13,-11,4,22,4,'trim' if truck else 'wood')
    c(-36,14,-16,51 if truck else 72,2,16,'wood' if truck else 'trim')
    c(-35,16,-14,15,12,6,'case')
    c(-33,18,-15,11,7,1,'hot')
    c(-36,34,-14,72,4,37,'edge')
    c(-37,33,-19,74,5,7,'awning')
    c(-34,38,-11,68,23,5,'case')
    c(-32,39,-12,64,21,1,{'north':'sign'},uv='fit')
    c(-34,61,-12,68,2,7,'hot')
    for x in (-36,20):
        c(x,33,-20,16,16,1,{'north':'snack'},uv='fit')
    for x in (-27,-14,0,14,27):
        c(x-1,31,-16,3,2,3,'bulb')
    save(m,'food')


def garden():
    m,c = model('food_garden',CYAN,'#564285')
    c(-17,11,-7,34,2,14,'wood')
    for x in (-13,10):
        c(x,0,-4,3,11,8,'case')
        c(x,0,-17,3,6,34,'trim')
    for z in (-18,11):
        c(-18,6,z,36,2,7,'wood')
    for x in (-28,26):
        c(x,0,-2,2,53,2,'case')
    c(-28,53,-2,56,1,2,'trim')
    for x in range(-24,25,8):
        h = 5-abs(x)//8
        c(x,53-h,-1,1,h,1,'case')
        c(x-1,49-h,-2,3,4,3,'bulb')
    c(29,0,5,10,14,10,'body')
    c(28,14,4,12,2,12,'edge')
    c(30,16,6,8,1,8,'case')
    save(m,'food')

def sport(key):
    m,c = model('sport_'+key,CYAN,'#553c93')
    mesh = Image.new('RGBA',(6,6))
    d = ImageDraw.Draw(mesh)
    d.line((0,0,5,0),PAPER)
    d.line((0,1,0,5),STEEL)
    m.material('mesh',mesh)
    net = {'north':'mesh','south':'mesh'}
    if key=='goal':
        for x in (-43,40):
            c(x,0,-1,3,44,3,'trim')
            c(x,0,2,3,2,20,'case')
            c(x+1,2,2,1,42,20,{'west':'mesh','east':'mesh'})
        c(-43,44,-1,86,3,4,'trim')
        c(-40,0,21,80,44,1,net)
        c(-40,43,2,80,1,19,{'up':'mesh','down':'mesh'})
        c(-40,45,-2,80,1,1,'hot')
    elif key=='net':
        for x in (-80,77):
            c(x,0,-2,3,19,4,'case')
            c(x,19,-2,3,2,4,'bulb')
        c(-77,0,0,154,15,1,net)
        c(-77,15,-1,154,2,3,'trim')
        c(-77,17,0,154,1,1,'edge')
    elif key=='racket':
        c(-2,0,-2,4,11,4,'case')
        c(-3,1,-3,6,2,6,'edge')
        c(-7,11,-1,14,2,3,'edge')
        c(-7,27,-1,14,2,3,'edge')
        for x in (-8,6):
            c(x,13,-1,2,14,3,'edge')
        c(-6,13,0,12,14,1,net)
    elif key=='bench':
        for x in (-16,12):
            c(x,0,-4,4,7,9,'case')
            c(x,7,5,4,11,2,'trim')
        c(-19,7,-5,38,2,10,'wood')
        c(-19,12,3,38,6,2,'body')
        c(-19,18,3,38,1,2,'hot')
    elif key=='hoop':
        c(-5,0,-6,10,3,12,'case')
        c(-2,3,-2,4,56,4,'trim')
        c(-2,55,-23,4,4,21,'case')
        c(-16,46,-25,32,20,2,'body')
        for x in (-8,7):
            c(x,49,-26,1,10,1,'hot')
        c(-8,59,-26,16,1,1,'hot')
        for z in (-40,-26):
            c(-8,47,z,16,2,2,'ball')
            c(-6,37,z,12,10,1,net)
        for x in (-8,6):
            c(x,47,-38,2,2,12,'ball')
    elif key=='board':
        for x in (-29,25):
            c(x,0,-2,4,34,4,'trim')
        c(-37,32,-3,74,25,6,'case')
        for y in (31,57):
            c(-38,y,-4,76,1,8,'hot')
        for x in (-36,34):
            c(x,33,-4,2,23,1,'body')
    else:
        size = {'football':8,'basketball':8,'padel':5}[key]
        color = {'football':'#dddced','basketball':'#ff8a3d','padel':'#c3ef43'}[key]
        tones = ramp(color)
        # Centred moving trackers use the ball centre as origin.
        for face,mid in [('up',3),('down',1),('side',2)]:
            faceart = Image.new('RGBA',(size,size),tones[mid])
            d = ImageDraw.Draw(faceart)
            d.line((0,0,size-1,0),tones[mid+1])
            d.line((0,size-1,size-1,size-1),tones[mid-1])
            if key=='football':
                d.polygon([(2,3),(4,2),(5,4),(4,5),(2,5)],INK)
                for x in (0,6):
                    d.rectangle((x,0,x+1,1),INK)
            elif key=='basketball':
                d.line((3,0,3,7),INK)
                d.line((0,4,7,4),INK)
                d.arc((-5,0,1,7),-90,90,INK)
                d.arc((6,0,12,7),90,270,INK)
            else:
                d.line((0,2,4,1),PAPER)
            m.material(face,faceart)
        c(-size/2,-size/2,-size/2,size,size,size,{'up':'up','down':'down','side':'side'},uv='fit')
    save(m,'sports')


if __name__=='__main__':
    for key in BRANDS:
        sign(key)
    rows = (ROOT/'plugins/nibiru-events/plugin/src/main/resources/food.yml').read_text(encoding='utf8')
    for i, row in enumerate(re.findall(r'"(\w+) \| (.+?) \| (\d+ lei)"',rows)):
        food(i,*row)
    garden()
    for key in ('goal','hoop','net','board','bench','racket','football','basketball','padel'):
        sport(key)
    sheet('food',3)
    sheet('sports',3)
    sheet('brands',5)
