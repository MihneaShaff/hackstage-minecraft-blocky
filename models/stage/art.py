"""Hand-pixelled graphics shared by the stage prints, screens and props."""
import math
from PIL import Image, ImageDraw
from bbkit import texture

INK, BLACK, PLUM, VIOLET, LILAC = '#190e35', '#0d0a21', '#381866', '#7936db', '#bc7aff'
PINK, BERRY, GOLD, SUN, ORANGE = '#ff5fb0', '#d62cae', '#f5b014', '#ffdf65', '#ff823d'
SEA, BLUE, CYAN, WHITE = '#2174bc', '#3947ab', '#43e0ff', '#fffaf2'
DARK, SLATE, STEEL = '#24223c', '#484964', '#8d93a6'
CLEAR = (0, 0, 0, 0)


def canvas(w, h, color=INK):
    im = Image.new('RGBA', (w, h), color)
    return im, ImageDraw.Draw(im)


def star(p, x, y, r, color=SUN):
    a = max(1, r//4)
    p.polygon([(x, y-r), (x+a, y-a), (x+r, y), (x+a, y+a),
               (x, y+r), (x-a, y+a), (x-r, y), (x-a, y-a)], color)
    if r > 4:
        p.line((x, y-r//2, x, y+r//2), WHITE, 2)


# Three columns leave room for Romanian diacritics on 24-texel placards.
FONT = dict(A='25755', B='65656', C='34443', D='65556', E='74647', F='74644',
            G='34553', H='55755', I='72227', J='11152', K='55655', L='44447',
            M='57755', N='57555', O='25552', P='65644', R='65655', S='34216',
            T='72222', U='55557', V='55552', Z='71247', **{'!':'22202', '?':'61202',
            ',':'00002', '-':'00700', ' ':'00000', '0':'75557', '1':'26227',
            '2':'71247', '3':'71617', '4':'55711', '5':'74617', '6':'64757',
            '7':'71122', '8':'75757', '9':'75713'})


def label(p, text, cx, y, color=WHITE, s=1):
    wide = {'M':[17,27,21,17,17], 'N':[9,13,15,11,9]}
    widths = [5 if ch=='M' else 4 if ch=='N' else 1 if ch in '!, ' or (ch=='I' and text=='UNDE-I') else 3 for ch in text]
    x = cx - (sum(widths)+len(text)-1)*s//2
    for ch,w in zip(text,widths):
        base = ch.translate(str.maketrans('ÎĂÂȘȚ', 'IAAST'))
        rows = list(enumerate(wide.get(base,FONT[base])))
        if ch in 'ÎÂĂ':
            rows += [(-3, '5' if ch == 'Ă' else '2'), (-2, '2' if ch == 'Ă' else '5')]
        if ch in 'ȘȚ':
            rows += [(6, '2'), (7, '4')]
        if ch == ',':
            rows.append((5, '2'))
        for j, bits in rows:
            for i in range(w):
                if int(bits) & (2 if w==1 else 1 << (w-1-i)):
                    a, b = x+i*s, y+j*s
                    p.rectangle((a, b, a+s-1, b+s-1), color)
        x += (w+1)*s


DISPLAY = dict(N=[17,25,29,23,19,17,17], E=[31,16,16,30,16,16,31],
               B=[30,17,17,30,17,17,30], U=[17]*6+[31], I=[7,2,2,2,2,2,7],
               R=[30,17,17,30,20,18,17])


def wordmark(p, cx, cy, s):
    """Chunky custom marquee with a staggered baseline and offset extrusion."""
    for color, pad, lift in [(INK, s, s), (BERRY, s//2+1, s//2), (WHITE, s//5, 0)]:
        x = cx-23*s
        for n, ch in enumerate('NEBUNIRU'):
            w = 3 if ch == 'I' else 5
            top = cy-7*s//2 + [0,-1,1,0,-1,1,0,-1][n]*s//2 + lift
            for j, row in enumerate(DISPLAY[ch]):
                for i in range(w):
                    if row & (1 << (w-1-i)):
                        a = x+i*s + (j-3)*-1*s//18
                        b = top+j*s
                        p.rectangle((a-pad,b-pad,a+s-1+pad,b+s-1+pad), color)
            x += (w+1)*s


def planet(p, x, y, r):
    # Small badge, read even on the laptop lid.
    def box(a,b,c,d,k):
        p.rectangle((x+round(a*r/8),y+round(b*r/8),x+round(c*r/8),y+round(d*r/8)),k)
    box(-6,-7,6,7,PLUM)
    box(-8,-5,8,5,VIOLET)
    box(-6,-7,6,5,VIOLET)
    box(-6,-7,6,-6,LILAC)
    box(-7,-3,7,-2,BLACK)
    for a in (-6,1):
        box(a,-2,a+5,0,BLACK)
        box(a+1,-2,a+2,-2,CYAN)
    box(-3,2,3,3,BLACK)
    box(-2,2,2,2,WHITE)
    p.arc((x-r*3//2,y-r//2,x+r*3//2,y+r*3//4), 345, 193, GOLD, max(1,r//4))
    p.arc((x-r*3//2,y-r//2,x+r*3//2,y+r*3//4), 10, 160, SUN, max(1,r//10))


def coast(w,h,t=0):
    im,p = canvas(w,h,PLUM)
    horizon = h*2//3
    r = min(w//3,h//3)
    cx = w//2
    for i,k in enumerate([VIOLET,BERRY,PINK,ORANGE]):
        y = horizon - (5-i)*h//10
        p.polygon([(0,y+h//12),(w,y-h//12),(w,h),(0,h)],k)
    p.ellipse((cx-r,horizon-2*r+5,cx+r,horizon+5), SUN)
    for j in range(1,6):
        y = horizon-r+j*r//6
        p.rectangle((cx-r,y,cx+r,y+j-1),ORANGE)
    for i in range(8):
        x,y = (i*37+7)%w, (i*13+3)%(h//3)
        star(p,x,y,2+(i+t)%4,WHITE)
    p.rectangle((0,horizon,w,h),BLUE)
    p.rectangle((0,horizon,w,horizon+2),CYAN)
    for i in range(60):
        y = horizon+3+(i*17)%(h-horizon-3)
        x = (w*i//7+11*i+5*t)%w
        p.line((x,y,x+2+i%13,y),[SEA,CYAN,VIOLET][i%3],1+i%2)
    for i in range(0,h//3-3,4):
        x = cx + ((i//4+t)%4-2)*r//9
        a = (r - i*r//h*2)//2
        p.rectangle((x-a,horizon+i,x+a,horizon+i+1),[SUN,PINK,ORANGE,PINK][(i//4+t)%4])
    for side in (-1,1):
        base = cx+side*int(w*.46)
        x,y = cx+side*int(w*.34), h*(40 if side<0 else 31)//100
        p.polygon([(base-w//16,h),(base,h*3//4),(x,y),(base+w//24,h)],INK)
        p.line((base,h,x,y),INK,max(2,w//34))
        for dx,dy in [(-20,5),(-15,-10),(-6,-19),(8,-16),(19,-5),(17,11),(-11,15)]:
            dx,dy = dx*w//100,dy*h//100
            p.polygon([(x,y),(x+dx//2-2,y+dy//2-h//20),(x+dx,y+dy),
                       (x+dx//2+2,y+dy//2+h//40)], INK)
        p.polygon([(base-w//4,h),(base,h*4//5),(base+w//4,h)],INK)
    return im


MODES = ('idle','bars','wave','strobe','drop')


def frame(w,h,mode,t):
    if mode == 'wave':
        return coast(w,h,t)
    im,p = canvas(w,h,BLACK)
    cx,cy = w//2,h//2
    tall = h>w
    if mode == 'bars':
        for y in range(6,h,10):
            p.line((0,y,w,y), PLUM,2)
        for i,x in enumerate(range(5,w-7,12)):
            n = int((h-24)*(.52+.28*math.sin(i*.65+t*1.57)+.18*math.cos(i*1.36-t*1.57))//8)
            for j in range(n+1):
                y = h-11-8*j
                k = [CYAN,SEA,VIOLET,PINK,ORANGE][min(4,40*j//(h-24))]
                p.rectangle((x,y,x+8,y+5), k)
            p.rectangle((x,y-9,x+8,y-7), SUN)
        return im
    if mode == 'strobe':
        # One bright beat per cycle, intervening iris outlines.
        if t==0:
            p.rectangle((0,0,w,h),WHITE)
        for i in range(12):
            r = (i*24+t*6)
            p.line([(cx-r,cy),(cx,cy-r),(cx+r,cy),(cx,cy+r),(cx-r,cy)],
                   (CYAN if i%2 else WHITE) if t else LILAC, 3 if t else 8)
        return im
    for i in range(24):
        a = (i+t*.18)*math.pi/12
        def point(r,b):
            return cx+round(r*math.cos(b)),cy+round(r*math.sin(b))
        p.polygon([point(10,a),point(w+h,a),point(w+h,a+.13)], PLUM if mode=='idle' else BERRY)
    if mode=='idle':
        r = 36 if tall else 27
        y = cy-34 if tall else cy-41
        planet(p,cx,y+[0,-3,0,3][t],r)
        wordmark(p,cx,cy+(29 if tall else 20),3 if tall else 7)
        label(p,'PLAJĂ, TE ROG!',cx,h-28, SUN, 2)
    else:
        for i in range(3):
            y = cy - 46 - 18*i - 4*t
            for j in (-1,1):
                p.line([(cx-27,cy+j*(cy-y-12)),(cx,cy+j*(cy-y)),(cx+27,cy+j*(cy-y-12))],SUN,6)
        s = 5 if tall else 10
        y = cy-5*s//2 + (3 if t%2 else -2)
        for dx,dy,k in [(3,4,INK),(0,0,WHITE)]:
            label(p,'SĂRIȚI!',cx+dx,y+dy,k,s)
    for i in range(16):
        x = (i*47+11)%(w//4)
        if i%2:
            x = w-x
        y = (i*37+9)%h
        if abs(y-cy)>h//4 and y<h-34:
            star(p,x,y,3+(i+t)%4, CYAN if i%3 else SUN)
    return im
