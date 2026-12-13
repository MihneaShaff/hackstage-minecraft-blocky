"""Generate the transition kit and world-space riding contract. See docs/SKATEPARK-BUILD.md."""
import json
import math
from pathlib import Path
import sys
import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
LAY = ROOT / "layouts"
IMG = ROOT / "docs/img/skate"
sys.path.insert(0, str(ROOT / "tools"))
from bbkit import Model, texture, ramp, load

CORAL, AQUA, PLUM, SUN, INK, MILK = "#ff6767", "#20cccb", "#8a3ffc", "#f5b014", "#2a1548", "#f5f1ea"
models, rails, profiles, points, boxes = [], [], [], {}, {}
X, Z = np.meshgrid(95.125 + np.arange(364)/4, 124.125 + np.arange(420)/4)
FLOOR, RAMP, COPING, WALL, OUT = range(5)


def place(name, at):
    models.append(dict(id="skate_"+name, at=at, yaw=180))


def save(m):
    if m.save(HERE / (m.name + ".bbmodel")):
        raise ValueError(m.name)


def ribbon(bone, axis, p, q, width, material, depth=1, faces=False):
    """Top edge p -> q (station, height), centred on the transverse axis. Dimensions in blocks."""
    s, h = (16*v for v in p)
    ds, dh = (16*(v-u) for u, v in zip(p, q))
    d = math.hypot(ds, dh)
    a = math.degrees(math.atan2(dh, ds))
    w = width*8
    mat = material if faces else {"up": material}
    if axis == 'z':
        bone.cube((-w,h-depth,s), (w,h,s+d), mat, (-a,0,0), (0,h,s))
    else:
        bone.cube((s,h-depth,-w), (s+d,h,w), mat, (0,0,a), (s,h,0))


def transition(name, axis, start, across, width, base, heights, color, sides=True):
    """Stations one block apart. Intersections (pool corners) take the higher envelope."""
    def xyz(s, y, t):
        return [s,y,t] if axis=='x' else [t,y,s]
    at = xyz(start,base,across+width/2)
    profiles.append((name,axis,start,across,width,base,heights))
    place(name,at)
    if not BUILD:
        return
    m = Model("skate_"+name)
    b = m.bone("shell")
    for j,(u,v) in enumerate(zip(heights,heights[1:])):
        assert u != v, "flat decks belong to the block core"
        w,h = width*16, math.ceil(math.hypot(1,v-u)*16)
        # Vitreous panels with pinstriped edges and a pair of broken lane guides.
        paint = texture("painted",color,w,h)
        pen = ImageDraw.Draw(paint)
        for k in (0,w-8):
            pen.rectangle((k,0,k+7,h-1),fill=INK)
            pen.rectangle((k+2,0,k+5,h-1),fill=SUN)
        for k in (16,w-18):
            pen.rectangle((k,0,k+1,h-1),fill=MILK)
        if j%3 != 1:
            for k in (w//3,2*w//3):
                pen.rectangle((k,2,k+1,h-2),fill=MILK)
        if axis=='x':
            paint=paint.transpose(Image.Transpose.TRANSPOSE)
        ribbon(b,axis,(j,u),(j+1,v),width,m.material("skin"+str(j),paint))
    if sides:
        # Transparent cutout fascia, offset outward one eighth texel so it never coincides with the core.
        length, height = (len(heights)-1)*16, int(max(heights)*16)
        art=texture("metal",INK,length,height)
        pen=ImageDraw.Draw(art)
        for col in range(length):
            top=height-round(16*np.interp((col+.5)/16,range(len(heights)),heights))
            if top>0:
                pen.line((col,0,col,top-1),fill=(0,0,0,0))
            pen.line((col,top,col,top+2),fill=CORAL)
            pen.line((col,top+4,col,top+5),fill=SUN)
        m.material("side",art)
        m.material("reverse",art.transpose(Image.Transpose.FLIP_LEFT_RIGHT))
        a=width*8+.125
        if axis=='z':
            b.cube((-a,0,0),(a,height,length),{"west":"side","east":"reverse"})
        else:
            b.cube((0,0,-a),(length,height,a),{"north":"reverse","south":"side"})
    save(m)


def rail(name, kind, path, width=.25, posts=False):
    rails.append(dict(name=name,kind=kind,width=width,points=path))
    axis = 'x' if path[0][0]!=path[-1][0] else 'z'
    i = 0 if axis=='x' else 2
    x,y,z = path[0]
    y = min(p[1] for p in path) - (1 if posts else .0625)
    place(name,[x,y,z])
    if not BUILD:
        return
    m=Model("skate_"+name)
    b=m.bone("steel")
    m.paint("gold","metal",SUN)
    m.paint("base","metal",INK)
    m.paint("line","metal",MILK)
    for p,q in zip(path,path[1:]):
        def local(v):
            return v[i]-path[0][i], v[1]-y
        ribbon(b,axis,local(p),local(q),width,{"up":"line" if kind=="coping" else "gold",
               "*":"base" if kind=="coping" else "gold"},depth=1 if kind=="coping" else 3,faces=True)
        if posts:
            n=math.ceil((q[i]-p[i])/3)
            for t in (np.arange(n)+.5)/n:
                a,h,c = ((np.array(p)*(1-t)+np.array(q)*t-[x,y,z])*16).tolist()
                b.cube((a-1,0,c-1),(a+1,h-1,c+1),"base")
    save(m)


def course():
    bowl=[0,.125,.4375,1.0625,2.125,4]
    for j in range(3):
        a=130+16*j
        transition("reef_w"+str(j),'x',114,a,16,76,bowl[::-1],AQUA,False)
        transition("reef_e"+str(j),'x',137,a,16,76,bowl,AQUA,False)
        for x in (113.875,142.125):
            rail("rim_"+str(int(x))+"_"+str(j),"coping",[[x,80.0625,a],[x,80.0625,a+16]])
    for a,h,z in [(130,bowl[::-1],129.875),(173,bowl,178.125)]:
        transition("reef_"+str(a),'z',a,114,28,76,h,PLUM,False)
        rail("rim_"+str(a),"coping",[[114,80.0625,z],[142,80.0625,z]])
    # Offset pump mounds leave a winding line between the deep end and the return.
    pump=[0,.25,.875,1.625,2,1.625,.875,.25,0]
    transition("snake_left",'z',148,114,16,76,pump,CORAL)
    transition("snake_right",'z',161,126,16,76,pump,CORAL)
    vert=[0,.125,.375,.8125,1.5,2.625,5]
    transition("vert",'x',149,159,13,80,vert[::-1],PLUM)
    transition("half",'x',171,159,13,80,bowl,CORAL)
    for x,y,name in [(148.875,85,"vert"),(176.125,84,"half")]:
        rail("lip_"+name,"coping",[[x,y+.0625,159],[x,y+.0625,172]])
    quarter=[0,.1875,.75,2]
    for a,h in [(182,quarter[::-1]),(191,quarter),(194,quarter[::-1]),(202,quarter)]:
        transition("wave_"+str(a),'z',a,122,13,80,h,AQUA if a in (182,202) else PLUM)
    for z in [181.875,194,205.125]:
        rail("lip_"+str(int(z)),"coping",[[122,82.0625,z],[135,82.0625,z]],.375 if z==194 else .25)
    transition("drop",'z',194,101,9,80,[0,.0625,.1875,.375,.625,1,1.5,2.125,2.875,3.75,4.75,
               5.75,6.75,7.75,8.75,9.75,10.625,11.375,12,12.4375,12.75,12.9375,13],CORAL)
    transition("launch",'z',188,101,9,80,[3,1.875,1.0625,.5,.1875,.0625,0],PLUM)
    transition("landing",'z',176,101,9,80,[0,.125,.375,.8125,1.375,2,2.5,2.875,3],AQUA)
    transition("wallride",'z',215,145,26,80,[0,.1875,.5625,1.125,1.875,2.875,5],PLUM)
    rail("lip_wall","coping",[[145,85.0625,221.125],[171,85.0625,221.125]])
    transition("box_in",'z',182,144,12,80,[0,.25,.6875,1.3125,1.75,2],AQUA)
    for x in [144,153]:
        transition("box_out"+str(x),'z',192,x,3,80,[2,1.75,1.5,1.25,1,.75,.5,.25,0],CORAL)
        rail("hubba_"+str(x),"ledge",[[x+1.5,82.375,189],[x+1.5,82.375,192],[x+1.5,80.375,200]],.625,True)
    rail("down","rail",[[150,82.875,191],[150,80.875,200]],.1875,True)
    rail("kink","rail",[[170,81.75,185],[170,81.75,188],[170,81,192],[170,81,196],[170,80.625,199]],.25,True)
    for x,a in [(161,177),(139,201),(111,147)]:
        rail("flat_"+str(x),"rail",[[x,80.75,a],[x,80.75,a+7]],.1875,True)
    for x,a in [(160,187),(163,200),(126,212)]:
        rail("pad_"+str(x),"ledge",[[x+.125,80.5625,a],[x+.125,80.5625,a+7]],.25)
    boxes.update({"skate.park":[95,75,124,186,110,229],"skate.pool":[114,76,130,142,80,178],
                  "skate.snake":[114,76,148,142,80,173],"skate.half":[146,80,159,179,85,172],
                  "skate.spine":[122,80,180,135,82,207],"skate.mega":[101,80,176,110,93,222],
                  "skate.street":[138,80,175,173,85,223],"skate.funbox":[144,80,182,156,82,200],
                  "skate.stand":[174,80,181,182,93,208],"skate.shop":[100,80,132,110,87,140]})
    points.update({"skate.shop":[105.5,80,137.5,0],"skate.judge":[175.5,81,194.5,90],
                   "skate.spawn.1":[110.5,80,143.5,-90],"skate.spawn.2":[162.5,80,165.5,90],
                   "skate.spawn.3":[105.5,93,219.5,180],"skate.spawn.4":[150,80,178,0],
                   "skate.spawn.5":[128.5,80,188.5,0]})
    from art import signage, decks, gear
    writer = save if BUILD else None
    signage(writer,place,points)
    decks(writer,place)
    gear(writer,place)
    # Paths are ordered control points. Height is sampled again along each segment by the rider.
    return [[(120,141),(125,138),(135,142),(133,151),(131,157),(124,162),(121,169),(128,172),
             (124,165),(123,159),(132,153),(133,145)],
            [(149.5,163),(161,164),(175.5,165),(166,168),(150,169),(155,166)],
            [(141,178),(149,179),(150,185),(150,190),(150,201),(155,209),(158,202),(158,184)]]


BUILD = "--build" in sys.argv
if __name__=="__main__":
    IMG.mkdir(parents=True,exist_ok=True)
    paths=course()
    if BUILD:
        LAY.mkdir(exist_ok=True)
        (LAY/"skate-profiles.tsv").write_text("".join("\t".join(map(str,[*p[:-1],*p[-1]]))+"\n" for p in profiles))
