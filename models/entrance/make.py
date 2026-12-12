"""Rebuild the two-sided sunset gate and its inspection views."""
from pathlib import Path
import math
import sys
from PIL import Image, ImageDraw
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / 'tools'))
from bbkit import Model, ramp, rgb, texture

m = Model('nebuniru_entrance')
root = m.bone('ne_gate')
idle = m.animation('idle', 8)
colors = dict(ink='190e35', plum='381866', violet='7936db', lilac='bc7aff',
              pink='ff5fb0', berry='d62cae', red='ad216f', orange='ff823d',
              gold='f5b014', sun='ffdf65', snow='fffaf2', cyan='43e0ff',
              sea='2174bc', black='0e0a21', steel='8d93a6', blue='3947ab')
def color(k):
    return rgb(colors[k])

for name, value in colors.items():
    kind = 'metal' if name in ('steel','gold','black') else 'painted'
    m.paint(name,kind,value)
    m.paint('lit_'+name,'neon',value)
m.stripes('awning','fabric',[colors[k] for k in ('pink','orange','gold')],15)

def box(x,y,z,w,h,d,mat,b=root,angle=0,light=False,origin=None):
    if light and isinstance(mat,str) and mat in colors:
        mat='lit_'+mat
    b.cube((x-w/2,y-h/2,z-d/2),(x+w/2,y+h/2,z+d/2),mat,
           rotation=(0,0,angle),origin=origin,light=15 if light else 0,uv='fit')

def cycle(phase,amp,axis=1):
    return {i/2:tuple(round(amp*math.sin(math.pi*(i%16)/8+phase),4) if j==axis else 0
                      for j in range(3)) for i in range(17)}

def panel(name,img):
    m.material(name,img)
    return dict(north=name,south=name,**{'*':'ink'})

# A miniature seaside print on each tower.
sky = Image.new('RGB',(46,136))
p = ImageDraw.Draw(sky)
for y,k in [(0,'ink'),(18,'plum'),(34,'violet'),(49,'berry'),(64,'pink'),
            (77,'orange'),(90,'gold'),(96,'sea'),(103,'blue'),(118,'plum')]:
    p.rectangle((0,y,45,135),color(k))
for x,y in [(8,11),(34,22),(14,37),(39,49),(22,18),(5,57),(29,42)]:
    p.line((x-2,y,x+2,y),color('snow'))
    p.line((x,y-3,x,y+3),color('snow'))
p.ellipse((9,61,44,96),color('sun'))
for y in range(78,96,5):
    p.line((6,y,45,y),color('orange'),2)
for i in range(34):
    x,y = i*17%46,97+i*7%38
    p.line((x,y,x+3+i%9,y),color(['cyan','violet','pink','sea'][i%4]))
p.polygon([(0,110),(6,93),(13,81),(20,69),(21,72),(14,88),(11,101),(24,107),(32,116),(0,115)],color('ink'))
for dx,dy in [(-23,5),(-17,-13),(-4,-21),(15,-16),(22,-2),(14,14),(-12,15)]:
    p.polygon([(20,71),(20+dx//2,64+dy//2),(20+dx,71+dy),
               (20+dx//2,70+dy//2)],color('ink'))
for i,img in enumerate([sky,sky.transpose(Image.Transpose.FLIP_LEFT_RIGHT)]):
    m.material('coast'+str(i),img.convert('RGBA'))

# Hand-pixelled Romanian marquee. The comma has a clear gap under the S.
font = dict(O='6999996',R='e99eaa9',A='699f999',Ș='788611e',U='9999996',
            L='888888f',F='f88e888',E='f88e88f',S='788611e',T='f222222',
            I='7222227',V='9999966')
sign = Image.new('RGBA',(192,24),color('ink'))
p = ImageDraw.Draw(sign)
p.rectangle((0,0,191,23),outline=color('berry'))
for i,ch in enumerate('ORAȘUL FESTIVAL'):
    if ch==' ': continue
    x=8+i*12
    for y,row in enumerate(font[ch]):
        for j in range(4):
            if int(row,16)&(8>>j):
                p.rectangle((x+2*j,4+2*y,x+2*j+1,5+2*y),color('sun' if i<6 else 'snow'))
    if ch=='Ș':
        p.line((x+4,19,x+4,20,x+3,21),color('sun'),2)
marquee=panel('marquee',sign)
# The bulbs, side diamonds and speaker cones are all painted in place.
trim=texture('neon',colors['pink'],350,4)
p=ImageDraw.Draw(trim)
for x in range(7,350,12):
    p.rectangle((x-2,0,x+1,3),color('sun'))
fascia=texture('painted',colors['plum'],316,28)
p=ImageDraw.Draw(fascia)
for side in (-1,1):
    for i in range(5):
        x=158+side*(107+i*10)
        p.polygon([(x-4,14),(x,10),(x+4,14),(x,18)],color('gold'))
        p.line((x-2,14,x,12,x+2,14),color('sun'),2)
woofer=texture('metal',colors['black'],28,52)
p=ImageDraw.Draw(woofer)
for y in (13,38):
    for radius,k in [(12,'plum'),(10,'pink'),(8,'ink'),(5,'blue'),(3,'black')]:
        p.ellipse((14-radius,y-radius,14+radius,y+radius),color(k))
    p.line((8,y-7,12,y-9),color('snow'),2)
    p.line((12,y-3,15,y-3),color('lilac'))
speaker=panel('woofer',woofer)
scanner=texture('metal',colors['steel'],8,23)
p=ImageDraw.Draw(scanner)
p.rectangle((0,4,7,10),color('black'))
p.rectangle((1,5,6,6),color('cyan'))
reader=panel('reader',scanner)
sidewall=texture('painted',colors['ink'],64,170)
p=ImageDraw.Draw(sidewall)
for i in range(14):
    y=154-i*9
    w=12+i%4*3
    k=['violet','pink','orange','gold'][i//4]
    p.rectangle((32-w,y,32+w,y+3),color(k))
    p.line((32-w,y,32+w,y),ramp(colors[k])[3])
m.material('vents',sidewall)
# Sew the diamond patch directly into the fabric on both sides.
flag_art=Image.new('RGBA',(45,24))
for i,k in enumerate(('pink','orange','gold')):
    flag_art.paste(texture('fabric',colors[k],15,24,i),(15*i,0))
p=ImageDraw.Draw(flag_art)
for r,k in [(9,'ink'),(5,'snow'),(2,'pink')]:
    p.polygon([(22-r,12),(22,12-r),(22+r,12),(22,12+r)],color(k))
cloth=panel('pennant',flag_art)|{'*':'awning'}
housing=texture('metal',colors['ink'],62,170)
p=ImageDraw.Draw(housing)
for x in (11,40):
    for j,k in enumerate(('pink','orange','sun')):
        for t in range(2+j):
            p.rectangle((x+4*j,15-3*t,x+4*j+2,16-3*t),color(k))
m.material('housing',housing)
box(0,190,0,316,28,66,panel('fascia',fascia),light=True)
box(0,189,0,192,24,76,marquee,light=True)
box(0,178,0,301,3,70,'cyan',light=True)
box(0,224,0,370,42,65,'ink')
box(0,251,0,355,23,60,'plum')
box(0,263,0,350,4,61,panel('bulbs',trim),light=True)
for s in (-1,1):
    x=s*184
    box(x,117,0,62,170,64,dict(east='vents',west='vents',north='housing',south='housing',**{'*':'ink'}))
    box(x,106,0,46,136,68,dict(north='coast'+str(int(s>0)),south='coast'+str(int(s<0)),**{'*':'plum'}),light=True)
    for a in (-1,1):
        box(x+a*27,107,0,6,137,73,'violet')
        box(x+a*27,107,0,3,133,76,'pink',light=True)
        for z in (-27,27):
            box(x+a*29,109,z,5,131,5,'cyan',light=True)
    for y,k,h in [(34,'violet',6),(38,'cyan',2),(175,'orange',5),(180,'pink',5),(201,'gold',5)]:
        box(x,y,0,64,h,78,k,light=k in ['cyan','pink'])
    # A walk-through ticket lane in each tower.
    for a in (-1,1):
        xx=x+a*27
        box(xx,16,0,9,32,61,'plum')
        box(xx,3,0,10,6,66,'violet')
        box(xx,16,0,8,23,70,reader,light=True)
    box(x,29,0,40,3,68,'sun',light=True)
    box(s*201,224,0,28,52,71,speaker)
    box(s*156,265,0,4,72,5,'gold')
    box(s*156,302,0,7,7,7,'sun',angle=45,light=True)
    flag=root.bone('ne_flag_'+str(int(s>0)),(s*156,285,0))
    idle.rotate(flag,cycle(s,12,1))
    box(s*179,283,0,45,24,3,cloth,flag)

# Stroke rectangles measured from the centre of a 36 x 46 cap.
stems=[(-13,0,10,46),(13,0,10,46)]
glyphs={
'N':stems+[(0,0,10,49,33)],
'E':[stems[0],(3,18,30,10),(0,0,24,9),(3,-18,30,10)],
'B':[stems[0],(0,18,25,10),(1,0,25,9),(0,-18,27,10),(11,9,10,16),(13,-9,10,16)],
'U':[(-13,3,10,40),(13,3,10,40),(0,-18,26,10)],
'I':[(0,0,11,46)],
'R':[stems[0],(0,18,26,10),(0,0,26,10),(12,9,10,16),(8,-11,11,26,35)]}
for i,(ch,x,y,tilt) in enumerate(zip('NEBUNIRU',[-157,-112,-67,-21,25,59,94,141],
                                    [231,237,230,234,232,237,231,236],[-7,5,-4,7,-6,-5,-7,7])):
    b=root.bone('ne_letter_'+str(i),(0,y,0))
    idle.move(b,cycle(-i*.8,2.1))
    strokes=glyphs[ch]
    for f in (-1,1):
        for j,(u,v,w,h,*rot) in enumerate(strokes):
            t=math.radians(tilt)
            xx=f*(x+u*math.cos(t)-v*math.sin(t))
            yy=y+v*math.cos(t)+u*math.sin(t)
            for depth,pad,k,off in [(36,8,'plum',-3),(39,5,'berry',-2),(46,0,'snow',0)]:
                box(xx,yy+off,f*(depth+j*.18),w+pad,h+pad,10,k,b,
                    f*(tilt+(rot or [0])[0]),k=='snow')

# Three intersecting volumes round out the silhouette. Both cheeks and the
# mouth live on the broad face, leaving just the glasses proud of the surface.
planet=root.bone('ne_planet',(0,317,0))
idle.move(planet,cycle(0,3))
face=texture('painted',colors['violet'],110,106)
p=ImageDraw.Draw(face)
tones=ramp(colors['violet'])
for x,y,r in [(19,17,7),(33,11,4),(86,18,8),(98,24,3),(12,86,5),(95,92,7)]:
    p.ellipse((x-r,y-r,x+r,y+r),tones[3])
    p.ellipse((x-r,y-r,x+r,y+r-2),tones[1])
    p.rectangle((x-r+2,y-2,x+1,y+1),tones[2])
for x in (14,95):
    p.rectangle((x-6,64,x+6,68),color('pink'))
    p.line((x-4,64,x,64),color('snow'))
for width,y,h,k in [(56,69,8,'black'),(46,77,6,'black'),(32,83,5,'black'),
                    (44,71,5,'snow'),(32,76,3,'snow'),(17,82,3,'pink')]:
    left=55-width//2
    p.rectangle((left,y,left+width-1,y+h-1),color(k))
box(0,317,0,110,106,108,panel('planet',face)|{'*':'violet'},planet)
box(0,317,0,132,78,82,'violet',planet)
box(0,317,0,84,122,84,'violet',planet)
lens=texture('metal',colors['black'],48,29)
p=ImageDraw.Draw(lens)
p.rectangle((3,4,44,24),color('ink'))
p.rectangle((4,5,43,20),color('black'))
for x,h in [(16,12),(25,8)]:
    p.line((x,7,x-h*2//3,7+h),color('snow'),4)
glasses=panel('lens',lens)|{'*':'black'}
for f in (-1,1):
    for s in (-1,1):
        box(s*27,324,f*57,48,29,9,glasses,planet)
        box(s*55,333,f*48,14,8,19,'black',planet)
    box(0,330,f*55,15,7,8,'black',planet)
ring=planet.bone('ne_orbit',(0,273,0),rotation=(0,0,-4))
idle.rotate(ring,cycle(0,2,2))
for i in range(16):
    a,b=[math.pi*j/8 for j in (i,i+1)]
    x,z=116*(math.cos(a)+math.cos(b))/2,79*(math.sin(a)+math.sin(b))/2
    dx,dz=116*(math.cos(b)-math.cos(a)),79*(math.sin(b)-math.sin(a))
    # Sweep both arcs below the grin and up at the tips.
    rise=20*(math.cos(b)**2-math.cos(a)**2)+7*(math.sin(b)-math.sin(a))
    y=273+10*(math.cos(a)**2+math.cos(b)**2)+3.5*(math.sin(a)+math.sin(b))
    length=math.sqrt(dx*dx+dz*dz+rise*rise)
    half=math.ceil(length+2)/2
    ring.cube((x-half,y-6,z-5),(x+half,y+6,z+5),'gold',
              rotation=(0,-math.degrees(math.asin(dz/length)),math.degrees(math.atan2(rise,dx))))

for x,y,r in [(-123,347,10),(-95,364,5),(100,351,9),(127,320,5),(-119,282,6),(89,276,8)]:
    star=Image.new('RGBA',(2*r+1,3*r+1))
    p=ImageDraw.Draw(star)
    mid=3*r//2
    p.polygon([(r,0),(r+r//3,mid-r//3),(2*r,mid),(r+r//3,mid+r//3),
               (r,3*r),(r-r//3,mid+r//3),(0,mid),(r-r//3,mid-r//3)],color('gold'))
    p.line((r,mid-r//2,r,mid+r//2),color('sun'),2)
    name='star'+str(r)
    m.material(name,star)
    box(x,y,0,star.width,star.height,1,dict(north=name,south=name,**{'*':None}),light=True)

print(m.cube_count(),len(m.bones))
assert m.cube_count()<=900
for bone in m.bones.values():
    for cube in bone.cubes:
        lo,hi=cube['frm'],cube['to']
        assert all(b-a>=1 and abs(round(b-a)-(b-a))<1e-6 for a,b in zip(lo,hi))
        if lo[1]<176:
            assert bone is root and not any(cube['rotation'])
            assert lo[0]>=152 or hi[0]<=-152
assert not m.lint()
m.save(HERE/'nebuniru_entrance.bbmodel')
for name,yaw,pitch,t in [('front',0,0,0),('back',180,4,0),('angle',35,11,0),
                         ('detail',-9,3,0),('idle_1',0,0,1),('idle_3',0,0,3),('idle_6',0,0,6)]:
    out=HERE/'preview'/f'{name}.png'
    m.render(out,yaw=yaw,pitch=pitch,size=2000 if name=='detail' else 1200,
             anim='idle',time=t,background='#ffbc98')
    if name=='detail':
        Image.open(out).crop((90,135,1820,1110)).save(out)
