#!/usr/bin/env python3
"""Compose the songs of the NEBUNIRU programme: one original loop per act. Every sound is computed, every melody written here.

Usage: python3 tools/make_act_tracks.py [--only id,id] [--wav dir] [--stats]       needs numpy and ffmpeg with libvorbis
On the Mac there is neither: run it on the host, tools/rt sh 'python3 tools/make_act_tracks.py' brings the files back.

Writes resourcepack/assets/nibiru/sounds/music/act_<id>.ogg, their entries in sounds.json, and the tracks of
plugins/nibiru-events/plugin/src/main/resources/programme/tracks.yml. SONGS is the one source of tempo and sections, so the
shows (beat: "drop 1.1") and the music can't disagree. Same input, same bytes.
"""
import argparse
import json
import pathlib
import subprocess
import sys
import zlib

import numpy as np

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent / "music"))
import synth as s  # noqa: E402
from synth import Song, fade, hz, master, noise, reverb, shape, sweep, time  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOUNDS = ROOT / "resourcepack/assets/nibiru/sounds.json"
OGG = ROOT / "resourcepack/assets/nibiru/sounds/music"
TRACKS = ROOT / "plugins/nibiru-events/plugin/src/main/resources/programme/tracks.yml"


def cycle(values, bar, first=1):
    return values[(bar - first) % len(values)]


def tune(song, bus, bars, phrase, voice, gain, up=0):
    """phrase: bars of (step, length in steps, note). voice(note, seconds) makes the sound."""
    for k, bar in enumerate(bars):
        for step, length, note in phrase[k % len(phrase)]:
            song.add(bus, bar, step, voice(note + up, length * song.step), gain)


def words(song, bus, bars, phrase, gain, octave=False):
    """phrase: bars of (step, length, note, syllable). A syllable is an optional consonant and a vowel: 'ca', 'e'."""
    for k, bar in enumerate(bars):
        for step, length, note, syllable in phrase[k % len(phrase)]:
            song.add(bus, bar, step, s.sing(note, length * song.step * 0.95, syllable[-1], syllable[:-1], slide=-1.5, octave=octave), gain)


# ---------------------------------------------------------------- the acts

def wiz(song):
    """Wiz Cafealifa: lo-fi on the beach. Dusty drums, electric piano, waves, a nylon guitar and the spoon in the third coffee."""
    chords = [(41, 57, 60, 64, 67), (40, 55, 59, 62, 66), (38, 53, 57, 60, 64), (43, 53, 57, 59, 64)]
    k, sn, h = shape(s.kick(48, 110, 11, 1.4, 0.1), None, 2200, 2), shape(s.snare(170, 20), 200, 5200, 2), shape(s.hat(0.03, 5500), None, 9000, 2)
    everything = range(1, song.bars + 1)
    drums = [b for b in everything if b not in song.span("intro") and b not in song.span("break")]
    song.steps("kick", drums, "9......6..8.....", k, 0.9)
    song.steps("drums", drums, "....8.......8..2", sn, 0.6)
    song.steps("drums", drums, "5.3.5.3.5.3.5.34", h, 0.35)
    for bar in everything:
        chord = cycle(chords, bar)
        for i, note in enumerate(chord[1:]):
            song.add("keys", bar, 0.15 * i, s.rhodes(note, song.bar * 0.9), 0.30)
            song.add("keys", bar, 10, s.rhodes(note, song.bar * 0.35), 0.16)
        if bar in drums:
            for step, length in ((0, 6), (7, 3), (10, 5)):
                song.add("bass", bar, step, s.bass(chord[0], length * song.step, 500), 0.5)
    guitar = [[(2, 3, 72), (5, 3, 69), (8, 4, 67), (13, 3, 69)], [(2, 3, 71), (5, 3, 67), (8, 6, 66)],
              [(2, 3, 69), (5, 3, 72), (8, 3, 76), (11, 5, 74)], [(0, 4, 71), (6, 2, 69), (8, 8, 67)]]
    tune(song, "guitar", [b for n in ("verse", "break", "out") for b in song.span(n)], guitar, lambda n, t: s.string(n, 1.6, 0.8), 0.42)
    hook = [[(0, 5, 69, "ma"), (6, 2, 69, "i"), (8, 6, 72, "u")], [(0, 4, 71, "na"), (4, 4, 67, "ca"), (8, 8, 66, "fe")],
            [(0, 5, 69, "ma"), (6, 2, 69, "i"), (8, 6, 76, "u")], [(0, 4, 74, "na"), (4, 4, 71, "ca"), (8, 8, 69, "fe")]]
    words(song, "voice", song.span("hook"), hook, 0.5)
    words(song, "voice", song.span("hook2"), hook, 0.5, True)
    for n in ("hook", "hook2"):
        tune(song, "guitar", song.span(n), [[(i, 2, note) for i, note in zip((2, 6, 10, 14), chord[1:])] for chord in chords], lambda n, t: s.string(n + 12, 0.9, 0.6), 0.2)
    spoon = s.metal(98, 0.35, (1, 2.4, 4.1), 14)
    for bar in everything:
        if bar % 4 == 0:
            for step in (12, 13.4, 14.8):
                song.add("drums", bar, step, spoon, 0.16)
        if bar % 8 == 5:
            song.add("fx", bar, 0, fade(s.hiss(song.beat * 2) * np.linspace(1, 0.1, int(song.beat * 2 * s.SR)), 0.1, 0.4), 0.10)
    t = np.arange(song.n) / song.n
    waves = shape(noise(song.n / s.SR + 0.01)[:song.n], 250, 2600, 1, True) * (0.5 - 0.5 * np.cos(2 * np.pi * 7 * t)) ** 2
    crackle = shape((s.RNG.random(song.n) > 0.99985) * s.RNG.standard_normal(song.n), 900, 7000, 2, True)
    b = song.bus
    keys = shape(b("keys"), 120, 3600, 2, True)
    music = keys + 0.35 * reverb(keys, 1.8) + b("guitar") + 0.5 * reverb(b("guitar"), 2.2) + 0.9 * b("voice") + 0.6 * reverb(b("voice"), 2.0) + 0.3 * song.echo(b("voice"), 0.75, 0.4)
    mix = 0.95 * b("kick") + b("drums") + song.ducked("kick", 0.35) * (0.8 * b("bass") + 0.8 * music) + b("fx") + 0.10 * waves + 1.6 * crackle
    return master(shape(mix, None, 11000, 1, True), air=0.1, drive=0.9)


def carti(song):
    """Playboi Cartoane: rage over a chess board. A hard synth loop, rolling hats, wooden pieces and a shuffled deck."""
    roots = [30, 30, 33, 28]
    k, c, h, ho, w = s.kick(50, 190, 9, 3, 0.4), s.clap(), s.hat(0.028), s.hat(0.12, 6500), s.wood(79)
    main = [b for n in ("verse", "drop", "drop2") for b in song.span(n)]
    for bar in main:
        song.steps("kick", [bar], "9.....9...9....." if bar % 2 else "9..9......9..9..", k)
        song.steps("drums", [bar], "........9.......", c, 0.7)
        song.steps("drums", [bar], ("7.5.7.5.7.5.7555", "7.5.7.557.5.7.5."  )[bar % 2], h, 0.38)
        if bar % 4 == 3:
            for i in range(12):
                song.add("drums", bar, 12 + i / 3, h, 0.16 + 0.02 * i)
        root = cycle(roots, (bar + 1) // 2)
        for step, length, to in (((0, 6, None), (6, 4, None), (10, 6, 5)) if bar % 2 else ((0, 3, None), (3, 7, None), (10, 3, None), (13, 3, 12))):
            song.add("bass", bar, step, s.sub(root + 12, length * song.step, None if to is None else root + 12 + to, 4.5, 0.6), 0.85)
    riff = [[(0, 2, 78), (2, 2, 73), (4, 2, 76), (6, 2, 78), (8, 2, 81), (10, 2, 78), (12, 2, 76), (14, 2, 73)],
            [(0, 2, 78), (2, 2, 73), (4, 2, 76), (6, 2, 78), (8, 2, 83), (10, 2, 81), (12, 2, 78), (14, 2, 76)],
            [(0, 2, 76), (2, 2, 73), (4, 2, 81), (6, 2, 76), (8, 2, 73), (10, 2, 81), (12, 2, 80), (14, 2, 76)],
            [(0, 2, 75), (2, 2, 71), (4, 2, 80), (6, 2, 75), (8, 2, 71), (10, 4, 80), (14, 2, 78)]]
    double = [bar for bar in riff for _ in (0, 1)]
    rage = lambda n, t: fade(np.tanh(1.8 * (s.supersaw(n, t * 1.1, 5, 0.2) + 0.5 * s.square(hz(n - 12), t * 1.1))), 0.002, 0.03)
    everything = range(1, song.bars + 1)
    tune(song, "lead", everything, double, rage, 0.30)
    for n in ("drop", "drop2"):
        tune(song, "lead", song.span(n), [[(0, 12, a), (12, 4, b)] for a, b in ((66, 69), (66, 64), (69, 73), (68, 64))], lambda n, t: s.supersaw(n + 12, t, 7, 0.25), 0.18)
    shout = [[(0, 2, 66, "ca"), (2, 2, 66, "ti"), (8, 3, 69, "e")], [], [(0, 2, 66, "ca"), (2, 2, 66, "ti"), (12, 3, 61, "u")], []]
    words(song, "voice", [b for n in ("drop", "drop2") for b in song.span(n)], shout, 0.75, True)
    flow = [[(i, 2, n, v) for i, n, v in ((0, 61, "sa"), (2, 61, "a"), (4, 64, "te"), (7, 61, "pe"), (10, 61, "ta"), (12, 59, "ba"), (14, 61, "la"))],
            [(i, 2, n, v) for i, n, v in ((0, 61, "ca"), (3, 64, "ti"), (6, 66, "le"), (8, 64, "no"), (11, 61, "i"))]]
    words(song, "voice", song.span("verse"), flow, 0.5)
    for bar in everything:                              # pieces on the board, and a deck shuffled before every section
        if bar % 2 == 0:
            for step in (4, 5.5, 14):
                song.add("drums", bar, step, w, 0.5)
        if bar + 1 in song.sections.values() or bar == song.bars:
            for i in range(28):
                song.add("fx", bar, i * 0.5, s.hat(0.012, 4000), 0.12 + 0.012 * i)
    for n in ("drop", "drop2", "verse"):
        song.add("fx", song.sections[n], 0, s.crash(), 0.35)
        song.add("fx", song.sections[n], 0, s.boom(), 0.7)
    b = song.bus
    cut = song.curve([(1, 0.0), (song.sections["verse"], 0.5), (song.sections["drop"] - 0.01, 0.6), (song.sections["drop"], 1), (song.sections["break"] - 0.01, 1), (song.sections["break"], 0.1),
                      (song.sections["drop2"] - 0.01, 0.8), (song.sections["drop2"], 1), (song.bars + 1, 1)])
    dark, bright = shape(b("lead"), 200, 900, 2, True), shape(b("lead"), 200, 9000, 2, True)
    lead = dark * (1 - cut) + bright * cut
    music = lead + 0.35 * reverb(lead, 1.2) + 0.9 * b("voice") + 0.4 * song.echo(b("voice"), 0.5, 0.45)
    return master(0.9 * b("kick") + b("drums") + song.ducked("kick", 0.5) * (0.9 * b("bass") + 0.9 * music) + b("fx"), drive=1.6)


def tigaia(song):
    """Tigaia: boom-bap straight off the stove. The ride is a frying pan, the noise under the beat is a sausage."""
    chords = [(38, 62, 65, 69), (38, 62, 65, 70), (34, 58, 62, 65), (33, 57, 61, 64)]
    k, sn, h, pan, lid = s.kick(52, 130, 12, 2.4, 0.2), s.snare(205, 22), s.hat(0.04, 6500), s.metal(86, 0.5, (1, 2.32, 4.25, 6.6), 9), s.metal(67, 0.9, (1, 1.59, 2.14, 2.65), 5)
    everything = range(1, song.bars + 1)
    main = [b for b in everything if b not in song.span("intro") and b not in song.span("break")]
    song.steps("kick", main, "9.5....79.......", k)
    song.steps("drums", main, "....9..2.2..9...", sn, 0.8)
    song.steps("drums", main, "6.4.6.4.6.4.6.4.", h, 0.3)
    song.steps("drums", everything, "..7...4...7.....", pan, 0.22)
    song.steps("drums", [b for b in everything if b % 4 == 0], "............8.89", lid, 0.30)
    for bar in everything:
        chord = cycle(chords, bar)
        for step, length in ((0, 4), (6, 2), (8, 5), (14, 2)):
            for note in chord[1:]:
                song.add("keys", bar, step, s.piano(note, length * song.step * 1.2), 0.16)
        if bar in main:
            for step, length, d in ((0, 3, 0), (3, 2, 0), (6, 2, 7), (8, 3, 0), (11, 3, 12), (14, 2, 10)):
                song.add("bass", bar, step, s.bass(chord[0] + d, length * song.step, 700), 0.62)
    horn = [[(0, 2, 74), (3, 1, 74), (6, 4, 77)], [(0, 2, 74), (3, 1, 74), (6, 2, 70), (10, 4, 69)], [(0, 2, 70), (3, 1, 70), (6, 4, 74)], [(0, 2, 69), (3, 1, 69), (6, 2, 73), (10, 5, 76)]]
    for n in ("hook", "hook2"):
        tune(song, "brass", song.span(n), horn, s.brass, 0.34)
        tune(song, "brass", song.span(n), horn, s.brass, 0.24, -12)
        words(song, "voice", song.span(n), [[(0, 2, 62, "ti"), (2, 2, 65, "ga"), (4, 2, 62, "i"), (6, 4, 62, "a")], [(8, 2, 62, "mu"), (10, 2, 60, "sta"), (12, 4, 57, "e")]], 0.7, True)
    rap = [[(i, 1.8, n, v) for i, n, v in ((0, 50, "pu"), (2, 50, "ne"), (3, 50, "ca"), (5, 53, "ta"), (6, 50, "ti"), (8, 50, "ga"), (10, 48, "i"), (11, 50, "a"), (14, 53, "pe"))],
           [(i, 1.8, n, v) for i, n, v in ((0, 53, "fo"), (2, 50, "cu"), (4, 50, "ce"), (6, 50, "sta"), (7, 48, "re"), (10, 45, "ca"), (12, 50, "lu"))]]
    for n in ("verse", "break"):
        words(song, "voice", song.span(n), rap, 0.62)
    sizzle = shape(noise(song.n / s.SR + 0.01)[:song.n], 3200, 9500, 2, True) * (0.6 + 0.4 * np.abs(shape(noise(song.n / s.SR + 0.01)[:song.n], None, 9, 1, True)) * 40)
    b = song.bus
    sizzle *= song.curve([(1, 1), (song.sections["verse"], 0.25), (song.sections["break"] - 0.01, 0.25), (song.sections["break"], 0.9), (song.sections["hook2"], 0.25), (song.bars, 0.3), (song.bars + 1, 1)])
    keys = shape(b("keys"), 180, 4200, 2, True)
    music = keys + 0.2 * reverb(keys, 1.0) + b("brass") + 0.25 * reverb(b("brass"), 1.1) + b("voice") + 0.2 * reverb(b("voice"), 0.8)
    return master(b("kick") + b("drums") + 0.2 * reverb(b("drums"), 0.6) + song.ducked("kick", 0.3) * (0.8 * b("bass") + 0.85 * music) + 0.05 * sizzle, drive=1.3)


def tolanit(song):
    """Don Tolanit: sung lying down. Slow, wide, half asleep: sliding voice, swimming guitars, a snare that takes its time."""
    chords = [(33, 57, 60, 64, 71), (29, 57, 60, 65, 69), (36, 55, 60, 64, 71), (31, 55, 59, 62, 69)]
    k, sn, h = s.kick(42, 120, 8, 1.6, 0.1), s.snare(160, 13, 0.4), s.hat(0.05, 6000)
    everything = range(1, song.bars + 1)
    main = [b for n in ("verse", "hook", "hook2") for b in song.span(n)]
    song.steps("kick", main, "9.........6.....", k, 0.9)
    song.steps("drums", main, "........9.......", sn, 0.8)
    song.steps("drums", main, "4.2.4.2.4.2.4222", h, 0.35)
    for bar in everything:
        chord = cycle(chords, bar)
        for note in chord[1:]:
            song.add("pads", bar, 0, fade(s.supersaw(note, song.bar * 1.25, 5, 0.22), 0.5, 0.8), 0.13)
        for i, step in enumerate((0, 3, 6, 9, 12, 14)):
            song.add("guitar", bar, step, s.string(chord[1 + (0, 2, 3, 1, 3, 2)[i]] + 12, 1.8, 0.3), 0.26)
        if bar in main:
            song.add("bass", bar, 0, s.sub(chord[0], song.step * 9, None, 1.6, 0.7), 0.75)
            song.add("bass", bar, 10, s.sub(chord[0], song.step * 6, chord[0] + (5 if bar % 2 else -2), 1.6, 0.7), 0.6)
    lazy = [[(0, 5, 64, "la"), (6, 2, 62, "so"), (8, 7, 60, "a")], [(0, 4, 60, "re"), (5, 3, 62, "ma"), (8, 8, 65, "i")],
            [(0, 5, 64, "sta"), (6, 2, 67, "u"), (8, 7, 64, "o")], [(0, 3, 62, "ra"), (4, 12, 59, "a")]]
    words(song, "voice", song.span("verse"), lazy, 0.55)
    high = [[(0, 7, 72, "so"), (8, 4, 71, "a"), (12, 4, 69, "re")], [(0, 10, 69, "le"), (12, 4, 65, "e")], [(0, 7, 72, "so"), (8, 4, 76, "a"), (12, 4, 74, "re")], [(0, 14, 71, "le")]]
    for n in ("hook", "hook2"):
        words(song, "voice", song.span(n), high, 0.45, True)
        words(song, "voice", song.span(n), [[(a, l, n - 12, v) for a, l, n, v in bar] for bar in high], 0.3)
    tune(song, "lead", song.span("hook2"), [[(a, l, n) for a, l, n, _ in bar] for bar in high], lambda n, t: fade(s.square(hz(n + 12) * (1 + 0.006 * np.sin(2 * np.pi * 5 * time(t))), t, 0.3), 0.06, 0.1), 0.10)
    b = song.bus
    t = np.arange(song.n) / song.n
    swim = 0.5 + 0.5 * np.sin(2 * np.pi * song.bars / 2 * t)          # the slow phaser of the guitars
    guitar = shape(b("guitar"), 150, 1400, 2, True) * (1 - swim) + shape(b("guitar"), 500, 5000, 2, True) * swim
    pads = shape(b("pads"), 160, 2600, 2, True)
    music = pads + 0.5 * reverb(pads, 3.5) + guitar + 0.7 * reverb(guitar, 3.2) + b("voice") + 0.6 * reverb(b("voice"), 3.0) + 0.45 * song.echo(b("voice"), 0.75, 0.5) + b("lead") + 0.6 * reverb(b("lead"), 3)
    return master(0.9 * b("kick") + b("drums") + 0.55 * reverb(b("drums"), 2.6) + song.ducked("kick", 0.3, 0.2) * (0.85 * b("bass") + 0.8 * music), air=0.2, drive=1.0)


def auzi(song):
    """Lil Auzi?: minimal house for headphones. Twice in the song somebody takes them off you."""
    k, c, ho, sh, r = s.kick(47, 140, 8.5, 2), s.clap(), s.hat(0.10, 7000), s.shaker(), s.rim()
    everything = range(1, song.bars + 1)
    song.steps("kick", everything, "9...9...9...9...", k)
    song.steps("drums", [b for b in everything if b > 4], "..8...8...8...8.", ho, 0.36)
    song.steps("drums", [b for b in everything if b > 8], "....8.......8...", c, 0.4)
    song.steps("drums", everything, "5354535453545354", sh, 0.4)
    song.steps("drums", everything, "...7..7....7..5.", r, 0.25)
    line = [[(2, 1.6, 33), (5, 1.2, 33), (7, 2, 36), (10, 1.6, 33), (13, 1.2, 31), (14, 1.6, 33)], [(2, 1.6, 33), (5, 1.2, 33), (7, 2, 40), (10, 1.6, 38), (13, 1.2, 36), (14, 1.6, 31)]]
    tune(song, "bass", [b for b in everything if b > 4], line, lambda n, t: s.bass(n + 12, t, 1100), 0.75)
    stab = [(57, 60, 64, 67), (57, 60, 65, 69)]
    for bar in everything:
        if bar > 8:
            for step in (3, 11) if bar % 2 else (3, 6, 14):
                for note in stab[(bar // 4) % 2]:
                    song.add("stab", bar, step, fade(s.supersaw(note, 0.22, 3, 0.1) * np.exp(-time(0.22) * 12), 0.002, 0.03), 0.22)
    # The hook asks a question and the next bar answers with nothing.
    question = [[(0, 1, 81), (3, 1, 81), (6, 1, 84), (8, 1, 88)], [], [(0, 1, 81), (3, 1, 81), (6, 1, 79), (8, 1, 76)], []]
    for n in ("groove", "drop", "drop2"):
        tune(song, "bleep", song.span(n), question, lambda n, t: fade(s.sine(hz(n), 0.16) * np.exp(-time(0.16) * 16), 0.001, 0.02), 0.4)
        words(song, "voice", song.span(n), [[], [(8, 2, 57, "a"), (10, 4, 64, "zi")], [], [(8, 2, 57, "a"), (10, 4, 60, "zi")]] if n == "groove" else [[], [(8, 2, 57, "a"), (10, 4, 64, "u"), (14, 2, 69, "zi")], [], [(8, 2, 57, "nu"), (12, 3, 52, "a")]], 0.7)
    for n in ("drop", "drop2"):
        song.add("fx", song.sections[n], 0, s.crash(), 0.3)
    b = song.bus
    music = b("stab") + 0.5 * song.echo(b("stab"), 0.75, 0.45) + b("bleep") + 0.6 * song.echo(b("bleep"), 0.75, 0.5) + 0.3 * reverb(b("bleep"), 1.8) + 0.9 * b("voice") + 0.4 * song.echo(b("voice"), 0.5, 0.5)
    mix = 0.95 * b("kick") + b("drums") + song.ducked("kick", 0.6) * (0.7 * b("bass") + 0.85 * music) + b("fx")
    # Headphones off: a thin, distant rest of the song for the last two bars before each drop.
    off = np.zeros(song.n)
    for n in ("drop", "drop2"):
        off[song.at(song.sections[n] - 2):song.at(song.sections[n])] = 1
    off = np.clip(shape(off, None, 12, 1, True), 0, 1)
    thin = 0.35 * shape(mix, 1800, 6000, 2, True)
    return master(mix * (1 - off) + thin * off, drive=1.2)


def imediat(song):
    """A$AP Imediat: drill on a waiting-room clock. The tune keeps looking at its watch; the doorbell is always somebody else."""
    k, sn, h, r = s.kick(50, 160, 10, 2.6, 0.3), s.snare(200, 24), s.hat(0.03), s.rim()
    everything = range(1, song.bars + 1)
    main = [b for n in ("verse", "drop", "drop2") for b in song.span(n)]
    for bar in everything:
        for i in range(8):
            song.add("clock", bar, i * 2, s.tick(i % 2 == 0), 0.55 if i % 2 == 0 else 0.35)
    for bar in main:
        song.steps("kick", [bar], ("9..9......7.....", "9.....8...9..8..")[bar % 2], k)
        song.steps("drums", [bar], ("......9.......9.", "......9......9..")[bar % 2], sn, 0.7)
        song.steps("drums", [bar], "7..7..7..7..7.7.", h, 0.4)
        if bar % 2 == 0:
            for i in range(3):
                song.add("drums", bar, 12 + i * 4 / 3, h, 0.25)
        root = cycle([31, 31, 27, 26], (bar + 1) // 2)
        for step, length, to in (((0, 6, None), (6, 5, 7), (11, 5, None)) if bar % 2 else ((0, 8, None), (8, 8, -5))):
            song.add("bass", bar, step, s.sub(root + 12, length * song.step, None if to is None else root + 12 + to, 2.6, 0.5), 0.85)
    bell = [[(0, 3, 79), (3, 3, 82), (6, 4, 81), (10, 6, 74)], [(0, 3, 79), (3, 3, 82), (6, 4, 86), (10, 6, 81)],
            [(0, 3, 79), (3, 3, 82), (6, 4, 81), (10, 6, 74)], [(0, 3, 75), (3, 3, 79), (6, 4, 78), (10, 6, 74)]]
    tune(song, "bell", everything, bell, lambda n, t: s.metal(n, 1.2, (1, 2.0, 3.01, 4.2), 4), 0.26)
    for n in ("drop", "drop2"):
        tune(song, "strings", song.span(n), [[(i, 1.6, c) for i in (0, 3, 6, 8, 11, 14)] for c in (67, 67, 67, 67, 63, 63, 62, 66)], s.strings, 0.26)
        words(song, "voice", song.span(n), [[(0, 3, 62, "vi"), (3, 3, 62, "ne"), (8, 2, 65, "i"), (10, 2, 65, "me"), (12, 2, 62, "di"), (14, 2, 60, "a")], []], 0.7, True)
        song.add("fx", song.sections[n], 0, s.boom(), 0.7)
        song.add("fx", song.sections[n], 0, s.crash(), 0.3)
    late = [[(i, 1.7, n, v) for i, n, v in ((0, 50, "ci"), (2, 50, "ci"), (4, 50, "mi"), (6, 53, "nu"), (8, 50, "te"), (11, 50, "a"), (13, 48, "ta"), (15, 50, "ta"))],
            [(i, 1.7, n, v) for i, n, v in ((1, 50, "su"), (3, 50, "ne"), (6, 53, "pe"), (9, 55, "ru"), (11, 53, "mu"))]]
    words(song, "voice", song.span("verse"), late, 0.6)
    for n in ("drop", "break", "drop2"):                 # the doorbell
        song.add("fx", song.sections[n] - 1, 8, s.metal(88, 1.3, (1, 2.0, 3.0), 3), 0.40)
        song.add("fx", song.sections[n] - 1, 12, s.metal(84, 1.6, (1, 2.0, 3.0), 3), 0.40)
    b = song.bus
    clock = b("clock") * song.curve([(1, 1), (song.sections["verse"], 0.45), (song.sections["break"] - 0.01, 0.35), (song.sections["break"], 1), (song.sections["drop2"], 0.35), (song.bars, 0.4), (song.bars + 1, 1)])
    music = b("bell") + 0.5 * reverb(b("bell"), 2.4) + b("strings") + 0.4 * reverb(b("strings"), 1.6) + 0.95 * b("voice") + 0.25 * reverb(b("voice"), 1.2)
    return master(0.95 * b("kick") + b("drums") + 0.55 * clock + 0.15 * reverb(clock, 1.2) + song.ducked("kick", 0.45) * (0.9 * b("bass") + 0.85 * music) + b("fx"), drive=1.4)


def bani(song):
    """50 de Bani: the headliner at a fair price. Orchestra, a till for a snare, coins that fall exactly on the beat."""
    roots, thirds = [38, 34, 41, 36], [(62, 65, 69), (58, 62, 65), (60, 65, 69), (60, 64, 67)]
    k, c, h, cash, lid = s.kick(46, 150, 8.5, 2.6, 0.3), s.clap(), s.hat(0.035), s.coin(), s.metal(60, 0.5, (1, 1.8, 3.1), 12)
    everything = range(1, song.bars + 1)
    main = [b for n in ("verse", "hook", "verse2", "hook2") for b in song.span(n)]
    song.steps("kick", main, "9....7....9..5..", k)
    song.steps("drums", main, "....9.......9...", c, 0.75)
    song.steps("drums", main, "....6.......6...", lid, 0.3)
    song.steps("drums", main, "6.4.6.446.4.6.4.", h, 0.35)
    for bar in everything:
        root, chord = cycle(roots, bar), cycle(thirds, bar)
        pattern = (0, 2, 3, 6, 8, 11, 12, 14) if bar % 2 else (0, 2, 3, 6, 9, 10, 13, 14)
        for i, step in enumerate(pattern):
            for note in (chord[i % 3], chord[0] - 12):
                song.add("strings", bar, step, s.strings(note + 12, song.step * 1.3), 0.26)
        if bar in main:
            for step, length in ((0, 5), (5, 5), (10, 6)):
                song.add("bass", bar, step, s.sub(root, length * song.step, None, 2.2, 0.8), 0.8)
    for n in ("hook", "hook2"):
        line = [[(0, 4, 74), (4, 2, 77), (6, 6, 76), (12, 4, 74)], [(0, 6, 70), (6, 2, 72), (8, 8, 74)], [(0, 4, 77), (4, 2, 81), (6, 6, 79), (12, 4, 77)], [(0, 6, 76), (6, 2, 74), (8, 8, 72)]]
        tune(song, "brass", song.span(n), line, s.brass, 0.30)
        tune(song, "brass", song.span(n), line, s.brass, 0.22, -12)
        words(song, "voice", song.span(n), [[(0, 2, 62, "ci"), (2, 2, 62, "ci"), (4, 2, 65, "ze"), (6, 2, 62, "ci"), (8, 2, 62, "de"), (10, 2, 65, "ba"), (12, 3, 62, "ni")], [(8, 2, 62, "re"), (10, 4, 57, "stu")]], 0.75, True)
        for bar in song.span(n):
            song.add("coins", bar, 0, cash, 0.4)
            song.add("coins", bar, 10, cash, 0.22)
        song.add("fx", song.sections[n], 0, s.crash(), 0.32)
        song.add("fx", song.sections[n], 0, s.boom(), 0.7)
    flow = [[(i, 1.8, n, v) for i, n, v in ((0, 50, "re"), (2, 50, "tu"), (4, 50, "co"), (5, 53, "re"), (7, 50, "ce"), (10, 50, "la"), (12, 48, "ca"), (14, 50, "sa"))],
            [(i, 1.8, n, v) for i, n, v in ((0, 53, "ma"), (2, 50, "ru"), (3, 50, "ni"), (6, 50, "pe"), (8, 48, "ma"), (9, 50, "sa"), (12, 45, "a"))]]
    for n in ("verse", "verse2"):
        words(song, "voice", song.span(n), flow, 0.65)
    for bar in song.span("intro"):
        song.add("coins", bar, 4 * ((bar - 1) % 4), cash, 0.5)
    b = song.bus
    music = b("strings") + 0.35 * reverb(b("strings"), 1.8) + b("brass") + 0.3 * reverb(b("brass"), 1.5) + b("voice") + 0.2 * reverb(b("voice"), 0.9) + b("coins") + 0.4 * reverb(b("coins"), 1.6)
    return master(b("kick") + b("drums") + 0.2 * reverb(b("drums"), 0.9) + song.ducked("kick", 0.4) * (0.85 * b("bass") + 0.85 * music) + b("fx"), drive=1.4)


def restul(song):
    """Restul: the encore of 50 de Bani, the change he keeps for last. The hook of the old arena show, at 128 BPM."""
    chords = {"Fm": (53, 60, 63, 68), "Db": (49, 56, 65, 68), "Ab": (56, 60, 63, 70), "Eb": (51, 58, 67, 70), "Bbm": (46, 58, 61, 65), "C": (48, 60, 64, 67)}
    order = ["Fm", "Db", "Ab", "Eb", "Bbm", "Db", "Eb", "C"]
    root = {"Fm": 29, "Db": 25, "Ab": 32, "Eb": 27, "Bbm": 34, "C": 24}
    hook = [[(0, 3, 72), (3, 3, 72), (6, 4, 68), (10, 2, 70), (12, 4, 72)], [(0, 3, 73), (3, 3, 72), (6, 4, 68), (10, 6, 65)],
            [(0, 3, 75), (3, 3, 75), (6, 4, 72), (10, 2, 70), (12, 4, 68)], [(0, 3, 70), (3, 3, 72), (6, 2, 70), (8, 8, 67)],
            [(0, 3, 73), (3, 3, 73), (6, 4, 77), (10, 2, 75), (12, 4, 73)], [(0, 3, 72), (3, 3, 73), (6, 4, 72), (10, 6, 68)],
            [(0, 3, 70), (3, 3, 70), (6, 4, 67), (10, 2, 70), (12, 4, 75)], [(0, 4, 72), (4, 4, 76), (8, 4, 79), (12, 4, 76)]]
    k, c, hc, ho, sn = s.kick(), s.clap(), s.hat(0.035), s.hat(0.12, 6500), s.snare()
    first = song.sections
    drops = [b for n in ("drop", "drop2") for b in song.span(n)]
    for bar in drops:
        p = (bar - first["drop"]) % 8
        song.steps("kick", [bar], "9...9...9......." if p == 7 else "9...9...9...9...", k)
        song.steps("drums", [bar], "....9.......9...", c, 0.55)
        song.steps("drums", [bar], "..9...9...9...9.", ho, 0.33)
        song.steps("drums", [bar], "9365936593659365", hc, 0.16)
        chord, late = order[p], bar in song.span("drop2")
        for step in ((1, 2, 3, 5, 6, 7, 9, 10, 11, 13, 14, 15) if late else (2, 6, 10, 14)):
            song.add("bass", bar, step, s.bass(root[chord] + 12 + (12 if late and step % 4 == 3 else 0), song.step * (0.95 if late else 1.9), 2000), 0.75)
        for step, length, note in hook[p]:
            t = time(length * song.step)
            stab = sum(s.supersaw(n + 12, length * song.step, 5) for n in chords[chord][1:])
            song.add("lead", bar, step, fade(stab * np.exp(-t * 2.2), 0.003, 0.03), 0.20)
            song.add("lead", bar, step, fade((s.supersaw(note, length * song.step) + (0.7 * s.supersaw(note + 12, length * song.step) if late else 0)) * np.exp(-t * 1.2), 0.003, 0.03), 0.42)
        if late:
            for i in range(16):
                song.add("keys", bar, i, s.pluck(chords[chord][(1, 2, 3, 2, 3, 1, 2, 3)[i % 8]] + 24, 0.25, 5), 0.10)
            if p % 2:
                song.add("fx", bar, 8, s.coin(), 0.3)
    for n, gain in (("intro", 0.16), ("build", 0.18), ("break", 0.18)):
        for i, bar in enumerate(song.span(n)):
            for note in chords[order[i % 8]]:
                song.add("pads", bar, 0, fade(s.supersaw(note, song.bar * 1.15, 5, 0.11), 0.2, 0.28), gain * 0.7)
            for step, _, note in hook[i % 8]:
                song.add("keys", bar, step, (s.piano if n == "break" else s.pluck)(note, 1.2), gain)
    for n, drop in (("build", "drop"), ("break", "drop2")):
        bars = [b for b in song.span(n)][-4:]
        seconds = len(bars) * song.bar - song.beat
        t = time(seconds)
        song.add("fx", bars[0], 0, fade(sweep(noise(seconds), [(0, 250), (seconds, 9000)], 0.5, True) * (t / seconds) ** 2, 0.01, 0.02), 0.17)
        for j, bar in enumerate(bars):
            every = (4, 2, 1, 1)[j]
            for step in range(0, 12 if j == 3 else 16, every):
                song.add("drums", bar, step, sn, 0.12 + 0.09 * j)
        for i, (note, syllable) in enumerate(((60, "ne"), (60, "bu"), (60, "ni"), (63, "ru"))):
            song.add("voice", bars[-1], 12 + i, s.sing(note, song.step * 1.1, syllable[1], syllable[0], octave=True), 1.1)
        song.add("fx", first[drop], 0, s.crash(3.2), 0.3)
        song.add("fx", first[drop], 0, s.boom(), 0.75)
    b = song.bus
    lead = shape(b("lead"), 260, 11500, 2, True)
    music = lead + 0.4 * reverb(lead, 1.6) + 0.25 * song.echo(lead, 0.75, 0.4) + b("pads") + b("keys") + 0.6 * reverb(b("keys"), 2.4) + b("voice") + 0.4 * reverb(b("voice"), 1.6)
    return master(0.85 * b("kick") + 1.1 * b("drums") + song.ducked("kick", 0.78) * (0.6 * b("bass") + 0.95 * music) + b("fx"), air=0.45)


def bunica(song):
    """Bad Bunica: perreo until one, then soup. A dembow, pot lids, a marimba and the accordion from the village wedding."""
    chords = [(33, 57, 60, 64), (29, 57, 60, 65), (36, 55, 60, 64), (28, 56, 59, 64)]
    k, sn, h, pot, lo, hi = s.kick(50, 130, 10, 2.2, 0.2), s.snare(230, 30, 0.16), s.shaker(), s.metal(72, 0.4, (1, 1.48, 2.02, 2.76), 12), s.conga(55), s.conga(62)
    everything = range(1, song.bars + 1)
    main = [b for n in ("verse", "hook", "hook2") for b in song.span(n)]
    song.steps("kick", main, "9...9...9...9...", k)
    song.steps("drums", main, "...9..9....9..9.", sn, 0.62)
    song.steps("drums", everything, "5353535353535353", h, 0.45)
    song.steps("drums", [b for b in everything if b % 2 == 0], "..........7.77.9", lo, 0.35)
    song.steps("drums", [b for b in everything if b % 2], "..7..7........7.", hi, 0.30)
    for bar in everything:
        chord = cycle(chords, bar)
        if bar in main:
            for step, length in ((0, 3), (3, 3), (6, 2), (8, 3), (11, 3), (14, 2)):
                song.add("bass", bar, step, s.bass(chord[0] + (12 if step in (6, 14) else 0), length * song.step, 700), 0.65)
        for step in (3, 6, 11, 14):
            for note in chord[1:]:
                song.add("marimba", bar, step, s.marimba(note + 12), 0.16)
        if bar % 4 == 0:
            for step in (12, 13, 14, 15):
                song.add("drums", bar, step, pot, 0.35)
    polka = [[(0, 2, 76), (2, 1, 77), (3, 3, 76), (6, 2, 72), (8, 2, 69), (10, 2, 72), (12, 4, 76)], [(0, 2, 77), (2, 1, 79), (3, 3, 77), (6, 2, 72), (8, 8, 69)],
             [(0, 2, 79), (2, 1, 81), (3, 3, 79), (6, 2, 76), (8, 2, 72), (10, 2, 76), (12, 4, 79)], [(0, 2, 80), (2, 1, 83), (3, 3, 80), (6, 2, 76), (8, 8, 71)]]
    for n in ("intro", "break", "hook2"):
        tune(song, "accordion", song.span(n), polka, s.accordion, 0.34)
        for bar in song.span(n):
            for step in (2, 6, 10, 14):
                for note in cycle(chords, bar)[1:]:
                    song.add("accordion", bar, step, s.accordion(note, song.step * 1.2), 0.10)
    chant = [[(0, 2, 69, "ha"), (3, 3, 69, "i"), (6, 2, 72, "la"), (8, 3, 69, "co"), (11, 3, 67, "ro"), (14, 2, 64, "ba")], [(0, 4, 65, "ba"), (6, 2, 65, "ga"), (8, 6, 69, "a")],
             [(0, 2, 67, "ma"), (3, 3, 67, "ma"), (6, 2, 72, "i"), (8, 3, 76, "pu"), (11, 3, 72, "ne"), (14, 2, 67, "o")], [(0, 4, 68, "li"), (6, 2, 71, "ga"), (8, 6, 64, "ra")]]
    for n in ("hook", "hook2"):
        words(song, "voice", song.span(n), chant, 0.65, True)
        song.add("fx", song.sections[n], 0, s.crash(), 0.3)
    talk = [[(i, 1.8, n, v) for i, n, v in ((0, 57, "ma"), (3, 57, "na"), (6, 60, "ca"), (8, 57, "ti"), (11, 55, "pu"), (14, 57, "i"))], [(i, 1.8, n, v) for i, n, v in ((0, 60, "ce"), (3, 57, "va"), (6, 57, "ca"), (8, 55, "lu"))]]
    words(song, "voice", song.span("verse"), talk, 0.6)
    b = song.bus
    music = b("marimba") + 0.25 * reverb(b("marimba"), 1.2) + b("accordion") + 0.2 * reverb(b("accordion"), 1.0) + b("voice") + 0.25 * reverb(b("voice"), 1.0) + 0.2 * song.echo(b("voice"), 0.75, 0.4)
    return master(b("kick") + b("drums") + song.ducked("kick", 0.45) * (0.8 * b("bass") + 0.9 * music) + b("fx"), drive=1.3)


# As the line-up writes them; the screens show "artist / song".
ARTISTS = {"wiz-cafealifa": "Wiz Cafealifa", "playboi-carti": "Playboi Cartoane", "tigaia": "Tigaia", "don-tolanit": "Don Tolanit", "lil-auzi": "Lil Auzi?", "asap-imediat": "A$AP Imediat", "50-de-bani": "50 de Bani", "bad-bunica": "Bad Bunica"}

# id: (composer, title, bpm, bars, swing, sections)
SONGS = {
    "wiz-cafealifa": (wiz, "A treia cafea", 88, 28, 0.28, {"intro": 1, "verse": 5, "hook": 9, "break": 17, "hook2": 21, "out": 25}),
    "playboi-carti": (carti, "Sah, septica si table", 150, 48, 0, {"intro": 1, "verse": 9, "drop": 17, "break": 33, "drop2": 37}),
    "tigaia": (tigaia, "Refren cu mustar", 94, 30, 0.16, {"intro": 1, "verse": 3, "hook": 11, "break": 19, "hook2": 23}),
    "don-tolanit": (tolanit, "Lasa-ma intins", 72, 24, 0, {"intro": 1, "verse": 3, "hook": 11, "break": 15, "hook2": 17}),
    "lil-auzi": (auzi, "Auzi?", 122, 40, 0.10, {"intro": 1, "groove": 9, "drop": 17, "break": 25, "drop2": 33}),
    "asap-imediat": (imediat, "Cinci minute", 142, 44, 0, {"intro": 1, "verse": 5, "drop": 13, "break": 29, "drop2": 33}),
    "50-de-bani": (bani, "Pret corect", 96, 32, 0.08, {"intro": 1, "verse": 5, "hook": 9, "verse2": 17, "hook2": 25}),
    "restul": (restul, "Restul", 128, 40, 0, {"intro": 1, "build": 5, "drop": 9, "break": 25, "drop2": 33}),
    "bad-bunica": (bunica, "Ciorba la unu", 98, 32, 0, {"intro": 1, "verse": 5, "hook": 13, "break": 21, "hook2": 25}),
}


def compose(song_id):
    composer, _, bpm, bars, swing, sections = SONGS[song_id]
    s.RNG = np.random.default_rng(zlib.crc32(song_id.encode()))
    song = Song(bpm, bars, swing, sections)
    return song, composer(song)


def stats(song, mix):
    """What an ear would check first: is every section audible, is the beat where the grid says, does the loop close."""
    rms = lambda x: float(20 * np.log10(np.sqrt(np.mean(x ** 2)) + 1e-9))
    sections = {n: round(rms(mix[song.at(song.span(n)[0]):song.at(song.span(n)[-1] + 1)]), 1) for n in song.sections}
    frame = 441
    energy = np.sum(np.diff(shape(mix, None, None, 1)[:len(mix) // frame * frame].reshape(-1, frame), axis=1) ** 2, axis=1)
    onset = np.maximum(0, np.diff(np.log(energy + 1e-3), prepend=0))
    lags = np.arange(25, 120)
    tempo = lags[np.argmax([np.dot(onset[:-lag], onset[lag:]) for lag in lags])]
    bands = [round(rms(shape(mix, lo, hi, 2, True)), 1) for lo, hi in ((None, 150), (150, 2000), (2000, None))]
    return f"{len(mix) / s.SR:5.1f}s peak {np.max(np.abs(mix)):.2f} seam {abs(mix[0] - mix[-1]):.3f} pulse {tempo * 10} ms (beat {song.beat * 1000:.0f}) low/mid/high {bands} {sections}"


def main():
    args = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    args.add_argument("--only", help="comma separated song ids")
    args.add_argument("--wav", help="also keep uncompressed copies in this folder")
    args.add_argument("--stats", action="store_true", help="print levels and tempo of every section")
    args = args.parse_args()
    OGG.mkdir(parents=True, exist_ok=True)
    for song_id in (args.only.split(",") if args.only else SONGS):
        song, mix = compose(song_id)
        ogg = OGG / f"act_{song_id.replace('-', '_')}.ogg"
        wav = pathlib.Path(args.wav or OGG) / f"{ogg.stem}.wav"
        s.write_wav(wav, mix)
        # Bit exact and without tags; 32 kHz mono keeps every note and halves the pack.
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-map_metadata", "-1", "-flags:a", "+bitexact", "-fflags", "+bitexact", "-ac", "1", "-ar", "32000",
                        "-c:a", "libvorbis", "-q:a", "1", str(ogg)], check=True)
        if not args.wav:
            wav.unlink()
        s.fix_serial(ogg)
        print(f"{ogg.name:26} {ogg.stat().st_size / 1000:5.0f} kB", stats(song, mix) if args.stats else "")
    write_index()


def write_index():
    sounds = json.loads(SOUNDS.read_text())
    lines = ["# Scris de tools/make_act_tracks.py din acelasi tabel care aranjeaza muzica: schimbati acolo, nu aici.", "# Formatul: docs/MUSIC-SYNC.md. Piesele se unesc cu cele din tracks.yml.", "tracks:"]
    for song_id, (_, title, bpm, bars, _, sections) in SONGS.items():
        key = f"act_{song_id.replace('-', '_')}"
        sounds[f"music.{key}"] = {"sounds": [{"name": f"nibiru:music/{key}", "stream": True}]}
        artist = ARTISTS["50-de-bani" if song_id == "restul" else song_id]
        lines += [f"  act-{song_id}:", f"    name: \"{title}\"", f"    artist: \"{artist}\"", f"    sound: nibiru:music.{key}", f"    bpm: {bpm}", "    offset: 0ms", "    beats-per-bar: 4",
                  f"    length: {round(bars * 240000 / bpm)}ms", "    sections: {" + ", ".join(f"{k}: {v}" for k, v in sections.items()) + "}"]
    SOUNDS.write_text(json.dumps(sounds, indent=2) + "\n")
    TRACKS.parent.mkdir(parents=True, exist_ok=True)
    TRACKS.write_text("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()
