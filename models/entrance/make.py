"""Rebuild the two-sided sunset gate and its inspection views."""
from pathlib import Path
import math
import sys
from PIL import Image, ImageDraw
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / 'tools'))
from bbkit import Model, noise, rgb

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
    img = noise(value, 6, 32, 32)
    draw = ImageDraw.Draw(img)
    for y, gain in [(0, 29), (2, 10), (23, -12), (29, -26)]:
        draw.rectangle((0,y,31, y+1 if y < 3 else 31), tuple(max(0,min(255,c+gain)) for c in color(name)))
    m.material(name,img)

def box(x,y,z,w,h,d,mat,b=root,angle=0,light=False,origin=None):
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
    panel('coast'+str(i),img.convert('RGBA'))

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
box(0,190,0,316,28,66,'plum')
box(0,189,0,202,25,76,marquee,light=True)
box(0,178,0,301,3,70,'cyan',light=True)
box(0,225,0,372,45,56,'violet')
box(0,224,0,370,42,65,'ink')
box(0,251,0,355,23,60,'plum')
box(0,263,0,350,4,61,'pink',light=True)
for x in range(-168,169,12):
    box(x,263,0,4,4,64,'sun',light=True)
for s in (-1,1):
    x=s*184
    box(x,117,0,62,170,64,'ink')
    box(x,106,0,46,136,68,'coast'+str(int(s>0)),light=True)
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
        box(xx,15.7,0,9,31.4,61,'plum')
        box(xx,3,0,10,6,66,'violet')
        for f in (-1,1):
            box(xx,16,f*32,7,23,5,'steel')
            box(xx,19,f*35,8,7,4,'black')
            box(xx,20,f*37.5,5,2,2,'cyan',light=True)
    for f in (-1,1):
        for a in (-1,1):
            box(x+a*14,28,f*32,18,3,4,'sun',light=True)
            for i,k in enumerate(['pink','orange','sun']):
                box(x+a*14+i*4-4,188,f*34,3,5+i*2,4,k,light=True)
        for i in range(5):
            box(s*(109+9*i),189,f*35,5,5,4,'sun',angle=45,light=True)
    # Twin woofers in a stepped cabinet.
    box(s*201,224,0,28,52,71,'black')
    for y in (212,236):
        for j,(r,k) in enumerate([(21,'plum'),(17,'pink'),(14,'ink'),(8,'blue'),(5,'black')]):
            box(s*201,y,0,r,r,73+2*j,k,angle=45 if j in (1,3) else 0,light=j==1)
    for i in range(14):
        box(x,46+i*9,0,63,3,24+i%4*6,['violet','pink','orange','gold'][i//4])
    box(s*156,265,0,4,72,5,'gold')
    box(s*156,302,0,7,7,7,'sun',angle=45,light=True)
    flag=root.bone('ne_flag_'+str(int(s>0)),(s*156,285,0))
    idle.rotate(flag,cycle(s,12,1))
    for j,k in enumerate(['pink','orange','gold']):
        box(s*(164+15*j),284-j*2,0,15.2,25-j*4,3+j*.3,k,flag)
    for f in (-1,1):
        box(s*175,283,3*f,10,10,3,'ink',flag,45)
        box(s*175,283,5*f,5,5,2,'snow',flag,45,True)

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
    strokes=glyphs[ch]+([(4,-26,4,14),(4,-36,5,5)] if i==7 else [])
    for f in (-1,1):
        for j,(u,v,w,h,*rot) in enumerate(strokes):
            t=math.radians(tilt)
            xx=f*(x+u*math.cos(t)-v*math.sin(t))
            yy=y+v*math.cos(t)+u*math.sin(t)
            for depth,pad,k,off in [(36,8,'plum',-3),(39,5,'berry',-2),(46,0,'snow',0)]:
                box(xx,yy+off,f*(depth+j*.18),w+pad,h+pad,10,k,b,
                    f*(tilt+(rot or [0])[0]),k=='snow')

# Layered, bevelled planet with a twin face and a continuous tilted orbit.
planet=root.bone('ne_planet',(0,317,0))
idle.move(planet,cycle(0,3))
for i,(y,w,d,k) in enumerate([(255,54,46,'plum'),(265,85,68,'red'),(277,105,85,'berry'),
 (291,121,99,'violet'),(307,132,107,'violet'),(324,130,105,'violet'),
 (340,119,98,'violet'),(354,102,84,'violet'),(366,79,65,'lilac'),(375,47,40,'pink')]):
    h=[10,10,14,14,18,16,16,12,12,6][i]
    box(0,y,0,w,h,d,k,planet)
    for s in (-1,1):
        box(s*w*.42,y,0,w*.19,h-.25,d*.69,'plum' if s>0 else 'berry',planet)
for f in (-1,1):
    for s in (-1,1):
        for j,(w,h,y,k) in enumerate([(48,23,326,'black'),(38,9,313,'black'),
                                      (34,6,318,'plum')]):
            box(s*27,y,f*(55+j),w,h,9,k,planet)
        for j in range(2):
            box(s*27+f*(j*9-6),329,f*61,4,13-j*5,3,'snow',planet,-f*35,True)
        box(s*55,333,f*51,14,8,10,'black',planet)
        box(s*39,301,f*52,11,5,6,'pink',planet)
    box(0,330,f*55,15,7,8,'black',planet)
    for j,(w,y,h,k) in enumerate([(54,296,8,'black'),(44,290,8,'black'),(29,284,7,'black'),
                                 (43,296,5,'snow'),(31,292,4,'snow'),(16,286,3,'pink')]):
        box(0,y,f*(53+j*.6),w,h,7,k,planet,light=k=='snow')
    for x,y,w in [(-24,356,18),(-38,349,9),(25,349,5)]:
        box(f*x,y,f*43,w,5,6,'lilac',planet)
ring=planet.bone('ne_orbit',(0,273,0),rotation=(0,0,-4))
idle.rotate(ring,cycle(0,2,2))
for i in range(32):
    a,b=[math.pi*j/16 for j in (i,i+1)]
    x,z=116*(math.cos(a)+math.cos(b))/2,79*(math.sin(a)+math.sin(b))/2
    dx,dz=116*(math.cos(b)-math.cos(a)),79*(math.sin(b)-math.sin(a))
    for dy,h,k,width in [(-3,6,'orange',10),(2,5,'gold',11),(5,2,'sun',9)]:
        # Sweep both arcs below the grin and up at the tips.
        rise=20*(math.cos(b)**2-math.cos(a)**2)+7*(math.sin(b)-math.sin(a))
        y=273+10*(math.cos(a)**2+math.cos(b)**2)+3.5*(math.sin(a)+math.sin(b))+dy+(i%2)*.22
        l=math.sqrt(dx*dx+dz*dz+rise*rise)/2+1.1
        ring.cube((x-l,y-h/2,z-width/2),(x+l,y+h/2,z+width/2),k,
                  rotation=(0,-math.degrees(math.asin(dz/(2*l-2.2))),math.degrees(math.atan2(rise,dx))),uv='fit',light=15 if k=='sun' else 0)

for x,y,r in [(-123,347,10),(-95,364,5),(100,351,9),(127,320,5),(-119,282,6),(89,276,8)]:
    for w,h,d,k in [(r*.55,r*2.7,5,'gold'),(r*2,r*.55,6,'gold'),(r,r,7,'sun')]:
        box(x,y,0,w,h,d,k,angle=45 if w==h else 0,light=True)

print(m.cube_count(),len(m.bones))
assert m.cube_count()<=900
m.save(HERE/'nebuniru_entrance.bbmodel')
for name,yaw,pitch,t in [('front',0,0,0),('back',180,4,0),('angle',35,11,0),
                         ('detail',-9,3,0),('idle_1',0,0,1),('idle_3',0,0,3),('idle_6',0,0,6)]:
    out=HERE/'preview'/f'{name}.png'
    m.render(out,yaw=yaw,pitch=pitch,size=2000 if name=='detail' else 1200,
             anim='idle',time=t,background='#ffbc98')
    if name=='detail':
        Image.open(out).crop((90,135,1820,1110)).save(out)
