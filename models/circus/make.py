"""Big Top kit. Coordinates in sixteenths of a block."""
from math import hypot
from kit import BOTH, COLORS, ZERO, Pack, art, box, child, eyes, idle, prop, ramp

pack = Pack(__file__, "Big Top", "Placement and game cues in [CIRCUS-BUILD](../../docs/CIRCUS-BUILD.md).")


def circus(name):
    return prop("circus_" + name)


def cannon():
    m, b = circus("cannon")
    box(b, "plum", 0, 0, 0, 46, 6, 42)
    box(b, "gold", 0, 6, 0, 44, 2, 40)
    yaw = child(b, "yaw", (0, 8, 0))
    box(yaw, "red", 0, 8, 0, 38, 6, 30)
    for s in BOTH:
        box(yaw, "plum", s*17, 14, 0, 5, 23, 12)
        box(yaw, "gold", s*21, 27, 0, 3, 10, 10)
        box(yaw, "lamp", s*23, 30, 0, 1, 4, 4)
        for z in BOTH:
            box(yaw, "ink", s*21, 1, z*12, 6, 14, 14)
            box(yaw, "gold", s*25, 5, z*12, 2, 6, 6)
    pitch = child(yaw, "pitch", (0, 32, 0), (45, 0, 0))
    box(pitch, "gold", 0, 28, 0, 30, 8, 8)
    tube = child(pitch, "recoil", (0, 32, 0))
    box(tube, "red", 0, 19, 3, 26, 26, 16)
    # Padded, open mouth with a continuous 20-unit square bore.
    for z, depth, width, paint in [(-15, 20, 26, "plum"), (-27, 4, 28, "gold"),
                                   (-39, 20, 26, "red"), (-52.5, 7, 30, "gold")]:
        t = (width-20)/2
        for s in BOTH:
            box(tube, paint, 0, 32+s*(10+t/2)-t/2, z, width, t, depth)
            box(tube, paint, s*(10+t/2), 22, z, t, 20, depth)
    for s in BOTH:
        for dy in BOTH:
            box(tube, "lamp", s*12, 31+dy*12, -56.5, 2, 2, 1)
    # Stored in the solid back at rest, pops past the lip before expanding.
    puff = child(pitch, "smoke", (0, 32, 3))
    for x, y, z, n in [(0, 0, 0, 6), (4, 3, -2, 4), (-4, 2, 1, 5), (1, -4, 2, 3)]:
        box(puff, "milk", x, 32+y-n/2, 3+z, n, n, n)
    fire = m.animation("fire", .9, "once")
    fire.move(tube, {0: ZERO, .1: (0, 0, 7), .45: (0, 0, -1), .65: ZERO, .9: ZERO})
    fire.move(puff, {0: ZERO, .05: (0, 0, -64), .4: (0, 8, -76),
                     .8: (0, 16, -80), .85: ZERO, .9: ZERO})
    fire.scale(puff, {0: (1,)*3, .25: (3,)*3, .8: (0,)*3, .85: (0,)*3, .9: (1,)*3})
    pack.add(m, "turntable base", yaw=55)


def targets():
    for i, color in enumerate(("cyan", "pink", "gold"), 1):
        m, b = circus("hoop_" + str(i))
        def rim(d):
            dark, shadow, mid, light, shine = ramp(COLORS[color])
            d.ellipse((0, 0, 79, 79), fill=dark)
            d.ellipse((1, 1, 78, 78), fill=shadow)
            d.ellipse((1, 1, 78, 76), fill=mid)
            d.arc((2, 2, 77, 77), 195, 316, fill=light, width=3)
            d.arc((2, 2, 77, 77), 210, 235, fill=shine, width=2)
            d.ellipse((6, 6, 73, 73), fill=COLORS["ink"])
            d.ellipse((8, 8, 71, 71), fill=(0, 0, 0, 0))
        mat = art(m, "rim", 80, 80, rim)
        box(b, {"north": mat, "south": mat}, 0, -40, 0, 80, 80, 1)
        for s in BOTH:
            box(b, "lamp", s*36, -3, 0, 5, 6, 4)
            box(b, "lamp", 0, s*36-2, 0, 6, 4, 4)
        pack.add(m, "aperture centre", yaw=12, pitch=5)

    m, b = circus("net")
    # Open mesh, concentric scoring bands, centre knot.
    def net(d):
        tones = [ramp(COLORS[c]) for c in ("gold", "pink", "cyan")]
        for x in range(96):
            for y in range(96):
                r = hypot(x-47.5, y-47.5)
                if r >= 48:
                    continue
                i = int(r//16)
                if r%16 >= 13 or (x+y)%8 < 2 or (x-y)%8 < 2:
                    d.point((x, y), tones[i][4 if r%16 >= 13 else 2 if y < 48 else 1])
    mat = art(m, "mesh", 96, 96, net)
    box(b, {"up": mat, "down": mat}, 0, -1, 0, 96, 1, 96)
    for s in BOTH:
        for x, z in [(s*46, 0), (0, s*46)]:
            box(b, "plum", x, -6, z, 7, 7, 7)
            box(b, "glow", x, -8, z, 5, 2, 5)
    pack.add(m, "mesh top centre", pitch=59)


def hammer():
    m, b = circus("hammer")
    box(b, "plum", 0, 0, -6, 30, 6, 34)
    box(b, "gold", 0, 6, -6, 28, 2, 32)
    box(b, "red", 0, 8, -14, 16, 4, 14)
    box(b, "ink", 0, 8, 3, 18, 83, 6)
    for s in BOTH:
        box(b, "candy", 10*s, 8, 3, 2, 84, 8)
        for i in range(8):
            box(b, "glow" if i < 5 else "lamp", 6*s, 16+9*i, -1, 4, 2, 2)
    box(b, "metal", 0, 8, -2, 3, 78, 4)
    puck = child(b, "puck", (0, 11, -4))
    box(puck, "pink", 0, 8.25, -5, 11, 6, 7)
    box(puck, "lamp", 0, 10.25, -9, 8, 2, 1)
    box(b, "gold", 0, 92, -1, 8, 3, 16)
    bell = child(b, "bell", (0, 92, -6))
    box(bell, "gold", 0, 82, -6, 11, 10, 10)
    box(bell, "lamp", 0, 80, -6, 15, 2, 14)
    mallet = child(b, "mallet", (0, 14, -29))
    box(mallet, "wood", 0, 13, -22, 3, 3, 17)
    box(mallet, "sea", 0, 12, -14, 13, 8, 8)
    for s in BOTH:
        box(mallet, "cyan", s*7.5, 11, -14, 2, 10, 10)
    for level, height in enumerate([24, 45, 65.75], 1):
        hit = m.animation("hit_" + str(level), 1.6, "once")
        hit.rotate(mallet, {0: ZERO, .3: (-65, 0, 0), .45: ZERO, 1.6: ZERO})
        hit.move(puck, {0: ZERO, .45: ZERO, .75: (0, height, 0), 1.3: ZERO,
                        1.4: (0, 5, 0), 1.6: ZERO})
        if level == 3:
            hit.rotate(bell, {0: ZERO, .75: ZERO, .85: (0, 0, 22), 1: (0, 0, -16),
                              1.2: (0, 0, 9), 1.6: ZERO})
    pack.add(m, "tower foot")


def trapeze():
    m, b = circus("trapeze")
    box(b, "gold", 0, -4, 0, 34, 4, 5)
    box(b, "metal", 0, 0, 0, 4, 16, 4)
    swing = child(b, "swing", ZERO)
    for s in BOTH:
        box(swing, "milk", 13*s, -90, 0, 2, 88, 2)
        box(swing, "gold", 13*s, -88, 0, 4, 5, 4)
    box(swing, "red", 0, -92, 0, 32, 3, 3)
    box(swing, "wave", 0, -89, 0, 12, 13, 7)
    box(swing, "tan", 0, -76, 0, 11, 11, 10)
    eyes(swing, 0, -72, -5, 3, 2)
    box(swing, "plum", 0, -65, 1, 13, 4, 13)
    box(swing, "pink", 0, -61, 3, 6, 5, 6)
    for s in BOTH:
        box(swing, "tan", 9*s, -81, 0, 4, 14, 4, (0, 0, -33*s))
        box(swing, "plum", 3*s, -89, -9, 5, 5, 14, (12, 0, 0))
        box(swing, "gold", 3*s, -86, -17, 6, 7, 5)
    idle(swing, 4, (27, 0, 0))
    pack.add(m, "swing pivot, 1 m below roof")


def seal():
    m, b = circus("seal")
    box(b, "candy", 0, 0, 0, 26, 9, 23)
    box(b, "gold", 0, 9, 0, 28, 2, 25)
    box(b, "sea", 0, 11, 1, 16, 10, 19)
    box(b, "sea", 0, 19, -4, 12, 10, 10, (-15, 0, 0))
    box(b, "pink", 0, 25, -5, 16, 3, 14)
    box(b, "sea", 0, 28, -6, 17, 12, 14)
    eyes(b, 0, 34, -13, 5)
    for s in BOTH:
        box(b, "milk", 3*s, 30, -15.25, 6, 5, 4)
        box(b, "cyan", 10*s, 12, -6, 5, 5, 14, (12, 0, 20*s))
        box(b, "sea", 4*s, 12, 13, 6, 4, 11, (-22.5, 20*s, 0))
    box(b, "ink", 0, 34, -17, 5, 4, 4)
    ball = child(b, "ball", (0, 46, -17))
    box(ball, "candy", 0, 38, -17, 16, 16, 16)
    box(ball, "gold", 0, 54, -17, 6, 1, 6)
    idle(ball, 3, (0, 55, 0))
    pack.add(m, yaw=39, pitch=4)


def bear():
    m, b = circus("bear")
    wheel = child(b, "wheel", (0, 10, 0))
    def tire(d):
        d.ellipse((0, 0, 19, 19), fill=COLORS["ink"])
        d.ellipse((3, 3, 16, 16), fill=COLORS["gold"])
        d.ellipse((5, 5, 14, 14), fill=(0, 0, 0, 0))
        d.line((1, 10, 18, 10), COLORS["pink"], 2)
        d.line((10, 1, 10, 18), COLORS["pink"], 2)
    mat = art(m, "tire", 20, 20, tire)
    box(wheel, {"north": mat, "south": mat}, 0, 0, 0, 20, 20, 4)
    box(b, "metal", 0, 9, 3, 3, 15, 3)
    box(b, "plum", 0, 22, 0, 15, 3, 8)
    rider = child(b, "rider", (0, 25, 0))
    box(rider, "candy", 0, 25, 0, 16, 14, 11)
    box(rider, "cyan", 0, 37, 0, 19, 4, 14)
    box(rider, "fur", 0, 41, 0, 20, 15, 16)
    eyes(rider, 0, 48, -8, 6)
    box(rider, "tan", 0, 42, -10, 12, 6, 4)
    box(rider, "red", 0, 46, -13, 6, 6, 6)
    for s in BOTH:
        box(rider, "fur", s*10, 52, 0, 6, 7, 5)
        box(rider, "tan", s*10, 54, -3, 3, 3, 1)
        box(rider, "fur", s*14, 33, 0, 14, 5, 6, (0, 0, s*12))
        box(rider, "fur", s*9, 15, 0, 6, 13, 7)
        box(rider, "red", s*10, 12, -3, 9, 5, 12)
    box(rider, "plum", 0, 56, 0, 14, 2, 13)
    box(rider, "pink", 0, 58, 0, 9, 6, 9)
    idle(rider, 2.4, (0, 0, 9))
    m.animations["idle"].rotate(wheel, {0: ZERO, .6: (0, 0, -32), 1.8: (0, 0, 32), 2.4: ZERO})
    pack.add(m, yaw=15)


def furniture():
    m, b = circus("curb")
    box(b, "plum", 0, 0, 0, 107, 3, 10)
    box(b, "candy", 0, 3, 0, 106, 5, 9)
    box(b, "gold", 0, 8, 0, 107, 2, 10)
    for x in range(-48, 49, 16):
        box(b, "lamp", x, 4, -5, 3, 3, 1)
    pack.add(m)

    m, b = circus("stand")
    box(b, "plum", 0, 0, 0, 40, 4, 36)
    box(b, "candy", 0, 4, 0, 36, 10, 32)
    box(b, "gold", 0, 14, 0, 40, 2, 36)
    box(b, "sea", 12, 16, -12, 3, 21, 3)
    horn = child(b, "megaphone", (12, 37, -12))
    for z, w, d, c in [(-7, 5, 6, "ink"), (-13, 9, 6, "milk"), (-19, 13, 6, "red"),
                        (-23, 16, 2, "gold"), (-24.5, 12, 1, "ink"), (-26, 5, 2, "lamp")]:
        box(horn, c, 12, 37-w/2, z, w, w, d)
    idle(horn, 5, (0, 25, 0))
    pack.add(m)

    m, b = circus("popcorn")
    for s in BOTH:
        box(b, "ink", s*15, 0, 0, 4, 13, 13)
        box(b, "gold", s*18, 3, 0, 2, 7, 7)
    box(b, "red", 0, 6, 0, 26, 12, 18)
    box(b, "gold", 0, 18, 0, 31, 2, 22)
    for s in BOTH:
        for t in BOTH:
            box(b, "red", s*12, 20, t*8, 2, 18, 2)
        box(b, "candy", 6*s, 20, -3, 8, 9, 8)
        for i, j in [(-2, 0), (2, 1), (0, 3)]:
            box(b, "lamp" if j == 1 else "milk", 6*s+i, 29+j, -3+j, 4, 4, 4)
    box(b, "candy", 0, 38, 0, 34, 6, 24)
    box(b, "gold", 0, 44, 0, 32, 2, 22)
    for x in range(-14, 15, 7):
        box(b, "lamp", x, 39, -13, 3, 3, 2)
    pack.add(m)

    m, b = circus("spot")
    box(b, "ink", 0, 0, 0, 22, 4, 19)
    for s in BOTH:
        box(b, "gold", s*9, 4, 0, 3, 14, 5)
    lamp = child(b, "lamp", (0, 16, 0), (25, 0, 0))
    box(lamp, "plum", 0, 9, 0, 14, 14, 17)
    box(lamp, "ink", 0, 8, -10, 16, 16, 3)
    box(lamp, "glow", 0, 10, -12.5, 12, 12, 2)
    idle(lamp, 6, (16, 0, 0))
    pack.add(m)

    m, b = circus("bunting")
    box(b, "gold", 0, -2, 0, 120, 2, 2)
    for i, color in enumerate(("red", "cyan", "gold", "pink", "plum", "teal", "orange")):
        def flag(d):
            a, _, c, _, e = ramp(COLORS[color])
            d.polygon([(0, 0), (13, 0), (7, 17)], a)
            d.polygon([(1, 0), (12, 0), (7, 14)], c)
            d.line((1, 1, 12, 1), e)
        f = art(m, color + "_flag", 14, 18, flag)
        box(b, {"north": f, "south": f}, (i-3)*16, -20, 0, 14, 18, 1)
    pack.add(m, "cord midpoint at top")

    m, b = circus("podium")
    for x, h, color in [(20, 11, "cyan"), (0, 16, "gold"), (-20, 7, "pink")]:
        box(b, "plum", x, 0, 0, 19, h-2, 20)
        box(b, color, x, h-2, 0, 20, 2, 21)
        box(b, "lamp", x, (h-5)/2, -11, 3, 3, 2, (0, 0, 45))
    pack.add(m)


if __name__ == "__main__":
    cannon()
    targets()
    hammer()
    trapeze()
    seal()
    bear()
    furniture()
    pack.finish()
