"""One to-scale arrangement for checking silhouettes. No extra exported model."""
from PIL import Image
from bbkit import Model, load


def lineup(folder):
    scene = Model('stage_reference')
    beam = scene.bone('structure')
    for name,color in [('beam','#272036'),('rail','#7036ac'),('edge','#ff5fb0')]:
        scene.paint(name,'metal',color)

    def place(name,x,y,z,mode=None):
        src = load(folder/f'stage_{name}.bbmodel')
        offset = (16*x,16*y,16*z)
        def shifted(v):
            return tuple(a+b for a,b in zip(v,offset))
        for key,image in src.materials.items():
            scene.material(name+key,image)
        def copy(parent,b):
            if mode and b.name!=src.name+'_body' and not b.name.endswith('_'+mode):
                return
            group = parent.bone(f'part{len(scene.bones)}',shifted(b.pivot),b.rotation)
            for c in b.cubes:
                mat = {side:name+key for side,key in c['material'].items()}
                group.cube(shifted(c['frm']),shifted(c['to']),mat,c['rotation'],shifted(c['origin']),
                           uv='fit',light=c['light'])
            for child in b.children:
                copy(group,child)
        for root in src.roots:
            copy(scene,root)

    def girder(x,y,z,w,h,d,mat='beam'):
        beam.cube(((x-w/2)*16,y*16,(z-d/2)*16),((x+w/2)*16,(y+h)*16,(z+d/2)*16),
                  mat,light=15 if mat=='edge' else 0)

    girder(0,-2,-2,56,2,10)
    girder(0,-1,-7,55,.25,.25,'edge')
    girder(0,0,1.5,50,17,1)
    girder(0,17,1,57,1,2,'rail')
    girder(0,17.5,0,56,.25,.25,'edge')
    place('screen_main',0,4,0,'wave')
    place('dj_booth',0,0,-4)
    place('logo',0,16.25,-1)
    place('planet',0,20,1)
    for s in (-1,1):
        place('screen_side',s*19,2,0,'bars')
        place('linearray',s*13,16,-1.5)
        place('banner_a' if s==1 else 'banner_c',s*26.5,17,0)
        place('flag',s*21,18,1)
        for x in (6,9,12):
            place('sub',s*x,0,-3)
            place('head',s*x,2,-3)
        for x in (16,20,24):
            place('blinder',s*x,0,-4)
        for x in (5,8,11):
            place('monitor',s*x,0,-6)
    path = folder/'preview'/'lineup.png'
    scene.render(path,yaw=9,pitch=5,size=1800,player=False,background='#17112d')
    with Image.open(path) as image:
        image.crop((0,390,1800,1410)).save(path)
