"""Check real generator output against public anchors, then render the ten facades without entities."""
from collections import deque
from itertools import product
import json
import sys
import yaml
from PIL import Image, ImageDraw, ImageColor
from brand_plaza import ROOT, DOC, OUT, CAST, palette, word

blocks = {}
for row in (ROOT/'build/plaza.tsv').read_text().splitlines():
    x,y,z,name=row.split()
    if name=='air': continue
    blocks[int(x),int(y),int(z)]=name.split('[')[0]
layout=json.loads((ROOT/'layouts/brands.json').read_text())
brands=yaml.safe_load((ROOT/'layouts/brands.yml').read_text())['brands']
assert list(brands)==list(CAST)
assert len(layout['models'])==21
assert blocks[172,84,336]=='pearlescent_froglight'
for item in layout['models']:
    assert (ROOT/'models/brands'/(item['id']+'.bbmodel')).is_file()
assert all(114<=x<=230 and 300<=z<=372 for x,y,z in blocks)
assert all((x,79,z) in blocks for x,z in product(range(114,231),range(300,373)))

# Flood from the north edge. Exclude decorative half steps to test a level, two-high route.
todo=deque([(114,300)])
visited=set()
while todo:
    x,z=todo.popleft()
    if (x,z) in visited or (x,79,z) not in blocks or any((x,y,z) in blocks for y in (80,81)):
        continue
    visited.add((x,z))
    todo.extend(((x+1,z),(x-1,z),(x,z+1),(x,z-1)))


def check(key):
    x,y,z,_=layout['points'][key+'.door']
    assert blocks[int(x)+3,int(y)+2,int(z)]=='sea_lantern'
    assert (ROOT/'models/brands'/(brands[key]['prop']+'.bbmodel')).is_file()
    for name,file in brands[key]['art'].items():
        with Image.open(OUT.parent/file) as im:
            if name.startswith('logo'):
                assert im.size==(int(name[4:]),)*2 and im.mode=='RGBA'
            elif name=='title':
                assert im.size==(288,160)
            else:
                assert im.size==(288,1280)
                assert len({im.crop((0,i*160,288,(i+1)*160)).tobytes() for i in range(8)})==8
    for name,position in layout['points'].items():
        if not name.startswith(key+'.'): continue
        x,y,z=map(int,position[:3])
        if name.endswith('.screen'):
            for u,h in product(range(-1,2),range(2)):
                assert (x+u,y+h,z) not in blocks,(name,x+u,y+h,z)
                assert blocks[x+u,y+h,z+(-1 if position[3]==0 else 1)]=="crying_obsidian"
        else: assert (x,z) in visited,(name,x,z)
    x,y,z,X,Y,Z=layout['boxes'][key+'.play']
    assert X-x>=8 and Z-z>=8 and Y-y>=4
    for q in product(range(x,X+1),range(y,Y+1),range(z,Z+1)):
        assert q not in blocks,(key,q,blocks[q])
    assert (x,z) in visited
    print(key,'OK')


COLORS=dict(red='dc2941',blue='3f46ae',lime='87cc38',green='508122',light_blue='47bdf2',
            cyan='199caa',orange='ff8636',yellow='ffd137',purple='802bc3',magenta='d343db',
            pink='ff8ba6',white='fff8ed',black='242037',brown='91432d',gray='515364',
            smooth_quartz='fff8ec',quartz_bricks='f1dcd6',sea_lantern='c5fff9',gold_block='ffbf32',
            ochre_froglight='ffff9d',crying_obsidian='27113e',birch_planks='f7d596',purpur_block='ca80d0',
            polished_blackstone_bricks='493367',flowering_azalea='81ad45',moss_block='59a03b',
            smooth_sandstone='fae6b5',stripped_birch_log='cfab67',oak_planks='c99a60',
            spruce_planks='89552f',bamboo_planks='eebf51',stripped_spruce_log='956332',
            warped_planks='2d9583',dark_prismarine='256463',cherry_planks='f4b7a3',
            prismarine_bricks='6bb8a4',oxidized_copper='49af98',stripped_warped_hyphae='13656b',
            flowering_azalea_leaves='6fb44a',slime_block='86d860',packed_ice='a1d9ff',
            blue_ice='72adff',shroomlight='ffa033',melon='73ab27',hay_block='fad353',
            honey_block='ff9d24',daylight_detector='7e6180',lightning_rod='d37854',
            amethyst_block='9763e3',smooth_basalt='493f55',polished_deepslate='343048',
            copper_block='d5764e',iron_block='d9e3ed',stripped_oak_log='c69b58',bookshelf='ae6636')


def render(key,index):
    # Local camera from the right and above with identical scale for comparison.
    im=Image.new('RGB',(420,464),'#b2e2f5')
    d=ImageDraw.Draw(im)
    sign=1 if index<5 else -1
    subset={}
    for (x,y,z),name in blocks.items():
        u,v=(x-126-index%5*23)*sign,(z-336)*sign+23
        if abs(u)<=11 and -12<=v<=12 and y>=79:
            subset[u,y-80,v]=name
    def proj(u,h,v): return (round(207+u*12-v*5),round(366+v*4+u*1.7-h*11))
    for (u,h,v),name in sorted(subset.items(),key=lambda e:5*e[0][0]+4*e[0][1]+12*e[0][2]):
        color=COLORS.get(name)
        if not color:
            color=next((COLORS[c] for c in ('light_blue',*COLORS) if name.startswith(c+'_')),'aa7766')
        rgb=ImageColor.getrgb('#'+color)
        for dx,dy,dz,light in [(1,0,0,.68),(0,0,1,.89),(0,1,0,1.05)]:
            if (u+dx,h+dy,v+dz) in subset: continue
            poly=[proj(u+dx+i*(1-dx),h+dy+j*(1-dy),v+dz+(i if dx else j)*(1-dz))
                  for i,j in [(0,0),(1,0),(1,1),(0,1)]]
            if dx: poly=[proj(u+1,h+i,v+j) for i,j in [(0,0),(1,0),(1,1),(0,1)]]
            c=tuple(min(255,round(a*light)) for a in rgb)
            d.polygon(poly,c,tuple(round(a*.93) for a in c))
    d.rectangle((0,428,419,463),palette(key)[0])
    word(im,key,210,445,360,32)
    return im


n=int(sys.argv[1]) if len(sys.argv)>1 else len(CAST)
out=Image.new('RGB',(420*5,464*2))
for i,k in enumerate(list(CAST)[:n]):
    check(k)
    out.paste(render(k,i),(420*(i%5),464*(i//5)))
print(len(blocks),'blocks',len(visited),'walkable')
out.save(DOC/'architecture.png' if n==10 else ROOT/'build/architecture.png')
