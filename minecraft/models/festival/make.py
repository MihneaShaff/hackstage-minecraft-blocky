"""Booths and Hype Play furniture, in bbkit's north-facing frame."""
import sys
from pathlib import Path
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1]/'tools'))
from bbkit import Model, tile
from make_brand_art import BRANDS, mark, label, INK, PAPER, GOLD
from PIL import ImageDraw


def model(name, accent, secondary):
    m = Model(name)
    for mat, kind, color in [('body','painted',secondary),('edge','metal',accent),
                             ('case','metal','#353249'),('trim','metal','#bfc1d1'),
                             ('wood','planks','#b98a55'),('hot','neon',accent),
                             ('bulb','neon','#ffda7c'),('ball','painted','#ff8a3d')]:
        m.paint(mat,kind,color)
    m.stripes('awning','fabric',[accent,PAPER],5)
    b = m.bone('frame')
    def part(x,y,z,w,h,d,mat,**kw):
        b.cube((x,y,z),(x+w,y+h,z+d),mat,light=15 if mat in ('hot','bulb') or isinstance(mat,dict) and mat.get('north') in ('game','sign') else 0,**kw)
    return m,part


def save(m):
    m.save(HERE/(m.name+'.bbmodel'))
    m.render(HERE/'preview'/(m.name+'.png'),yaw=26,pitch=14,size=480)


def booth(key):
    title,a,b,_ = BRANDS[key]
    m,c = model('stand_'+key,a,b)
    # Centre of the 3x2 map wall is two blocks behind the anchor.
    c(-36,0,29,72,49,6,'body')
    badge = tile(INK,24,24)
    badge.alpha_composite(mark(key))
    m.material('badge',badge)
    sign = tile(INK,90,11)
    label(ImageDraw.Draw(sign),45,2,title,1,a)
    m.material('sign',sign)
    for x in (-48,24):
        c(x,14,27,24,24,10,{'north':'badge','south':'badge','*':'edge'},uv='fit')
        c(x+8,0,30,7,54,4,'case')
        c(x+4,40,26,16,5,12,'bulb')
        c(x+10,54,31,2,21,2,'trim')
        c(x+12 if x>0 else x-5,60,31,15,14,1,'awning')
    c(-45,51,28,90,11,8,{'north':'sign','south':'sign','*':'case'},uv='fit')
    c(-46,49,26,92,2,12,'hot')
    c(-21,0,-6,42,13,12,'wood' if key=='ladita' else 'body')
    c(-23,13,-8,46,2,16,'edge')
    c(-19,3,-7,38,2,1,'hot')
    if key=='bulbuc':
        c(-38,46,9,76,3,17,'awning')
        for x,h in [(-19,11),(12,8)]:
            c(x,15,-3,6,h,6,'edge')
            c(x+1,15+h,-2,4,3,4,'trim')
            c(x+1,18+h,-2,4,2,4,'bulb')
    elif key=='transilvampira':
        for x in (-34,22):
            c(x,0,5,12,42,12,'case')
            c(x-1,42,4,14,5,14,'edge')
            c(x+3,47,7,6,9,8,'hot')
        c(-18,15,-4,12,12,9,'trim')
        c(-16,17,-5,8,8,1,'case')
        c(-14,19,-6,4,4,1,'bulb')
    elif key=='emagie':
        for x,y,z in [(20,0,-5),(32,0,-3),(23,11,-4),(-17,15,-5)]:
            c(x,y,z,11,11,11,'wood')
            c(x+4,y,z-1,3,11,1,'edge')
        c(-25,62,30,50,5,4,'hot',rotation=(0,0,8))
    elif key=='ladita':
        c(-40,44,-8,80,4,34,'awning')
        for x in (-38,34):
            c(x,0,-6,4,44,4,'wood')
        for x in (-31,21):
            c(x,0,-4,10,12,12,'wood')
            c(x+1,12,-2,5,5,5,'ball')
            c(x+5,12,2,4,4,4,'edge')
    else:
        for x in (-36,28):
            c(x,0,3,8,37,8,'edge')
            for y in range(3,36,7):
                c(x+2,y,2,4,4,1,'bulb')
        c(-20,15,-2,11,8,5,'case')
        c(-17,16,-4,6,6,2,'hot')
        c(-12,23,-2,3,2,3,'bulb')
    m.mask_seams()
    save(m)


def furniture(key):
    m,c = model('hp_'+key, '#ff5fb0' if key in ['photo','dance','claw','console'] else '#43e0ff','#53258c')
    if key in ('arcade', 'console'):
        width, height = (14, 10) if key == 'arcade' else (22, 12)
        screen = tile(INK, width, height)
        pen = ImageDraw.Draw(screen)
        if key == 'arcade':
            for y, row in enumerate([' #    # ', '  ####  ', ' ##  ## ', '########', '# #### #', ' #    # ']):
                for x, ch in enumerate(row):
                    if ch == '#':
                        pen.point((3+x, 1+y), '#43e0ff')
            pen.line((1,8,7,8), GOLD)
            pen.line((10,8,12,8), '#ff5fb0')
        else:
            pen.ellipse((9,1,13,5),GOLD)
            pen.polygon([(0,8),(5,3),(10,8),(16,2),(21,7),(21,10),(0,10)],'#8a3ffc')
            pen.rectangle((0,8,21,11),'#28406b')
            for x in range(1,21,5):
                pen.line((x,9,x+2,9),'#43e0ff')
            pen.line((0,11,21,11),'#ff5fb0')
        m.material('game', screen)
    if key in ('arcade','claw','photo'):
        c(-10,0,-8,20,10,16,'body')
        c(-10,10,6,20,22,2,'case')
        for x in (-10,8):
            c(x,10,-8,2,22,14,'edge')
        c(-10,32,-8,20,3,16,'hot')
        c(-8,10,-9,16,2,9,'trim')
        if key=='arcade':
            c(-8,15,0,16,14,3,'case',rotation=(-10,0,0))
            c(-7,17,-1,14,10,1,{'north':'game','*':'hot'},rotation=(-10,0,0),origin=(0,22,1),uv='fit')
            for x in (2,5):
                c(x,12,-7,2,1,2,'bulb')
            c(-6,12,-7,2,3,2,'case')
            c(-7,15,-8,4,3,4,'ball')
        elif key=='claw':
            for x in (-7,-2,3):
                c(x,12,-5,4,5,5,'ball' if x==-2 else 'edge')
            c(-1,26,-2,2,6,2,'trim')
            for x in (-4,2):
                c(x,22,-2,2,5,3,'trim',rotation=(0,0,22.5 if x<0 else -22.5))
        else:
            c(-6,18,3,12,9,3,'trim')
            c(-3,19,1,6,6,2,'case')
            c(-2,20,0,4,4,1,'hot')
            c(3,27,2,3,2,3,'bulb')
    elif key=='hoop':
        c(-3,0,4,6,35,5,'case')
        c(-15,28,1,30,15,3,'edge')
        c(-7,29,0,14,9,1,'case')
        for x in (-7,5):
            c(x,29,-11,2,2,11,'ball')
            for z in (-10,-7,-4):
                c(x,23,z,1,6,1,'trim')
        c(-5,29,-11,10,2,2,'ball')
        c(-5,29,-2,10,2,2,'ball')
    elif key=='football':
        for x in (-19,14):
            for z in (-9,4):
                c(x,0,z,5,13,5,'case')
        c(-22,13,-11,44,2,22,'body')
        for z in (-11,9):
            c(-22,15,z,44,5,2,'edge')
        for x in (-22,20):
            c(x,15,-9,2,4,18,'trim')
        for x in (-15,-5,5,15):
            c(x,18,-15,1,1,30,'trim')
            for z in (-7,-1,5):
                c(x-1,16,z,3,5,2,'hot' if x in (-5,15) else 'ball')
        c(-1,15,-2,2,2,2,'bulb')
    elif key=='vr':
        c(-10,0,-12,20,4,26,'edge')
        c(-7,4,-5,14,6,13,'case')
        c(-7,10,6,14,17,5,'body',rotation=(12,0,0))
        c(-6,15,0,12,6,4,'trim')
        c(-5,16,-1,10,4,1,'hot')
        for x in (-10,7):
            c(x,4,-7,3,10,16,'case')
    elif key=='dance':
        for x in (-20,17):
            c(x,0,17,3,27,3,'case')
        c(-20,27,17,40,3,3,'hot')
        for x,z,angle in [(0,-16,0),(0,16,180),(-16,0,90),(16,0,-90)]:
            for u,v,w,h in [(-1,0,2,6),(-3,-4,6,2),(-5,-2,10,2),(-1,-6,2,2)]:
                c(x+u,0,z+v,w,1,h,'hot' if x else 'bulb',rotation=(0,angle,0),origin=(x,0,z))
    elif key in ('prizes','console'):
        c(-20,0,-6,40,12,12,'body')
        c(-21,12,-7,42,2,14,'edge')
        c(-18,3,-7,36,2,1,'hot')
        if key=='console':
            c(-12,14,1,24,14,3,'case')
            c(-11,15,0,22,12,1,{'north':'game','*':'hot'},uv='fit')
            for x in (-10,4):
                c(x,14,-6,6,2,4,'trim')
                c(x+1,16,-5,2,1,2,'ball')
        else:
            for x in (-17,-4,9):
                c(x,14,-4,8,8,8,'ball')
                c(x+3,14,-5,2,8,1,'bulb')
    save(m)


if __name__ == '__main__':
    for brand in BRANDS:
        booth(brand)
    for item in 'arcade claw hoop photo football dance vr prizes console'.split():
        furniture(item)
