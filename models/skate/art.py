"""Original 1:1 silk screens, signage, decks and gear."""
from PIL import Image,ImageDraw
import json
from pathlib import Path
from bbkit import Model, texture, ramp

INK,FOAM,MINT,PUNCH,ORBIT,MANGO="#2a1548","#f5f1ea","#43e0ff","#ff5fb0","#8a3ffc","#f5b014"
ROOT=Path(__file__).resolve().parents[2]
PACK=ROOT/"resourcepack/assets/nibiru"
CARDS=ROOT/"plugins/nibiru-ui/art/cards"
GLYPHS={
    "V":[17,17,17,17,17,10,4],"A":[14,17,17,31,17,17,17],"L":[16,16,16,16,16,16,31],
    "Z":[31,1,2,4,8,16,31],"B":[30,17,17,30,17,17,30],"O":[14,17,17,17,17,17,14],
    "R":[30,17,17,30,20,18,17],"T":[31,4,4,4,4,4,4],"I":[31,4,4,4,4,4,31],
    "S":[15,16,16,14,1,1,30],"U":[17,17,17,17,17,17,14],"P":[30,17,17,30,16,16,16],
}


def tag(word,w,h,accent):
    image=texture("painted",ORBIT,w,h)
    d=ImageDraw.Draw(image)
    # A comet flies behind a chunky italic wordmark. Draw the shadow and keyline as complete passes.
    d.polygon([(0,h*3//4),(w,h//5),(w,h//2),(0,h-2)],INK)
    d.polygon([(0,h//2),(w//2,h//4),(0,h*2//3)],accent)
    for x,y,r in [(w//7,h//2,h*2//5),(w*6//7,h//3,h//4)]:
        d.ellipse((x-r,y-r,x+r,y+r),MANGO,INK,2)
        d.arc((x-r*2,y-r//3,x+r*2,y+r//3),0,205,FOAM,2)
    k=min((w-6)//(len(word)*6+2),(h-6)//7)
    for offset,border,color in [(3,2,INK),(0,2,INK),(0,0,accent)]:
        for i,c in enumerate(word):
            for row,mask in enumerate(GLYPHS[c]):
                for col in range(5):
                    if mask & (16>>col):
                        x=(w-len(word)*6*k)//2+(6*i+col)*k+(6-row)*k//4-offset
                        y=(h-7*k)//2+row*k+offset
                        d.rectangle((x-border,y-border,x+k-1+border,y+k-1+border),FOAM if row<2 and not border else color)
    return image


def signage(save,place,points):
    for name,text,w,h,face,at,accent in [
        ("val","VAL",13,4,"north",[128.5,82,205.98],MINT),
        ("zbor","ZBOR",16,4,"east",[100.02,80,158],PUNCH),
        ("shop","ROTI",6,2,"south",[105,85,139.02],MINT),
        ("start","SUS",7,2,"north",[105.5,97,219.98],PUNCH)]:
        place(name,at)
        if not save:
            continue
        m=Model("skate_"+name)
        a=w*8
        m.material("ink",tag(text,w*16,h*16,accent))
        lo,hi={"north":((-a,0,0),(a,h*16,1)),"south":((-a,0,-1),(a,h*16,0)),
               "east":((-1,0,-a),(0,h*16,a))}[face]
        m.bone("wall").cube(lo,hi,{face:"ink"},uv="fit")
        save(m)
    for n,(x,z) in enumerate([(105.5,219.5),(129.5,188.5),(150.5,180.5),(162.5,166.5),(128.5,144.5)],1):
        y=93 if n==1 else 76 if n==5 else 80
        place("marker",[x,y-.05,z])
        points["skate.trick."+str(n)]=[x,y,z,180]
    if not save:
        return
    m=Model("skate_marker")
    mark=texture("metal",INK,16,16)
    d=ImageDraw.Draw(mark)
    for y,c in [(2,FOAM),(7,MANGO)]:
        d.polygon([(2,y+5),(7,y),(8,y),(13,y+5),(10,y+5),(8,y+3),(7,y+3),(5,y+5)],c)
    m.material("chevron",mark)
    m.bone("plate").cube((-8,0,-8),(8,1,8),{"up":"chevron"},light=15)
    save(m)

# Graphics run from nose to tail. Two contrasting inks over maple, one symbol per colourway.
PRINTS=[
    ("orbit",ORBIT,MANGO,["..##..",".####.","##..##","##..##",".####.","..##.."]),
    ("tide",MINT,INK,["...###","..##..",".##...","##..##","####..","##...."]),
    ("bolt",MANGO,INK,["..###.",".###..","#####.","..###.","..##..",".##..."]),
    ("kiss",PUNCH,FOAM,["##..##","######","######",".####.","..##..","......"]),
    ("check",INK,FOAM,["##..##","##..##","..##..","..##..","##..##","##..##"]),
    ("bloom","#ff8a3d",ORBIT,["..##..","######","##..##","##..##","######","..##.."]),
    ("viper","#91e84e",INK,["##..##","##..##",".####.","..##..",".####.","##..##"]),
    ("nova","#215fc1",MINT,["..##..","..##..","######","######","..##..","..##.."])]


def graphic(index):
    label,base,accent,glyph=PRINTS[index]
    art=texture("painted",base,6,14)
    d=ImageDraw.Draw(art)
    for y in (1,11):
        d.line((0,y+1,5,y),accent,1)
    for y,row in enumerate(glyph):
        for x,v in enumerate(row):
            if v=="#":
                d.point((x,4+y),accent)
    return art


def write_json(path,value):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(value,indent=2)+"\n")


def inventory(m):
    """Reuse the actual 3D geometry and atlas, including kick angles, in the vanilla item."""
    key="skate/"+m.name
    tex="item/"+key
    atlas,place=m._atlas()
    png=PACK/("textures/"+tex+".png")
    png.parent.mkdir(parents=True,exist_ok=True)
    atlas.save(png)
    elems=[]
    def centre(v):
        return [v[0]+8,v[1]+(5 if "board" in key else 0),v[2]+8]
    for b in m.bones.values():
        for c in b.cubes:
            elem={"from":centre(c["frm"]),"to":centre(c["to"]),"faces":{}}
            for face in ("up","down","north","south","west","east"):
                uv=m._uv(c,face,place)
                if uv:
                    elem["faces"][face]={"texture":"#deck","uv":[v*16/atlas.width for v in uv]}
            if any(c["rotation"]):
                elem["rotation"]={"axis":"x","angle":c["rotation"][0],"origin":centre(c["origin"])}
            elems.append(elem)
    display={"gui":{"rotation":[-65,25,25] if "board" in key else [25,35,0],"scale":[.86]*3},
             "thirdperson_righthand":{"rotation":[0,90,25],"scale":[.8]*3},
             "firstperson_righthand":{"rotation":[20,45,0],"scale":[.65]*3}}
    write_json(PACK/("models/"+tex+".json"),dict(textures=dict(deck="nibiru:"+tex,particle="#deck"),elements=elems,display=display))
    write_json(PACK/("items/"+key+".json"),{"model":{"type":"minecraft:model","model":"nibiru:"+tex}})


def decks(save,place):
    place("rack",[105,81.6,133.07])
    if not save:
        return
    CARDS.mkdir(exist_ok=True,parents=True)
    rack=Model("skate_rack")
    shelf=rack.bone("decks")
    gallery=Image.new("RGBA",(4*128,2*128),INK)
    for i,(label,base,accent,_) in enumerate(PRINTS):
        name="skate_board"+("_"+label if i else "")
        m=Model(name)
        for key,color in [("grip",INK),("tire",FOAM),("axle","#8d93a6"),("tip",base),("cap",accent)]:
            m.paint(key,"metal" if key=="axle" else "painted",color)
        art=graphic(i)
        m.material("art",art)
        b=m.bone("deck")
        b.cube((-3,3,-7),(3,4,7),{"down":"art","up":"grip","side":"tip"})
        roll=m.animation("roll",length=.6)
        for sign,part in [(-1,"front"),(1,"rear")]:
            z=sign*5
            b.cube((-2.875,3,7*sign-(2 if sign<0 else 0)),(2.875,4,7*sign+(2 if sign>0 else 0)),
                   {"up":"cap","*":"tip"},rotation=(-22.5*sign,0,0),origin=(0,3,7*sign))
            b.cube((-2,1,z-.5),(2,2,z+.5),"axle")
            b.cube((-1,2,z-.5),(1,3,z+.5),"axle")
            ax=b.bone(part,pivot=(0,1,z))
            for x in (-3,2):
                ax.cube((x,0,z-1),(x+1,2,z+1),{"up":"cap","*":"tire"})
            roll.rotate(ax,{0:(0,0,0),.15:(90,0,0),.30:(180,0,0),.45:(270,0,0),.6:(360,0,0)})
        save(m)
        inventory(m)
        small=Image.new("RGBA",(10,20))
        d=ImageDraw.Draw(small)
        d.rounded_rectangle((1,0,8,19),radius=3,fill=base,outline=ramp(base)[0])
        small.paste(art,(2,3))
        for y in (3,15):
            for x in (0,8):
                d.rectangle((x,y,x+1,y+1),FOAM)
            d.line((2,y,7,y),"#8d93a6")
        card=small.resize((20,40),Image.Resampling.NEAREST).rotate(-32,Image.Resampling.NEAREST,expand=True)
        dst=Image.new("RGBA",(48,48))
        dst.paste(card,((48-card.width)//2,(48-card.height)//2))
        dst.save(CARDS/(name+".png"))
        gallery.alpha_composite(dst.resize((96,96),Image.Resampling.NEAREST),((i%4)*128+16,(i//4)*128+16))
        key=rack.material(label,art)
        rack.paint(label+"_rim","painted",base)
        x=i*11-42
        shelf.cube((x,0,0),(x+6,14,1),{"south":key,"*":label+"_rim"})
    save(rack)
    gallery.save(ROOT/"docs/img/skate/decks.png")


def gear(save,place):
    place("trophy",[102.5,81,138.5])
    if not save:
        return
    for item in ["helmet","pads","trophy"]:
        m=Model("skate_"+item)
        for key,color in [("ink",INK),("gold",MANGO),("mint",MINT),("pink",PUNCH),("light",FOAM)]:
            m.paint(key,"metal",color)
        b=m.bone("shell")
        if item=="helmet":
            b.cube((-5,3,-5),(5,7,5),"mint")
            b.cube((-4,7,-4),(4,8,4),"pink")
            b.cube((-5,0,2),(5,3,5),"ink")
            for x in (-5,3):
                b.cube((x,0,-2),(x+2,3,2),"ink")
            b.cube((-3,3,-6),(3,4,-5),"gold")
        elif item=="pads":
            for x in (-5,1):
                b.cube((x,0,-2),(x+4,5,2),"ink")
                b.cube((x,1,-3),(x+4,4,-2),"mint")
                b.cube((x+1,2,-4),(x+3,3,-3),"gold")
        else:
            b.cube((-5,0,-3),(5,2,3),"ink")
            b.cube((-4,2,-2),(4,3,2),"gold")
            b.cube((-1,3,-1),(1,8,1),"pink")
            b.cube((-4,8,-3),(4,12,3),"gold")
            b.cube((-5,12,-4),(5,13,4),"light",light=15)
            for x in (-7,6):
                b.cube((x,9,-1),(x+1,12,1),"gold")
                b.cube((min(x,-4) if x<0 else 4,8,-1),(-4 if x<0 else 7,9,1),"gold")
            b.cube((-1,9,-4),(1,11,-3),"mint")
        save(m)
        inventory(m)
    for layer,item in [("humanoid","helmet"),("humanoid_leggings","pads")]:
        key="skate_"+item
        skin=Image.new("RGBA",(64,32))
        d=ImageDraw.Draw(skin)
        if item=="helmet":
            skin.paste(texture("painted",MINT,16,8),(8,0))
            skin.paste(texture("metal",MINT,32,4),(0,8))
            d.rectangle((0,12,7,13),INK)
            d.rectangle((16,12,31,13),INK)
            d.rectangle((11,0,12,11),PUNCH)
            d.line((8,11,15,11),MANGO)
        else:
            d.rectangle((0,24,15,28),INK)
            d.rectangle((4,24,7,27),MINT)
            d.rectangle((5,25,6,26),MANGO)
            d.line((0,28,15,28),ORBIT)
        folder=PACK/"textures/entity/equipment"/layer
        folder.mkdir(parents=True,exist_ok=True)
        skin.save(folder/(key+".png"))
        write_json(PACK/"equipment"/(key+".json"),{"layers":{layer:[{"texture":"nibiru:"+key}]}})
