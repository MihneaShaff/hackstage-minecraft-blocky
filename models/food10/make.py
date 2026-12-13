"""Bake the boulevard props and review sheets from the order menu and hand sprites."""
import json
import re
import sys
from pathlib import Path
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0,str(ROOT/"tools"))
from bbkit import Model, ramp, tile
from make_brand_art import label, INK, PAPER, GOLD
from mascots import sculpt

SOURCE = Path(sys.argv[1]) if len(sys.argv)>1 else ROOT
data = (SOURCE/"plugins/nibiru-food/src/main/resources/food.yml").read_text()
layout = json.loads((ROOT/"layouts/food.json").read_text())
brands = [key.split(".")[0] for key in layout["boxes"] if key.endswith(".inside")]
rows = []
out = ROOT/"docs/img/food10"
out.mkdir(parents=True,exist_ok=True)
pal = dict(ink=INK, cream=PAPER, gold=GOLD, red="#e73e54", pink="#ff73ac", cocoa="#693943",
           biscuit="#dc8947", teal="#28c4ab", lime="#96cd44", steel="#8892b1", white="#fffaf2",
           grape="#8543de", orange="#ff8a3d", cyan="#43e0ff", cola="#432837")

def start(name, a="#ff5fb0", b="#43e0ff"):
    m = Model(name)
    for k,color in dict(pal,main=a,trim=b).items():
        m.paint(k,"metal" if k in ("steel","gold") else "painted",color)
    m.paint("lit","neon",a)
    m.paint("bulb","neon",PAPER)
    bone=m.bone("frame")
    def c(x,y,z,w,h,d,mat,**kw):
        bone.cube((x,y,z),(x+w,y+h,z+d),mat,light=15 if isinstance(mat,dict) or mat in ("lit","bulb") else 0,**kw)
    return m,c

def save(m,anchor):
    if m.save(HERE/(m.name+".bbmodel")):
        raise ValueError(m.name)
    bounds=[(max(c["to"][i] for b in m.bones.values() for c in b.cubes)-
             min(c["frm"][i] for b in m.bones.values() for c in b.cubes))/16 for i in range(3)]
    rows.append("| "+" | ".join([m.name," × ".join("%.2f"%v for v in bounds),str(m.cube_count()),str(len(m.bones)),
                                ", ".join(m.animations) or "–",anchor])+" |")
    m.render(HERE/"preview"/(m.name+".png"),yaw=18,pitch=11,size=360,background="#312449",player=True)

def face(m,c,im,x,y,z,depth=2,side="ink",name="art"):
    m.material(name,im)
    c(x,y,z,im.width,im.height,depth,{"north":name,"*":side},uv="fit")

def stamp(im,text,x,y,size,color):
    d=ImageDraw.Draw(im)
    label(d,x+1,y+1,text,size,INK)
    label(d,x,y,text,size,color)

def sprite(dish):
    im = Image.open(SOURCE/("resourcepack/assets/nibiru/textures/item/food10/"+dish+".png")).convert("RGBA")
    # Keep the icing highlights in the same warm white as the lettering.
    d = ImageDraw.Draw(im)
    for y in range(im.height):
        for x in range(im.width):
            if im.getpixel((x,y)) == (255,255,255,255):
                d.point((x,y),PAPER)
    return im

def brand(key):
    section=data.split("\n  "+key+":\n")[1].split("\n\n")[0]
    title,a,b=[re.search('    '+f+': "([^"]+)"',section)[1] for f in ("name","color","accent")]
    dishes=re.findall(r'      (\w+): \{name: "([^"]+)"',section)
    assert len(dishes)==6
    m,c=start(key+"_sign",a,b)
    # Backlit framed wordmark, a diamond service badge and chase bulbs.
    im=tile(INK,172,40)
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((1,1,170,38),7,ramp(b)[0],a,2)
    d.rounded_rectangle((4,4,167,35),5,INK)
    d.polygon([(6,20),(20,6),(34,20),(20,34)],b,a)
    im.alpha_composite(sprite(dishes[0][0]),(12,12))
    lines=title.upper().replace("'","").split()
    if len(title)>11:
        top=lines[0] if len(lines)<3 or key=="kmc" else " ".join(lines[:-1])
        bottom=" ".join(lines[1:]) if key=="kmc" else lines[-1]
        stamp(im,top,100,5,2,PAPER)
        if key=="dunkin_donkey":
            d.line([(138,6),(138,9),(136,11)],PAPER,2)
        stamp(im,bottom,100,21,2,GOLD)
    else:
        stamp(im,title.upper(),100,13,2,PAPER)
    face(m,c,im,-86,3,-4,5,"trim")
    for x in (-89,86):
        c(x,6,-5,3,34,7,"main")
        for y in range(8,40,7):
            c(x,y,-6,3,3,1,"bulb")
    for y in (0,43):
        c(-83,y,-5,166,3,6,"main")
        c(-77,y+1,-6,154,1,1,"lit")
    save(m,"fascia")
    m,c=start(key+"_menu",a,b)
    for i,(dish,text) in enumerate(dishes[:3]):
        im=tile(INK,96,30)
        d=ImageDraw.Draw(im)
        d.rectangle((0,0,95,1),a)
        d.rectangle((0,28,95,29),b)
        d.rounded_rectangle((2,4,21,25),3,ramp(a)[0])
        im.alpha_composite(sprite(dish),(4,7))
        # Up to three rows, eleven letters per row beside the dish sprite.
        words=text.upper().replace("&"," ").replace("-"," ").split()
        lines=[]
        for word in words:
            if lines and len(lines[-1])+len(word)<11:
                lines[-1]+=" "+word
            else:
                lines.append(word)
        assert len(lines)<=3 and max(map(len,lines))<=11, text
        for k,line in enumerate(lines):
            label(d,59,15-4*len(lines)+k*8,line,1,PAPER if k!=1 else GOLD)
        face(m,c,im,50-i*98,0,-2,3,"ink",dish)
    save(m,"pass")
    m,c=start("food_kiosk" if key=="minedonalds" else "food_kiosk_"+key,a,b)
    c(-9,0,-6,18,2,12,"ink")
    c(-7,2,-4,14,2,8,"steel")
    # Keep the header below the floating order prompt at 2.45 m.
    c(-5,4,-3,10,5,6,"main")
    c(-9,9,-4,18,27,8,"cream")
    c(-10,10,-3,1,25,6,"trim")
    c(9,10,-3,1,25,6,"trim")
    im=tile(INK,16,21)
    im.alpha_composite(sprite(dishes[0][0]),(0,0))
    d=ImageDraw.Draw(im)
    d.rectangle((2,16,13,19),a)
    d.line((5,17,10,17),PAPER)
    face(m,c,im,-8,14,-5,1)
    c(-6,11,-5,7,1,1,"ink")
    c(4,10,-6,3,3,2,"trim")
    c(4,12,-7,3,1,1,"bulb")
    c(-8,36,-3,16,2,6,"lit")
    save(m,"floor")
    m,c=start(key+"_mascot",a,b)
    sculpt(key,m,c)
    if key == "burger_king_kong":
        m.mask_seams()
    save(m,"rooftop")

def service():
    for name,text,sub,width in [("map","NEBUNIRU","10 RESTAURANTE",94),("snack","GUSTARI","LA PACHET",64)]:
        m,c=start("food_"+name)
        im=tile(INK,width,24)
        stamp(im,text,width//2,3,1,GOLD)
        stamp(im,sub,width//2,14,1,PAPER)
        face(m,c,im,-width//2,2,-2)
        for y in (0,26):
            c(-width//2,y,-3,width,2,4,"lit")
        for x in (-width//2-2,width//2):
            c(x,0,-3,2,28,4,"trim")
        save(m,"street")
    for name,text,width in [("wc","WC  OCUPAT DIN 1999",120),("up","TERASA  SUS",74)]:
        m,c=start("food_"+name)
        im=tile(INK,width,13)
        stamp(im,text,width//2,3,1,PAPER)
        face(m,c,im,-width//2,0,-2)
        for x in (-width//2,width//2-2):
            c(x,13,-2,2,6,2,"steel")
        c(-width//2,19,-2,width,2,2,"lit")
        c(-width//2,0,-3,width,1,1,"lit")
        save(m,"above doorway")
    m,c=start("food_numbers")
    c(-15,0,-6,30,2,12,"steel")
    for i in range(4):
        x=i*7-13
        c(x,2,-3,5,10,6,"ink")
        c(x,12,-3,5,2,6,"lit")
    im=tile(INK,70,12)
    stamp(im,"LOCATOARE",35,2,1,PAPER)
    face(m,c,im,-35,15,-3,4)
    for x in (-14,12):
        c(x,2,3,2,21,2,"main")
    save(m,"counter")
    m,c=start("food_tray")
    c(-7,0,-5,14,1,10,"trim")
    for x in (-8,7):
        c(x,0,-6,1,2,12,"ink")
    for z in (-6,5):
        c(-7,0,z,14,2,1,"ink")
    c(-6,1,-4,12,1,8,"cream")
    save(m,"table")
    m,c=start("food_locator")
    c(-5,0,-3,10,1,6,"ink")
    c(-4,1,-2,8,1,4,"steel")
    c(-1,2,-1,2,4,2,"ink")
    im=tile(INK,9,9)
    label(ImageDraw.Draw(im),4,1,"7",1,GOLD)
    face(m,c,im,-4.5,6,-1,2)
    led=m.bone("signal",pivot=(0,15,0))
    led.cube((-4,15,-1),(4,17,1),"lit",light=15)
    m.animation("idle",2).move(led,{0:(0,0,0),1:(0,.5,0),2:(0,0,0)})
    m.animation("blink",.6).scale(led,{0:(1,1,1),.25:(1,1,1),.3:(.01,.01,.01),.55:(.01,.01,.01),.6:(1,1,1)})
    save(m,"table")

service()
for key in brands:
    brand(key)
(HERE/"README.md").write_text("""# Food boulevard models

Run `python3 models/food10/make.py` after exporting the layout and installing the NibiruFood source and its hand sprites in the checkout. An optional first argument points at an alternate source tree for those two inputs. The menu features the first three dishes per restaurant. All faces look north at yaw 180. Anchors are bottom centres. Sizes are unrotated bounds in blocks.

| ID | X × Y × Z | Cubes | Bones | Animation | Anchor |
| --- | --- | --- | --- | --- | --- |
"""+"\n".join(rows)+"\n")
