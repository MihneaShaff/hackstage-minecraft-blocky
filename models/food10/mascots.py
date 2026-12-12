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
    else:
        raise ValueError(key)
