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
from check import geometry
from scene import lineup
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
        box(b,0,0,1.5,w,h,13,'dark',north=off,south=off)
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
    for y in (0,71):
        box(b,0,y,1,264,9,8,'ink')
        box(b,0,y+3,-4,262,3,2,'pink',lit=True)
        for x in (-137,137):
            box(b,x,y+1,0,8,7,5,'gold',lit=True)
    for x in (-130,-65,0,65,130):
        box(b,x,6,2,5,68,5,'slate')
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
            xx, yy = x-(u+j*.18)*math.cos(a)-(v+j*.18)*math.sin(a), y+(v+j*.18)*math.cos(a)-(u+j*.18)*math.sin(a)
            for pad,z,k in [(5,-2,'berry'),(0,-6,'white')]:
                box(b,xx,yy-(h+pad)/2-pad*.2,z-.2*j,w+pad,h+pad,6 if pad else 2,k,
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
        box(b,s*64,109.5,-25,8,7,23,'black')
    box(b,0,106,-50.5,13,8,8,'black')
    ring = b.bone(m.name+'_orbit',(0,45,0))
    idle.rotate(ring,{t:(0,y,3) for t,(_,y,_) in cycle(8,1,10).items()})
    for i in range(20):
        def vertex(j):
            a = math.pi*j/10
            return np.array([88.8*math.cos(a),45+19*math.cos(a)**2+5*math.sin(a),67*math.sin(a)])
        u,v = vertex(i),vertex(i+1)
        x,y,z = (u+v)/2
        dx,dy,dz = v-u
        length = np.linalg.norm(v-u)
        rot = (0,-math.degrees(math.asin(dz/length)),math.degrees(math.atan2(dy,dx)))
        box(ring,x,y-5,z,math.ceil(length+2),10,8,'gold',rot=rot,up='sun')
        if i%5==2:
            box(ring,x,y-3,z,5,6,9,'sun',lit=True,rot=rot)
    for x,y,r in [(-84,151,9),(80,161,11),(64,20,6),(-70,11,8),(-89,32,4),(91.5,75,4)]:
        im,p = canvas(2*r+1,2*r+1,CLEAR)
        star(p,r,r,r)
        box(b,x,y-r,-24,2*r+1,2*r+1,1,None,north=im,south=im,lit=True)


def cloth():
    for i,k in enumerate('abc'):
        m,b = start('banner_'+k,(3,9,.25),'Hang from truss')
        box(b,0,-4,0,48,4,4,'gold')
        for s in (-1,1):
            box(b,s*17,-9,0,5,8,3,'ink')
        im = coast(44,138) if i==1 else texture('fabric',[PLUM,PINK,BLUE][i],44,138)
        p = ImageDraw.Draw(im)
        if i!=1:
            for n in range(7):
                y = 10+n*19
                p.polygon([(0,y-9),(22,y+3),(44,y-9),(44,y+2),(22,y+14),(0,y+2)],
                          [VIOLET,BERRY,PINK,ORANGE,GOLD,SUN,WHITE][n] if i==0 else [CYAN,SEA][n%2])
            p.ellipse((2,43,41,83),INK)
            if i==0:
                planet(p,22,63,12)
            else:
                star(p,22,63,16)
                star(p,22,26,6,WHITE)
        else:
            star(p,22,22,12)
        for x in (1,42):
            p.line((x,0,x,137),GOLD)
            for y in range(4,137,6):
                p.line((x,y,x,y+2),WHITE)
        p.polygon([(0,123),(0,137),(21,137)],CLEAR)
        p.polygon([(43,123),(43,137),(23,137)],CLEAR)
        sail = b.bone(m.name+'_sail',(0,-6,0))
        box(sail,0,-144,0,44,138,1,None,north=im,south=im)
        m.animation('idle',6).rotate(sail,cycle(6,0,3,i*2))
    m,b = start('flag',(2,5,.25),'Base of pole')
    box(b,-14,2,0,3,76,3,'steel')
    box(b,-14,76,0,4,4,4,'gold')
    box(b,-14,0,0,4,8,4,'plum')
    im,p = canvas(30,21,BERRY)
    for i,k in enumerate((PINK,ORANGE,SUN)):
        p.polygon([(0,7*i),(30,7*i-6),(30,7*i+2),(0,7*i+7)],k)
    planet(p,15,10,7)
    a = m.animation('idle',2)
    for i in range(3):
        part = b.bone(m.name+'_fold'+str(i),(-14+i*10,66,0))
        img = im.crop((20-i*10,0,30-i*10,21))
        box(part,-9+i*10,55,0,10,21,1,None,north=img,south=img.transpose(Image.Transpose.FLIP_LEFT_RIGHT))
        a.rotate(part,cycle(2,1,13,i*1.6))
        b = part


def signs():
    texts = [('MAMĂ,','SUNT','BINE!'),('UNDE-I','BAIA?'),('ÎNCĂ','UNA!'),('N-AM','VOCE!'),
             ('DĂ-I','BAS!'),('MI-E','FOAME!'),('CÂNT','PE MUT'),('ȘI EU','SUNT','DJ!')]
    for i,lines in enumerate(texts):
        m,b = start('placard_'+str(i+1),(1.5,2,.25),'Crowd · '+' '.join(lines))
        paper,color,trim = [(SUN,INK,BERRY),(CYAN,INK,BLUE),(INK,WHITE,PINK),(PINK,INK,SUN)][i%4]
        im,p = canvas(24,24,paper)
        p.line((0,0,23,0),trim)
        p.line((0,23,23,23),trim)
        if len(lines)==2:
            for x in (3,20):
                star(p,x,20,1,trim)
            p.line((8,20,16,20),trim)
        for n,line in enumerate(lines):
            y = ([4,11,17] if i==0 else [2,11,17] if len(lines)==3 else [5,12])[n]
            label(p,line,12,y,color)
        box(b,0,0,1,3,24,2,'wood')
        box(b,0,8,-1,24,24,2,'plum',north=im,south=im)


def speaker(w,h,cones=1):
    im = grille(w,h)
    p = ImageDraw.Draw(im)
    r = min((w//cones-2)//2,h//2-1)
    for i in range(cones):
        x,y = int(w*(i+.5)/cones),h//2
        for radius,k in [(r,BLACK),(r-1,SLATE),(r-2,INK),(r*2//3,DARK),(r//3,BLACK)]:
            p.ellipse((x-radius,y-radius,x+radius-1,y+radius-1),k)
        p.line((x-r//2,y-r+2,x+1,y-r+2),STEEL)
        p.line((x-1,y-1,x+1,y-1),VIOLET)
    return im


def sound():
    for name,w,h,d,n in [('linearray',32,128,32,8),('delay_array',24,64,24,4)]:
        m,b = start(name,(w/16,h/16,d/16),'Hang above audience')
        box(b,0,-4,0,w,4,d,'slate')
        for x in (-w//2+2,w//2-2):
            box(b,x,-6,0,2,4,d-5,'black')
        # Bottom enclosures toe down progressively. Continuous rear spine.
        box(b,0,-h+3,d//2-6,w-10,h-7,5,'ink')
        bottom = 7*math.cos(math.radians(21))+(d-12)/2*math.sin(math.radians(21))
        for i in range(n):
            angle = -round(21*(i/(n-1))**2)
            y = -12-i*(h-12-bottom)/(n-1)
            z = -4+round(7*(i/(n-1))**3)
            pivot = (0,y,z)
            rot = (angle,0,0)
            depth = d-12
            box(b,.15*(i%2),y-7,z,w-4,14,depth,'black',north=speaker(w-4,14,2),rot=rot)
            for s in (-1,1):
                box(b,s*(w/2-2),y-6,z,3,12,depth-2,'slate',rot=rot,pivot=pivot)
                box(b,s*(w/2-2),y+1,z-1,4,2,depth-3,'ink',rot=rot,pivot=pivot)
            box(b,0,y-5,z-depth/2,4,2,1,'cyan' if i%4==0 else 'violet',lit=True,rot=rot,pivot=pivot)
    m,b = start('sub',(3,2,2),'Dual front-loaded sub')
    box(b,0,1,.5,46,30,30,'black',east=grille(30,30),west=grille(30,30))
    box(b,0,5,-15,44,22,2,'ink',north=speaker(44,22,2))
    for y in (0,28):
        box(b,0,y,.5,48,4,31,'slate')
        box(b,0,y+1.25,-15,40,2,1,'black')
    for s in (-1,1):
        for y in (4,24):
            box(b,s*22,y,0,4,4,28,'dark')
        box(b,s*22.5,12,0,2,8,13,'ink')
        box(b,s*23,15,0,2,2,10,'steel')
    box(b,0,2,-15.5,7,1,1,'pink',lit=True)
    m,b = start('monitor',(1.5,1,1),'Stage lip · aim at DJ')
    box(b,0,0,0,24,4,15,'black')
    box(b,0,2.78,0,22,11,11,'dark',rot=(38,0,0),north=speaker(22,11,2))
    for s in (-1,1):
        box(b,s*11,4,4,2,8,8,'slate')
    box(b,0,1,-7.5,9,1,1,'cyan',lit=True)


def console(w,d,lighting):
    im,p = canvas(w,d,DARK)
    for i,x in enumerate(range(1,w-2,4)):
        hue = ([PINK,ORANGE,SUN,CYAN] if lighting else [CYAN,BLUE,VIOLET,WHITE])[i//3%4]
        p.rectangle((x,1,x+2,3),hue)
        p.line((x+1,5,x+1,d-3),BLACK)
        y = 5+i*7%(d-7)
        p.line((x,y,x+2,y),WHITE)
        p.line((x,d-2,x+2,d-2),hue)
    return im


def display(w,h,lighting):
    im,p = canvas(w,h,BLACK)
    if lighting:
        for i,k in enumerate((PINK,ORANGE,CYAN,VIOLET)):
            x = 1+i*(w-1)//4
            p.rectangle((x,1,x+2,h-2),PLUM)
            p.rectangle((x,1+i%(h-2),x+2,h-2),k)
    else:
        for i in range(w-2):
            a = (i*3+i//2)%(h//2)
            p.line((i+1,h//2-a,i+1,h//2+a),CYAN if i<w//2 else PINK)
    return im


def desks():
    for lighting in (True,False):
        m,b = start('desk_'+('light' if lighting else 'sound'),(4,1.5,1.5),'Front of house · operator at −Z')
        for s in (-1,1):
            box(b,24*s,1,0,10,11,19,'dark',north=grille(10,12))
            box(b,24*s,0,0,12,2,21,'slate')
            box(b,30*s,10.25,0,4,6,24,'violet' if lighting else 'blue')
        box(b,0,10,0,60,4,23,'black')
        box(b,0,14,-3,56,1,16,'slate',up=console(56,16,lighting))
        box(b,0,13,9,55,4,6,'dark')
        n = 3 if lighting else 2
        for j in range(n):
            x = (j-(n-1)/2)*18
            box(b,x,15.88,9,17,8,2,'slate',rot=(10,0,0))
            box(b,x,17,8,15,6,1,'black',north=display(15,6,lighting),lit=True,rot=(10,0,0))
        for i in range(14):
            box(b,-26+4*i,15,-9+i*3%7,3,1,2,'white' if i%4 else 'pink')
        for x in (-26,26):
            box(b,x,15,2,3,2,3,'gold')
        box(b,0,11,-11.5,48,1,1,'pink' if lighting else 'cyan',lit=True)
    m,b = start('dj_booth',(7,3,3),'Decks · DJ at +Z')
    box(b,0,1,0,106,22,42,'ink',south=grille(106,22))
    for y in (0,22):
        box(b,0,y,0,112,3,48,'slate')
    im,p = canvas(104,18,BLACK)
    for x in range(2,104,4):
        h = 3+int(5+5*math.sin(x*.45))
        p.rectangle((x,16-h,x+1,16),VIOLET)
        p.line((x,16-h,x+1,16-h),PINK)
    wordmark(p,52,8,2)
    box(b,0,3,-23,104,18,2,'black',north=im,lit=True)
    for s in (-1,1):
        box(b,s*54,3,-21,3,19,3,'cyan',lit=True)
        box(b,s*46,25,-9,14,5,12,'dark')
        box(b,s*46,30,-9,15,18,14,'black',south=speaker(15,18),north=grille(15,18))
        box(b,s*46,31,-16,6,1,1,'pink',lit=True)
        x = s*25
        box(b,x,25,8,22,3,25,'black',up=console(22,25,True))
        jog,p = canvas(16,16,DARK)
        for r,k in [(8,SLATE),(7,BLACK),(5,PINK),(4,INK),(2,WHITE)]:
            p.ellipse((8-r,8-r,7+r,7+r),k)
        p.line((9,4,12,1),CYAN)
        box(b,x,28,8,16,2,16,'slate',up=jog)
        for j in range(4):
            box(b,x-8+5*j,28,18,3,1,2,['pink','gold','blue','cyan'][j],lit=True)
        # Routed patch leads along the back of each player.
        for j in range(2):
            z = -8-3*j
            box(b,s*(25+j*3),25.2,z/2-2,1,1,abs(z)-4,'black')
            box(b,s*17,25.4,z,15+6*j,1,1,'black')
            box(b,s*(9-3*j),25.2,z/2-1.5,1,1,abs(z)-3,'black')
    box(b,0,25,9,23,4,24,'dark',up=console(23,24,False))
    for i in range(5):
        box(b,-9+i*4,29,12+i*4%7,3,1,2,'steel')
    box(b,0,25,-15,5,8,5,'steel')
    box(b,0,33,-12,25,1,13,'slate',up=grille(25,13))
    lid,p = canvas(24,13,DARK)
    planet(p,12,6,5)
    box(b,0,34,-18,24,13,2,'steel',rot=(-10,0,0),north=lid,south=display(24,13,False))


def optics(size,color):
    im,p = canvas(size,size,BLACK)
    for i,k in enumerate([SLATE,color,WHITE][:size//2]):
        p.ellipse((i,i,size-i-1,size-i-1),k)
    p.line((1,1,size//2,1),WHITE)
    return im


def fixtures():
    m,b = start('head',(1,1.125,.90625),'Motorised head')
    box(b,0,0,0,16,3,14,'black',north=grille(16,3))
    box(b,0,1,-7,7,1,1,'cyan',lit=True)
    yoke = b.bone(m.name+'_pan',(0,3,0))
    box(yoke,0,3,0,13,2,10,'slate')
    for s in (-1,1):
        box(yoke,s*6,4,0,2,11,6,'dark')
        box(yoke,s*6,11.5,0,4,4,4,'slate')
        box(yoke,s*6,6,-3,1,4,1,'pink',lit=True)
    head = yoke.bone(m.name+'_tilt',(0,13,0))
    box(head,0,9,1,9,8,9,'black',south=grille(9,8))
    box(head,0,8,-2,7,10,5,'dark')
    box(head,0,9,-5,8,8,3,'slate')
    box(head,0,10,-6.5,6,6,1,'black',north=optics(6,CYAN),lit=True)
    for name,length,pan,tilt in [('idle',8,20,7),('sweep',4,65,21)]:
        a = m.animation(name,length)
        a.rotate(yoke,cycle(length,1,pan))
        a.rotate(head,{t:(18+x,0,0) for t,(x,_,_) in cycle(length,0,tilt,1.57).items()})
    park = m.animation('park',.6,'hold')
    park.rotate(yoke,{0:(0,0,0),.6:(0,0,0)})
    park.rotate(head,{0:(18,0,0),.6:(-62,0,0)})

    m,b = start('laser',(1,.625,.875),'Laser projector')
    box(b,0,0,0,16,2,12,'black')
    box(b,0,2,0,14,8,12,'dark',east=grille(12,8),west=grille(12,8))
    box(b,0,3,-5.5,12,6,2,'black')
    box(b,2,4,-6.5,4,4,1,'cyan',lit=True,north=optics(4,CYAN))
    for j in range(2):
        box(b,-3,4+2*j,-6.5,3,1,1,'pink' if j else 'cyan',lit=True)
    for s in (-1,1):
        box(b,s*7,2.25,0,2,4,4,'slate')
    box(b,0,4,6,9,4,2,'slate')

    for name,k in [('flame','orange'),('co2','cyan')]:
        m,b = start(name,(.75,1,.75),'Vertical effect · '+('warm' if k=='orange' else 'cold')+' trim')
        box(b,0,0,0,12,2,12,'slate')
        box(b,0,2,0,10,8,10,'black',north=grille(10,8),south=grille(10,8))
        box(b,0,9,0,11,2,11,k)
        box(b,0,4,-5,6,1,1,k,lit=True)
        for s in (-1,1):
            box(b,s*5,3,0,2,5,6,'dark')
        if name=='flame':
            box(b,0,11,0,7,4,7,'dark')
            box(b,0,14,0,8,2,8,'slate',up=optics(8,ORANGE))
        else:
            box(b,0,11,0,4,3,4,'steel')
            box(b,0,13,0,7,3,7,'slate',up=grille(7,7))
            box(b,4,10,0,2,4,2,'blue')
    m,b = start('firework',(1.125,.75,.75),'Show rack')
    box(b,0,0,0,18,3,12,'black')
    for x in (-6,0,6):
        for z in (-3,3):
            box(b,x,2,z,5,8,5,'dark')
            box(b,x,10,z,5,2,5,'steel',up=grille(5,5))
    for s in (-1,1):
        box(b,0,5,s*5,18,3,2,'gold')
        box(b,s*8,3,0,2,6,8,'slate')
    m,b = start('blinder',(1.125,.75,.625),'Four warm lamps')
    box(b,0,1,0,16,11,7,'black',south=grille(16,11))
    box(b,0,0,1,18,2,8,'slate')
    for s in (-1,1):
        box(b,s*8,2,0,2,7,3,'dark')
        for y in (2,7):
            box(b,s*4,y-.25,-3,6,5,3,'dark')
            box(b,s*4,y+.5,-4.5,4,4,1,'sun',lit=True,north=optics(4,SUN))


def cases():
    m,b = start('rack',(1,2,1),'Amp rack')
    for x in (-7,7):
        box(b,x,0,0,2,32,16,'slate')
    for y in (0,30):
        box(b,0,y,0,12,2,16,'steel')
    box(b,0,2,1.5,12,28,12,'black',south=grille(12,28))
    for i in range(7):
        box(b,0,2+4*i,-6,12,3,3,'dark',north=grille(12,3))
        box(b,-3,3+4*i,-7.5,4,1,1,'cyan' if i%2 else 'pink',lit=True)
        box(b,3,3+4*i,-7.5,2,1,1,'steel')
    m,b = start('flightcase',(1.5,1,1),'Road case')
    front,p = canvas(22,12,INK)
    planet(p,11,6,5)
    box(b,0,3.5,0,22,12,14,'ink',north=front)
    for y in (3,11,14):
        box(b,0,y,0,23,1,15,'steel')
    for s in (-1,1):
        box(b,s*10.5,6,0,2,4,8,'black')
        box(b,s*11,7,0,2,1,6,'steel')
        for t in (-1,1):
            box(b,s*9,0,t*5,3,3,2,'black')
            box(b,s*11,4,t*7,2,12,2,'slate')
            box(b,s*7,9,t*7,3,4,2,'gold')
    m,b = start('spot',(1,2,1.5),'Follow spot')
    box(b,0,0,0,16,2,16,'slate')
    box(b,0,2,0,4,17,4,'steel')
    box(b,0,12,0,5,4,5,'black')
    box(b,0,18,0,14,2,6,'dark')
    for s in (-1,1):
        box(b,6*s,20,0,2,7,5,'dark')
        box(b,6*s,24,0,4,4,4,'gold')
    box(b,0,21,4,10,11,14,'black',east=grille(14,11),west=grille(14,11))
    box(b,0,22,-6,8,8,8,'slate')
    box(b,0,21,-10,10,10,3,'black')
    box(b,0,22,-11.5,8,8,1,'sun',lit=True,north=optics(8,SUN))
    box(b,0,24,11,7,2,2,'steel')


def backstage():
    m,b = start('mirror',(2,2,1),'Dressing room vanity')
    glass,p = canvas(24,22,'#80bdda')
    for x in (4,8,20):
        p.line((x+8,0,x-8,21),'#bef6ff',3 if x==4 else 1)
    p.line((0,21,23,21),SEA)
    box(b,0,0,0,32,4,16,'plum')
    box(b,0,4,4,32,28,4,'berry')
    box(b,0,6,2,24,22,1,'steel',north=glass)
    for x in (-14,14):
        for y in range(6,30,5):
            box(b,x,y,1,3,3,3,'sun',lit=True)
    for x in range(-10,11,5):
        box(b,x,28.5,1,3,3,3,'white',lit=True)
    for x,h,k in [(-11,4,'pink'),(-7,6,'cyan'),(10,3,'violet')]:
        box(b,x,4,-4,3,h,3,k)
        box(b,x,h+4,-4,2,1,2,'gold')

    m,b = start('wardrobe',(2,2,1),'Costume rail')
    box(b,0,0,0,32,3,16,'wood')
    box(b,0,3,7,32,28,2,'plum')
    for s in (-1,1):
        box(b,s*15,3,-1,2,28,14,'wood')
    box(b,0,30,0,30,2,15,'wood')
    box(b,0,27,0,29,1,2,'steel')
    for i,k in enumerate(('pink','violet','cyan','gold')):
        x = i*7-10.5
        box(b,x,23,0,1,4,1,'gold')
        box(b,x,20,0,6,4,11,k)
        im = texture('fabric',PALETTE[k],5,14+i%3)
        p = ImageDraw.Draw(im)
        p.line((2,0,2,12),INK)
        p.line((0,1,4,1),WHITE)
        box(b,x,7-i%3,0,5,14+i%3,10,k,north=im)
        box(b,x,17.5,-4,2,4,4,k)
    m,b = start('photowall',(8,4,1),'Photo call')
    im = coast(124,58)
    p = ImageDraw.Draw(im)
    wordmark(p,62,12,2)
    for x in (12,112):
        planet(p,x,36,7)
    box(b,0,4,0,124,58,3,'plum',north=im,south=im)
    for s in (-1,1):
        box(b,59*s,0,0,10,3,16,'slate')
        box(b,62*s,3,0,4,60,5,'violet')
        box(b,62*s,6,-3,2,53,1,'cyan',lit=True)
    box(b,0,61,0,122,3,6,'berry')
    box(b,0,62,-3,118,1,1,'pink',lit=True)


def cart():
    m,b = start('golfcart',(2,2,3.5),'Crew transport')
    box(b,0,4,0,25,5,52,'dark')
    box(b,0,8.25,0,27,2,54,'violet')
    box(b,0,6,27,28,3,2,'slate')
    rim,p = canvas(10,10,BLACK)
    for r,k in [(4,DARK),(3,STEEL),(2,SLATE),(1,GOLD)]:
        p.ellipse((5-r,5-r,4+r,4+r),k)
    for s in (-1,1):
        for z in (-17,17):
            box(b,13*s,0,z,6,10,10,'black',east=rim,west=rim)
            box(b,13*s,10.5,z,5,2,14,'pink')
        box(b,13*s,11,15,2,19,2,'slate')
        box(b,13*s,10,-15,2,20,2,'slate',rot=(12,0,0))
        box(b,14*s,5,0,4,2,16,'steel')
    box(b,0,10,-20,26,6,13,'berry')
    box(b,0,14.5,-20,25,2,12,'pink')
    box(b,0,6,-27,28,3,2,'slate')
    box(b,0,10.5,-26,11,4,2,'black',north=grille(11,4))
    for s in (-1,1):
        box(b,9*s,11,-26,5,3,2,'sun',lit=True)
        box(b,10*s,11,26,4,2,2,'orange',lit=True)
    box(b,0,10,5,22,4,12,'plum')
    box(b,0,14,5,23,3,13,'white')
    box(b,0,16,11,22,7,3,'white',rot=(8,0,0))
    box(b,0,10,21,25,5,10,'violet')
    box(b,0,15,21,22,1,8,'dark')
    box(b,7,11,-9,2,8,2,'black',rot=(35,0,0))
    box(b,7,17,-6,8,2,6,'dark',rot=(25,0,0))
    box(b,0,29,0,32,3,44,'pink')
    sign,p = canvas(26,9,INK)
    label(p,'ECHIPĂ',13,4,SUN)
    box(b,0,20,-21,26,9,2,'plum',north=sign)
    for s in (-1,1):
        box(b,s*14.5,28.5,0,2,1,43,'cyan',lit=True)


def render(name,m):
    """Render the saved UVs. Keep both scale and detail views for small kit."""
    anim = 'idle' if 'idle' in m.animations else None
    flat = name.startswith(('screen','placard','banner','logo','photowall'))
    yaw,pitch = (4,3) if flat else (26,15)
    if name=='planet':
        yaw,pitch = (11,4)
    if name.startswith('desk'):
        pitch = 31
    m.render(PREVIEW/(m.name+'.png'),yaw=yaw,pitch=pitch,size=920 if flat or name in ('dj_booth','planet') else 600,
             anim=anim,player=False,background='#b7d5e9')
    m.render(PREVIEW/(m.name+'_scale.png'),yaw=155 if not flat else -24,pitch=26 if name=='dj_booth' else 11,
             size=720 if name=='dj_booth' else 440,anim=anim,time=1,background='#ffbf9e')
    if name.startswith('screen'):
        for k in (*MODES,'off'):
            m.render(PREVIEW/(m.name+'_'+k+'.png'),yaw=0,pitch=0,size=800,player=False,
                     anim=k,background='#201736')


def sheet(title, names, cols, size, height=None):
    """Contact sheets retain hard pixel edges and a shared background."""
    h = height or size
    result = Image.new('RGB',(size*cols,h*math.ceil(len(names)/cols)),'#b7d5e9')
    for i,name in enumerate(names):
        im = Image.open(PREVIEW/('stage_'+name+'.png'))
        im = im.resize((size,size),Image.Resampling.NEAREST)
        result.paste(im.crop((0,(size-h)//2,size,(size+h)//2)),(i%cols*size,i//cols*h))
    result.save(PREVIEW/(title+'.png'))


def build():
    screens()
    logo()
    mascot()
    desks()
    sound()
    cloth()
    signs()
    cases()
    backstage()
    cart()
    fixtures()
    assert len(models)==36
    for name,(m,dim,use) in models.items():
        path = HERE/(m.name+'.bbmodel')
        assert m.cube_count() < (25 if name in GEAR else 120)
        for bone in m.bones.values():
            for c in bone.cubes:
                for a,b in zip(c['frm'],c['to']):
                    assert b-a>=1 and abs(b-a-round(b-a))<1e-6
        issues = m.save(path)
        assert not issues
        if name.startswith('screen'):
            animate_sheet(m,path)
        saved = load(path)
        assert not saved.lint()
        geometry(saved,dim)
        render(name,saved)
    lineup(HERE)
    sheet('fixtures',GEAR,3,410)
    sheet('crowd',['placard_'+str(i) for i in range(1,9)],4,330)
    sheet('textiles',['banner_a','banner_b','banner_c','flag'],4,390)
    sheet('backstage',['golfcart','wardrobe','mirror','flightcase','rack','spot'],3,380)
    sheet('video',['screen_main_'+k for k in (*MODES,'off')],2,790,420)
    sheet('wings',['screen_side_'+k for k in (*MODES,'off')],3,405)
    sheet('audio',['linearray','delay_array','sub','monitor','desk_sound','desk_light'],3,380)


GEAR = ('head','laser','flame','co2','firework','blinder')
if __name__ == '__main__':
    build()
