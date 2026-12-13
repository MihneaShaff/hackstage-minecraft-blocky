"""Public plaza coordinates. u goes right when looking in, v points out towards the square."""
import json
from brand_plaza import CAST, ROOT

data = dict(models=[], points={}, boxes={})
for index,key in enumerate(CAST):
    sign = 1 if index < 5 else -1
    x,z = 126 + index%5*23, 336 - sign*23
    front = 0 if sign==1 else 180

    def pos(u,h,v):
        return [x+sign*u+.5,80+h,z+sign*v+.5]

    def point(name,u,h,v,yaw):
        data['points'][key+'.'+name]=pos(u,h,v)+[yaw]

    def box(name,r,back,top,face):
        a,b = sorted([z+back*sign,z+face*sign])
        data['boxes'][key+'.'+name]=[x-r,80,a,x+r,80+top,b]

    point('door',0,0,9,180-front)
    point('desk',-5,0,4,front)
    point('play',0,0,-1,180-front)
    point('screen',0,2,-7,front)
    point('photo',5,0,5,front)
    for n in range(4): point(f'queue.{n+1}',-5+n,0,6,180-front if not n else 90*sign)
    box('inside',6,-6,6,7)
    box('play',4,-5,4,3)
    data['models'].append(dict(id='brand_'+key+'_sign',at=pos(0,5,10.75),yaw=front))

    data['models'].append(dict(id='brand_'+key+'_photo',at=pos(5,2,4.59),yaw=front))

data['models'].append(dict(id='brand_carousel',at=[172.5,85,336.5],yaw=180))
(ROOT/'layouts/brands.json').write_text(json.dumps(data,indent=2)+'\n')
