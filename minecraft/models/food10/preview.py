"""Elevations from the pedestrian axis. Blocks only, six pixels per metre, approximate colours."""
from pathlib import Path
import sys
from PIL import Image, ImageDraw

palette = dict(black="211e2c",purple="7441b8",magenta="da55c3",pink="ff98b3",red="c9313e",
               lime="8fd338",cyan="149eaa",blue="485acc",yellow="f7c124",orange="fa812e",
               green="639137",white="fff9ea",brown="713f31",light_blue="59beeb",
               warped="249690",acacia="b85c35",mangrove="9f4846",crimson="9e4666",
               cherry="fdafc5",dark_oak="634334",bamboo="d6b364",jungle="b47854")

def color(b):
    if "leaves" in b:
        return "e794b4" if "cherry" in b else "699941"
    if "froglight" in b or "lantern" in b:
        return "fffed7"
    if "glass" in b:
        return "8bd5e6"
    for k,v in palette.items():
        if b.removeprefix("stripped_").startswith(k+"_"):
            return v
    if "quartz" in b or "bone" in b:
        return "f8f2ea"
    if "gold" in b or "honeycomb" in b:
        return "ffba23"
    return "d6aa76"

blocks=[]
for line in Path(sys.argv[1]).read_text().splitlines():
    x,y,z,b=line.split()
    blocks.append((int(x),int(y),int(z),b.split("[")[0]))
canvas=Image.new("RGB",(1624,688),"#262036")
p=ImageDraw.Draw(canvas)
for s,front,base in [(1,330,322),(-1,278,662)]:
    # Render each row from the street facing its doors. Positive depth recedes.
    p.rectangle((8,8+base-322,1615,base+12),"#abd4ed")
    parts=sorted(((z-front)*s,x,y,b) for x,y,z,b in blocks if -11<=(z-front)*s<=29 and y>=79)
    for d,x,y,b in reversed(parts):
        u=8+8*(100-s*(x-10))
        v=base-8*(y-79)-2*(d+11)
        rgb=bytes.fromhex(color(b))
        shade=1-min(.35,max(d,0)*.012)
        p.rectangle((u,v,u+7,v+7),tuple(int(i*shade*.85) for i in rgb))
        p.rectangle((u,v-2,u+7,v-1),tuple(int(i*shade) for i in rgb))
dest=Path("docs/img/food10")
dest.mkdir(parents=True,exist_ok=True)
canvas.save(dest/"elevations.png")
