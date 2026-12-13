"""Conservative route check. Only the two designated stair lanes may change levels."""
import json
import sys
from collections import deque
from pathlib import Path

layout = json.loads(Path("layouts/food.json").read_text())
blocks = {}
for line in Path(sys.argv[1]).read_text().splitlines():
    x,y,z,b = line.split()
    blocks[int(x),int(y),int(z)] = b

points = layout["points"]
def xyz(p):
    from math import floor
    return tuple(map(floor,p[:3]))

for name,box in layout["boxes"].items():
    if not name.endswith(".inside"):
        continue
    brand = name.split(".")[0]
    start = xyz(points[brand+".pass"])
    door = xyz(points[brand+".door"])
    s = 1 if start[2] > door[2] else -1
    kiosks = {xyz(m["at"]) for m in layout["models"] if m["id"].startswith("food_kiosk")}
    lanes = {}
    for i in range(7):
        for u in (-10,-9):
            x,y,z = door[0]+s*u,80+i,door[2]+s*(8+i)
            assert "_stairs" in blocks[x,y,z] and ("south" if s==1 else "north") in blocks[x,y,z]
            assert (x,y+1,z) not in blocks and (x,y+2,z) not in blocks
            lanes[x,z] = y+1
    seen = {start}
    q = deque(seen)
    while q:
        x,y,z = q.popleft()
        for a,b in [(x+1,z),(x-1,z),(x,z+1),(x,z-1)]:
            if abs(a-door[0])>16 or not -11<=(b-door[2])*s<=26:
                continue
            h = lanes.get((a,b),80 if y<84 else 87)
            p = a,h,b
            if abs(h-y)>1 or p in seen or p in kiosks or p in blocks or (a,h+1,b) in blocks:
                continue
            if (a,h-1,b) not in blocks:
                continue
            q.append(p)
            seen.add(p)
    seats=0
    for key,point in points.items():
        if not key.startswith(brand+"."):
            continue
        x,y,z = xyz(point)
        if key.endswith(".screen"):
            assert (x,y,z) not in blocks
            continue
        if ".seat." in key:
            seats+=1
            assert "_stairs" in blocks[x,y,z] and (x,y+1,z) not in blocks and (x,y+2,z) not in blocks, key
            assert any(n in seen for n in [(x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1)]), key
        elif ".table." in key:
            assert "slab[type=top]" in blocks[x,y-1,z] and (x,y,z) not in blocks,key
        else:
            assert (x,y,z) in seen,key
    print(brand,seats,"accessible seats")
