"""The ten skyline sculptures. Eyes and cheek marks sit on the front plane of the face."""
def sculpt(key,m,c):
    def eyes(y,z,gap=15):
        for side in (-1,1):
            x=gap*side
            c(x-7,y,z-2,14,18,2,"white")
            c(x-5,y+1,z-4,9,13,2,"ink")
            c(x-4,y+9,z-5,4,4,1,"bulb")
            c(x-6+side*6,y-6,z-1,12,4,1,"pink")

    if key=="minedonalds":
        for i in range(7):
            h=[30,38,33,42,37,29,34][i]
            c(-34+i*10,44,-6,8,h,14,"gold",rotation=(0,0,(3-i)*5))
        c(-31,0,-15,62,42,30,"trim")
        c(-35,42,-17,70,6,34,"cream")
        c(-30,2,-16,60,3,1,"lit")
        eyes(20,-15,13)
        c(-9,9,-17,18,6,2,"ink")
        c(-5,9,-18,10,3,1,"pink")
        for side in (-1,1):
            c(side*39-10,15,-8,20,10,16,"trim",rotation=(0,0,side*22.5))
            c(side*49-8,16,-10,16,16,20,"cream")
    elif key=="kmc":
        c(-48,0,-32,96,63,64,"cream")
        c(-38,63,-29,76,8,58,"white")
        for i in range(3):
            c(-23+16*i,71,-8,14,13+7*(i%2),16,"main")
        eyes(33,-32,24)
        c(-20,17,-52,40,12,20,"gold")
        c(-15,10,-49,30,7,17,"orange")
        c(-7,1,-39,14,9,7,"main")
        for side in (-1,1):
            c(side*61-17,20,-11,34,14,26,"white",rotation=(0,0,side*22.5))
            c(side*40-6,32,-35,12,21,3,"main")
            c(side*24-11,54,-34,22,4,2,"cocoa",rotation=(0,0,side*10))
    elif key=="burger_king_kong":
        # Waving monarch with a five-point crown and little milk teeth.
        c(-62,0,-36,124,96,72,"cocoa")
        c(-39,3,-40,78,66,4,"biscuit")
        c(-58,73,-46,116,100,92,"cola")
        for side in (-1,1):
            c(side*63-12,106,-19,24,40,38,"cocoa")
            c(side*65-8,112,-21,16,27,2,"biscuit")
            c(side*28-24,112,-49,48,38,3,"biscuit")
            c(side*27-20,146,-54,40,10,6,"cocoa",rotation=(0,0,side*12))
            c(side*76-16,38,-30,32,55,60,"cola")
            c(side*72-17,0,-49,34,41,71,"cocoa")
            c(side*29-18,0,-66,36,23,26,"cola")
        eyes(119,-49,27)
        c(-39,76,-65,78,36,19,"biscuit")
        c(-22,99,-71,44,16,6,"cola")
        for x in (-15,6):
            c(x,103,-73,9,6,2,"ink")
        c(-24,81,-68,48,12,3,"ink")
        c(-19,87,-69,38,6,1,"white")
        c(-9,81,-69,18,4,1,"pink")
        c(-55,173,-42,110,15,84,"gold")
        for i in range(-2,3):
            c(i*22-9,188,-40,18,24-abs(i)*4,80,"gold")
            c(i*22-6,177,-44,12,12,2,"red" if i%2 else "cyan",rotation=(0,0,45))
    elif key=="pizza_hat":
        # A moustached slice on a pair of green boots.
        for side in (-1,1):
            c(side*14-10,0,-13,20,10,26,"trim")
        c(-23,10,-10,46,46,20,"gold")
        for side in (-1,1):
            c(side*30-9,11,-9,18,53,18,"orange",rotation=(0,0,-side*22.5))
            c(side*32-7,41,-12,14,14,3,"red")
        c(-48,56,-13,96,14,26,"biscuit")
        c(-44,66,-10,88,7,20,"cream")
        eyes(34,-10,12)
        for side in (-1,1):
            c(side*11-12,20,-16,24,7,5,"ink",rotation=(0,0,-side*16))
        c(-5,25,-20,10,8,10,"red")
    elif key=="subwai":
        # Conductor sandwich, pickle wheels and a peaked cap.
        c(-59,14,-16,118,18,32,"biscuit")
        c(-62,32,-18,124,7,36,"lime")
        c(-57,39,-17,114,5,34,"red")
        c(-61,44,-18,122,6,36,"cream")
        c(-56,50,-16,112,22,32,"biscuit")
        c(-47,72,-14,94,5,28,"gold")
        for side in (-1,1):
            c(side*39-12,0,-12,24,16,24,"main")
            c(side*39-7,2,-14,14,10,2,"trim")
        eyes(51,-16)
        c(-8,53,-19,16,4,3,"ink")
        c(-29,77,-23,58,4,32,"ink")
        c(-24,81,-15,48,13,28,"main")
        c(-5,83,-17,10,8,2,"gold")
    elif key=="taco_bloc":
        # A taco mariachi with a striped sombrero and a pair of maracas.
        c(-43,0,-13,86,42,26,"gold")
        c(-39,42,-9,78,8,18,"cocoa")
        for i in range(-3,4):
            c(i*11-5,50,-10,10,5+3*(i%2),20,"red" if i%2 else "lime")
        eyes(18,-13,16)
        c(-11,7,-15,22,6,2,"ink")
        c(-7,7,-16,14,3,1,"pink")
        c(-51,58,-20,102,7,40,"trim")
        c(-32,65,-17,64,5,34,"main")
        c(-21,70,-14,42,16,28,"biscuit")
        c(-22,73,-15,44,5,30,"teal")
        for side in (-1,1):
            c(side*55-3,3,-4,6,23,8,"cocoa",rotation=(0,0,-side*22.5))
            c(side*60-9,23,-9,18,18,18,"main")
            c(side*60-10,30,-10,20,5,20,"trim")
    elif key=="starbarks":
        # Singing terrier with floppy ears, a tongue and two fins.
        c(-40,16,-14,80,61,28,"biscuit")
        c(-12,39,-16,24,38,2,"cream")
        for side in (-1,1):
            c(side*41-10,32,-21,20,45,34,"cocoa",rotation=(0,0,side*22.5))
            c(side*36-15,0,-12,30,18,24,"main",rotation=(0,0,side*22.5))
            c(side*60-3,18,-7,6,25,8,"gold",rotation=(0,0,-side*45))
        eyes(45,-16,17)
        c(-24,17,-29,48,23,15,"cream")
        c(-10,30,-35,20,12,6,"cola")
        c(-13,15,-32,26,10,3,"ink")
        c(-8,5,-36,16,15,4,"pink")
        c(-26,77,-12,52,6,24,"main")
        for i in (-1,0,1):
            c(i*17-6,83,-8,12,16-abs(i)*5,16,"gold")
    elif key=="dunkin_donkey":
        # Donkey through a doughnut, one ear cocked.
        c(-43,0,-29,86,76,58,"steel")
        c(-11,44,-31,22,32,2,"cream")
        for side in (-1,1):
            angle=side*(-22.5 if side>0 else -10)
            c(side*27-10,72,-9,20,51,18,"steel",rotation=(0,0,angle))
            c(side*27-6,78,-11,12,39,2,"pink",rotation=(0,0,angle))
        eyes(41,-31,20)
        c(-35,3,-47,70,31,18,"cream")
        for x in (-24,12):
            c(x,22,-49,12,6,2,"cocoa")
        c(-16,7,-49,32,8,2,"ink")
        c(-10,9,-50,9,6,1,"white")
        c(1,9,-50,9,6,1,"white")
        c(-10,76,-17,20,10,40,"cola")
    elif key=="springtimid":
        # A blushing pastry hiding behind the folded corners of its wrapper.
        c(-43,0,-23,86,33,46,"trim")
        c(-39,33,-21,78,34,42,"biscuit")
        c(-31,67,-18,62,8,36,"gold")
        c(-20,75,-14,40,6,28,"cream")
        eyes(45,-21,17)
        c(-5,38,-24,10,3,3,"cocoa")
        for side in (-1,1):
            c(side*27-17,8,-31,34,36,8,"cream",rotation=(0,0,-side*22.5))
            c(side*29-9,24,-36,18,16,5,"trim")
            c(side*12-13,84,-6,26,13,12,"main",rotation=(0,0,side*22.5))
        c(-4,81,-4,8,10,8,"lime")
    elif key=="saorma_cosmica":
        # A spit turns between two fixed bearings. Onion and pepper layers separate the meat.
        c(-20,0,-20,40,4,40,"steel")
        c(-16,4,-16,32,4,32,"lit")
        c(-3,8,-3,6,104,6,"cream")
        c(-9,112,-9,18,8,18,"cyan")
        spit=m.bone("spit",pivot=(0,60,0))
        for i in range(12):
            r=14+i
            color=("biscuit","cocoa","orange","lime","biscuit","cream")[i%6]
            spit.cube((-r,10+8*i,-r),(r,18+8*i,r),color,rotation=(0,0 if i>=8 else i*22.5,0))
        for x in (-12,6):
            spit.cube((x,85,-25),(x+6,95,-23),"ink")
            spit.cube((x,91,-26),(x+3,95,-25),"bulb",light=15)
        spit.cube((-8,74,-24),(8,79,-22),"ink")
        m.animation("idle",8).rotate(spit,{t:(0,45*t,0) for t in range(0,9,2)})
    else:
        raise ValueError(key)
