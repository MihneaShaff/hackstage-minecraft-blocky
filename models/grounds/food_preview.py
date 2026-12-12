"""Path-side study with baked stalls and simplified mannequins in the shipped skins."""
import json
import re
from PIL import Image
import bbkit


def render(here, root):
    res = root/'plugins/nibiru-events/plugin/src/main/resources'
    textures = root/'resourcepack/assets/nibiru/textures'
    scene = bbkit.Model('promenade')
    floor = scene.bone('paving')
    scene.paint('stone','stone','#aba4b5')
    scene.paint('lamp','neon','#ffda7c')
    for x in range(-7,8):
        for z in range(-8,2):
            lit = z == -2 and x%5 == 0
            floor.cube((16*x-8,-2,16*z-8),(16*x+8,0,16*z+8),'lamp' if lit else 'stone')

    def place(key,x,z):
        m = bbkit.load(here/f'food_{key}.bbmodel')
        b = scene.bone(key)
        for k,img in m.materials.items():
            scene.material(key+k,img)
        for part in m.bones['frame'].cubes:
            def shift(p):
                return (p[0]+16*x,p[1],p[2]+16*z)
            b.cube(shift(part['frm']),shift(part['to']),{f:key+k for f,k in part['material'].items()},
                   part['rotation'],shift(part['origin']),'fit',part['light'])

    def person(name,skin,x,z,yaw,food=None):
        image = Image.open(textures/f'entity/npc/{skin}.png').convert('RGBA')
        X,Z = x*16,z*16
        b = scene.bone(name,(X,0,Z),(0,yaw,0))

        def box(x,y,w,h,d,u,v):
            faces = {}
            for face,start,width in [('east',u,d),('north',u+d,w),('west',u+d+w,d),('south',u+d*2+w,w)]:
                faces[face] = scene.material(f'{skin}{u}_{v}{face}',image.crop((start,v+d,start+width,v+d+h)))
            faces['up'] = scene.material(f'{skin}{u}_{v}top',image.crop((u+d,v,u+d+w,v+d)))
            b.cube((X+x,y,Z-d/2),(X+x+w,y+h,Z+d/2),faces,uv='fit')
        box(-4,24,8,8,8,0,0)
        box(-4,12,8,12,4,16,16)
        for x in (-4,0):
            box(x,0,4,12,4,0,16)
        for x in (-8,4):
            box(x,12,4,12,4,40,16)
        if food:
            scene.material(food,Image.open(textures/f'item/food/{food}.png'))
            b.cube((X-11,9,Z-4),(X-1,19,Z-3),{'north':food,'south':food},uv='fit')

    menu = re.findall(r'"(\w+) \| ',(res/'food.yml').read_text(encoding='utf8'))
    for i in (4,5,6):
        x = (i-5)*5
        place(menu[i],x,0)
        person('vendor'+str(i),'chef_1',x,.26,0,menu[i])
    place('garden',-2.5,-6)
    life = (res/'life.yml').read_text(encoding='utf8').split('\nfood-row:')[1]
    for name,skin,offset in re.findall(r'    (lemonade-\d|diner-3): \{skin: (\w+), offset: (\[.*?\])',life):
        x,_,z = json.loads(offset)
        if name == 'diner-3':
            person('diner',skin,x-25,-z,90,'gelato')
        elif name == 'lemonade-1':
            person('leaving',skin,0,-3,0,'lemonade')
        else:
            person(name.replace('-',''),skin,x-25,1.45-z,180)
    for name,pitch,height in [('path',8,700),('tables',25,920)]:
        out = root/f'docs/img/food/{name}.png'
        scene.render(out,yaw=29,pitch=pitch,size=1440,player=False,background='#26203f')
        with Image.open(out) as im:
            cropped = im.crop((0,720-height//2,1440,720+height//2))
        if name == 'tables':
            cropped = cropped.crop((460,160,1390,870))
        cropped.save(out)
