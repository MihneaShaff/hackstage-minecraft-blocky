"""One-bone delivery equipment. Front is -Z. The bag's print is visible on both sides."""
from pathlib import Path
import sys
HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parents[1]/'tools'))
from bbkit import Model, texture
from brand_plaza import palette, WHITE, star, label
from PIL import ImageDraw

ink,orange,ice=palette('emagie')


def start(name):
    m=Model('courier_'+name)
    for k,t,c in [('ink','fabric',ink),('strap','fabric','#393354'),('lid','metal',orange),
                  ('glow','neon',ice),('cloth','fabric',orange),('paper','painted',WHITE),
                  ('box','painted','#cd884f'),('tape','painted','#ffd687'),('frame','metal',ink),
                  ('steel','metal','#8294c0'),('wood','planks','#b98a55')]:
        m.paint(k,t,c)
    b=m.bone('body')
    def part(x,y,z,w,h,d,mat,**kw):
        b.cube((x,y,z),(x+w,y+h,z+d),mat,light=15 if mat=='glow' else 0,uv='fit',**kw)
    return m,part


def save(m):
    if m.save(HERE/(m.name+'.bbmodel')): raise ValueError(m.name)
    m.render(HERE/'preview'/(m.name+'.png'),yaw=155 if m.name.endswith('backpack') else 25,
             pitch=15,size=384,player=False)


def backpack():
    m,c=start('backpack')
    patch=texture('fabric',ink,16,14)
    d=ImageDraw.Draw(patch)
    d.polygon([(2,7),(7,9),(13,7),(13,11),(7,13),(2,11)],orange)
    d.line((7,10,7,12),WHITE)
    star(d,7,4,4,ice)
    d.line((1,4,3,5),WHITE)
    d.line((11,5,14,3),WHITE)
    m.material('patch',patch)
    c(-8,1,-5,16,14,10,{'north':'patch','south':'patch','*':'cloth'})
    c(-8,0,-5,16,1,10,'frame')
    c(-9,15,-6,18,2,12,'lid')
    c(-9,14,-6,18,1,1,'glow')
    c(-9,14,5,18,1,1,'glow')
    for s in (-1,1):
        x=-10 if s==-1 else 8
        c(x,2,-4,2,6,8,'ink')
        c(x,8,-4,2,1,8,'lid')
        c(s*6-1,2,-6,2,12,1,'strap')
        c(s*6-1,2,5,2,12,1,'cloth')
        c(s*6-1,10,6,2,2,1,'glow')
        c(s*3-1,17,-1,2,1,2,'strap')
    c(-4,18,-1,8,1,2,'strap')
    save(m)


def parcel(kind):
    m,c=start('parcel_'+kind)
    w,h,d={'small':(10,8,8),'medium':(16,12,12),'fragile':(14,15,12)}[kind]
    skin=texture('painted','#ce9055',w,h)
    pen=ImageDraw.Draw(skin)
    pen.rectangle((w//2-1,0,w//2+1,h-1),'#ffda88')
    pen.rectangle((1,2,4,5),WHITE)
    pen.line((2,3,3,3),ink)
    if kind=='fragile':
        pen.rectangle((4,4,12,12),'#d53e49')
        pen.polygon([(6,5),(10,5),(9,8),(8,9),(7,8)],WHITE)
        pen.line((8,8,8,11),WHITE)
        pen.line((6,11,10,11),WHITE)
    m.material('skin',skin)
    c(-w//2,0,-d//2,w,h,d,{'north':'skin','south':'skin','*':'box'})
    c(-2, h,-d//2,4,1,d,'tape')
    for x in (-w//2-1,w//2):
        c(x,0,-d//2,1,2,d,'lid')
        c(x,h-2,-d//2,1,2,d,'ink')
    save(m)


def furniture():
    m,c=start('dispatcher_desk')
    sign=texture('painted',ink,40,12)
    label(ImageDraw.Draw(sign),20,2,'EMAGIE',1,ice)
    m.material('sign',sign)
    c(-19,0,-6,38,2,12,'frame')
    c(-20,2,-7,40,12,14,{'north':'sign','*':'cloth'})
    c(-22,14,-8,44,2,16,'lid')
    c(-21,13,-8,42,1,1,'glow')
    c(4,16,1,6,6,3,'frame')
    c(0,20,0,15,10,2,'steel')
    c(1,21,-1,13,8,1,'ink')
    for y,w in [(22,8),(24,5),(26,10)]: c(2,y,-2,w,1,1,'glow')
    c(-16,16,-5,11,8,10,'box')
    c(-12,24,-5,3,1,10,'tape')
    c(-12,16,-6,3,8,1,'tape')
    c(-3,16,-6,14,1,5,'ink')
    save(m)
    m,c=start('parcel_shelf')
    for x in (-23,20):
        for z in (-7,5): c(x,0,z,3,50,2,'frame')
    for j in range(4):
        h=j*15+2
        c(-20,h,-7,40,2,14,'steel')
        c(-20,h,-8,40,2,1,'lid')
        if j==3: continue
        for i in range(3):
            if (i,j)==(0,1): continue
            x=-18+i*13
            height=7+(i+j)%3*2
            c(x,h+2,-5,10,height,10,'box')
            c(x+4,h+2,-6,2,height,1,'tape')
            c(x+4,h+height+2,-5,2,1,10,'tape')
            c(x+6,h+4,-6,3,3,1,'paper')
    save(m)


if __name__=='__main__':
    backpack()
    for kind in ['small','medium','fragile']: parcel(kind)
    furniture()
