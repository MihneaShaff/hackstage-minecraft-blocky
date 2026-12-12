#!/usr/bin/env python3
"""Synthesise "Plajă pe Nibiru", the music of the arena show. Every sound is computed here: no samples, no borrowed melodies.

Usage: python3 tools/make_show_track.py [--wav out.wav]      needs numpy, and soundfile (libsndfile) for the Ogg Vorbis
Writes shows/arena/pack/assets/nibiru/sounds/music/nebuniru_arena.ogg, its sounds.json entry and shows/arena/tracks.yml.
SECTIONS below is the one source for the arrangement and for the grid in tracks.yml, so lights and music can't disagree.
Same input, same bytes: noise comes from a fixed seed and the Ogg stream number is fixed too.
"""
import argparse
import json
import pathlib
import struct

import numpy as np

SR, BPM, BARS = 44100, 128, 104
BEAT = 60 / BPM
BAR, STEP = 4 * BEAT, BEAT / 4
TAIL = 4.0                                            # seconds of reverb after the last bar
SECTIONS = {"intro": 1, "groove": 9, "build": 17, "drop": 25, "break": 41, "lift": 49, "build2": 57, "drop2": 65, "finale": 81, "outro": 97}
N = int(round((BARS * BAR + TAIL) * SR))
RNG = np.random.default_rng(1974)
ARENA = pathlib.Path(__file__).resolve().parent.parent / "shows" / "arena"


def at(bar, step=0.0):
    """Sample of a position: bar counts from 1, step in sixteenths from 0."""
    return int(round(((bar - 1) * BAR + step * STEP) * SR))


def hz(note):
    return 440.0 * 2 ** ((note - 69) / 12)


def add(track, start, sound, gain=1.0):
    end = min(len(track), start + len(sound))
    if start < end:
        track[start:end] += gain * sound[:end - start]


def time(seconds):
    return np.arange(int(seconds * SR)) / SR


def fade(x, attack=0.003, release=0.01):
    a, r = int(attack * SR), min(len(x), int(release * SR))
    x = x.copy()
    x[:a] *= np.linspace(0, 1, a)[:len(x)]
    x[len(x) - r:] *= np.linspace(1, 0, r)
    return x


def saw(freq, seconds, phase=0.0):
    """Band-limited enough (polyBLEP) that high notes don't whistle."""
    f = np.broadcast_to(freq, int(seconds * SR)) / SR
    p = (phase + np.cumsum(f) - f[0]) % 1
    x = 2 * p - 1
    low, high = p < f, p > 1 - f
    t = p[low] / f[low]
    x[low] -= t + t - t * t - 1
    t = (p[high] - 1) / f[high]
    x[high] -= t * t + t + t + 1
    return x


def supersaw(note, seconds, voices=7, spread=0.16):
    detune = np.linspace(-1, 1, voices) ** 3 * spread + np.linspace(-1, 1, voices) * spread * 0.5
    return sum(saw(hz(note + d), seconds, p) * (1.0 if abs(d) < 0.02 else 0.72) for d, p in zip(detune, RNG.random(voices))) / voices ** 0.5


def shape(x, low=None, high=None, slope=4):
    """Static filter in the frequency domain: high-pass at low, low-pass at high, slope in poles."""
    n = 1 << (len(x) - 1).bit_length()
    f = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1e-3)
    g = np.ones(len(f))
    if low:
        g /= np.sqrt(1 + (low / f) ** (2 * slope))
    if high:
        g /= np.sqrt(1 + (f / high) ** (2 * slope))
    return np.fft.irfft(np.fft.rfft(x, n) * g, n)[:len(x)]


def sweep(x, cutoff, resonance=0.0, high_pass=False):
    """A filter whose cutoff moves: cutoff is (seconds, hz) pairs. Overlapping windows, one gain curve each."""
    size, hop = 2048, 512
    window = np.hanning(size + 1)[:-1]
    times, values = zip(*cutoff)
    padded = np.concatenate([np.zeros(size), x, np.zeros(2 * size)])
    out, f = np.zeros(len(padded)), np.maximum(np.fft.rfftfreq(size, 1 / SR), 1)
    for i in range(0, len(padded) - size, hop):
        c = np.exp(np.interp((i - size / 2) / SR, times, np.log(values)))
        ratio = c / f if high_pass else f / c
        g = 1 / np.sqrt(1 + ratio ** 8) + resonance * np.exp(-((np.log2(f / c)) / 0.25) ** 2)
        out[i:i + size] += np.fft.irfft(np.fft.rfft(padded[i:i + size] * window) * g, size) * window
    return out[size:size + len(x)] / 1.5


def reverb(x, seconds, low=250, high=6000, predelay=0.02):
    t = time(seconds)
    ir = RNG.standard_normal(len(t)) * np.exp(-6.9 * t / seconds)
    ir = shape(np.concatenate([np.zeros(int(predelay * SR)), ir]), low, high, 2)
    ir /= np.sqrt(np.sum(ir ** 2))
    n = 1 << (len(x) + len(ir)).bit_length()
    return np.fft.irfft(np.fft.rfft(x, n) * np.fft.rfft(ir, n), n)[:len(x)]


def echo(x, beats, feedback, repeats=5):
    out, d = np.zeros(len(x)), int(round(beats * BEAT * SR))
    for k in range(1, repeats + 1):
        out[k * d:] += x[:len(x) - k * d] * feedback ** k
    return out


# ---------------------------------------------------------------- drums

def kick():
    t = time(0.42)
    pitch = 43.7 + 150 * np.exp(-t * 38) + 900 * np.exp(-t * 320)
    body = np.sin(2 * np.pi * np.cumsum(pitch) / SR) * np.exp(-t * 7.5)
    click = shape(RNG.standard_normal(len(t)), 2500, 9000) * np.exp(-t * 400)
    return fade(np.tanh(2.1 * body) + 0.25 * click, 0.0005, 0.05)


def clap():
    t = time(0.35)
    noise = shape(RNG.standard_normal(len(t)), 900, 7000, 2)
    env = np.exp(-t * 17) * 0.7
    for tap in (0, 0.011, 0.021):
        env = np.maximum(env, np.where(t >= tap, np.exp(-(t - tap) * 160), 0))
    return fade(noise * env, 0.0005)


def snare(tone=190):
    t = time(0.16)
    return fade(0.6 * shape(RNG.standard_normal(len(t)), 1200, 9000, 2) * np.exp(-t * 30) + 0.5 * np.sin(2 * np.pi * tone * t) * np.exp(-t * 35), 0.0005)


def hat(length, low=7500):
    t = time(length * 2.2)
    return fade(shape(RNG.standard_normal(len(t)), low, 15500) * np.exp(-t * 3.2 / length), 0.0005)


def crash(seconds=3.2):
    t = time(seconds)
    return fade(shape(RNG.standard_normal(len(t)), 3500, 14000, 2) * np.exp(-t * 2.0), 0.001, 0.3)


def boom():
    t = time(2.6)
    return fade(np.sin(2 * np.pi * np.cumsum(32 + 45 * np.exp(-t * 5)) / SR) * np.exp(-t * 1.6), 0.001, 0.2)


# ---------------------------------------------------------------- voices and notes

CHORDS = {"Fm": (53, 60, 63, 68), "Db": (49, 56, 65, 68), "Ab": (56, 60, 63, 70), "Eb": (51, 58, 67, 70), "Bbm": (46, 58, 61, 65), "C": (48, 60, 64, 67)}
PHRASE = ["Fm", "Db", "Ab", "Eb", "Bbm", "Db", "Eb", "C"]
ROOT = {"Fm": 29, "Db": 25, "Ab": 32, "Eb": 27, "Bbm": 34, "C": 24}

# The hook, eight bars: (sixteenth, length, midi note). Written for this show.
HOOK = [
    [(0, 3, 72), (3, 3, 72), (6, 4, 68), (10, 2, 70), (12, 4, 72)],
    [(0, 3, 73), (3, 3, 72), (6, 4, 68), (10, 6, 65)],
    [(0, 3, 75), (3, 3, 75), (6, 4, 72), (10, 2, 70), (12, 4, 68)],
    [(0, 3, 70), (3, 3, 72), (6, 2, 70), (8, 8, 67)],
    [(0, 3, 73), (3, 3, 73), (6, 4, 77), (10, 2, 75), (12, 4, 73)],
    [(0, 3, 72), (3, 3, 73), (6, 4, 72), (10, 6, 68)],
    [(0, 3, 70), (3, 3, 70), (6, 4, 67), (10, 2, 70), (12, 4, 75)],
    [(0, 4, 72), (4, 4, 76), (8, 4, 79), (12, 4, 76)],
]


def pluck(note, seconds=0.7, bright=9.0):
    t = time(seconds)
    x = sum(np.sin(2 * np.pi * hz(note) * h * t) / h * np.exp(-t * (4 + h * bright / 3)) for h in range(1, 9) if hz(note) * h < 15000)
    return fade(x, 0.002, 0.05)


def piano(note, seconds=2.2):
    t = time(seconds)
    x = sum(np.sin(2 * np.pi * hz(note) * h * (1 + 0.0004 * h * h) * t + h) / h ** 1.4 * np.exp(-t * (1.1 + 0.55 * h)) for h in range(1, 13) if hz(note) * h < 14000)
    return fade(x, 0.002, 0.2)


VOWELS = {"e": (480, 1850, 2550), "u": (320, 800, 2300), "i": (290, 2250, 2950)}


def chant(note, sixteenths=4):
    """The crowd robot: NE-BU-NI-RU, a buzzing source through the three formants of each vowel."""
    out = np.zeros(int((4 * sixteenths * STEP + 0.3) * SR))
    for i, (consonant, vowel) in enumerate(("ne", "bu", "ni", "ru")):
        length = sixteenths * STEP * (1.25 if i == 3 else 0.92)
        t = time(length)
        source = sum(saw(hz(note + d) * (1 + 0.004 * np.sin(2 * np.pi * 5.2 * t)), length) for d in (-0.11, 0, 0.1, 12.05))
        voiced = sum(shape(source, f * 0.86, f * 1.14, 3) * g for f, g in zip(VOWELS[vowel], (1.0, 0.75, 0.4)))
        # A hum for n, a closed mouth for b, a tap for r: enough for the ear to hear the word.
        hum = shape(source, 120, 350, 3)
        opening = np.clip((t - {"n": 0.055, "b": 0.02, "r": 0.03}[consonant]) / 0.03, 0, 1)
        x = voiced * opening + hum * (1 - opening) * {"n": 0.9, "b": 0.15, "r": 0.5}[consonant]
        if consonant == "r":
            x *= 1 - 0.8 * np.exp(-((t - 0.03) / 0.008) ** 2)
        add(out, int(i * sixteenths * STEP * SR), fade(x, 0.004, 0.06))
    return out / 2


def bars(first, count):
    """(bar, position in the eight-bar phrase)"""
    return [(b, (b - first) % 8) for b in range(first, first + count)]


def up(bar):
    """The finale lifts the whole song by a tone."""
    return 2 if bar >= SECTIONS["finale"] else 0


def compose():
    s = SECTIONS
    drops = [(s["drop"], 16), (s["drop2"], 16), (s["finale"], 16)]
    beats = np.zeros(N)                                # kick only, also drives the pumping
    drums, room, bass, stabs, lead, pads, keys, voice, fx = (np.zeros(N) for _ in range(9))
    K, C, HC, HO, SN, CR, BM = kick(), clap(), hat(0.035), hat(0.12, 6500), snare(), crash(), boom()

    # -- kick, clap, hats
    soft = shape(K, None, 170, 2)
    for bar in range(s["groove"], s["build"]):
        for q in range(4):
            add(beats, at(bar, q * 4), soft if bar < s["groove"] + 4 else K, 0.75)
    for bar in range(s["build"], s["drop"] - 1):
        for q in range(4):
            add(beats, at(bar, q * 4), K, 0.8)
    for bar in range(s["lift"], s["build2"]):
        add(beats, at(bar), soft, 0.8)
        add(beats, at(bar, 3), soft, 0.45)
    for bar in range(s["build2"], s["drop2"] - 1):
        for q in range(4):
            add(beats, at(bar, q * 4), K, 0.8)
    for first, count in drops:
        for bar in range(first, first + count):
            for q in range(4):
                # A one-beat hole before every eighth bar turns over keeps sixteen bars from feeling flat.
                if (bar - first) % 8 == 7 and q == 3:
                    continue
                add(beats, at(bar, q * 4), K)
                if q % 2:
                    add(drums, at(bar, q * 4), C, 0.55)
                    add(room, at(bar, q * 4), C, 0.5)
                add(drums, at(bar, q * 4 + 2), HO, 0.33)
            for i in range(16):
                add(drums, at(bar, i), HC, (0.16, 0.07, 0.11, 0.08)[i % 4])
            if (bar - first) % 8 == 7:
                for i in range(12, 16):
                    add(drums, at(bar, i), SN, 0.25 + 0.08 * (i - 12))
    for bar in range(s["groove"] + 2, s["drop"] - 1):
        for q in range(4):
            add(drums, at(bar, q * 4 + 2), HO, 0.2)
        if bar >= s["groove"] + 4:
            for i in range(16):
                add(drums, at(bar, i), HC, 0.09 if i % 2 else 0.05)
    for bar in range(s["lift"], s["drop2"] - 1):
        for i in range(0, 16, 2):
            add(drums, at(bar, i), HC, 0.10 if i % 4 else 0.05)

    # -- the two builds: a roll that doubles three times, noise and a siren climbing, then one beat of nothing
    for first, drop in ((s["build"], s["drop"]), (s["build2"], s["drop2"])):
        for bar in range(first, drop):
            left = drop - bar
            every = 4 if left > 4 else 2 if left > 2 else 1 if left > 1 else 0.5
            for k in range(int(16 / every)):
                step = k * every
                if left == 1 and step >= 12:
                    break
                progress = (bar - first + step / 16) / (drop - first)
                add(drums, at(bar, step), SN, 0.10 + 0.34 * progress)
                add(room, at(bar, step), SN, 0.2 * progress)
        seconds = (drop - first) * BAR - BEAT
        t = time(seconds)
        noise = sweep(RNG.standard_normal(len(t)), [(0, 250), (seconds, 9000)], 0.5, True) * (t / seconds) ** 2
        add(fx, at(first), fade(noise, 0.01, 0.02), 0.17)
        siren = saw(hz(53) * 2 ** (2 * (t / seconds) ** 1.6), seconds) + saw(hz(53.12) * 2 ** (2 * (t / seconds) ** 1.6), seconds)
        add(fx, at(first), fade(sweep(siren, [(0, 300), (seconds, 6500)]) * (t / seconds) ** 1.5, 0.01, 0.02), 0.13)
        add(voice, at(drop - 1, 8), chant(60, 1), 0.9)      # NE-BU-NI-RU fills the hole, right before the drop

    for bar in (s["drop"], s["drop"] + 8, s["drop2"], s["drop2"] + 8, s["finale"], s["finale"] + 8, s["outro"]):
        add(fx, at(bar), CR, 0.28)
    for bar in (s["intro"], s["drop"], s["break"], s["drop2"], s["finale"], s["outro"]):
        add(fx, at(bar), BM, 0.75)
    for bar in (s["intro"] + 2, s["intro"] + 4, s["intro"] + 6):
        add(fx, at(bar), BM, 0.4)

    # -- bass: off the beat in the first drop, rolling sixteenths in the second, both in the finale
    for k, (first, count) in enumerate(drops):
        for bar, p in bars(first, count):
            root = ROOT[PHRASE[p]] + up(bar) + 12
            steps = [2, 6, 10, 14] if k == 0 else [1, 2, 3, 5, 6, 7, 9, 10, 11, 13, 14, 15]
            for i in steps:
                length = STEP * (1.9 if k == 0 else 0.92)
                t = time(length)
                octave = 12 if k and i % 4 == 3 else 0
                x = 0.6 * saw(hz(root + octave), length) + 0.4 * saw(hz(root + octave + 0.08), length) + 0.9 * np.sin(2 * np.pi * hz(root) * t)
                add(bass, at(bar, i), fade(x * np.exp(-t * 3), 0.003, 0.02), 0.55)
    for bar in range(s["groove"] + 4, s["drop"] - 1):
        root = ROOT[PHRASE[(bar - s["groove"]) % 8]] + 12
        for i in (2, 6, 10, 14):
            t = time(STEP * 1.7)
            add(bass, at(bar, i), fade(np.sin(2 * np.pi * hz(root) * t) + 0.25 * saw(hz(root), STEP * 1.7), 0.004, 0.02), 0.42)

    # -- stabs (chords on the hook's rhythm) and the lead
    for k, (first, count) in enumerate(drops):
        for bar, p in bars(first, count):
            for step, length, note in HOOK[p]:
                seconds = length * STEP
                chord = sum(supersaw(n + 12 + up(bar), seconds, 5) for n in CHORDS[PHRASE[p]][1:])
                t = time(seconds)
                add(stabs, at(bar, step), fade(chord * np.exp(-t * 2.2), 0.003, 0.03), 0.17)
                tune = supersaw(note + up(bar), seconds) + (0.7 * supersaw(note + 12 + up(bar), seconds) if k else 0)
                add(lead, at(bar, step), fade(tune * np.exp(-t * 1.2), 0.003, 0.03), 0.30 if k == 0 else 0.25)
            if k:                                      # an arpeggio on top from the second drop on
                notes = [n + 24 + up(bar) for n in CHORDS[PHRASE[p]][1:]]
                for i in range(16):
                    add(keys, at(bar, i), pluck(notes[(0, 1, 2, 1, 2, 0, 1, 2)[i % 8]], 0.25, 5), 0.10)
            if k == 2 and p % 2:                       # the finale answers the hook
                add(voice, at(bar, 8), chant(65 + up(bar), 2), 0.5)

    # -- pads, the plucked preview of the hook, piano and chant in the calm part
    quiet = [(s["intro"], 16, 0.16), (s["break"], 24, 0.085), (s["outro"], 4, 0.13)]
    for first, count, gain in quiet:
        for bar, p in bars(first, count):
            for n in CHORDS[PHRASE[p]]:
                x = supersaw(n + up(bar), BAR * 1.15, 5, 0.11)
                add(pads, at(bar), fade(x, 0.25, 0.28), gain)
    for bar, p in bars(s["intro"] + 4, 20):
        for step, _, note in HOOK[p]:
            if bar >= s["groove"] or step in (0, 6):
                add(keys, at(bar, step), pluck(note, 0.8), 0.16 if bar >= s["groove"] else 0.11)
    for bar, p in bars(s["break"], 16):
        for i, n in enumerate(CHORDS[PHRASE[p]]):
            add(keys, at(bar, i * 0.12), piano(n), 0.115)
            add(keys, at(bar, 10), piano(n, 1.2), 0.065)
        for step, _, note in HOOK[p]:
            if bar >= s["lift"] or step in (0, 6, 12):
                add(keys, at(bar, step), piano(note, 1.6), 0.15)
    for bar, p in bars(s["build2"], 7):
        for step, _, note in HOOK[p]:
            add(keys, at(bar, step), pluck(note, 0.8), 0.18)
    for bar, gain in ((s["intro"] + 6, 0.45), (s["break"] + 3, 0.55), (s["break"] + 7, 0.55), (s["lift"] + 3, 0.65), (s["lift"] + 7, 0.65), (s["outro"] + 2, 0.5)):
        add(voice, at(bar), chant(53 + up(bar), 4), gain)

    # -- the end: the last chord, struck once and left to ring
    for n in CHORDS["Fm"]:
        add(keys, at(s["outro"] + 4), piano(n + 2, 6), 0.3)
        add(pads, at(s["outro"] + 4), fade(supersaw(n + 2, BAR * 3, 5, 0.11), 0.02, BAR * 2.5), 0.13)
    add(fx, at(s["outro"] + 4), BM, 0.5)

    # ---------------------------------------------------------------- mix
    def sec(bar):
        return (bar - 1) * BAR

    end = N / SR
    pads = sweep(pads, [(0, 260), (sec(s["groove"]), 900), (sec(s["drop"]), 3500), (sec(s["break"]), 700), (sec(s["build2"]), 1600),
                        (sec(s["drop2"]), 6000), (sec(s["outro"]), 2500), (end, 250)])
    pads = shape(pads, 140)
    stabs, lead = shape(stabs, 260, 11000), shape(lead, 320, 12500)
    bass = shape(bass, 32, 2200, 2)
    keys = shape(keys, 160)
    # Everything but the drums ducks under each kick: that is the pumping of this kind of music.
    env = np.ones(N)
    dip = 1 - 0.78 * np.exp(-((time(BEAT) / 0.13) ** 2))
    for first, count in drops:
        for bar in range(first, first + count):
            for q in range(4):
                if not ((bar - first) % 8 == 7 and q == 3):
                    i = at(bar, q * 4)
                    env[i:i + len(dip)] = dip
    wet_lead = reverb(lead + 0.6 * stabs, 1.6) + 0.35 * echo(lead, 0.75, 0.45)
    wet_keys = reverb(keys, 2.6) * 0.8 + 0.5 * echo(keys, 0.75, 0.5)
    wet_voice = reverb(voice, 2.2) * 0.6 + 0.3 * echo(voice, 0.5, 0.4)
    music = 1.5 * stabs + 1.9 * lead + 0.50 * wet_lead + pads + 0.35 * reverb(pads, 3.0) + keys + wet_keys + 1.1 * voice + wet_voice
    mix = 0.70 * beats + 1.45 * drums + 0.45 * reverb(room, 1.1, 500, 9000) + env * (0.55 * bass + 0.80 * music) + fx + 0.15 * reverb(fx, 2.5)
    # The breath before each drop: everything stops but the voice, so the drop lands.
    hole = np.ones(N)
    for drop in (s["drop"], s["drop2"]):
        a, b = at(drop - 1, 12), at(drop)
        hole[a:b] = np.linspace(1, 0.12, b - a) ** 2
        hole[a:b] = np.maximum(hole[a:b], 0.05)
    mix *= hole
    mix = shape(mix, 28)
    mix = mix + 0.45 * shape(mix, 2200, None, 1)         # air, as on any festival master
    level = np.percentile(np.abs(mix), 99.7)
    mix = np.tanh(1.25 * mix / level)
    tail = int(1.5 * SR)
    mix[-tail:] *= np.linspace(1, 0, tail) ** 2
    return 0.72 * mix / np.max(np.abs(mix))


# ---------------------------------------------------------------- files

def crc_table():
    table = []
    for i in range(256):
        r = i << 24
        for _ in range(8):
            r = ((r << 1) ^ 0x04C11DB7 if r & 0x80000000 else r << 1) & 0xFFFFFFFF
        table.append(r)
    return table


def fix_serial(path, serial=0x4E45):
    """libsndfile gives every Ogg stream a random number. A fixed one keeps the pack's sha1 stable between builds."""
    data, i, table = bytearray(path.read_bytes()), 0, crc_table()
    while i < len(data):
        assert data[i:i + 4] == b"OggS"
        segments = data[i + 26]
        size = 27 + segments + sum(data[i + 27:i + 27 + segments])
        data[i + 14:i + 18] = struct.pack("<I", serial)
        data[i + 22:i + 26] = bytes(4)
        crc = 0
        for byte in data[i:i + size]:
            crc = (crc << 8 & 0xFFFFFFFF) ^ table[crc >> 24 ^ byte]
        data[i + 22:i + 26] = struct.pack("<I", crc)
        i += size
    path.write_bytes(data)


def write_wav(path, mix):
    import wave
    with wave.open(str(path), "wb") as w:
        w.setparams((1, 2, SR, 0, "NONE", ""))
        w.writeframes((mix * 32767).astype("<i2").tobytes())


TRACKS = """# Written by tools/make_show_track.py from the same table that arranges the music: change it there, not here.
# Merge this entry into plugins/NibiruEvents/tracks.yml. Format: docs/MUSIC-SYNC.md.
tracks:
  nebuniru-arena:
    name: "Plajă pe Nibiru"
    sound: nibiru:music.nebuniru_arena
    bpm: {bpm}
    offset: 0ms
    beats-per-bar: 4
    length: {length}ms
    sections: {{{sections}}}
"""


def main():
    args = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    args.add_argument("--wav", help="also write an uncompressed copy")
    args = args.parse_args()
    mix = compose()
    if args.wav:
        write_wav(args.wav, mix)
    (ARENA / "tracks.yml").write_text(TRACKS.format(bpm=BPM, length=round(N / SR * 1000), sections=", ".join(f"{k}: {v}" for k, v in SECTIONS.items())))
    assets = ARENA / "pack/assets/nibiru"
    ogg = assets / "sounds/music/nebuniru_arena.ogg"
    ogg.parent.mkdir(parents=True, exist_ok=True)
    (assets / "sounds.json").write_text(json.dumps({"music.nebuniru_arena": {"sounds": [{"name": "nibiru:music/nebuniru_arena", "stream": True}]}}, indent=2) + "\n")
    try:
        import soundfile
    except ImportError:
        wav = ogg.with_suffix(".wav")
        write_wav(wav, mix)
        raise SystemExit(f"no soundfile here: wrote {wav}. Encode it with: oggenc -q 4 {wav} -o {ogg}")
    with soundfile.SoundFile(ogg, "w", SR, 1, format="OGG", subtype="VORBIS", compression_level=0.4) as out:
        for i in range(0, N, SR):                      # libsndfile crashes on one huge Vorbis block
            out.write(mix[i:i + SR])
    fix_serial(ogg)
    print(f"{ogg}: {ogg.stat().st_size / 1e6:.2f} MB, {N / SR:.1f} s")


if __name__ == "__main__":
    main()
