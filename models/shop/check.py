"""Read ShopPreview's block dump. Check routes without swimming, flying or jumping."""
from collections import deque
from pathlib import Path
import json
import math
import sys
from PIL import Image, ImageDraw, ImageFont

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
ink, cream, ice, gold = '#25153d', '#fff4de', '#6ee6ff', '#ffd750'
step = 14
im = Image.new('RGB',(1420,1036),ink)
d = ImageDraw.Draw(im)


def label(x, y, text, size, colour, background=None, anchor='mm'):
    font = ImageFont.load_default(size)
    if background:
        l,t,r,b = d.textbbox((x,y),text,font=font,anchor=anchor)
        d.rounded_rectangle((l-6,t-5,r+6,b+5),4,background)
    d.text((x,y),text,colour,font=font,anchor=anchor)


label(36,33,'NEBUNIRU SHOP',30,cream,anchor='lm')
label(1384,33,'NORTH  ^     /     1 square = 1 block',16,ice,anchor='rm')
for i,h in enumerate([80,87]):
    offset=36+690*i
    label(offset,80,['01    /    RECEPTIE + IRL REWARDS     Y 80','02    /    GALERIE + CABINE     Y 87'][i],19,gold,anchor='lm')

    def at(x,z):
        return offset+step*(x-114), 108+step*(z-236)

    for x in range(114,161):
        for z in range(236,297):
            u,v = at(x,z)
            for y in range(h-1,h+2):
                block = blocks.get((x,y,z),'air')
                if block in ('air','light'):
                    continue
                col = colours.get(block.split('_')[0],'#fff6bb')
                if 'glass' in block:
                    col='#79b8df'
                d.rectangle((u,v,u+step-1,v+step-1),col,outline='#663f77' if y>=h else None)
    for k,(x,y,z,yaw) in layout['points'].items():
        if y in (h,h+1):
            u,v = at(x,z)
            col = gold if k.startswith('shop.rack.') else ice if 'mirror' in k else cream
            d.ellipse((u-7,v-7,u+7,v+7),col,ink,2)
            if k.startswith('shop.rack.'):
                a = math.radians(yaw)
                d.line((u,v,u-10*math.sin(a),v+10*math.cos(a)),ink,2)
    notes = [(137.5,243,'INTRARE'),(128.5,256.5,'RECEPTIE'),(122,267,'SUS'),
             (152,270,'TOBOGAN'),(123.5,287.5,'FOTO'),(137.5,282,'IRL REWARDS')] if not i else [
             (137.5,268,'TRICOURI'),(122,267,'JOS'),(152,270,'TOBOGAN'),
             (123.5,285,'CABINA 1'),(137.5,285,'CABINA 2'),(151.5,285,'CABINA 3')]
    for x,z,title in notes:
        label(*at(x,z),title,14,cream,ink)
for x,col,title in [(43,gold,'Rack approach and direction'),(372,ice,'Fitting room'),(590,cream,'Other layout points')]:
    d.ellipse((x-6,994,x+6,1006),col)
    label(x+17,1000,title,17,cream,anchor='lm')
label(1384,1000,'Street at top    /    X 114 to 160    Z 236 to 296',16,ice,anchor='rm')
im.save(root/'docs/img/shop/plan.png')
assert not unreachable
