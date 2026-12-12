"""Generate the NEBUNIRU stage pack. No external images or fonts."""
import base64
import io
import json
import math
from pathlib import Path
import sys

from PIL import Image, ImageDraw
import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / 'tools'))
from bbkit import Model, texture, ramp, load
from art import (BLACK, INK, PLUM, VIOLET, LILAC, PINK, BERRY, GOLD, SUN, ORANGE,
                 SEA, BLUE, CYAN, WHITE, DARK, SLATE, STEEL, CLEAR, canvas, star,
                 label, planet, wordmark, frame, MODES, coast)

PALETTE = dict(black=BLACK, ink=INK, plum=PLUM, violet=VIOLET, lilac=LILAC, pink=PINK,
               berry=BERRY, gold=GOLD, sun=SUN, orange=ORANGE, sea=SEA, blue=BLUE,
               cyan=CYAN, white=WHITE, dark=DARK, slate=SLATE, steel=STEEL, wood='#b98a55')
PREVIEW = HERE/'preview'
models = {}


def start(name, size, use):
    m = Model('stage_'+name)
    for k,color in PALETTE.items():
        kind = 'metal' if k in ('dark','slate','gold','steel','black') else 'painted'
        m.paint(k, 'planks' if k=='wood' else kind, color)
        m.paint('lit_'+k, 'neon', color)
    models[name] = m,size,use
    return m, m.bone(m.name+'_body')


def box(b, x,y,z, w,h,d, mat='dark', *, rot=(0,0,0), pivot=None, lit=False, **faces):
    """X/Z centre, Y at the bottom. Face images are always at native size."""
    m = b.model
    if lit and mat in PALETTE:
        mat = 'lit_'+mat
    for side,im in faces.items():
        if isinstance(im,Image.Image):
            faces[side] = m.material('art'+str(len(m.materials)),im)
    frm = (x-w/2,y,z-d/2)
    to = (x+w/2,y+h,z+d/2)
    b.cube(frm,to,dict(faces,**{'*':mat}),rotation=rot,origin=pivot,uv='fit',light=15 if lit else 0)


def cycle(length, axis, amp, phase=0):
    return {i*length/8:tuple(round(amp*math.sin(math.pi*(i%8)/4+phase),4)
                            if a==axis else 0 for a in range(3)) for i in range(9)}


def grille(w,h):
    im = texture('metal',DARK,w,h)
    p = ImageDraw.Draw(im)
    for y in range(2,h-1,3):
        for x in range(2,w-3,7):
            p.rectangle((x,y,x+3,y+1),BLACK)
    return im


def screens():
    for name,w,h in [('screen_main',384,192),('screen_side',160,224)]:
        m,b = start(name, (w/16,h/16,1), 'Video wall' if w>h else 'Portrait wing screen')
        off,p = canvas(w,h,BLACK)
        for x in range(0,w,24):
            p.line((x,0,x,h),INK)
        for y in range(0,h,24):
            p.line((0,y,w,y),INK)
        box(b,0,0,1.5,w,h,13,'dark',north=off,south=grille(w,h))
        for s in (-1,1):
            box(b,s*(w/2-2),.2,-6.5,4,h-1,2,'slate')
            box(b,s*(w/2-2),h//3,-7.5,2,h//3,1,'cyan',lit=True)
        for y in (0,h-4):
            box(b,0,y,-6.5,w-8,4,2,'slate')
            for x in range(-w//2+12,w//2-20,32):
                box(b,x+6,y+1,-7.5,12,2,1,'pink',lit=True)
        layers = {}
        for i,k in enumerate(MODES):
            layer = b.bone(m.name+'_'+k,(0,h/2,0))
            layers[k] = layer
            # One north face. Inactive channels retract into the dark cabinet.
            box(layer,0,4,-7+i*.35,w-8,h-8,1,None,lit=True,north=frame(w-8,h-8,k,0))
        for k in (*MODES,'off'):
            a = m.animation(k,1)
            for key,layer in layers.items():
                v = (1,1,1 if key==k else .5)
                a.scale(layer,{0:v,1:v})


def animate_sheet(m,path):
    """Keep the original square UV space and stack four square animation cells."""
    doc = json.loads(path.read_text())
    tex = doc['textures'][0]
    side = tex['width']
    first = Image.open(io.BytesIO(base64.b64decode(tex['source'].split(',')[1])))
    sheet = Image.new('RGBA',(side,side*4))
    for t in range(4):
        sheet.paste(first,(0,t*side))
        for e in doc['elements']:
            mode = e['name'].split('_')[-2]
            if mode not in MODES:
                continue
            x,y,u,v = e['faces']['north']['uv']
            im = frame(u-x,v-y,mode,t)
            # Verify all generated frames with the same lint as the first.
            check = Model('frame')
            check.bone('pixels').cube((0,0,0),(u-x,v-y,1),{'north':check.material('img',im)},uv='fit',light=15)
            assert not check.lint()
            for dx,dy in [(-1,0),(1,0),(0,1),(0,-1),(0,0)]:
                sheet.paste(im,(x+dx,t*side+y+dy))
    buf = io.BytesIO()
    sheet.save(buf,'PNG')
    tex.update(height=side*4, frame_time=5, fps=4,
               source='data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode())
    path.write_text(json.dumps(doc,separators=(',',':')))


def logo():
    m,b = start('logo',(18,5,1),'Neon header')
    box(b,0,13,4,288,54,8,'plum',south=grille(288,54))
    for y in (1,70):
        box(b,0,y,1,264,9,8,'ink')
        box(b,0,y+3,-4,262,3,2,'pink',lit=True)
        for x in (-137,137):
            box(b,x,y+1,0,8,7,5,'gold',lit=True)
    for x in (-130,-65,0,65,130):
        box(b,x,6,2,5,68,6,'slate')
    # Individual channel letters with metallic returns and a raised white face.
    stems = [(-10,0,7,42),(10,0,7,42)]
    glyph = dict(N=stems+[(0,0,7,43,29)],
                 E=[stems[0],(2,17,23,8),(0,0,19,7),(2,-17,23,8)],
                 B=[stems[0],(0,17,22,8),(0,0,22,7),(0,-17,22,8),(10,9,7,15),(10,-9,7,15)],
                 U=[(-10,2,7,38),(10,2,7,38),(0,-17,25,8)],
                 I=[(0,0,8,42)], R=[stems[0],(0,17,23,8),(0,0,22,7),(10,9,7,15),(6,-10,8,24,34)])
    for i,(ch,x) in enumerate(zip('NEBUNIRU',[124,88,52,16,-20,-47,-74,-111])):
        y = 39 if i%2==0 else 42
        tilt = 4 if i%2 else -4
        for j,(u,v,w,h,*angle) in enumerate(glyph[ch]):
            a = math.radians(tilt)
            xx, yy = x-u*math.cos(a)-v*math.sin(a), y+v*math.cos(a)-u*math.sin(a)
            for pad,z,k in [(5,-2,'berry'),(0,-6,'white')]:
                box(b,xx,yy-(h+pad)/2-pad*.2,z-.18*j,w+pad,h+pad,6 if pad else 2,k,
                    lit=not pad,rot=(0,0,tilt-(angle or [0])[0]))


def mascot():
    m,b = start('planet',(12,11,9),'Floating mascot')
    idle = m.animation('idle',8)
    idle.move(b,cycle(8,1,3))
    im = texture('painted',VIOLET,116,110)
    p = ImageDraw.Draw(im)
    for x,y,r in [(17,19,9),(31,12,4),(92,18,8),(102,27,3),(18,94,5),(100,87,7)]:
        p.ellipse((x-r,y-r,x+r,y+r),LILAC)
        p.ellipse((x-r,y-r,x+r,y+r-2),BLUE)
        p.rectangle((x-r+2,y-2,x+1,y+1),VIOLET)
    rear = im.copy()
    for x in (15,100):
        p.rectangle((x-7,65,x+7,70),PINK)
        p.line((x-5,66,x-1,66),WHITE,2)
    for w,y,h,k in [(56,68,9,BLACK),(46,76,8,BLACK),(32,83,5,BLACK),
                     (46,70,6,WHITE),(32,76,3,WHITE),(18,82,3,PINK)]:
        p.rectangle((58-w//2,y,57+w//2,y+h-1),k)
    box(b,0,39,0,116,110,96,'violet',north=im,south=rear)
    box(b,0,52,0,134,85,78,'violet')
    box(b,0,29,0,92,130,80,'violet')
    # Oversized headphones, telescoping stems, illuminated ear pads.
    box(b,0,160,1,110,9,21,'black')
    box(b,0,165,1,94,5,18,'pink',lit=True)
    for s in (-1,1):
        box(b,s*64,133,1,10,39,20,'black',rot=(0,0,s*36))
        box(b,s*76,102,1,9,40,18,'steel')
        box(b,s*72,80,1,11,44,40,'ink')
        box(b,s*80,84,1,10,36,35,'berry')
        box(b,s*85,88,1,5,28,29,'cyan',lit=True)
        box(b,s*89,92,1,5,20,20,'plum')
        lens,p = canvas(49,30,BLACK)
        p.rectangle((2,3,46,26),INK)
        p.rectangle((4,4,44,22),BLACK)
        for x,h in [(19,15),(28,9)]:
            p.line((x,6,x-h*2//3,6+h),WHITE,4)
        p.line((30,24,44,24),VIOLET,2)
        box(b,s*28,89,-51,49,30,10,'black',north=lens)
        box(b,s*56,109,-42,15,8,18,'black')
        box(b,s*63,109,-25,8,7,23,'black')
    box(b,0,106,-50,13,8,8,'black')
    ring = b.bone(m.name+'_orbit',(0,45,0))
    idle.rotate(ring,{t:(0,y,3) for t,(_,y,_) in cycle(8,1,10).items()})
    for i in range(20):
        def vertex(j):
            a = math.pi*j/10
            return np.array([90*math.cos(a),45+19*math.cos(a)**2+5*math.sin(a),66*math.sin(a)])
        u,v = vertex(i),vertex(i+1)
        x,y,z = (u+v)/2
        dx,dy,dz = v-u
        length = np.linalg.norm(v-u)
        rot = (0,-math.degrees(math.asin(dz/length)),math.degrees(math.atan2(dy,dx)))
        box(ring,x,y-5,z,math.ceil(length+2),10,8,'gold',rot=rot,up='sun')
        if i%5==2:
            box(ring,x,y-3,z,5,6,9,'sun',lit=True,rot=rot)
    for x,y,r in [(-84,151,9),(80,156,11),(64,20,6),(-70,16,8),(-89,32,4),(87,75,4)]:
        im,p = canvas(2*r+1,2*r+1,CLEAR)
        star(p,r,r,r)
        box(b,x,y-r,-24,2*r+1,2*r+1,1,None,north=im,south=im,lit=True)
