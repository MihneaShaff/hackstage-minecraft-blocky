"""Generate the NEBUNIRU shop, from the repository root or this directory."""
import json
import math
from pathlib import Path
import sys

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
from bbkit import Model, texture

INK, GRAPE, PINK, GOLD, ICE, MILK, PEACH = (
    '#2a1548', '#8a3ffc', '#ff5fb0', '#f5b014', '#43e0ff', '#fff4dc', '#ff8a3d')
GLYPHS = dict(zip("0123456789-% ABCDEFGHIJKLMNOPQRSTUVWXYZ",
                  "75557 26227 71747 71717 55711 74717 74757 71122 75757 75717 00700 51245 00000 "
                  "25755 65656 34443 65556 74647 74644 34553 55755 72227 11152 55655 44447 57755 57555 "
                  "25552 65644 25573 65655 34216 72222 55557 55552 55775 55255 55222 71247".split()))


def lettering(draw, word, cx, cy, color, size=1):
    for i, char in enumerate(word):
        for y, row in enumerate(GLYPHS[char]):
            for x in range(3):
                if int(row) & (4 >> x):
                    u = int(cx - (len(word)*4 - 1)*size/2) + (4*i+x)*size
                    v = int(cy - 2.5*size) + y*size
                    draw.rectangle((u, v, u+size-1, v+size-1), color)


def prop(name):
    m = Model('shop_' + name)
    for k, color in zip('ink grape pink gold ice milk peach'.split(), (INK, GRAPE, PINK, GOLD, ICE, MILK, PEACH)):
        m.paint(k, 'metal' if k in ('gold', 'ink') else 'painted', color)
        m.paint(k+'cloth', 'fabric', color)
    m.paint('light', 'neon', GOLD)
    return m, m.bone('frame')


def save(m, yaw=22, pitch=12):
    if m.name.startswith(('shop_rack_', 'shop_mannequin', 'shop_conveyor')):
        m.mask_seams()
    assert not m.save(HERE / (m.name+'.bbmodel'))
    m.render(HERE / 'preview' / (m.name+'.png'), yaw=yaw, pitch=pitch, size=600)


def wheel():
    m, b = prop('wheel')
    b.cube((-22, 0, -9), (22, 3, 10), 'ink')
    b.cube((-20, 3, -8), (20, 5, 9), 'gold')
    b.cube((-6, 5, 4), (6, 87, 8), 'ink')
    for s in (-1, 1):
        b.cube((s*12-2, 4, 2), (s*12+2, 37, 6), 'gold', rotation=(0, 0, s*22.5))
    # Front is -Z. UVs run right-to-left in local X. Positive image angles run clockwise.
    face = Image.new('RGBA', (80, 80))
    hues = (ICE, PINK, '#ffe76b', '#68ffc4', '#ff9668')
    for x in range(80):
        for y in range(80):
            r = math.hypot(x-39.5, 39.5-y)
            a = math.atan2(x-39.5, 39.5-y) * 5/math.pi + .5
            if r < 40:
                col = hues[math.floor(a) % 5]
                if r > 38 or min(a%1, 1-a%1)*r < 1.15:
                    col = INK
                elif r > 37:
                    col = MILK
                face.putpixel((x, y), (*bytes.fromhex(col[1:]), 255))
    # Author on the actual pixel grid. Resampling tilted 3x5 glyphs loses strokes.
    d = ImageDraw.Draw(face)
    for label, x, y in [('-10%',40,11),('-20%',58,16),('-30%',66,31),('-40%',66,49),
                        ('-50%',58,64),('-80%',40,70),('-99%',22,64),('PUNCTE',17,46),
                        ('MERCH',15,32)]:
        lettering(d, label, x, y, INK)
    # The final sector narrows towards the centre. Step the baseline by glyph.
    d.line((16,12,16,16),INK)
    lettering(d,'NCA',24,15,INK)
    d.rectangle((26,18,28,20),outline=INK)
    for i, char in enumerate('DATA'):
        lettering(d, char, 21+4*i, 21+2*i, INK)
    disc = b.bone('disc', (0, 46, 0))
    disc.cube((-40, 6, -2), (40, 86, 0), {'north': m.material('segments', face)}, light=15, uv='fit')
    rim = Image.new('RGBA', (88, 88))
    d = ImageDraw.Draw(rim)
    for i, color in enumerate([INK, '#be5016', GOLD, '#ffe97d', INK, GRAPE]):
        d.ellipse((i, i, 87-i, 87-i), color)
    for i in range(30):
        a = i*math.pi/15
        x, y = round(43+41*math.sin(a)), round(43+41*math.cos(a))
        d.rectangle((x, y, x+1, y+1), MILK)
    b.cube((-44, 2, 0), (44, 90, 2), {'north': m.material('marquee', rim), 'south': 'marquee'}, uv='fit', light=15)
    for radius, z, col in [(7,-4,'ink'), (6,-5,'gold'), (4,-6,'pink')]:
        b.cube((-radius, 46-radius, z), (radius, 46+radius, z+1), col, light=15)
    b.cube((-1, 43, -7), (1, 49, -6), 'light', light=15)
    b.cube((-3, 45, -7.2), (3, 47, -6.2), 'light', light=15)
    pointer = b.bone('pointer', (0, 88, -5))
    pointer.cube((-5, 84, -5), (5, 91, 4), 'ink')
    pointer.cube((-4, 82, -6), (4, 90, -5), 'peach', rotation=(0,0,45), light=15)
    pointer.cube((-2, 85, -7), (2, 89, -6), 'light', light=15)
    # BetterModel only looks at a bone again when a keyframe passes: one every tick lets the shop turn the disc itself.
    m.animation('turn', 1).rotate('disc', {i/20: (0, 0, i % 2 / 100) for i in range(21)})
    save(m, 0, 2)



def marquee(d,word,w,h,size,colour):
    letters = dict(N=[17,25,25,21,19,19,17], E=[31,16,16,30,16,16,31],
                   B=[30,17,17,30,17,17,30], U=[17]*6+[14], I=[31,4,4,4,4,4,31],
                   R=[30,17,17,30,20,18,17], S=[15,16,16,14,1,1,30],
                   H=[17,17,17,31,17,17,17], O=[14,17,17,17,17,17,14],
                   P=[30,17,17,30,16,16,16], L=[16]*6+[31], W=[17,17,17,21,21,27,17],
                   A=[14,17,17,31,17,17,17], D=[30,17,17,17,17,17,30])
    for offset,ink in [(size//2,GRAPE),(0,colour)]:
        for i,char in enumerate(word):
            for j,row in enumerate(letters.get(char,())):
                for k in range(5):
                    if row & (16>>k):
                        x=(w-size*(6*len(word)-1))//2+size*(6*i+k)
                        y=(h-size*7)//2+size*j+offset
                        d.rectangle((x,y,x+size-1,y+size-1),ink)


def panel(b, key, text, width, height, y, z, size, colour=MILK, trim=ICE):
    im=Image.new('RGBA',(width,height),INK)
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((1,1,width-2,height-2),radius=min(height//3,8),outline=trim,width=max(1,size//2))
    if text in ('NEBUNIRU SHOP','IRL REWARDS'):
        marquee(d,text,width,height,4 if width>200 else 2,colour)
    else:
        lettering(d,text,width/2,height/2+max(1,size//2),GRAPE,size)
        lettering(d,text,width/2,height/2,colour,size)
    b.cube((-width/2,y,z),(width/2,y+height,z+2),
           {'north':b.model.material(key,im),'*':'ink'},uv='fit',light=15)


def shirt(b,x,y,z,colour,accent):
    c=b.cube
    c((x-5,y,z-2),(x+5,y+12,z+2),colour+'cloth')
    for s in (-1,1):
        u=x+s*7
        c((u-2,y+6,z-1.875),(u+2,y+12,z+1.875),colour+'cloth')
        c((u-2,y+5,z-2),(u+2,y+6,z+2),accent)
    c((x-2,y+11,z-2.25),(x+2,y+12,z+2.25),accent)
    c((x-2,y+5,z-2.25),(x+2,y+9,z-1.25),accent)
    c((x-3,y+6,z-2.5),(x+3,y+7,z-1.5),'milk')
    c((x-5,y,z-2.125),(x+5,y+1,z+2.125),accent)


def fixtures():
    m,b=prop('reception')
    c=b.cube
    c((-37,0,-8),(37,2,8),'ink')
    c((-36,2,-7),(36,14,7),'pink')
    c((-38,14,-9),(38,16,9),'milk')
    c((-37,12,-8),(37,14,8),'gold',light=15)
    for x in (-32,-28,-24,24,28,32):
        c((x-1,2,-8),(x+1,12,-7),'grape')
    panel(b,'front','RECEPTIE',40,10,2,-9,1)
    c((-26,16,-3),(-17,18,3),'ink')
    c((-23,18,-1),(-20,21,1),'gold')
    c((-29,21,-2),(-14,30,1),'ink')
    c((-28,22,-2.25),(-15,29,-1.25),'ice',light=15)
    for x,k in [(13,'grape'),(23,'ice')]:
        c((x-4,16,-3),(x+4,25,2),k)
        c((x-1,18,-3.25),(x+1,21,-2.25),'gold')
        for s in (-2,1):
            c((x+s,25,-1),(x+s+1,28,0),'ink')
        c((x-2,28,-1),(x+2,29,0),'ink')
    save(m)
    for style in ('shoes','shelves','rail','hats'):
        m,b=prop('rack_'+style)
        c=b.cube
        if style=='hats':
            c((-8,0,-8),(8,2,8),'ink')
            c((-6,2,-6),(6,3,6),'gold')
            c((-1,3,-1),(1,39,1),'grape')
            for i,k in enumerate(['pink','ice','peach','grape','milk']):
                y,x=8+i*7, (-1)**i*7 if i<4 else 0
                c((min(0,x)-1,y-1,-1),(max(0,x)+1,y+1,1),'gold')
                c((x-5,y+1,-5),(x+5,y+2,5),k)
                c((x-4,y+2,-4),(x+4,y+5,4),k+'cloth')
                c((x-1,y+3,-4.25),(x+1,y+4,-3.25),'gold')
        elif style=='rail':
            c((-26,0,-7),(26,2,7),'grape')
            for x in (-24,24):
                c((x-1,2,-1),(x+1,30,1),'gold')
                c((x-2,2,-5),(x+2,4,5),'pink')
            c((-26,30,-1),(26,32,1),'ink')
            for i,x in enumerate((-16,0,16)):
                z = -3 if i==1 else 1
                c((x-1,24,z-1),(x+1,33,2),'gold')
                shirt(b,x,12,z,['pink','grape','ice'][i],['ink','gold','pink'][i])
                c((x-5,4,z-1),(x+5,12,z+1),['pinkcloth','grapecloth','icecloth'][i])
        else:
            c((-25,0,5),(25,40,7),'grape')
            for x in (-24,24):
                c((x-1,0,-6),(x+1,39,5),'pink')
            for i,y in enumerate((1,12,23)):
                c((-23,y,-6),(23,y+2,5),'milk')
                c((-23,y,-7),(23,y+1,-6),'light',light=15)
                for j,x in enumerate((-16,-5,6,17)):
                    k=['pink','ice','peach','grape'][(i+j)%4]
                    if style=='shoes':
                        c((x-4,y+2,-4),(x+4,y+3,1),'ink')
                        c((x-4,y+3,-4),(x+4,y+5,1),k)
                        c((x-4,y+5,-4),(x,y+7,1),k+'cloth')
                        c((x-2,y+4,-4.25),(x+1,y+5,-3.25),'milk')
                    else:
                        for f,col in enumerate((k,'milk',k)):
                            c((x-4,y+2+2*f,-4),(x+4,y+4+2*f,4),col+'cloth')
            panel(b,'tag','DROP' if style=='shoes' else 'ACCESORII',50,10,32,-7,1)
        save(m)


def figures():
    # The shop equips an invisible armour stand here. Keep the centreline,
    # shoulders and head fixed to its skeleton so daily drops fit over the body.
    for suffix,col,accent in [('', 'grape','gold'),('_coral','pink','ink'),('_aqua','ice','pink')]:
        m,b=prop('mannequin'+suffix)
        c=b.cube
        c((-9,0,-9),(9,1,9),'grape')
        c((-8,1,-8),(8,2,8),'light',light=15)
        for x in (-4,0):
            c((x,2,-3),(x+4,5,2),accent)
            c((x,5,-2),(x+4,12,2),'ink')
        c((-4,12,-2),(4,24,2),col+'cloth')
        c((-4,12,-2.125),(4,13,2.125),accent)
        c((-2,17,-2.25),(2,21,-1.25),accent)
        c((-3,18,-2.5),(3,19,-1.5),'milk')
        for x in (-8,4):
            c((x,12,-1.75),(x+4,18,1.75),'milk')
            c((x,18,-2),(x+4,24,2),col+'cloth')
            c((x,17,-2),(x+4,18,2),accent)
        c((-4,24,-4),(4,32,4),'milk')
        for x in (-2,1):
            c((x,27,-4.125),(x+1,29,-3.125),'ink')
        save(m)
    m,b=prop('conveyor')
    for z in (-10,10):
        b.cube((-62,26,z-1),(62,28,z+1),'gold',light=15)
    for x in (-62,62):
        b.cube((x-1,26,-11),(x+1,28,11),'pink')
        b.cube((x-1,28,-1),(x+1,96,1),'grape')
    path=[(-60,-10),(-30,-10),(0,-10),(30,-10),(60,-10),(60,10),(30,10),(0,10),(-30,10),(-60,10)]
    anim=m.animation('idle',10)
    for i,k in enumerate(['grape','pink','ice','peach','milk']):
        hanger=b.bone('tee_'+str(i))
        u,v=path[2*i]
        shirt(hanger,u,6,v,k,'grape' if i else 'gold')
        hanger.cube((u-1,18,v-1),(u+1,29,v+1),'ink')
        anim.move(hanger,{t:(x-u,0,z-v) for t,(x,z) in enumerate((path*3)[2*i:2*i+11])})
    save(m,25,16)


def planet(draw, cx, cy, radius):
    # Draw at poster resolution. Keep a crisp orbit behind the sunglasses.
    r = radius
    edge, shade, mid, light = '#160e2b', '#752073', '#a9309f', '#d6658f'
    draw.ellipse((cx-r,cy-r,cx+r-1,cy+r-1), shade)
    draw.ellipse((cx-r,cy-r,cx+r-1,cy+r-4), mid)
    draw.arc((cx-r,cy-r,cx+r-1,cy+r-1), 190, 325, light, 2)
    draw.line((cx-r//2,cy-r+4,cx-2,cy-r+4),light)
    orbit = (cx-r-7,cy-5,cx+r+6,cy+5)
    draw.arc(orbit, 125, 235, GOLD, 2)
    draw.arc(orbit, -55, 55, GOLD, 2)
    draw.line((cx-r-5,cy+3,cx-7,cy+4),GOLD,2)
    draw.line((cx+6,cy+4,cx+r+4,cy+3),GOLD,2)
    draw.line((cx-r+2,cy-4,cx+r-3,cy-4),edge,2)
    for x in (cx-r+3, cx+1):
        draw.rounded_rectangle((x,cy-6,x+r-5,cy),2,edge)
        draw.line((x+2,cy-4,x+4,cy-4),MILK)
    draw.polygon([(cx-7,cy+3),(cx+6,cy+3),(cx+3,cy+8),(cx-4,cy+8)],edge)
    draw.rectangle((cx-5,cy+3,cx+4,cy+4),MILK)
    draw.line((cx-2,cy+7,cx+1,cy+7),PINK)


def signs():
    for name,word,w,h,size in [('neon','NEBUNIRU SHOP',340,54,6),('rewards','IRL REWARDS',148,24,3),
                               ('cabine','CABINE',64,16,2),('foto','FOTO',48,16,2),('desk','RECEPTIE',76,18,2),
                               ('up','ETAJ',48,16,2),('slide','TOBOGAN',64,16,2)]:
        m,b=prop(name)
        panel(b,'letters',word,w,h,0,-2,size,MILK if name!='rewards' else '#ffe469',PINK if name=='neon' else ICE)
        b.cube((-w/2,0,0),(w/2,h,3),'grape')
        for s in (-1,1):
            x=s*(w/2-2)
            b.cube((x-1,2,-3),(x+1,h-2,-2),'light',light=15)
        save(m,5,4)
    m,b=prop('hanger')
    # A bent luminous tube with a single cutout hook above the pitched shoulders.
    b.cube((-154,0,-4),(154,9,4),'gold',light=15)
    for s in (-1,1):
        b.cube((s*76-83,32,-4),(s*76+83,41,4),'gold',rotation=(0,0,-s*22.5),light=15)
        b.cube((s*147-6,1,-5),(s*147+6,12,5),'pink',light=15)
    hook=Image.new('RGBA',(70,70))
    d=ImageDraw.Draw(hook)
    d.arc((10,2,60,52),180,450,GOLD,10)
    d.arc((12,4,58,50),180,450,MILK,2)
    d.rectangle((31,43,40,70),GOLD)
    d.line((32,45,32,69),MILK,2)
    b.cube((-35,64,-4),(35,134,4),{'north':m.material('hook',hook),'south':'hook'},light=15,uv='fit')
    save(m,5,5)
    for name,word,colour in [('poster','DROP',PINK),('poster_blue','MERCH',ICE),('photo','NEBUNIRU',GOLD)]:
        m,b=prop(name)
        w,h=(96,60) if name=='photo' else (70,70)
        im=Image.new('RGBA',(w,h),INK)
        d=ImageDraw.Draw(im)
        for i,col in enumerate([GRAPE,colour,INK]):
            d.rounded_rectangle((i*3,i*3,w-1-i*3,h-1-i*3),8,col)
        lettering(d,word,w/2,h-13,colour,2)
        planet(d,w//2,27 if h==70 else 23,18 if h==70 else 14)
        b.cube((-w/2,0,-2),(w/2,h,2),{'north':m.material('poster',im),'*':'grape'},uv='fit',light=15)
        save(m,10,4)


def layout():
    points, models = {}, []

    def add(name, x, y, z, yaw=180):
        models.append(dict(id='shop_'+name, at=[x, y, z], yaw=yaw))

    def point(name, x, y, z, yaw=180):
        points['shop.'+name] = [x, y, z, yaw]

    point('door', 137.5, 80, 247.5, 0)
    point('reception', 128.5, 80, 258.5)
    point('rewards', 133.5, 80, 284.5, -155)
    point('wheel', 137.5, 80, 288.5)
    add('wheel', 137.5, 80, 288.5)
    add('reception', 128.5, 80, 257)
    add('neon', 137.5, 87, 245.8)
    for i, (x, y, z, yaw, style) in enumerate([
            (120,80,256,-90,'shoes'), (155,80,256,90,'shelves'),
            (146,80,258,180,'rail'), (127,80,264,180,'hats'),
            (147,80,269,180,'rail'), (124,80,278,180,'rail'),
            (151,80,282,180,'hats'), (120,87,255,-90,'shelves'),
            (154,87,255,90,'shoes'), (127,87,261,180,'rail'),
            (146,87,261,180,'hats'), (120,87,279,-90,'shoes'),
            (154,87,280,90,'shelves'), (128,87,279,180,'rail')], 1):
        add('rack_'+style, x+.5, y, z+.5, yaw)
        point(f'rack.{i}', x+.5-round(2*math.sin(math.radians(yaw))), y,
              z+.5+round(2*math.cos(math.radians(yaw))), (yaw+360)%360-180)
    for i, x in enumerate([121,125,129,145,149,153], 1):
        point(f'mannequin.{i}', x+.5, 81, 249.5)
        add('mannequin'+['','_coral','_aqua'][(i-1)%3], x+.5, 81, 249.5)
    for i, x in enumerate([123,137,151], 1):
        point(f'mirror.{i}', x+.5, 87, 288.7, 0)
    for i, (x, y, z, yaw) in enumerate([(141,80,253,180),(129,80,273,0),(145,87,277,90)], 1):
        point(f'staff.{i}', x+.5, y, z+.5, yaw)
    add('hanger',137.5,91,244.8)
    add('rewards',137.5,86,284.8)
    add('poster',128.5,81,239.7)
    add('poster_blue',146.5,81,239.7)
    add('conveyor',137.5,88,268)
    add('photo',123.5,80,289.8)
    add('foto',123.5,84,285.8)
    add('desk',128.5,84,256.5)
    add('up',122,84,263.5)
    add('slide',152,90,276.5,0)
    for x in (123,137,151):
        add('cabine',x+.5,91,287.8)
    doc = dict(models=models, points=points, boxes={
        'shop.inside':[118,80,248,156,94,292], 'shop.upstairs':[118,87,248,156,94,292]})
    (ROOT / 'layouts').mkdir(exist_ok=True)
    (ROOT / 'layouts/shop.json').write_text(json.dumps(doc, indent=2)+'\n')


if __name__ == '__main__':
    layout()
    wheel()
    fixtures()
    figures()
    signs()
