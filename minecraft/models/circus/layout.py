"""Generate absolute game anchors and check the ideal ride against Landmarks.bigTop."""
from math import cos, floor, hypot, radians, sin, sqrt
from pathlib import Path
import json

models, points = [], {}
cx, cz = -257.5, 132.5


def place(name, x, y, z, yaw):
    models.append(dict(id="circus_" + name, at=[round(v, 5) for v in (x, y, z)], yaw=yaw))


def point(name, x, y, z, yaw):
    points[name] = [round(v, 5) for v in (x, y, z)] + [yaw]


place("cannon", -263.5, 80, 145.5, 180)
point("cannon.entry", -261, 80, 145.5, 90)
point("cannon.pivot", -263.5, 82, 145.5, 180)
point("cannon.seat", -263.5, 83.8, 143.5, 180)
offset = 3.5/sqrt(2)
point("cannon.muzzle", -263.5, 82+offset, 145.5-offset, 180)
point("arc.target", -263.5, 82.5, 119.5, 180)
place("net", -263.5, 82.5, 119.5, 0)


def arc(t):
    x, y, z, _ = points["cannon.muzzle"]
    return x, y+(82.5-y)*t+25.5*t*(1-t), z+(119.5-z)*t


for i, t in enumerate((.2, .5, .8), 1):
    point("hoop." + str(i), *arc(t), 180)
    place("hoop_" + str(i), *arc(t), 0)

for i in range(101):
    x, y, z = arc(i/100)
    assert abs(x-cx) > 1
    assert y+2 < 97-floor((hypot(x-cx, z-cz)+1)/2+.5)

place("hammer", -246.5, 80, 140.5, 90)
point("hammer.spot", -247.375, 80.75, 140.5, -90)
point("hammer.player", -249, 80, 140.5, -90)
place("trapeze", -251.5, 93, 132.5, 0)
place("stand", -253.5, 80, 143.5, 0)
place("seal", -269.5, 80, 128.5, -65)
place("bear", -249.5, 80, 124.5, 40)
place("popcorn", -252.5, 80, 147.75, 90)
place("podium", -270, 80, 140, -90)
point("record", -270, 81, 140, -90)
point("npc.ringmaster", -253.5, 81, 143.5, 0)
point("npc.popcorn", -250.75, 80, 147.75, 90)
point("npc.hammer", -246.5, 80, 143, 125)
for i, z in enumerate((126.5, 129.5, 135.5, 138.5), 1):
    point(f"spectator.{i}", -259.5, 80, z, 90)
    point(f"spectator.{i+4}", -272.5, 80, z+3, -90)
for i, x in enumerate((-259, -256), 1):
    point(f"exit.{i}", x, 80, 155.5, 0)
for i in range(16):
    yaw = i*22.5
    a = radians(yaw)
    if i != 8:  # south door
        place("curb", cx+18.25*sin(a), 80, cz-18.25*cos(a), yaw if yaw <= 180 else yaw-360)
    if i in (2, 6, 10, 14):
        place("spot", cx+16.5*sin(a), 80, cz-16.5*cos(a), yaw if yaw <= 180 else yaw-360)
    if i % 2 == 0:
        place("bunting", cx+20.375*sin(a), 86, cz-20.375*cos(a), yaw if yaw <= 180 else yaw-360)

layout = dict(models=models, points=points, boxes={
    "play": [-277, 80, 113, -238, 97, 152],
    "flight": [-267, 80, 116, -260, 93, 147],
    "door": [-260, 80, 154, -256, 82, 154]})
(Path(__file__).resolve().parents[2] / "layouts/circus.json").write_text(json.dumps(layout, indent=2)+"\n")
