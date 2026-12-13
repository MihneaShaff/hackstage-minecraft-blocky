"""NEBUNIRU plaza identity masters. Run from any directory with Pillow, NumPy and PyYAML."""
import math
import yaml
from PIL import Image, ImageDraw
from make_brand_art import MAIN, ROOT, FONT, label
from bbkit import ramp

OUT = MAIN / 'resources/screens/plaza'
DOC = ROOT / 'docs/img/brands2'
WHITE = '#fff6db'
# Name, sector, ink / signature / foil, line, mascot, speech, repeat motif
CAST = {
    'bulbuc': ('Bulbuc Cola', 'COLA', '331747 f53965 41f6cd', 'Desfa vara!', 'Dop, balonul cu freza',
               'Scurt si acidulat. Poc! Iar tu?', 'Bule in perechi'),
    'transilvampira': ('Banca Transilvampira', 'BANCA', '21154c 9980ff ffc845', 'Dobanda dupa apus.', 'Contele Maruntis',
                      'Politicos dupa miezul noptii.', 'Colti de aur'),
    'emagie': ('eMagie', 'COMERT', '202163 ff792e 66f3fa', 'Zis si trimis!', 'Plici, coletul vrajitor',
               'Livram si glume. Cu tracking.', 'Scantei in romb'),
    'ladita': ('Ladita', 'PIATA', '114439 b9e94b ff765d', 'Marfa de pus pe story.', 'Marcel, marul cu mustata',
               'Ca in piata. Ia de gusta!', 'Seminte duble'),
    'opa': ('OPA!', 'TELEFOANE', '37175b ff62b3 fbea5c', 'Ai clipit? Perfect.', 'Fani, blitzul ciclop',
            'Lauda si cadrele miscate.', 'Colturi de cadru'),
    'alolo': ('AloLO', 'TELECOM', '102e64 2bd9ff baff40', 'Te aud si din valuri.', 'Cip, crabul cu antene',
              'Alo? Da, tot eu. Pe val.', 'Ecouri concentrice'),
    'talpici': ('Talpici', 'PANTOFI SPORT', '301942 ff623d e6fa63', 'Da-i talpa!', 'Trop, iepurele cu siret',
                'Verbe la sprint. Hop. Inca una!', 'Urme in zigzag'),
    'vinacu': ('VinAcu', 'CURSE SI LIVRARI', '003f46 23ebaa ffba30', 'Sunt la colt. Care colt?', 'Nelu, melcul pe roti',
               'Sofer calm, replici in trafic.', 'Drum cu marcaj'),
    'puf': ('Puf de Plaja', 'CREMA SOLARA', '8b2556 ff9862 ffe876', 'Prajim doar porumb.', 'Pufi, soarele in halat',
            'Prietena cu geanta de plaja.', 'Razele umbrelei'),
    'incaunu': ('IncaUnu', 'STREAMING', '241447 b547fa 51f3e5', 'Ultimul episod. Iar.', 'Bufi, bufnita de canapea',
                'Sopteste. Fara spoilere.', 'Perforatii de film')
}


def palette(key):
    return tuple('#' + c for c in CAST[key][2].split())


def star(d, x, y, r, color):
    d.polygon([(x,y-r),(x+1,y-1),(x+r,y),(x+1,y+1),(x,y+r),(x-1,y+1),(x-r,y),(x-1,y-1)], color)


def mark(key):
    """32px die-cut character marks, each built around one identifying silhouette."""
    ink,a,b = palette(key)
    shade,light = ramp(a)[0],ramp(a)[4]
    im = Image.new('RGBA',(32,32))
    d = ImageDraw.Draw(im)
    def oval(box,c,edge=ink): d.ellipse(box,c,edge)
    def badge(box,r,c=a): d.rounded_rectangle(box,r,c,ink)
    def eyes(x,y,gap=7):
        for i in [x,x+gap]:
            badge((i,y,i+3,y+5),1,ink)
            d.line((i+1,y+1,i+2,y+1),WHITE)
    def grin(x,y):
        d.arc((x-4,y-5,x+4,y),0,180,ink,2)
    if key=='bulbuc':
        oval((3,7,27,30),shade)
        oval((3,6,27,27),a)
        d.arc((6,9,24,25),185,247,WHITE,2)
        d.polygon([(11,9),(10,4),(22,1),(24,6)],b,ink)
        for x,y,r in [(3,6,2),(27,9,3),(29,2,1)]: oval((x-r,y-r,x+r,y+r),b)
        eyes(10,14,8)
        oval((16,18,29,30),b)
        d.arc((19,20,27,28),190,265,WHITE,2)
    if key=='transilvampira':
        for s in (1,-1):
            d.polygon([(15+s*x,y) for x,y in [(5,12),(15,6),(15,17),(12,15),(10,20),(6,18),(3,23)]],a,ink)
        d.polygon([(6,4),(15,9),(24,4),(23,19),(7,19)],b,ink)
        oval((6,7,24,26),shade)
        oval((7,7,23,23),b)
        d.arc((9,9,21,21),185,280,WHITE,2)
        eyes(10,13)
        for x in [9,17]: d.polygon([(x,21),(x+4,21),(x+2,29)],WHITE,ink)
    if key=='emagie':
        d.polygon([(3,13),(15,9),(28,13),(28,25),(15,30),(3,25)],a,ink)
        d.polygon([(22,15),(28,13),(28,25),(22,27)],shade,ink)
        d.polygon([(1,15),(7,12),(14,1),(15,6),(21,12),(25,15)],b,ink)
        d.line((7,12,20,12),ink,2)
        star(d,24,6,5,b)
        eyes(7,17,8)
        grin(13,26)
    if key=='ladita':
        d.polygon([(14,11),(13,5),(5,5),(3,1),(12,1),(16,6),(23,1),(28,2),(24,7),(17,8),(17,11)],a,ink)
        for x in [3,12]: oval((x,8,x+16,29),b)
        d.rectangle((11,10,21,27),b)
        d.line((6,16,9,12),WHITE,2)
        eyes(10,13,8)
        for x in [7,15]: oval((x,19,x+9,23),ink)
        d.polygon([(2,23),(17,26),(29,22),(27,28),(15,31),(4,29)],a,ink)
    if key=='opa':
        badge((1,9,30,28),6,shade)
        badge((1,7,30,25),5)
        d.rectangle((2,14,29,18),ink)
        oval((5,8,23,26),WHITE)
        oval((8,11,20,23),ink)
        oval((10,12,15,17),b,None)
        d.rectangle((16,18,18,20),WHITE)
        star(d,25,6,6,b)
    if key=='alolo':
        for x in [1,22]:
            oval((x,10,x+8,19),b)
            d.polygon([(x+2,10),(x+5,15),(x+7,10)],ink)
            d.line((x+4,18,x+6,25),a,3)
        badge((6,15,25,27),6)
        for x in [10,18]: badge((x,10,x+4,19),2,b)
        eyes(11,12,8)
        grin(16,24)
        for i in (0,4): d.arc((6+i,1+i,25-i,18-i),212,328,a,2)
    if key=='talpici':
        d.polygon([(14,18),(3,11),(0,6),(7,6),(15,11),(9,3),(10,0),(17,3),(22,14)],a,ink)
        d.line((12,4,18,12),b,2)
        badge((8,11,26,26),7)
        eyes(15,14,6)
        badge((3,21,30,28),3,b)
        d.line((5,25,11,25,14,22,17,25,20,22,23,25),ink,2)
        d.line((1,18,6,18),b,2)
    if key=='vinacu':
        oval((1,6,21,26),a)
        d.arc((5,10,17,22),90,360,ink,2)
        d.line((16,16,11,16,11,18),ink,2)
        badge((18,10,28,25),4,b)
        badge((4,21,30,26),2,b)
        for x in [6,21]: oval((x,24,x+6,30),WHITE)
        eyes(19,12,6)
        for x in (20,27):
            d.line((x,11,x,5),b,2)
            oval((x-2,3,x+2,7),a)
    if key=='puf':
        for i in range(12):
            t=i*math.pi/6
            d.line([(round(15+math.cos(t)*r),round(15+math.sin(t)*r)) for r in [10,15]],b,3)
        oval((4,4,26,26),a)
        d.arc((6,6,24,24),194,278,WHITE,2)
        for x in (6,16):
            badge((x,12,x+8,17),2,ink)
            d.line((x+2,15,x+4,13),WHITE,2)
        grin(15,22)
        d.polygon([(5,21),(15,26),(25,21),(24,28),(15,31),(6,28)],WHITE,ink)
        d.line((15,26,19,29),shade,2)
    if key=='incaunu':
        d.polygon([(3,2),(15,7),(28,2),(27,19),(23,26),(15,30),(8,26),(4,20)],a,ink)
        for x in (4,16):
            oval((x,9,x+11,20),b)
            oval((x+3,11,x+10,18),ink)
            d.line((x+4,12,x+6,12),WHITE,2)
        d.polygon([(13,19),(18,19),(15,23)],WHITE,ink)
        d.polygon([(10,23),(10,31),(16,27),(22,31),(22,23),(16,26)],b,ink)
    return im


def pattern(key,w,h,t=0):
    ink,a,b = palette(key)
    im=Image.new('RGB',(w,h),ink)
    d=ImageDraw.Draw(im)
    c=ramp(ink)[3]
    for j in range(-1,h//24+2):
        for i in range(-2,w//32+2):
            x,y=i*32+(j%2)*16+4*t,j*24
            if key=='bulbuc':
                d.ellipse((x,y,x+14,y+14),outline=c,width=3)
                d.ellipse((x+17,y+14,x+21,y+18),c)
            elif key=='transilvampira':
                for u in [x,x+10]: d.polygon([(u,y),(u+8,y),(u+3,y+15)],c)
            elif key=='emagie': star(d,x,y,10,c)
            elif key=='ladita':
                for u in (x,x+7): d.line((u,y,u+4,y+7),c,4)
            elif key=='opa':
                d.line((x,y+8,x,y,x+8,y),c,3)
                d.line((x+8,y+15,x+16,y+15,x+16,y+7),c,3)
            elif key=='alolo':
                for r in (5,10): d.arc((x-r,y-r,x+r,y+r),190,350,c,3)
            elif key=='talpici':
                d.line((x,y,x+8,y+8,x+16,y,x+24,y+8,x+32,y),c,5)
                d.line((x+4,y+14,x+11,y+14),c,2)
            elif key=='vinacu': d.line((x,y,x+14,y),c,4)
            elif key=='puf':
                for k in range(0,180,45):
                    u,v=round(10*math.cos(math.radians(k))),round(10*math.sin(math.radians(k)))
                    d.line((x-u,y-v,x+u,y+v),c,3)
            else:
                d.rectangle((x,y,x+12,y+7),c)
                d.rectangle((x+17,y,x+29,y+7),c)
    return im


def word(im,key,cx,cy,width,height):
    """Custom block lettering with heavy stems, a stepped shadow and optical spacing."""
    ink,a,b=palette(key)
    s=CAST[key][0].upper()
    lines={'transilvampira':['BANCA','TRANSILVAMPIRA'],'puf':['PUF DE','PLAJA'],'bulbuc':['BULBUC','COLA']}.get(key,[s])
    d=ImageDraw.Draw(im)
    slant=key in ('talpici','emagie','vinacu','opa')
    for k,line in enumerate(lines):
        size=max(1,min(width//(6*len(line)+int(slant)),height//(8*len(lines))))
        x=cx-(6*len(line)-1)*size//2
        y=cy+(2*k-len(lines)+1)*(height//(2*len(lines)))-7*size//2
        for off,color in [(max(1,size//2),a),(0,WHITE if k==0 else b)]:
            for n,ch in enumerate(line):
                for i,p in enumerate(FONT[ch]):
                    if p!='#': continue
                    u=x+(6*n+i%5)*size+(size*(3-i//5)//4 if slant else 0)+off
                    v=y+i//5*size+off
                    d.rectangle((u,v,u+size-1+size//3,v+size-1),color)


def icon(im,key,x,y,size):
    badge=mark(key).resize((size,size),Image.Resampling.NEAREST)
    im.paste(badge,(x-size//2,y-size//2),badge)


def card(key,mode=0,t=0):
    ink,a,b=palette(key)
    im=pattern(key,288,160,t)
    d=ImageDraw.Draw(im)
    if mode==2:
        for i in range(5):
            x=72*i-36+9*t
            icon(im,key,x,50+round(10*math.sin(x*math.pi/72+t*math.pi/4)),64)
        d.rectangle((0,92,287,159),ink)
        d.line((0,92,287,92),b,3)
        word(im,key,144,125,258,58)
    else:
        dy=round(6*math.sin(math.pi*t/4))
        d.polygon([(0,0),(121,0),(79,160),(0,160)],a)
        d.line((121,0,79,160),b,4)
        d.ellipse((4,17+dy,118,131+dy),ink,b,3)
        icon(im,key,61,74+dy,96)
        word(im,key,202,67,164,68)
        for x,y in [(132,18),(265,105),(110,121),(269,13)]:
            star(d,x,y,4+(t%4),b)
        d.rounded_rectangle((103,126,284,148),10,ink,b)
        label(d,194,134,CAST[key][3].upper(),1,WHITE)
    return im


def sheet(key,index):
    name,sector,_,slogan,mascot,voice,motif=CAST[key]
    ink,a,b=palette(key)
    im=Image.new('RGB',(512,320),WHITE)
    im.paste(pattern(key,512,170),(0,0))
    d=ImageDraw.Draw(im)
    d.polygon([(0,0),(208,0),(149,169),(0,169)],a)
    d.ellipse((12,10,162,160),ink,b,3)
    icon(im,key,87,85,128)
    word(im,key,346,75,296,88)
    label(d,343,137,slogan.upper(),2,b)
    def line(x,y,s,c=ink):
        label(d,x+(6*len(s)-1)//2,y,s.upper(),1,c)
    line(16,185,f'NEBUNIRU / {index:02}   {sector}')
    for j,(title,copy) in enumerate([('MASCOTA',mascot),('VOCE',voice),('MOTIV',motif)]):
        y=209+j*16
        line(16,y,title)
        line(70,y,copy)
    for j,color in enumerate([ink,a,b]):
        x=16+j*95
        d.rectangle((x,267,x+87,287),color)
        line(x,295,color)
    im.paste(pattern(key,174,70),(322,184))
    d.rectangle((322,267,495,305),ink)
    for x,n in [(348,16),(399,24),(461,32)]: icon(im,key,x,286,n)
    im.resize((1536,960),Image.Resampling.NEAREST).save(DOC/f'{key}.png')


def build():
    OUT.mkdir(exist_ok=True,parents=True)
    DOC.mkdir(exist_ok=True,parents=True)
    brands={}
    for i,(key,(name,sector,_,slogan,mascot,voice,motif)) in enumerate(CAST.items(),1):
        art={}
        for size in (32,96,192):
            art['logo'+str(size)]=f'plaza/{key}-{size}.png'
            mark(key).resize((size,size),Image.Resampling.NEAREST).save(OUT/f'{key}-{size}.png')
        for mode,slug in enumerate(['title','pulse','parade']):
            strip=Image.new('RGB',(288,160 if mode==0 else 1280))
            for t in range(strip.height//160): strip.paste(card(key,mode,t),(0,t*160))
            strip.save(OUT/f'{key}-{slug}.png')
            art[slug]=f'plaza/{key}-{slug}.png'
        sheet(key,i)
        brands[key]=dict(id=key,name=name,colours=list(palette(key)),slogan=slogan,sector=sector,
                         mascot=mascot,voice=voice,pattern=motif,prop='brand_'+key+'_drop',art=art)
    (ROOT/'layouts/brands.yml').write_text(yaml.safe_dump(dict(brands=brands),sort_keys=False))
    (OUT/'files.txt').write_text(''.join(f'{path}\n' for row in brands.values() for path in row['art'].values()))


if __name__=='__main__': build()
