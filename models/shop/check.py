"""Read ShopPreview's block dump. Check routes without swimming, flying or jumping."""
from collections import deque
from pathlib import Path
import json
import math
import sys
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[2]
layout = json.loads((root/'layouts/shop.json').read_text())
blocks = {}
for row in Path(sys.argv[1]).read_text().splitlines():
    x,y,z,name = row.split()
    assert 114 <= int(x) <= 160 and 236 <= int(z) <= 296
    blocks[int(x), int(y), int(z)] = name.partition('[')[0]


def clear(x,y,z):
    return blocks.get((x,y,z),'air') in ('air','light')


def floor(x,y,z):
    return not clear(x,y-1,z) and clear(x,y,z) and clear(x,y+1,z)


def walk():
    q = deque([(137,80,236)])
    seen = set(q)
    while q:
        x,y,z = q.popleft()
        for u,v in [(x-1,z),(x+1,z),(x,z-1),(x,z+1)]:
            for h in (y,y+1,y-1):
                dest = (u,h,v)
                if dest in seen or not floor(*dest):
                    continue
                if h != y:
                    high = dest if h>y else (x,y,z)
                    if not blocks[high[0],high[1]-1,high[2]].endswith('_stairs'):
                        continue
                q.append(dest)
                seen.add(dest)
    return seen


seen = walk()
unreachable = []
for k, (x,y,z,yaw) in layout['points'].items():
    if k!='shop.wheel' and 'mannequin' not in k and (int(x),y,int(z)) not in seen:
        unreachable.append(k)
    if k.startswith('shop.mirror.'):
        assert floor(int(x),y,int(z+1.8)), f'{k}: reflection intersects glass'
    if k.startswith('shop.rack.'):
        rack = next(m for m in layout['models'] if m['id'].startswith('shop_rack') and
                    math.dist(m['at'], (x-2*math.sin(math.radians(yaw)),y,z+2*math.cos(math.radians(yaw)))) < .01)
        assert (rack['yaw']-yaw)%360 == 180
        assert floor(int((x+rack['at'][0])/2),y,int((z+rack['at'][2])/2)), f'{k}: blocked approach'
print(len(blocks), 'blocks,', len(seen), 'accessible squares, unreachable:',unreachable)
colours = dict(pink='#ff94b0', magenta='#cc3c99', purple='#6b35a9', cherry='#f9c0bf', light='#3cb4ed',
               yellow='#fddb54', gold='#ffa827', bamboo='#f4bf55', birch='#f4d0a6', blue='#294bb4', water='#3987df',
               cyan='#32cccc', barrier='#43235d', flowering='#5ea66b', azalea='#357751', moss='#45996c', smooth='#fff4de')
im = Image.new('RGB',(1010,680),'#25153d')
d = ImageDraw.Draw(im)
for i,h in enumerate([80,87]):
    offset=24+500*i
    d.text((offset,13),['01   /   IRL REWARDS','02   /   CABINE'][i],'#fff4de')
    for x in range(114,161):
        for z in range(236,297):
            u,v = offset+10*(x-114), 42+10*(z-236)
            for y in range(h-1,h+2):
                block = blocks.get((x,y,z),'air')
                if block in ('air','light'):
                    continue
                col = colours.get(block.split('_')[0],'#fff6bb')
                if 'glass' in block:
                    col='#79b8df'
                if y==h-1:
                    d.rectangle((u,v,u+9,v+9),col)
                else:
                    d.rectangle((u,v,u+9,v+9),col,outline='#663f77')
    for k,(x,y,z,yaw) in layout['points'].items():
        if y in (h,h+1):
            u,v = offset+10*(x-114), 42+10*(z-236)
            d.ellipse((u-5,v-5,u+5,v+5),'#d62468' if k in unreachable else '#361b64','#ffffff')
im.save(root/'docs/img/shop/plan.png')
assert not unreachable
