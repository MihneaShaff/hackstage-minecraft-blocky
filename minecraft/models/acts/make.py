#!/usr/bin/env python3
"""The artists of the programme: eight acts and the stage host, each a full character with the same skeleton and animations.

    python3 models/acts/make.py          writes act_<id>.bbmodel, preview/<id>.png and preview/cast.png

All movements are written at 120 BPM (one beat = 0.5 s). The plugin plays them at song tempo / 120, so steps land on the beat.
Nobody here is a real person: the characters are built from their joke names (docs/PROGRAMME.md).
"""
import pathlib
import sys

from PIL import Image, ImageDraw

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / "tools"))
from bbkit import Model, ramp, rgb  # noqa: E402

GOLD, INK, CREAM, STEEL = "#f5b014", "#2b2438", "#f5f1ea", "#8d93a6"


def art(w, h, base, rows=(), colors=None, shade=True, contrast=0.5):
    """A face of w x h texels: calm cloth in three tones, then a drawing. rows are strings, a letter is a key of colors."""
    tones = ramp(base, contrast=contrast)
    im = Image.new("RGBA", (w, h), tones[2] + (255,))
    d = ImageDraw.Draw(im)
    if shade:
        d.line((0, 0, w, 0), tones[3] + (255,))
        d.line((0, h - 1, w, h - 1), tones[1] + (255,))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c in (colors or {}):
                im.putpixel((x, y), rgb(colors[c])[:3] + (255,))
    return im


class Artist:
    """Skeleton of a player: 32 units tall, front to the north. Right arm (+X) holds the microphone."""

    def __init__(self, name, skin, hair, top, legs, shoes, face, chest=(), chest_colors=None, sleeve=None, back=None, mic=True):
        self.m = m = Model("act_" + name)
        self.name = name
        for key, kind, color in (("skin", "painted", skin), ("hair", "fabric", hair), ("top", "fabric", top), ("sleeve", "fabric", sleeve or top), ("legs", "fabric", legs), ("shoes", "painted", shoes),
                                 ("gold", "metal", GOLD), ("steel", "metal", STEEL), ("ink", "painted", INK), ("cream", "painted", CREAM)):
            m.paint(key, kind, color)
        s = ramp(skin, contrast=0.68)
        colors = {"s": s[1], "S": s[0], "l": s[3], "h": ramp(hair)[1], "H": ramp(hair)[3], "w": "#fff3de", "k": "#302036", "g": GOLD, "c": "#43e0ff", "p": "#ff5fb0", "r": "#a6404e"}
        m.material("face", art(8, 8, skin, face, colors, contrast=0.68))
        m.material("chest", art(8, 12, top, chest, {"s": s[2], "S": s[1], **colors, **(chest_colors or {})}))
        m.material("back", art(8, 12, top, back or (), {**colors, **(chest_colors or {})}))
        self.root = m.bone("root")
        self.hips = self.root.bone("hips", (0, 12, 0))
        self.torso = self.hips.bone("torso", (0, 12, 0))
        self.torso.cube((-4, 12, -2), (4, 24, 2), {"north": "chest", "south": "back", "*": "top"}, uv="tile")
        self.head = self.torso.bone("head", (0, 24, 0))
        self.head.cube((-4, 24, -4), (4, 32, 4), {"north": "face", "up": "hair", "south": "hair", "*": "skin"})
        self.arm, self.hand, self.leg, self.shin = {}, {}, {}, {}
        for side, x in (("r", 1), ("l", -1)):
            a, b = sorted((x * 4, x * 8))
            self.arm[side] = self.torso.bone("arm_" + side, (x * 5.5, 22.5, 0))
            self.arm[side].cube((a + .05, 18, -1.95), (b - .05, 24, 1.95), "sleeve")
            self.hand[side] = self.arm[side].bone("hand_" + side, (x * 6, 18, 0))
            self.hand[side].cube((a + .2, 12, -1.8), (b - .2, 18.4, 1.8), {"down": "skin", "*": "skin" if name in ("wiz_cafealifa", "bad_bunica") else "sleeve"})
            self.hand[side].cube((a + .1, 11.6, -1.9), (b - .1, 14, 1.9), "skin")
            c, e = sorted((0, x * 4))
            self.leg[side] = self.hips.bone("leg_" + side, (x * 2, 12, 0))
            self.leg[side].cube((c + .03, 6, -1.95), (e - .03, 12, 1.95), "legs")
            self.shin[side] = self.leg[side].bone("shin_" + side, (x * 2, 6, 0))
            self.shin[side].cube((c + .15, 1, -1.85), (e - .15, 6.3, 1.85), "legs")
            self.shin[side].cube((c + .02, 0, -3), (e - .02, 2, 2), "shoes")
        if mic:
            self.hand["r"].cube((5.5, 12, -5), (6.5, 13, 0), "ink").cube((5, 11.5, -7), (7, 13.5, -5), "steel")

    # ---------------------------------------------------------------- movement

    def animate(self, dance):
        m, arm, hand, leg, shin = self.m, self.arm, self.hand, self.leg, self.shin
        beats = lambda n, *poses: {round(i * n * 0.5, 3): p for i, p in enumerate(poses)}

        def bounce(a, beats_long, depth=1.2):
            """Knees on every beat: hips drop, thighs and shins fold so the feet stay put."""
            keys, half = {}, 0.25
            for i in range(beats_long * 2 + 1):
                keys[round(i * half, 3)] = i % 2
            angle = 22 * depth
            a.move(self.hips, {t: (0, -depth * d, 0) for t, d in keys.items()})
            for s in "rl":
                a.rotate(leg[s], {t: (angle * d, 0, 0) for t, d in keys.items()})
                a.rotate(shin[s], {t: (-angle * 1.7 * d, 0, 0) for t, d in keys.items()})

        def mouth(a, length, wobble=4):
            """The microphone stays at the mouth, and moves a little, because a hand does."""
            a.rotate(arm["r"], {0: (38, 34, 0), length / 2: (38 + wobble, 34, 0), length: (38, 34, 0)})
            a.rotate(hand["r"], {0: (102, 0, 0), length / 2: (102 - wobble, 0, 0), length: (102, 0, 0)})

        a = m.animation("idle", 4)
        a.rotate(self.torso, beats(2, (0, 0, 0), (2, 0, 0), (0, 0, 0), (2, 0, 0), (0, 0, 0)))
        a.rotate(self.head, beats(2, (0, 0, 0), (0, 14, 0), (3, 14, 0), (0, -12, 0), (0, 0, 0)))
        a.rotate(arm["l"], beats(2, (0, 0, -5), (3, 0, -8), (0, 0, -5), (3, 0, -8), (0, 0, -5)))
        a.rotate(arm["r"], beats(2, (12, 0, 5), (15, 0, 8), (12, 0, 5), (15, 0, 8), (12, 0, 5)))
        a.rotate(hand["r"], {0: (35, 0, 0), 4: (35, 0, 0)})

        a = m.animation("walk", 1)
        for s, k in (("r", 1), ("l", -1)):
            a.rotate(leg[s], {0: (30 * k, 0, 0), .25: (0, 0, 0), .5: (-30 * k, 0, 0), .75: (0, 0, 0), 1: (30 * k, 0, 0)})
            a.rotate(shin[s], {0: (-5, 0, 0), .25: (-5 if k > 0 else -45, 0, 0), .5: (-5, 0, 0), .75: (-45 if k > 0 else -5, 0, 0), 1: (-5, 0, 0)})
            a.rotate(arm[s], {0: (-26 * k, 0, 0), .5: (26 * k, 0, 0), 1: (-26 * k, 0, 0)})
            a.rotate(hand[s], {0: (18, 0, 0), 1: (18, 0, 0)})
        a.move(self.hips, {0: (0, -.6, 0), .25: (0, 0, 0), .5: (0, -.6, 0), .75: (0, 0, 0), 1: (0, -.6, 0)})
        a.rotate(self.torso, {0: (4, 5, 0), .5: (4, -5, 0), 1: (4, 5, 0)})

        a = m.animation("sing", 4)
        bounce(a, 8, 0.8)
        mouth(a, 4)
        a.rotate(self.torso, beats(2, (3, 0, 0), (-4, 14, 2), (3, 0, 0), (-4, -14, -2), (3, 0, 0)))
        a.rotate(self.head, beats(1, (6, 0, 0), (-4, 6, 0), (6, 10, 0), (-4, 6, 0), (6, 0, 0), (-4, -6, 0), (6, -10, 0), (-4, -6, 0), (6, 0, 0)))
        a.rotate(arm["l"], beats(1, (20, 0, -18), (70, 0, -30), (95, 0, -35), (70, 0, -30), (20, 0, -18), (55, 0, -50), (150, 0, -25), (60, 0, -40), (20, 0, -18)))
        a.rotate(hand["l"], beats(2, (30, 0, 0), (15, 0, 0), (30, 0, 0), (5, 0, 0), (30, 0, 0)))

        a = m.animation("hype", 2)
        up, low = {0: 0, .25: 1, .5: 0, .75: 1, 1: 0, 1.25: 1, 1.5: 0, 1.75: 1, 2: 0}, 26
        a.move(self.hips, {t: (0, 4.5 * u - 1 * (1 - u), 0) for t, u in up.items()})
        for s in "rl":
            a.rotate(leg[s], {t: (low * (1 - u) + 4 * u, 0, 0) for t, u in up.items()})
            a.rotate(shin[s], {t: (-low * 1.7 * (1 - u) - 12 * u, 0, 0) for t, u in up.items()})
        mouth(a, 2, 6)
        a.rotate(arm["l"], {t: (150 + 22 * u, 0, -12) for t, u in up.items()})
        a.rotate(hand["l"], {t: (30 - 25 * u, 0, 0) for t, u in up.items()})
        a.rotate(self.head, {t: (8 - 14 * u, 0, 0) for t, u in up.items()})

        a = m.animation("talk", 6)
        mouth(a, 6, 3)
        a.rotate(self.head, {0: (0, 0, 0), 1: (2, 18, 0), 1.5: (-3, 18, 0), 3: (2, -18, 0), 3.5: (-3, -16, 0), 5: (3, 0, 0), 6: (0, 0, 0)})
        a.rotate(self.torso, {0: (0, 0, 0), 1: (0, 10, 0), 3: (0, -10, 0), 5: (3, 0, 0), 6: (0, 0, 0)})
        a.rotate(arm["l"], {0: (10, 0, -10), .7: (60, 0, -45), 1.3: (55, 0, -20), 2.6: (10, 0, -10), 3.2: (95, 0, -30), 4: (90, 0, -55), 5: (30, 0, -10), 6: (10, 0, -10)})
        a.rotate(hand["l"], {0: (20, 0, 0), .7: (50, 0, 0), 2.6: (20, 0, 0), 3.2: (10, 0, 0), 5: (40, 0, 0), 6: (20, 0, 0)})

        a = m.animation("dj", 2)
        bounce(a, 4, 0.7)
        a.rotate(self.torso, {0: (10, 4, 0), 1: (10, -4, 0), 2: (10, 4, 0)})
        a.rotate(self.head, {0: (16, 0, 0), .25: (2, 4, 0), .5: (16, 8, 0), .75: (2, 4, 0), 1: (16, 0, 0), 1.25: (2, -4, 0), 1.5: (16, -8, 0), 1.75: (2, -4, 0), 2: (16, 0, 0)})
        a.rotate(arm["r"], {0: (34, 10, 0), .5: (44, -6, 0), 1: (34, 10, 0), 1.5: (40, 16, 0), 2: (34, 10, 0)})
        a.rotate(hand["r"], {0: (48, 0, 0), .5: (36, 0, 0), 1: (48, 0, 0), 2: (48, 0, 0)})
        a.rotate(arm["l"], {0: (38, -8, 0), 1: (30, 10, 0), 1.25: (36, 0, 0), 2: (38, -8, 0)})
        a.rotate(hand["l"], {0: (40, 0, 0), 1: (52, 0, 0), 2: (40, 0, 0)})

        a = m.animation("wave", 2, "once")
        a.rotate(arm["l"], {0: (0, 0, 0), .35: (160, 0, -25), .7: (160, 0, 5), 1: (160, 0, -25), 1.3: (160, 0, 5), 1.6: (160, 0, -20), 2: (0, 0, 0)})
        a.rotate(hand["l"], {0: (0, 0, 0), .35: (15, 0, 0), 1.6: (15, 0, 0), 2: (0, 0, 0)})

        a = m.animation("bow", 3, "once")
        a.rotate(self.torso, {0: (0, 0, 0), .5: (-6, 0, 0), 1.1: (72, 0, 0), 2: (72, 0, 0), 2.7: (0, 0, 0), 3: (0, 0, 0)})
        a.rotate(self.head, {0: (0, 0, 0), 1.1: (18, 0, 0), 2: (18, 0, 0), 2.7: (0, 0, 0)})
        a.rotate(arm["l"], {0: (0, 0, 0), .5: (70, 0, -80), 1.1: (70, 60, 0), 2: (70, 60, 0), 2.7: (0, 0, 0)})
        a.rotate(hand["l"], {0: (0, 0, 0), 1.1: (70, 0, 0), 2: (70, 0, 0), 2.7: (0, 0, 0)})
        a.rotate(arm["r"], {0: (0, 0, 0), .5: (30, 0, 70), 1.1: (-20, 0, 60), 2: (-20, 0, 60), 2.7: (0, 0, 0)})
        a.move(self.hips, {0: (0, 0, 0), 1.1: (0, 0, 3), 2: (0, 0, 3), 2.7: (0, 0, 0)})

        a = m.animation("photo", 4)
        bounce(a, 8, 0.4)
        a.rotate(arm["l"], beats(2, (165, 0, -28), (160, 0, -10), (165, 0, -28), (160, 0, -10), (165, 0, -28)))
        a.rotate(arm["r"], beats(2, (165, 0, 28), (160, 0, 10), (165, 0, 28), (160, 0, 10), (165, 0, 28)))
        a.rotate(self.head, beats(2, (-8, 0, 6), (-8, 0, -6), (-8, 0, 6), (-8, 0, -6), (-8, 0, 6)))

        a = m.animation("dance", 4)
        dance(self, a, bounce, mouth, beats)
        # Limbs hang from their pivot, torso and head stand on theirs: the same sign would bend them the other way. All poses are
        # written with "positive = forward", so the standing bones are turned around here, once.
        for anim in m.animations.values():
            for bone in ("torso", "head"):
                if "rotation" in anim.tracks.get(bone, {}):
                    keys, how = anim.tracks[bone]["rotation"]
                    anim.tracks[bone]["rotation"] = ({t: (-x, y, z) for t, (x, y, z) in keys.items()}, how)

    def save(self):
        self.m.save(HERE / f"{self.m.name}.bbmodel")
        return self.m


# ---------------------------------------------------------------- signature moves: one per act, four seconds = eight beats

def yoga(s, a, bounce, mouth, beats):
    """Slow tree pose, coffee never spilled."""
    mouth(a, 4, 2)
    a.rotate(s.leg["l"], {0: (0, 0, 0), .8: (62, 48, 0), 3.2: (62, 48, 0), 4: (0, 0, 0)})
    a.rotate(s.shin["l"], {0: (0, 0, 0), .8: (-120, 0, 0), 3.2: (-120, 0, 0), 4: (0, 0, 0)})
    a.rotate(s.arm["l"], {0: (40, 0, -20), 1: (172, 0, -8), 2: (172, 0, 4), 3: (172, 0, -8), 4: (40, 0, -20)})
    a.rotate(s.torso, beats(2, (0, 0, 0), (0, 0, 5), (0, 0, -3), (0, 0, 4), (0, 0, 0)))
    a.rotate(s.hand["l"], {0: (70, 0, 0), 1: (0, 0, 0), 3: (0, 0, 0), 4: (70, 0, 0)})


def lean(s, a, bounce, mouth, beats):
    """Leaning far back over bent knees, cards fanned out, like a piece that won't leave the board."""
    mouth(a, 4, 8)
    bounce(a, 8, 2.2)
    a.rotate(s.torso, beats(1, (-14, 0, 8), (8, 18, 0), (-14, 0, -8), (8, -18, 0), (-14, 0, 8), (8, 18, 0), (-14, 0, -8), (8, -18, 0), (-14, 0, 8)))
    a.rotate(s.arm["l"], beats(1, (110, 0, -40), (60, 0, -70), (110, 0, -40), (60, 0, -20), (110, 0, -40), (60, 0, -70), (110, 0, -40), (60, 0, -20), (110, 0, -40)))
    a.rotate(s.head, beats(1, (14, 0, 0), (-10, 0, 0), (14, 0, 0), (-10, 0, 0), (14, 0, 0), (-10, 0, 0), (14, 0, 0), (-10, 0, 0), (14, 0, 0)))


def flip(s, a, bounce, mouth, beats):
    """Tosses the sausage in the pan on every second beat, and looks up after it."""
    mouth(a, 4, 5)
    bounce(a, 8, 1.2)
    keys_arm, keys_head, keys_food = {}, {}, {}
    for i in range(4):
        t = i * 1.0
        keys_arm.update({t: (48, 0, -14), round(t + .3, 2): (30, 0, -14), round(t + .42, 2): (74, 0, -14), round(t + .8, 2): (48, 0, -14)})
        keys_head.update({t: (8, -12, 0), round(t + .5, 2): (-16, -12, 0), round(t + .85, 2): (8, -12, 0)})
        keys_food.update({t: (0, 0, 0), round(t + .4, 2): (0, 0, 0), round(t + .62, 2): (0, 13, 0), round(t + .9, 2): (0, 0, 0)})
    a.rotate(s.arm["l"], keys_arm | {4: (48, 0, -14)})
    a.rotate(s.hand["l"], {0: (40, 0, 0), 4: (40, 0, 0)})
    a.rotate(s.head, keys_head | {4: (8, -12, 0)})
    a.move("food", keys_food | {4: (0, 0, 0)})


def slow(s, a, bounce, mouth, beats):
    """Sways as if the mattress were still under him."""
    mouth(a, 4, 3)
    a.rotate(s.torso, beats(2, (-6, 0, 10), (-2, 8, 0), (-6, 0, -10), (-2, -8, 0), (-6, 0, 10)))
    a.rotate(s.head, beats(2, (-6, 0, 14), (4, 0, 0), (-6, 0, -14), (4, 0, 0), (-6, 0, 14)))
    a.rotate(s.arm["l"], beats(2, (80, 0, -60), (95, 0, -30), (80, 0, 0), (95, 0, -30), (80, 0, -60)))
    a.move(s.hips, beats(2, (1.5, 0, 0), (0, -.4, 0), (-1.5, 0, 0), (0, -.4, 0), (1.5, 0, 0)))
    a.rotate(s.leg["r"], beats(2, (0, 0, 7), (0, 0, 0), (0, 0, -7), (0, 0, 0), (0, 0, 7)))
    a.rotate(s.leg["l"], beats(2, (0, 0, 7), (0, 0, 0), (0, 0, -7), (0, 0, 0), (0, 0, 7)))


def listen(s, a, bounce, mouth, beats):
    """A hand on the ear cup: do you hear it? Then the answer, with the whole body."""
    bounce(a, 8, 1.3)
    a.rotate(s.arm["l"], {0: (140, 28, 0), 2: (140, 28, 0), 2.25: (160, 0, -40), 3.75: (160, 0, -10), 4: (140, 28, 0)})
    a.rotate(s.hand["l"], {0: (62, 0, 0), 2: (62, 0, 0), 2.25: (10, 0, 0), 3.75: (10, 0, 0), 4: (62, 0, 0)})
    a.rotate(s.arm["r"], beats(1, (45, 0, 10), (55, 0, 40), (45, 0, 10), (55, 0, 40), (150, 0, 30), (165, 0, 5), (150, 0, 30), (165, 0, 5), (45, 0, 10)))
    a.rotate(s.hand["r"], {0: (50, 0, 0), 2: (20, 0, 0), 4: (50, 0, 0)})
    a.rotate(s.head, beats(1, (10, 20, 12), (-2, 20, 12), (10, 20, 12), (-2, 20, 12), (10, 0, 0), (-8, 0, 0), (10, 0, 0), (-8, 0, 0), (10, 20, 12)))


def watch(s, a, bounce, mouth, beats):
    """Looks at the watch, taps the foot, points at the door: any minute now."""
    mouth(a, 4, 3)
    a.rotate(s.arm["l"], {0: (62, 45, 0), 1.75: (62, 45, 0), 2: (85, 0, -70), 2.5: (95, 0, -70), 3: (85, 0, -70), 3.75: (85, 0, -70), 4: (62, 45, 0)})
    a.rotate(s.hand["l"], {0: (80, 0, 0), 1.75: (80, 0, 0), 2: (5, 0, 0), 3.75: (5, 0, 0), 4: (80, 0, 0)})
    a.rotate(s.head, {0: (22, -14, 0), .5: (26, -14, 0), 1: (22, -14, 0), 1.75: (22, -14, 0), 2: (0, -38, 0), 3.75: (0, -38, 0), 4: (22, -14, 0)})
    tap = {round(i * .25, 2): (14 * (i % 2), 0, 0) for i in range(17)}
    a.rotate(s.leg["l"], tap)
    a.rotate(s.shin["l"], {t: (-x * 1.1, 0, 0) for t, (x, _, _) in tap.items()})
    a.rotate(s.torso, beats(1, (4, 0, 0), (-2, 0, 0), (4, 0, 0), (-2, 0, 0), (4, -8, 0), (-2, -8, 0), (4, -8, 0), (-2, -8, 0), (4, 0, 0)))


def rain(s, a, bounce, mouth, beats):
    """Throws change into the crowd, one coin at a time. It is all he has."""
    mouth(a, 4, 5)
    bounce(a, 8, 1.3)
    a.rotate(s.arm["l"], beats(1, (50, 0, -10), (150, 0, -30), (50, 0, -10), (150, 0, -30), (50, 0, -10), (150, 0, -30), (90, 0, -80), (90, 0, -80), (50, 0, -10)))
    a.rotate(s.hand["l"], beats(1, (95, 0, 0), (5, 0, 0), (95, 0, 0), (5, 0, 0), (95, 0, 0), (5, 0, 0), (0, 0, 0), (0, 0, 0), (95, 0, 0)))
    a.rotate(s.torso, beats(1, (2, -12, 0), (-4, 12, 0), (2, -12, 0), (-4, 12, 0), (2, -12, 0), (-4, 12, 0), (-8, 0, 0), (-8, 0, 0), (2, -12, 0)))
    a.rotate(s.head, beats(2, (6, -8, 0), (-2, 8, 0), (6, -8, 0), (-12, 0, 0), (6, -8, 0)))


def stir(s, a, bounce, mouth, beats):
    """Stirs a very large pot with the whole body, then tastes it."""
    bounce(a, 8, 1.1)
    circle = [(52, 18, 0), (62, 0, 0), (52, -20, 0), (40, 0, 0)]
    a.rotate(s.arm["r"], beats(1, *(circle + circle[:2]), (62, 34, 0), (62, 34, 0), circle[0]))
    a.rotate(s.hand["r"], beats(1, *([(28, 0, 0)] * 6), (88, 0, 0), (88, 0, 0), (28, 0, 0)))
    a.rotate(s.arm["l"], beats(1, (30, 0, -40), (20, 0, -55), (30, 0, -40), (20, 0, -55), (30, 0, -40), (20, 0, -55), (150, 0, -30), (165, 0, -10), (30, 0, -40)))
    a.rotate(s.hand["l"], {0: (75, 0, 0), 2.75: (75, 0, 0), 3: (10, 0, 0), 3.75: (10, 0, 0), 4: (75, 0, 0)})
    a.rotate(s.torso, beats(1, (10, 10, 6), (12, 0, 0), (10, -10, -6), (8, 0, 0), (10, 10, 6), (12, 0, 0), (-6, 0, 0), (-6, 0, 0), (10, 10, 6)))


def present(s, a, bounce, mouth, beats):
    """The host: one arm to the crowd, one to the big screen."""
    mouth(a, 4, 5)
    bounce(a, 8, 0.8)
    a.rotate(s.arm["l"], beats(2, (90, 0, -85), (150, 0, -40), (60, 0, -20), (150, 0, -40), (90, 0, -85)))
    a.rotate(s.torso, beats(2, (0, -14, 0), (0, 0, 0), (0, 14, 0), (0, 0, 0), (0, -14, 0)))
    a.rotate(s.head, beats(2, (0, -20, 0), (-8, 0, 0), (0, 14, 0), (-8, 0, 0), (0, -20, 0)))


# ---------------------------------------------------------------- the cast

def wiz():
    s = Artist("wiz_cafealifa", "#b6744f", "#4a2f2a", "#f0dfc2", "#3aa39b", "#b98a55", sleeve="#f0dfc2",
               face=["hhhhhhhh", "hhhhhhhh", "sssssss", "kkkkkkkk", "kckkkckk", "shhhhhhs", "hhrrrrhh", "hhhhhhhh"],
               chest=["..sSSs..", "..sSSs..", "..sSs...", "t..Ss..t", "tt.gg.tt", "t..gg..t", "........", "tt....tt", "t......t", "........", "tttttttt", "bbbbbbbb"], chest_colors={"t": "#3aa39b", "b": "#8a5a35"},
               back=["........", "...bb...", "..bbbb..", ".bbccbb.", ".bcccb..", ".bbccbb.", "..bbbb..", "...bb...", "........", "tttttttt"])
    m = s.m
    m.paint("cup", "painted", CREAM)
    m.paint("coffee", "painted", "#6b4226")
    m.paint("stripe", "painted", "#e0703a")
    m.material("beard", art(8, 3, "#4a2f2a", ["hh.rr.hh"], {"h": "#5d3d34", "r": "#a6404e"}))
    s.head.cube((-4.1, 22.5, -4.7), (4.1, 25.5, -3.6), "hair")                                           # beard
    for x in (-3.7, .3):
        s.head.cube((x, 27.2, -5.2), (x + 3.4, 30, -4.1), "ink")                                          # round shades
    cup = s.head.bone("cup", (0, 32, 0))                                                                  # the third coffee
    cup.cube((-4.6, 31.4, -4.6), (4.6, 39, 4.6), {"up": "coffee", "*": "cup"}).cube((-4.8, 33.5, -4.8), (4.8, 35.5, 4.8), {"up": None, "down": None, "*": "stripe"})
    cup.cube((4.8, 37, -1), (7.8, 38.2, 1), "cup").cube((6.7, 33.4, -1), (7.8, 37, 1), "cup").cube((4.8, 32.4, -1), (7.8, 33.5, 1), "cup")
    s.hand["l"].cube((-7.5, 11.5, -5), (-4.5, 15, -2), {"up": "coffee", "*": "stripe"})
    return s, yoga


def carti():
    board = ["wwkkwwkk", "wwkkwwkk", "kkwwkkww", "kkwwkkww"] * 3
    s = Artist("playboi_carti", "#8a5638", "#f5f1ea", "#2b2438", "#f5f1ea", "#a6404e", sleeve="#2b2438",
               face=["HHHHHHHH", "HHsHHsHH", "ssssssss", "skwsswks", "ssssssss", "ssssssss", "ssrrrrss", "sssrrsss"], chest=board, chest_colors={"w": CREAM, "k": INK}, back=board)
    m = s.m
    m.material("ace", art(3, 4, CREAM, ["r..", ".r.", "rrr", ".r."], {"r": "#a6404e"}, False))
    m.material("spade", art(3, 4, CREAM, ["k..", ".k.", "kkk", ".k."], {"k": INK}, False))
    m.material("cardback", art(3, 4, "#8a3ffc", ["g.g", ".g.", "g.g", ".g."], {"g": GOLD}, False))
    crown = s.head.bone("crown", (0, 32, 0))                                                              # the white king
    crown.cube((-4.5, 31.4, -4.5), (4.5, 34, 4.5), "cream").cube((-3.5, 34, -3.5), (3.5, 37, 3.5), "cream").cube((-4.7, 32.2, -4.7), (4.7, 33.2, 4.7), {"up": None, "down": None, "*": "gold"})
    crown.cube((-1, 37, -1), (1, 42, 1), "gold").cube((-2.5, 39, -1.1), (2.5, 40.6, 1.1), "gold")
    for i, (face, angle) in enumerate((("ace", 32), ("spade", 11), ("ace", -11), ("spade", -32))):
        s.hand["l"].cube((-7.5, 8.2, -3.4 - i * .3), (-4.5, 12.2, -2.4 - i * .3), {"north": face, "south": "cardback", "*": "cream"}, rotation=(0, 0, angle), origin=(-6, 13, -3), uv="tile")
    for x in (-4.9, 3.9):
        s.head.cube((x, 24.6, -2), (x + 1, 31, 4.4), "hair")
    s.torso.cube((-2.5, 18, -2.95), (2.5, 19, -1.9), "gold").cube((-1, 15, -3), (1, 18, -2), "gold")
    return s, lean


def tigaia():
    s = Artist("tigaia", "#e6ac84", "#613825", "#ebdacf", "#364868", "#352332",
               face=["hhhhhhhh", "ssssssss", "ssssssss", "skwsswks", "ssssssss", "shhhhhhs", "hhsrrshh", "ssssssss"],
               chest=[".k....k.", ".k....k.", ".k.yy.k.", "yyyyyyyy", "yyyyyyyy", "yyyrryyy", "yyrrrryy", "yyyrryyy", "yyyyyyyy", "yyyyyyyy", "yYYYYYYy", "yyyyyyyy"], chest_colors={"y": "#e8b22c", "Y": "#c48a1e", "k": "#e8b22c", "r": "#a63343"})
    m = s.m
    m.paint("pan", "metal", "#3d3a4a")
    m.paint("sausage", "painted", "#b2503a")
    m.paint("egg", "painted", "#fff1cb")
    hat = s.head.bone("hat", (0, 32, 0))
    hat.cube((-4.3, 31.2, -4.3), (4.3, 34.2, 4.3), "cream").cube((-5.5, 34.2, -5.5), (5.5, 39, 5.5), "cream")
    s.head.cube((-3.4, 26, -5), (3.4, 27.2, -3.9), "hair")                                                # the moustache goes first
    s.torso.cube((-4.1, 10.2, -2.6), (4.1, 13, -1.6), "gold")
    pan = s.hand["l"].bone("pan", (-6, 12.5, -1))
    pan.cube((-6.5, 12, -7), (-5.5, 13, -1.5), "ink").cube((-9.5, 11.8, -14), (-2.5, 13.6, -7), {"up": "pan", "*": "pan"})
    food = pan.bone("food", (-6, 13.6, -10.5))
    food.cube((-8, 13.7, -11.8), (-4, 14.9, -10.4), "sausage", rotation=(0, 24, 0)).cube((-7.5, 13.65, -9.8), (-5, 14.65, -8), "egg")
    return s, flip


def tolanit():
    moon = ["........", "..mm....", ".mm...m.", ".mm.....", "..mm....", "......m.", "gggggggg", "gggggggg", ".m......", "...mm...", "...m..m.", "........"]
    s = Artist("don_tolanit", "#915239", "#352332", "#4a3a96", "#4a3a96", "#ff8a3d", face=["hhhhhhhh", "pppppppp", "pckppckp", "ssssssss", "skksskks", "ssssssss", "sssrrsss", "shhhhhhs"],
               chest=moon, chest_colors={"m": "#ffcf8a", "g": "#ff8a3d"}, back=["........", "..mm....", ".mm...m.", ".mm.....", "..mm....", "......m.", "gggggggg", "gggggggg"])
    m = s.m
    m.paint("cap", "fabric", "#4a3a96")
    m.paint("pom", "fabric", "#ffcf8a")
    m.paint("pillow", "fabric", CREAM)
    cap = s.head.bone("cap", (0, 32, 0))                                                                  # nightcap
    cap.cube((-4.5, 31, -4.5), (4.5, 33, 4.5), "pom").cube((-4, 33, -4), (4, 36, 4), "cap").cube((-1.5, 34, 0), (6, 37.5, 3.6), "cap", rotation=(0, 0, -24), origin=(0, 35, 2))
    cap.bone("pompom", (6.6, 32.8, 2)).cube((5.4, 30.4, .6), (8.4, 33.4, 3.6), "pom")
    s.torso.cube((-5, 23, 2.2), (5, 31, 5.2), "pillow")                                                   # the pillow travels with him
    for x in (-3.2, .8):
        s.shin["r" if x > 0 else "l"].cube((x, 1.6, -3.4), (x + 2.4, 3, -1.8), "pom")
    return s, slow


def auzi():
    bars = ["........", "....c...", "..c.c...", "..c.c.c.", "c.c.ccc.", "ccccccc.", "c.c.ccc.", "..c.c.c.", "..c.c...", "........", ".pppppp.", ".pppppp."]
    s = Artist("lil_auzi", "#d19164", "#6ff3bf", "#2f8f6a", "#313250", "#f5f1ea", mic=False,
               face=["HHHHHHHH", "HHHHsHHs", "HssssssH", "skwsswks", "ssssssss", "ssssssss", "ssswwsss", "ssssssss"], chest=bars, chest_colors={"c": "#43e0ff", "p": "#216f55"}, back=bars)
    m = s.m
    m.paint("cup", "painted", "#ff5fb0")
    m.paint("glow", "neon", "#43e0ff")
    s.torso.cube((-4.8, 22, -2.4), (4.8, 25.5, 4.4), "top")                                                # hood, down
    phones = s.head.bone("phones", (0, 28, 0))                                                            # headphones for somebody twice the size
    phones.cube((-6.5, 33, -1.5), (6.5, 35, 1.5), "ink")
    for x in (-1, 1):
        a, b = sorted((x * 4.2, x * 7.4))
        phones.cube((a, 24.5, -3.5), (b, 31.5, 3.5), "cup")
        a, b = sorted((x * 7.4, x * 8.4))
        phones.cube((a, 26, -2), (b, 30, 2), "glow", light=15)
        a, b = sorted((x * 5.5, x * 6.6))
        phones.cube((a, 31, -1.4), (b, 34, 1.4), "ink")
    for x, h, z in ((-3, 2.5, -3), (-.5, 3.5, -2), (2, 2.5, -3), (-1.5, 3, 1.8), (1, 2.5, 2)):
        s.head.cube((x - 1, 31.6, z - 1), (x + 1.2, 31.6 + h, z + 1.2), "hair", rotation=(0, 0, -x * 6))
    return s, listen


def imediat():
    s = Artist("asap_imediat", "#673b30", "#2b2438", "#e8622c", "#293052", "#f5f1ea",
               face=["hhhhhhhh", "hhhhhhhh", "ssssssss", "skwsskws", "ssssssss", "ssssssss", "sswwwwss", "shhhhhhs"],
               chest=["yyykkyyy", "...kk...", "YYYkkYYY", "...kk...", "yyykkyyy", "...kk...", "YYYkkYYY", "...kk...", "yyykkyyy", "...kk...", "YYYkkYYY", "...kk..."], chest_colors={"y": "#ff9a5c", "Y": "#b84820", "k": "#293052"},
               back=["yyyyyyyy", "........", "YYYYYYYY", "........", "yyyyyyyy", "........", "YYYYYYYY", "........", "yyyyyyyy", "........", "YYYYYYYY"])
    m = s.m
    dial = art(10, 10, CREAM, ["..gggggg..", ".gwwkwwwg.", "gwwwkwwwwg", "gwwwkwwwwg", "gkwwkwwwkg", "gwwwkkkkwg", "gwwwwwwwwg", "gwwwwwwwwg", ".gwwwkwwg.", "..gggggg.."], {"g": GOLD, "w": CREAM, "k": INK}, False)
    for x, y in ((0, 0), (1, 0), (0, 1), (9, 0), (8, 0), (9, 1), (0, 9), (1, 9), (0, 8), (9, 9), (8, 9), (9, 8)):
        dial.putpixel((x, y), (0, 0, 0, 0))
    m.material("dial", dial)
    m.paint("cap", "fabric", "#293052")
    s.torso.cube((-5, 13.5, -3.6), (5, 23.5, -2.6), {"north": "dial", "south": "dial", "*": None}).cube((-3.5, 15, -3.4), (3.5, 22, -2.1), {"north": None, "*": "gold"})    # the station clock
    s.torso.cube((-4.7, 12.5, -2.3), (4.7, 21, 2.6), {"north": None, "*": "top"})                          # puffer
    s.head.cube((-4.4, 30, -4.4), (4.4, 33.5, 4.4), "cap").cube((-3.5, 30, 4.2), (3.5, 31.2, 7.5), "cap")   # cap, the wrong way round
    for side, x in (("l", -6), ("r", 6)):
        for y in ((14.25, 15.75) if side == "l" else (14.25,)):
            s.hand[side].cube((x - 2.3, y, -2.4), (x + 2.3, y + 1, 2.4), "gold")
    return s, watch


def bani():
    stripe = [".P..P..P"] * 12
    chest = ["P.wwwwP.", "P.wkkwP.", "P..wwgP.", "Pg.ww.gP", "P.g..gP.", "P..gg..P", "P.GGGG.P", "PGgkkgGP", "PGkggkGP", "PGgkkgGP", "P.GGGG.P", "P..P...P"]
    s = Artist("50_de_bani", "#915239", "#352332", "#5c2a86", "#5c2a86", "#f5b014", face=["ssssssss", "ssssssss", "ssssssss", "gggggggg", "gkkggkkg", "ssssssss", "ssggggss", "shhhhhhs"],
               chest=chest, chest_colors={"P": "#7a43a8", "w": CREAM, "G": "#c97f12", "g": GOLD, "k": "#6b3a10"}, back=stripe)
    m = s.m
    coin = art(8, 8, GOLD, [".oooooo.", "oyyyyyyo", "oykkykkyo"[:8], "oykyykyo", "oykkykyo", "oyykykyo", "oykkykko", ".oooooo."], {"o": "#a86410", "y": "#ffd45c", "k": "#7a4410"}, False)
    for x, y in ((0, 0), (7, 0), (0, 7), (7, 7)):
        coin.putpixel((x, y), (0, 0, 0, 0))
    m.material("coin", coin)
    m.paint("felt", "fabric", "#5c2a86")
    s.head.cube((-4.3, 27, -4.7), (4.3, 29, -3.7), {"north": None, "*": "gold"})
    hat = s.head.bone("hat", (0, 32, 0))                                                                  # a stack of change for a top hat
    hat.cube((-6.5, 31.4, -6.5), (6.5, 32.6, 6.5), "felt").cube((-4.3, 32.6, -4.3), (4.3, 36.6, 4.3), "felt").cube((-4.5, 32.6, -4.5), (4.5, 34, 4.5), {"up": None, "down": None, "*": "gold"})
    for i, (x, z) in enumerate(((0, 0), (.6, -.4), (-.4, .4))):
        hat.cube((-3.2 + x, 36.6 + i * 1.2, -3.2 + z), (3.2 + x, 37.7 + i * 1.2, 3.2 + z), "gold")
    s.torso.cube((-4, 13, -3.9), (4, 21, -2.9), {"north": "coin", "south": "coin", "*": None}).cube((-3, 14, -3.7), (3, 20, -2.1), {"north": None, "*": "gold"})
    s.torso.cube((-3.4, 21, -2.7), (-2.2, 24.2, -1.7), "gold").cube((2.2, 21, -2.7), (3.4, 24.2, -1.7), "gold")
    s.hand["l"].cube((-7, 11, -3.4), (-5, 13, -1.4), "gold")
    return s, rain


def bunica():
    flowers = ["........", ".p....y.", "ppp..yyy", ".p....y.", "........", "...y...p", "..yyy.pp", "...y...p"]
    s = Artist("bad_bunica", "#f4cbad", "#908897", "#c2417c", "#613825", "#352332", sleeve="#c2417c", mic=False,
               face=["HHHHHHHH", "ssssssss", "gggssggg", "gkgssgkg", "gggssggg", "sssssss", "ssrrrrss", "ssssssss"],
               chest=["..wwww..", "...ww...", "...ww...", "..kwwk..", "...ww...", "..kwwk..", "yyyyyyyy", "yyyyyyyy", "ywwwwwwy", "ywrrrrwy", "ywwwwwwy", "yyyyyyyy"], chest_colors={"w": CREAM, "y": "#7fb04a", "k": GOLD, "r": "#c2417c"})
    m = s.m
    m.material("scarf", art(8, 8, "#3d2a6e", flowers, {"p": "#ff5fb0", "y": "#ffcf5a"}))
    m.material("skirt", art(8, 8, "#2f4f8a", flowers, {"p": "#ff8a3d", "y": "#f5f1ea"}))
    s.head.cube((-4.6, 30, -4.6), (4.6, 33.2, 4.8), "scarf").cube((-4.7, 23.6, -2.5), (-3.7, 31, 4.9), "scarf").cube((3.7, 23.6, -2.5), (4.7, 31, 4.9), "scarf").cube((-3.7, 23.6, 3.9), (3.7, 30, 4.9), "scarf")
    s.head.cube((-1.5, 22.4, -4.5), (1.5, 24.2, -2.5), "scarf")                                            # the knot
    s.hips.cube((-5, 4.5, -3.2), (5, 12.5, 3.2), "skirt")
    s.torso.cube((-4.4, 12.2, -2.6), (-1.5, 22, 2.5), {"north": None, "*": "top"}).cube((1.5, 12.2, -2.6), (4.4, 22, 2.5), {"north": None, "*": "top"})
    ladle = s.hand["r"].bone("ladle", (6, 12.5, 0))                                                       # the microphone of the house
    ladle.cube((5.5, 12, -9), (6.5, 13, 2), "steel").cube((4, 11, -13), (8, 13.5, -9), "steel")
    for x in (-5.2, 4.2):
        s.head.cube((x, 24, -1.5), (x + 1, 26, -.5), "gold")
    return s, stir


def gazda():
    s = Artist("gazda", "#e6ac84", "#f5b014", "#e03ac8", "#2b2438", "#f5f1ea", sleeve="#e03ac8",
               face=["HHHHHHHH", "HHHsssHH", "ssssssss", "skwsswks", "ssssssss", "ssssssss", "ssrwwrss", "sssrrsss"],
               chest=["L.wkkw.L", "L.kkkk.L", "Lw.kk.wL", "L.wwww.L", ".L.ww.L.", ".L.kw.L.", "..LwwL..", "...kw...", "y..LL..y", "...L....", "...L..y.", "y..L...."], chest_colors={"w": CREAM, "k": INK, "L": "#8a3ffc", "y": "#ffd45c"},
               back=["..y.....", "......y.", ".y......", "....y...", ".......y", "..y.....", ".....y..", "y.......", "...y...y", "........", "..y...y."])
    s.head.cube((-4.2, 31.4, -4.8), (4.2, 35, 3.8), "hair").cube((-3.4, 34, -6), (3, 37.4, 0), "hair", rotation=(14, 0, 0))
    return s, present


def deck():
    """The travelling stage of the small venues: five blocks wide, half a block high, with a lit edge."""
    m = Model("act_deck")
    m.paint("planks", "planks", "#6b4a7a")
    m.paint("frame", "metal", "#3d3a4a")
    m.paint("pink", "neon", "#ff5fb0")
    m.paint("cyan", "neon", "#43e0ff")
    m.paint("front", "painted", "#2a1548")
    b = m.bone("deck")
    b.cube((-40, 1, -24), (40, 8, 24), {"up": "planks", "down": "frame", "*": "front"})
    b.cube((-41, 0, -25), (41, 1, 25), "frame").cube((-41, 6, -25), (41, 8.2, -24), "pink", light=15)
    for x in (-41, 40):
        b.cube((x, 6, -24), (x + 1, 8.2, 24), "cyan", light=15)
    for x in range(-32, 33, 16):
        b.cube((x - 5, 2, -24.6), (x + 5, 5, -23.6), {"north": "cyan" if x % 32 else "pink", "*": "frame"}, light=15)
    for x in (-36, 36):                                  # two steps on each side of the front
        b.cube((x - 6, 0, -31), (x + 6, 4, -25), "frame")
    m.save(HERE / "act_deck.bbmodel")
    m.render(HERE / "preview" / "deck.png", yaw=25, pitch=20, size=500)
    return len(m.lint(0))


CAST = {"wiz": wiz, "carti": carti, "tigaia": tigaia, "tolanit": tolanit, "auzi": auzi, "imediat": imediat, "bani": bani, "bunica": bunica, "gazda": gazda}


def main():
    preview = HERE / "preview"
    preview.mkdir(exist_ok=True)
    rows, problems = [], deck()
    for build in CAST.values():
        artist, dance = build()
        artist.animate(dance)
        m = artist.save()
        problems += len(m.lint(0))
        shots, camera = [], None
        for anim, t, yaw in (("idle", 0, 25), ("sing", 1, 25), ("dance", 1, 25), ("hype", .25, 25), ("bow", 1.5, 60), ("idle", 0, 205)):
            path = preview / "_tmp.png"
            camera = m.render(path, yaw=yaw, pitch=12, size=420, anim=anim, time=t, player=False, camera=(8.2, 0, 21))
            shots.append(Image.open(path).convert("RGB"))
            path.unlink()
        row = Image.new("RGB", (420 * len(shots), 420))
        for i, shot in enumerate(shots):
            row.paste(shot, (i * 420, 0))
        rows.append(row)
        print(f"{m.name}: {m.cube_count()} cubes, {len(m.bones)} bones")
    sheet = Image.new("RGB", (rows[0].width, 420 * len(rows)))
    for i, row in enumerate(rows):
        sheet.paste(row, (0, i * 420))
    sheet.resize((sheet.width // 2, sheet.height // 2), Image.LANCZOS).save(preview / "cast.png", optimize=True)
    print("rules broken:", problems)


if __name__ == "__main__":
    main()
