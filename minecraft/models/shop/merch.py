"""One set of player-pixel meshes for item JSON, cards and displays."""
import json
from PIL import Image, ImageDraw, ImageFilter
from make import ROOT, INK, MILK, GRAPE, PINK, PEACH, ICE, GOLD, prop
from bbkit import FACES, texture

PACK = ROOT/'resourcepack/assets/nibiru'
CARDS = ROOT/'plugins/nibiru-ui/art/cards'
HATS = 'bucket_hat cap sunglasses headphones glow_crown alien_antennae cat_ears star_visor'.split()
BODY = 'planet_hoodie backpack floatie towel_cape bumbag flag'.split()


def planet(d,x,y):
    d.rectangle((x+1,y,x+4,y+4),GRAPE)
    d.rectangle((x,y+1,x+5,y+3),GRAPE)
    d.line((x-1,y+3,x+6,y+1),GOLD)
    d.line((x+1,y+1,x+2,y+1),MILK)


def equipment(name):
    """Vanilla humanoid chest UVs (64x32). Leave the skin visible through unused panels."""
    img = Image.new('RGBA',(64,32))
    d = ImageDraw.Draw(img)
    if name == 'planet_hoodie':
        for box in [(16,20,24,12),(20,16,16,4),(40,20,16,12),(44,16,8,4)]:
            x,y,w,h = box
            img.paste(texture('fabric',GRAPE,w,h),(x,y))
        for x in (20,32,44):
            d.line((x,30,x+7,30),PINK)
        d.rectangle((40,27,55,29),ICE)
        d.rectangle((40,30,55,31),INK)
        d.rectangle((22,20,25,20),INK)
        for x in (21,26):
            d.line((x,21,x,23),MILK)
        d.rectangle((21,27,26,29),INK)
        d.line((22,27,25,27),PINK)
        planet(d,33,23)
        planet(d,21,22)
    elif name in ('backpack','flag'):
        for x in (20,26):
            d.rectangle((x,16,x+1,28),INK)
            d.line((x,21,x,26),ICE)
            d.line((x,26,x+1,26),GOLD)
        d.rectangle((32,20,39,30),INK)
        d.rectangle((33,21,38,29),PEACH if name=='backpack' else GRAPE)
        if name=='backpack':
            d.rectangle((32,26,39,29),PINK)
            d.line((33,26,38,26),MILK)
            d.line((36,26,36,27),GOLD)
            d.rectangle((35,22,36,23),INK)
        else:
            d.rectangle((32,21,39,22),PINK)
            d.rectangle((32,27,39,28),ICE)
            planet(d,33,22)
    elif name=='towel_cape':
        d.rectangle((20,16,27,20),PEACH)
        d.rectangle((32,20,39,31),ICE)
        for y in (21,24,27,30):
            d.line((32,y,39,y),MILK)
        d.rectangle((32,20,39,21),PEACH)
        for x in (20,26):
            d.rectangle((x,20,x+1,23),ICE)
        planet(d,33,23)
    elif name=='bumbag':
        d.rectangle((16,27,39,28),INK)
        d.rectangle((20,26,27,30),GRAPE)
        d.rectangle((21,26,26,29),PINK)
        d.line((20,27,27,27),MILK)
        d.line((25,27,25,28),GOLD)
        d.rectangle((35,27,36,28),GOLD)
    elif name=='floatie':
        d.rectangle((16,26,39,30),GRAPE)
        d.rectangle((16,26,39,28),PINK)
        for x in range(16,40,6):
            d.rectangle((x,26,x+1,30),MILK)
        d.rectangle((22,22,25,27),PINK)
        for x in (22,25):
            d.point((x,24),INK)
        d.rectangle((23,25,24,25),PEACH)
        d.line((23,26,24,26),INK)
    return img


def model(name):
    m,b = prop(name)
    m.name='merch_'+name
    c=b.cube
    if name=='bucket_hat':
        c((-5,2,-5),(5,6,5),'grapecloth')
        c((-5.125,2,-5.125),(5.125,3,5.125),'pink')
        c((-6,1,-6),(6,2,6),'ice')
        c((-1,3,-6),(1,5,-5),'gold')
        c((-2,3,-6.25),(2,4,-5.25),'milk')
    elif name=='cap':
        c((-5,1.5,-5),(5,5.5,5),'pinkcloth')
        c((-4,1,-9),(4,2,-4),'ice')
        c((-1,5.5,-1),(1,6.5,1),'gold')
        c((-1,2.5,-6),(1,4.5,-5),'milk')
        c((-2,3,-6.125),(2,4,-5.125),'grape')
    elif name in ('sunglasses','star_visor'):
        c((-5,-.5,-5.625),(5,.5,-4.625),'gold' if name=='sunglasses' else 'pink')
        for s in (-1,1):
            x=s*5
            c((x-.5,-.5,-5),(x+.5,.5,2),'ink')
            x=s*2.75
            c((x-2,-2,-6),(x+2,1,-5),'ink')
            c((x-1.5,-1.5,-6.25),(x+1.5,.5,-5.25),'pink' if name=='sunglasses' else 'ice',light=15)
            c((x,-1,-6.375),(x+1,0,-5.375),'milk',light=15)
            if name=='star_visor':
                c((x-1,-3,-6.625),(x+1,2,-5.625),'gold',light=15)
                c((x-2,-1,-6.875),(x+2,0,-5.875),'light',light=15)
    elif name=='headphones':
        c((-5,4.5,-1),(5,5.5,1),'ink')
        for s in (-1,1):
            x=s*5
            c((x-.5,0,-1),(x+.5,5,1),'grape')
            c((x-1,-2.5,-2),(x+1,2.5,2),'ink')
            x=s*6.5
            c((x-.5,-2,-2),(x+.5,2,2),'ice',light=15)
            x=s*7
            c((x-.5,-1,-1),(x+.5,1,1),'pink')
    elif name=='glow_crown':
        for s in (-1,1):
            x=s*5
            c((x-.5,2,-4.5),(x+.5,4,4.5),'gold',light=15)
            c((-5.5,2,x-.5),(5.5,4,x+.5),'gold',light=15)
            for u in (-4,0,4):
                h=7 if u==0 else 6
                c((u-1,4,x-.5),(u+1,h,x+.5),'gold',light=15)
                c((u-.5,h,x-.5),(u+.5,h+1,x+.5),'light',light=15)
            c((-.5,3,x+s*.375-.5),(.5,5,x+s*.375+.5),'pink',light=15)
    elif name in ('alien_antennae','cat_ears'):
        c((-5,4.5,-1),(5,5.5,1),'ink')
        for s in (-1,1):
            x=s*3
            if name=='alien_antennae':
                c((x-.5,5.5,-.5),(x+.5,9.5,.5),'grape')
                c((x-1.5,9.5,-1.5),(x+1.5,12.5,1.5),'ice',light=15)
                c((x-.5,10.5,-2),(x+.5,11.5,-1),'milk',light=15)
            else:
                c((x-2,5.5,-1),(x+2,7.5,1),'grape')
                c((x-1+s,7.5,-1),(x+1+s,9.5,1),'grape')
                c((x-1,5.5,-1.375),(x+1,7.5,-.375),'pink')
    elif name=='planet_hoodie':
        c((-4,-6,-2),(4,5,2),'grapecloth')
        c((-4,4,-2.5),(4,8,3.5),'grape')
        c((-3,5,-3),(3,7,-2),'ink')
        for s in (-1,1):
            x=s*6
            c((x-2,-5,-2),(x+2,5,2),'grapecloth')
            c((x-2,-6,-2),(x+2,-5,2),'ice')
        c((-4,-5,-3),(4,5,-2),{'north':m.material('badge',equipment(name).crop((20,20,28,30)))},uv='fit')
    elif name=='backpack':
        c((-4,-5,-2),(4,5,2),'peachcloth')
        c((-3,-4,-4),(3,0,-2),'pink')
        c((-3,0,-4),(3,1,-2),'milk')
        c((-1,2,-3),(1,4,-2),'ink')
        for x in (-3,2):
            c((x,-5,2),(x+1,5,4),'ink')
        c((-2,5,0),(2,6,1),'ice')
    elif name=='floatie':
        for s in (-1,1):
            x=s*6
            c((x-2,-2,-4),(x+2,2,4),'pink')
            c((-6,-2,x-2),(6,2,x+2),'pink')
            c((x-2.125,-2.125,-1),(x+2.125,2.125,1),'milk')
        c((-1,2,-7),(1,5,-5),'pink')
        c((-2,5,-9),(2,9,-5),'pink')
        c((-1,5,-11),(1,7,-9),'peach')
        c((-1,4,-11),(1,5,-10),'ink')
        for x in (-2,1):
            c((x,7,-9.25),(x+1,8,-8.25),'ink')
    elif name=='towel_cape':
        m.stripes('stripes','fabric',[ICE,MILK],2)
        c((-5,-7,-1),(5,6,1),'stripes')
        c((-5,6,-2),(5,8,2),'peach')
        c((-5,-8,-1),(5,-7,1),'gold')
    elif name=='bumbag':
        c((-7,-1,-1),(7,1,1),'ink')
        c((-4,-2,-3),(4,2,-1),'pink')
        c((-4,1,-3.25),(4,2,-2.25),'milk')
        c((1,0,-3.375),(2,2,-2.375),'gold')
    elif name=='flag':
        c((-6,-8,-1),(-5,9,0),'gold')
        c((-5,0,-1),(7,8,0),'grape')
        c((-5,6,-1.25),(7,8,-.25),'pink')
        c((-5,0,-1.25),(7,2,-.25),'ice')
        c((-1,2,-2),(3,6,-1),'peach')
        c((-2,3,-2.25),(4,4,-1.25),'milk')
    return m,b


def write(folder, name, data):
    path=PACK/folder/(name+'.json')
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(data,separators=(',',':'))+'\n')


def export(name):
    m,b = model(name)
    assert not m.lint()
    sheet,place=m._atlas()
    sheet.save(PACK/'textures/item'/f'{m.name}.png')
    elements=[]
    for cube in b.cubes:
        faces={}
        for f in FACES:
            uv=m._uv(cube,f,place)
            if uv:
                faces[f]=dict(uv=[round(x*16/sheet.width,6) for x in uv],texture='#0')
        elements.append({'from':[x+8 for x in cube['frm']], 'to':[x+8 for x in cube['to']],
                         'faces':faces, 'light_emission':cube['light']})
    def display(angle,scale,shift=0):
        return dict(rotation=angle,translation=[0,shift,0],scale=[scale]*3)
    path='nibiru:item/'+m.name
    top=max(c['to'][1] for c in b.cubes)
    bottom=min(c['frm'][1] for c in b.cubes)
    scale=min(.93,13/(top-bottom))
    center=-(top+bottom)/2
    transforms={'head':display([0,0,0],1.6), 'gui':display([18,155,0],scale,round(center*scale,2)),
                'fixed':display([0,0,0],1), 'ground':display([0,0,0],.42,2)}
    for side in ('left','right'):
        for view in ('first','third'):
            transforms[view+'person_'+side+'hand']=display([0,155,0],.52,round(center*.52,2))
    write('models/item',m.name,dict(textures={'0':path,'particle':path},elements=elements,display=transforms))
    write('items',m.name,dict(model=dict(type='minecraft:model',model=path)))
    if name in BODY:
        write('equipment',m.name,dict(layers=dict(humanoid=[dict(texture='nibiru:'+m.name)])))
        equipment(name).save(PACK/'textures/entity/equipment/humanoid'/f'{m.name}.png')
    # Render directly at card resolution. A one-pixel keyline keeps pale hems visible.
    card = CARDS/f'{m.name}.png'
    m.render(card,yaw=-24,pitch=17,size=48,background='#00ff00',player=False,zoom=.92)
    im=Image.open(card).convert('RGBA')
    mask=Image.new('L',im.size)
    for x in range(48):
        for y in range(48):
            if im.getpixel((x,y))[:3] != (0,255,0):
                mask.putpixel((x,y),255)
    out=Image.new('RGBA',im.size,INK)
    out.putalpha(mask.filter(ImageFilter.MaxFilter(3)))
    out.paste(im,mask=mask)
    out.save(card)
    return out


if __name__=='__main__':
    for folder in (CARDS,PACK/'textures/item',PACK/'textures/entity/equipment/humanoid'):
        folder.mkdir(parents=True,exist_ok=True)
    sheet=Image.new('RGB',(7*56,2*56),'#eddaf6')
    for i,name in enumerate(HATS+BODY):
        card=export(name)
        sheet.paste(card,(4+i%7*56,4+i//7*56),card)
    sheet.resize((1176,336),Image.Resampling.NEAREST).save(ROOT/'docs/img/shop/cards.png')
