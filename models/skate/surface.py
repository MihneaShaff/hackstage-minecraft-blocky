"""Audit the saved Blockbench faces against a Java block dump and the game's byte stream."""
import argparse
from make import *

DTYPE=np.dtype([("height","<i2"),("material","u1")])
GRID=LAY/"skate-surface.bin"
META=LAY/"skate.json"


def blocks(source):
    top=np.full(X.shape,-1.)
    for line in Path(source).read_text().splitlines():
        x,y,z,block=line.split()
        x,y,z=int(x),int(y),int(z)
        assert 99<=x<=181 and 128<=z<=224 and (x<=144 or z>=156)
        if block=="air" or block.startswith("light["):
            continue
        # The start gate spans the roll-in. Only its uprights obstruct the deck.
        if 101<x<109 and z==220 and y>=97:
            continue
        i,j=(z-124)*4,(x-95)*4
        tile=top[i:i+4,j:j+4]
        if "stairs[" in block:
            if "facing=north" in block: tile=tile[::-1]
            if "facing=east" in block: tile=tile.T
            tile[:2]=np.maximum(tile[:2],y+.5)
            tile[2:]=np.maximum(tile[2:],y+1)
        else:
            tile[:]=np.maximum(tile,y+(.5 if "slab[type=bottom]" in block else 1))
    return top


def data(top,paths):
    h=top.copy()
    mat=np.where(h<0,OUT,FLOOR)
    for name,axis,s,a,w,y,levels in profiles:
        u,v=(X,Z) if axis=='x' else (Z,X)
        mask=(u>=s)&(u<s+len(levels)-1)&(v>=a)&(v<a+w)
        target=y+np.interp(u[mask]-s,range(len(levels)),levels)
        h[mask]=np.maximum(h[mask],target)
        mat[mask]=RAMP
    for rail in rails:
        if rail["kind"]!="coping" and not rail["name"].startswith("pad_"):
            continue
        (x,y,z),(x2,_,z2)=rail["points"]
        mask=(X>=x)&(X<x2)&(abs(Z-z)<rail["width"]/2) if z==z2 else (Z>=z)&(Z<z2)&(abs(X-x)<rail["width"]/2)
        mat[mask]=COPING
        h[mask]=y
    # Rails over air have their own collision path. Never make a rider teleport up from below.
    # Architecture and tall edges have no rideable surface. The access stairs remain walkable.
    for x,z,u,v in [(99,131,110,141),(174,181,182,208),(110,205,113,218)]:
        mat[(X>=x)&(X<u)&(Z>=z)&(Z<v)]=WALL
    mat[(top>80)&(mat==FLOOR)&~(
        ((X>=101)&(X<113)&(Z>=216)&(Z<222)) |
        ((X>=146)&(X<179)&(Z>=159)&(Z<172)) |
        ((X>=122)&(X<135)&(Z>=180)&(Z<207)) |
        ((X>=145)&(X<171)&(Z>=221)&(Z<223)) |
        ((X>=144)&(X<156)&(Z>=187)&(Z<200)) |
        (top==80.5))]=WALL
    mat[(X>=101)&(X<113)&(Z>=216)&(Z<222)&(top>93)]=WALL
    mat[(Z>=206)&(Z<207)&(X>=122)&(X<135)]=WALL
    mat[top<0]=OUT
    h[top<0]=0
    packed=np.zeros(X.shape,dtype=DTYPE)
    packed["height"]=np.rint(h*64)
    packed["material"]=mat
    def sample(x,z):
        i,j=int((z-124)*4),int((x-95)*4)
        assert mat[i,j]<WALL, (x,z)
        return float(packed["height"][i,j])/64
    routes={}
    for n,path in enumerate(paths,1):
        key="skate.npc."+str(n)
        for a,b in zip(path,path[1:]+path[:1]):
            for x,z in np.linspace(a,b,math.ceil(math.dist(a,b)*16)+1):
                sample(x,z)
        routes[key]=[[x,sample(x,z),z] for x,z in path]
        points[key]=routes[key][0]+[round(math.degrees(math.atan2(path[0][0]-path[1][0],path[1][1]-path[0][1])),2)]
    for key,(x,y,z,yaw) in points.items():
        if ".spawn." in key or ".trick." in key:
            assert abs(y-sample(x,z))<.125
    meta=dict(models=models,points=points,boxes=boxes,paths=routes,rails=rails,
              surface=dict(file=GRID.name,origin=[95.125,124.125],size=[364,420],spacing=.25,
                           order="z-major, x fastest",record="int16le round(y*64), uint8 material",
                           heightScale=64,materials=dict(floor=FLOOR,ramp=RAMP,coping=COPING,wall=WALL,out=OUT)))
    return meta,packed.tobytes()


def audit(top,layout,raw):
    g=np.frombuffer(raw,DTYPE).reshape(X.shape)
    actual=np.maximum(0,top)
    railmap={"skate_"+r["name"]:r for r in layout["rails"]}
    measured={}
    ramps={"skate_"+p[0]:p for p in profiles}
    worst=0
    for entry in layout["models"]:
        key=entry["id"]
        assert entry["yaw"]==180
        if key not in railmap and key not in ramps and key!="skate_marker":
            continue
        m=load(HERE/(key+".bbmodel"))
        # Intersect vertical rays with each finite top quad, after recovering its saved rotation and pivot.
        _,atlas=m._atlas()
        rail=railmap.get(key)
        for face,_,_ in m._quads(atlas,None,0):
            p,q,_,r=face/16+entry["at"]
            u,v=q-p,r-p
            det=u[0]*v[2]-u[2]*v[0]
            if det<1e-8:
                continue
            if rail:
                # The narrowest tube misses the grid. Test its centre line every 1/16 metre.
                line=rail["points"]
                idx=0 if line[0][0]!=line[-1][0] else 2
                if max(abs(u[idx]),abs(v[idx]))<.5:
                    continue # post
                stations=np.array(line)[:,idx]
                lo,hi=sorted([p[idx],(q+r-p)[idx]])
                s=np.linspace(lo,hi,round((hi-lo)*16)+1)
                err=float(np.max(abs(np.linspace(p[1],(q+r-p)[1],len(s))-np.interp(s,stations,np.array(line)[:,1]))))
                assert max(abs(p[2-idx]+(u[2-idx]+v[2-idx])/2-line[0][2-idx]),abs(abs(u[2-idx]+v[2-idx])-rail["width"]))<1e-5
                worst=max(worst,err)
                measured.setdefault(key,[]).append([lo,hi])
                if rail["kind"]!="coping" and not key.startswith("skate_pad_"):
                    continue
            a=((X-p[0])*v[2]-(Z-p[2])*v[0])/det
            b=((Z-p[2])*u[0]-(X-p[0])*u[2])/det
            mask=(a>=0)&(a<1)&(b>=0)&(b<1)
            actual[mask]=np.maximum(actual[mask],p[1]+u[1]*a[mask]+v[1]*b[mask])
    assert measured.keys()==railmap.keys() and worst<=.125
    for key,segments in measured.items():
        line=railmap[key]["points"]
        idx=0 if line[0][0]!=line[-1][0] else 2
        expected=[[a[idx],b[idx]] for a,b in zip(line,line[1:])]
        assert np.allclose(sorted(segments),expected,rtol=0,atol=1e-6),key
    err=abs(actual-g["height"]/64)
    print(f"{g.size} samples, {len(measured)} lines. Max grid error {err.max():.6f} m, max rail error {worst:.6f} m.")
    assert err.max()<=.125, (np.unravel_index(err.argmax(),X.shape),err.max())
    # Survey image, left = actual surface, right = decoded grid. Red indicates >1/8 m error.
    palette=np.array([[255,143,128],[63,208,206],[255,208,57],[91,69,137],[29,21,54]])
    def shade(h):
        dz,dx=np.gradient(h)
        lum=np.clip(.84+(h-80)*.025-.6*dx-.45*dz,.35,1.18)
        pixels=(palette[g["material"]]*lum[:,:,None]).clip(0,255).astype("uint8")
        pixels[g["material"]==OUT]=palette[OUT]
        pixels[err>.125]=[255,0,0]
        return Image.fromarray(pixels).resize((728,840),Image.Resampling.NEAREST)
    IMG.mkdir(parents=True,exist_ok=True)
    view=Image.new("RGB",(1516,935),INK)
    for i,(h,title) in enumerate([(actual,"JAVA + BBMODEL"),(g["height"]/64,"DECODED GRID")]):
        x=20+i*748
        view.paste(shade(h),(x,60))
        pen=ImageDraw.Draw(view)
        pen.text((x,15),title,fill=MILK,font_size=26)
        for rail in railmap.values():
            pen.line([(x+(a-95)*8,60+(c-124)*8) for a,_,c in rail["points"]],SUN,3)
    pen.text((20,905),f"NORTH UP     /     {g.size:,} SAMPLES     /     0.25 M     /     MAX ERROR  {err.max():.6f} M     /     {len(railmap)} GRIND LINES",MILK,font_size=17)
    view.save(IMG/"survey.png")


if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("dump")
    parser.add_argument("--export",action="store_true")
    args=parser.parse_args()
    paths=course()
    top=blocks(args.dump)
    layout,raw=data(top,paths)
    if not args.export:
        assert json.loads(META.read_text())==layout, "Stale skate.json"
        assert GRID.read_bytes()==raw, "Stale skate-surface.bin"
    audit(top,layout,raw)
    if args.export:
        GRID.write_bytes(raw)
        META.write_text(json.dumps(layout,indent=2)+"\n")
