"""One display per object. A ten-sided animated frieze, ten shop signs and ten stage drops."""
from pathlib import Path
import sys
HERE = Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parents[1]/'tools'))
from bbkit import Model, texture
from brand_plaza import CAST, DOC, WHITE, palette, mark, pattern, word, star
from PIL import Image, ImageDraw


def start(key,kind):
    m=Model('brand_'+key+'_'+kind if key else 'brand_carousel')
    ink,a,b=palette(key or 'bulbuc')
    for k,t,c in [('ink','metal',ink),('a','painted',a),('b','painted',b),('lamp','neon',b),
                  ('milk','painted',WHITE),('gold','metal','#ffc845'),('lens','metal','#5064af')]:
        m.paint(k,t,c)
    body=m.bone('body')
    def part(x,y,z,w,h,d,mat,**kw):
        body.cube((x,y,z),(x+w,y+h,z+d),mat,uv='fit',light=15 if mat=='lamp' else 0,**kw)
    return m,part


def save(m,yaw=22,pitch=12):
    if m.save(HERE/(m.name+'.bbmodel')): raise ValueError(m.name)
    m.render(HERE/'preview'/(m.name+'.png'),yaw=yaw,pitch=pitch,size=400,player=False)


def sign(key):
    m,c=start(key,'sign')
    ink,a,b=palette(key)
    panel=pattern(key,144,36).convert('RGBA')
    d=ImageDraw.Draw(panel)
    d.polygon([(0,0),(44,0),(34,35),(0,35)],a)
    d.ellipse((2,0,37,35),ink,b,2)
    panel.alpha_composite(mark(key),(4,2))
    word(panel,key,92,17,98,33)
    m.material('print',panel)
    c(-72,2,-2,144,36,4,{'north':'print','*':'ink'})
    for x in (-75,72):
        c(x,2,-2,3,36,4,'a')
        for h in (6,18,30): c(x,h,-3,3,3,1,'lamp')
    c(-72,0,-2,144,2,4,'b')
    c(-72,38,-2,144,2,4,'a')
    for x in (-46,42): c(x,3,2,4,6,36,'ink')
    save(m,8,2)


def portrait(key):
    m,c=start(key,'photo')
    m.material('badge',mark(key))
    c(-16,1,-1,32,32,2,{'north':'badge','*':'ink'})
    for x in (-18,16): c(x,1,-1,2,32,2,'a')
    for y in (0,33): c(-16,y,-1,32,1,2,'lamp')
    save(m,8,2)


def carousel():
    m,c=start(None,None)
    for i,key in enumerate(CAST):
        ink,a,b=palette(key)
        img=texture('metal',ink,40,44)
        d=ImageDraw.Draw(img)
        d.rectangle((1,1,38,42),outline=a,width=2)
        d.line((6,40,33,40),b,2)
        img.alpha_composite(mark(key),(4,5))
        m.material(key,img)
        m.paint(key+'_edge','neon',b)
        rot=dict(rotation=(0,i*36,0),origin=(0,0,0))
        c(-20,4,-66,40,44,4,{'north':key,'*':'ink'},**rot)
        for h in (0,48):
            c(-20,h,-66,40,4,5,key+'_edge',**rot)
            c(-3,h+1,-67,6,2,1,'lamp',**rot)
        c(-2,24,-62,4,4,40,'gold',**rot)
    m.animation('idle',30).rotate('body',{i*5:(0,i*60,0) for i in range(7)})
    save(m,16,16)


def drop(key):
    m,c=start(key,'drop')
    ink,a,b=palette(key)
    if key=='bulbuc':
        c(-5,0,-5,10,3,10,'ink')
        c(-5,3,-5,10,12,10,'a')
        c(-4,15,-4,8,3,8,'a')
        c(-2,18,-2,4,4,4,'b')
        c(-3,22,-3,6,2,6,'ink')
        c(-5,6,-6,10,6,1,'milk')
        for x,y,r in [(-4,9,2),(-1,7,3),(2,9,2)]: c(x,y,-7,r,r,1,'b')
        c(-3,13,-6,2,2,1,'milk')
    elif key=='transilvampira':
        coin=texture('metal',b,16,16)
        d=ImageDraw.Draw(coin)
        d.ellipse((1,1,14,14),a,ink)
        d.polygon([(2,5),(7,8),(13,5),(11,12),(8,9),(5,12)],ink)
        for x in [5,9]: d.polygon([(x,8),(x+2,8),(x+1,12)],WHITE)
        m.material('bat',coin)
        c(-8,2,-2,16,16,4,{'north':'bat','south':'bat','*':'gold'})
        for x in (-10,8): c(x,5,-2,2,10,4,'gold')
        for y in (0,18): c(-5,y,-2,10,2,4,'gold')
    elif key=='emagie':
        c(-8,0,-6,16,13,12,'a')
        c(-2,13,-6,4,1,12,'b')
        for z in (-7,6):
            c(-2,0,z,4,13,1,'b')
            c(3,3,z,4,4,1,'milk')
        c(-8,13,-5,5,1,10,'ink',rotation=(0,0,-22.5),origin=(-3,13,0))
        c(3,13,-5,5,1,10,'ink',rotation=(0,0,22.5),origin=(3,13,0))
        c(-2,16,-2,4,4,4,'lamp',rotation=(0,0,45))
    elif key=='ladita':
        c(-7,2,-6,14,10,12,'b')
        c(-5,0,-4,10,2,8,'b')
        for x in (-6,1): c(x,12,-5,5,2,10,'b')
        c(-1,12,-1,2,6,2,'ink',rotation=(0,0,22.5))
        c(0,15,-2,7,2,4,'a',rotation=(0,0,22.5))
        c(-5,8,-7,2,3,1,'milk')
        for x in (-3,1): c(x,4,-7,3,2,1,'ink')
    elif key=='opa':
        snap=pattern(key,16,16).convert('RGBA')
        d=ImageDraw.Draw(snap)
        d.ellipse((6,3,13,10),b)
        d.polygon([(0,7),(9,14),(15,8),(15,15),(0,15)],a)
        star(d,3,4,2,WHITE)
        m.material('snap',snap)
        c(-10,0,-1,20,23,2,'milk')
        c(-8,5,-2,16,16,1,{'north':'snap','*':'ink'})
        c(-7,2,-2,9,1,1,'a')
        c(5,1,-2,3,3,1,'b')
        c(-8,4,1,16,17,1,'ink')
    elif key=='alolo':
        c(-7,0,-5,14,4,10,'ink')
        c(-7,4,-5,14,2,10,'a')
        for x in (-6,4):
            c(x,6,2,2,8,2,'b')
            c(x,14,2,2,2,2,'lamp')
        for x in (-5,-1,3): c(x,2,-6,2,1,1,'lamp')
        for x in (-9,7): c(x,3,-3,2,4,4,'a')
    elif key=='talpici':
        c(-5,0,-10,10,3,20,'milk')
        c(-5,3,-10,10,4,20,'a')
        c(-5,7,0,10,6,10,'a')
        c(-5,13,0,10,2,10,'ink')
        c(-3,15,2,6,1,6,'ink')
        c(-3,6,-6,6,9,2,'b',rotation=(35,0,0),origin=(0,6,-6))
        for y,z in [(7,-7),(9,-6),(11,-4)]: c(-5,y,z,10,1,2,'milk')
        for x in (-6,5): c(x,5,3,1,3,5,'ink',rotation=(22.5,0,0))
    elif key=='vinacu':
        c(-9,3,-5,18,5,10,'a')
        c(-6,8,-4,11,4,8,'ink')
        c(-6,12,-4,11,1,8,'b')
        c(-2,13,-2,4,2,4,'lamp')
        for z in (-6,5):
            c(-1,8,-5 if z<0 else 4,1,4,1,'a')
            for x in (-7,3):
                c(x,0,z,4,4,1,'ink')
                c(x+1,1,z+(-1 if z<0 else 1),2,2,1,'milk')
        for z in (-4,2): c(9,5,z,1,2,2,'lamp')
    elif key=='puf':
        c(-4,0,-3,8,4,6,'ink')
        c(-5,4,-3,10,13,6,'a')
        c(-6,17,-2,12,4,4,'milk')
        c(-7,21,-1,14,2,2,'b')
        c(-3,8,-4,6,6,1,'b')
        for x in (-3,1): c(x,11,-5,2,1,1,'ink')
        c(-1,9,-5,2,1,1,'milk')
    elif key=='incaunu':
        c(-10,0,-2,20,12,4,'ink')
        c(-10,12,-2,20,3,4,'a')
        rot=dict(rotation=(0,0,22.5),origin=(-10,15,0))
        c(-10,15,-2,20,3,4,'ink',**rot)
        for x in range(-9,9,5):
            c(x,15,-3,3,3,1,'b',**rot)
            c(x,12,-3,3,3,1,'milk')
        for y,w in [(3,10),(6,15),(9,7)]: c(-7,y,-3,w,1,1,'a')
    else: raise KeyError(key)
    save(m,50 if key=='talpici' else 23)


if __name__=='__main__':
    for key in CAST:
        drop(key)
        sign(key)
        portrait(key)
    carousel()
    out=Image.new('RGB',(1400,560),WHITE)
    for i,key in enumerate(CAST):
        out.paste(Image.open(HERE/'preview'/f'brand_{key}_drop.png').resize((280,280)),
                  (280*(i%5),280*(i//5)))
    out.save(DOC/'drops.png')
