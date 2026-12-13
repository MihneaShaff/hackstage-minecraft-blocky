"""The instruments behind every NEBUNIRU track: pure numpy, no samples. Used by tools/make_act_tracks.py.

Every song is a loop. Song.add() wraps past the last bar and the effects are circular, so the tail of the last bar rings
into the first one and the file repeats without a seam.
"""
import struct

import numpy as np

SR = 44100
RNG = np.random.default_rng(1974)


def hz(note):
    return 440.0 * 2 ** ((np.asarray(note, float) - 69) / 12)


def time(seconds):
    return np.arange(int(seconds * SR)) / SR


def noise(seconds):
    return RNG.standard_normal(int(seconds * SR))


def fade(x, attack=0.003, release=0.01):
    a, r = min(len(x), int(attack * SR)), min(len(x), int(release * SR))
    x = x.copy()
    if a:
        x[:a] *= np.linspace(0, 1, a)
    if r:
        x[len(x) - r:] *= np.linspace(1, 0, r)
    return x


def phase(freq, seconds):
    f = np.broadcast_to(np.asarray(freq, float), int(seconds * SR)) / SR
    return f, np.cumsum(f) - f[0]


def sine(freq, seconds):
    return np.sin(2 * np.pi * phase(freq, seconds)[1])


def saw(freq, seconds, start=0.0):
    """Band-limited enough (polyBLEP) that high notes don't whistle."""
    f, p = phase(freq, seconds)
    p = (start + p) % 1
    x = 2 * p - 1
    low, high = p < f, p > 1 - f
    t = p[low] / f[low]
    x[low] -= t + t - t * t - 1
    t = (p[high] - 1) / f[high]
    x[high] -= t * t + t + t + 1
    return x


def square(freq, seconds, width=0.5):
    return (saw(freq, seconds) - saw(freq, seconds, width)) / 1.4


def supersaw(note, seconds, voices=7, spread=0.16):
    detune = np.linspace(-1, 1, voices) ** 3 * spread + np.linspace(-1, 1, voices) * spread * 0.5
    return sum(saw(hz(note + d), seconds, p) * (1.0 if abs(d) < 0.02 else 0.72) for d, p in zip(detune, RNG.random(voices))) / voices ** 0.5


def shape(x, low=None, high=None, slope=4, circular=False):
    """Static filter: high-pass at low, low-pass at high, slope in poles."""
    n = len(x) if circular else 1 << max(1, len(x) - 1).bit_length()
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
    return np.fft.irfft(np.fft.rfft(x) * np.fft.rfft(ir, len(x)), len(x))


# ---------------------------------------------------------------- drums

def kick(body=44, punch=150, decay=7.5, drive=2.1, click=0.25):
    t = time(0.42)
    pitch = body + punch * np.exp(-t * 38) + 900 * np.exp(-t * 320)
    x = np.sin(2 * np.pi * np.cumsum(pitch) / SR) * np.exp(-t * decay)
    return fade(np.tanh(drive * x) + click * shape(noise(0.42), 2500, 9000) * np.exp(-t * 400), 0.0005, 0.05)


def clap():
    t = time(0.35)
    env = np.exp(-t * 17) * 0.7
    for tap in (0, 0.011, 0.021):
        env = np.maximum(env, np.where(t >= tap, np.exp(-(t - tap) * 160), 0))
    return fade(shape(noise(0.35), 900, 7000, 2) * env, 0.0005)


def snare(tone=190, decay=26, length=0.22):
    t = time(length)
    return fade(0.65 * shape(noise(length), 1200, 9000, 2) * np.exp(-t * decay) + 0.5 * np.sin(2 * np.pi * tone * t) * np.exp(-t * 32), 0.0005)


def rim():
    t = time(0.08)
    return fade((np.sin(2 * np.pi * 1720 * t) + 0.6 * np.sin(2 * np.pi * 820 * t)) * np.exp(-t * 90), 0.0003)


def hat(length=0.035, low=7500):
    t = time(length * 2.2)
    return fade(shape(noise(length * 2.2), low, 15500)[:len(t)] * np.exp(-t * 3.2 / length), 0.0005)


def shaker(length=0.07):
    t = time(length)
    return fade(shape(noise(length), 5000, 12000, 2) * np.sin(np.pi * t / length) ** 2, 0.001)


def conga(note, slap=0.2):
    t = time(0.28)
    f = hz(note) * (1 + 0.35 * np.exp(-t * 60))
    return fade(np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 16) + slap * shape(noise(0.28), 1500, 6000) * np.exp(-t * 120), 0.0005)


def crash(seconds=2.6):
    t = time(seconds)
    return fade(shape(noise(seconds), 3500, 14000, 2) * np.exp(-t * 2.2), 0.001, 0.3)


def boom():
    t = time(2.2)
    return fade(np.sin(2 * np.pi * np.cumsum(32 + 45 * np.exp(-t * 5)) / SR) * np.exp(-t * 1.8), 0.001, 0.2)


def metal(note, seconds=0.7, ratios=(1, 2.76, 5.4, 8.93, 13.3), decay=6.0):
    """Struck metal: a pan, a bell, a coin. The ratios are those of a free bar, so it never sounds like a string."""
    t = time(seconds)
    return fade(sum(np.sin(2 * np.pi * hz(note) * r * t + i) / (1 + 0.6 * i) * np.exp(-t * decay * (1 + 0.5 * i))
                    for i, r in enumerate(ratios) if hz(note) * r < 15000), 0.0005, 0.04)


def coin():
    x = np.zeros(int(0.75 * SR))
    for start, note, gain in ((0, 99, 1.0), (0.07, 104, 0.9), (0.15, 102, 0.4)):
        ring = metal(note, 0.5, (1, 1.51, 2.3), 9)
        i = int(start * SR)
        x[i:i + len(ring)] += gain * ring
    return x


def tick(high=True):
    t = time(0.05)
    f = 2900 if high else 2150
    return fade((np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * f * 2.4 * t)) * np.exp(-t * 170), 0.0002)


def wood(note=76):
    """A chess piece put down on the board."""
    t = time(0.12)
    return fade(np.sin(2 * np.pi * hz(note) * t) * np.exp(-t * 55) + 0.4 * np.sin(2 * np.pi * hz(note) * 2.7 * t) * np.exp(-t * 90), 0.0003)


def hiss(seconds, low=3000, high=11000):
    return shape(noise(seconds), low, high, 2)


# ---------------------------------------------------------------- notes

def pluck(note, seconds=0.7, bright=9.0):
    t = time(seconds)
    x = sum(np.sin(2 * np.pi * hz(note) * h * t) / h * np.exp(-t * (4 + h * bright / 3)) for h in range(1, 9) if hz(note) * h < 15000)
    return fade(x, 0.002, 0.05)


def piano(note, seconds=2.2):
    t = time(seconds)
    x = sum(np.sin(2 * np.pi * hz(note) * h * (1 + 0.0004 * h * h) * t + h) / h ** 1.4 * np.exp(-t * (1.1 + 0.55 * h)) for h in range(1, 13) if hz(note) * h < 14000)
    return fade(x, 0.002, 0.2)


def rhodes(note, seconds=2.0):
    """Electric piano: two-operator FM with a short bell on the attack and a slow tremolo."""
    t = time(seconds)
    f = hz(note)
    x = np.sin(2 * np.pi * f * t + 1.4 * np.exp(-t * 3) * np.sin(2 * np.pi * f * t)) + 0.18 * np.sin(2 * np.pi * f * 14 * t) * np.exp(-t * 22)
    return fade(x * np.exp(-t * 1.5) * (1 + 0.18 * np.sin(2 * np.pi * 4.6 * t)), 0.003, 0.12)


def string(note, seconds=1.4, damp=0.4):
    """Plucked string (Karplus-Strong): nylon guitar when damp is high."""
    n, length = int(seconds * SR), max(2, int(SR / hz(note)))
    ring = shape(RNG.standard_normal(length * 4), None, 7000 * (1 - damp) + 900, 1)[:length]
    out, keep = np.zeros(n), 0.9965 - 0.004 * damp
    for start in range(0, n, length):
        part = ring[:min(length, n - start)]
        out[start:start + len(part)] = part
        ring = keep * 0.5 * (ring + np.roll(ring, 1))
    return fade(out / max(1e-9, np.max(np.abs(out))), 0.001, 0.08)


def marimba(note, seconds=0.5):
    t = time(seconds)
    return fade(np.sin(2 * np.pi * hz(note) * t) * np.exp(-t * 9) + 0.35 * np.sin(2 * np.pi * hz(note) * 3.93 * t) * np.exp(-t * 26), 0.001, 0.04)


def accordion(note, seconds):
    """Two reeds a few cents apart: the musette beating of a village party."""
    x = square(hz(note), seconds, 0.36) + square(hz(note + 0.13), seconds, 0.36) + 0.5 * square(hz(note + 12.07), seconds, 0.3)
    return fade(shape(x, 180, 5200, 2), 0.02, 0.04) / 2


def strings(note, seconds, attack=0.008):
    x = supersaw(note, seconds, 6, 0.10) + 0.5 * supersaw(note + 12, seconds, 4, 0.10)
    return fade(shape(x, 170, 6500, 2), attack, 0.05) / 1.5


def brass(note, seconds):
    t = time(seconds)
    x = saw(hz(note) * (1 - 0.02 * np.exp(-t * 40)), seconds) + saw(hz(note + 0.07), seconds)
    return fade(sweep(x, [(0, 700), (0.05, 4200), (max(0.06, seconds), 1500)], 0.2), 0.008, 0.04) / 1.6


def sub(note, seconds, glide=None, drive=1.6, decay=1.2):
    """808: a long sine through a soft clip. glide is the note it slides to over its second half."""
    t = time(seconds)
    line = np.full(len(t), float(note))
    if glide is not None:
        line += (glide - note) * np.clip((t / seconds - 0.45) / 0.22, 0, 1)
    x = np.sin(2 * np.pi * np.cumsum(hz(line) * (1 + 0.9 * np.exp(-t * 55))) / SR) * np.exp(-t * decay)
    return fade(np.tanh(drive * x) / np.tanh(drive), 0.002, 0.04)


def bass(note, seconds, high=900):
    t = time(seconds)
    return fade(shape(0.55 * saw(hz(note), seconds), None, high, 2) + 0.9 * np.sin(2 * np.pi * hz(note) * t), 0.004, 0.02) * np.exp(-t * 1.4)


VOWELS = {"a": (760, 1250, 2600), "e": (480, 1850, 2550), "i": (290, 2250, 2950), "o": (470, 880, 2500), "u": (320, 800, 2300)}


def sing(note, seconds, vowel="a", start="", slide=0.0, vibrato=0.004, octave=False):
    """One sung syllable: a buzzing source through three formants, so the ear hears a (robotic) singer, never a real one."""
    t = time(seconds)
    line = hz(note + slide * np.exp(-t * 16)) * (1 + vibrato * np.sin(2 * np.pi * 5.4 * t) * np.clip(t / 0.25, 0, 1))
    source = sum(saw(line * 2 ** (d / 12), seconds) for d in ((-0.09, 0, 0.1) + ((12.04,) if octave else ())))
    x = sum(shape(source, f * 0.85, f * 1.16, 3) * g for f, g in zip(VOWELS[vowel], (1.0, 0.7, 0.35)))
    if start in ("m", "n", "l", "r"):
        opening = np.clip((t - 0.05) / 0.03, 0, 1)
        x = x * opening + shape(source, 120, 360, 3) * (1 - opening) * 0.8
    elif start:                                        # c, t, p, s: a short burst before the vowel
        burst = shape(noise(seconds), 2500 if start in ("s", "t") else 1100, 9000, 2) * np.exp(-t * (28 if start == "s" else 120))
        x = x * np.clip((t - (0.06 if start == "s" else 0.018)) / 0.015, 0, 1) + 1.1 * burst
    return fade(x, 0.004, min(0.06, seconds / 3))


class Song:
    """A loop of whole bars. Positions are (bar from 1, step in sixteenths from 0); swing delays every second sixteenth."""

    def __init__(self, bpm, bars, swing=0.0, sections=None):
        self.bpm, self.bars, self.swing, self.sections = bpm, bars, swing, sections or {}
        self.beat = 60 / bpm
        self.bar, self.step = 4 * self.beat, self.beat / 4
        self.n = int(round(bars * self.bar * SR))
        self.buses = {}

    def span(self, name):
        """Bars of a section."""
        starts = sorted(self.sections.values()) + [self.bars + 1]
        first = self.sections[name]
        return range(first, starts[starts.index(first) + 1])

    def at(self, bar, step=0.0):
        late = self.swing * self.step if step % 2 == 1 else 0
        return int(round(((bar - 1) * self.bar + step * self.step + late) * SR))

    def bus(self, name):
        return self.buses.setdefault(name, np.zeros(self.n))

    def add(self, name, bar, step, sound, gain=1.0):
        track, i = self.bus(name), self.at(bar, step) % self.n
        while len(sound):
            part = sound[:self.n - i]
            track[i:i + len(part)] += gain * part
            sound, i = sound[len(part):], 0

    def steps(self, name, bars, pattern, sound, gain=1.0):
        """pattern: sixteen characters, one a sixteenth: '.' rest, '1'..'9' loudness."""
        for bar in bars:
            for i, c in enumerate(pattern):
                if c != ".":
                    self.add(name, bar, i, sound, gain * int(c) / 9)

    def echo(self, x, beats, feedback, repeats=4):
        out, d = np.zeros(len(x)), int(round(beats * self.beat * SR))
        for k in range(1, repeats + 1):
            out += np.roll(x, k * d) * feedback ** k
        return out

    def ducked(self, bus, depth=0.7, length=0.13):
        """The gain curve that dips under every hit on a bus: the pumping of dance music."""
        trigger = np.abs(self.bus(bus))
        env, window = np.ones(self.n), int(0.02 * SR)
        last = -SR
        for i in np.flatnonzero(trigger > 0.25):
            if i - last > 0.15 * SR:
                dip = 1 - depth * np.exp(-((time(0.45) / length) ** 2))
                part = dip[:self.n - i]
                env[i:i + len(part)] = np.minimum(env[i:i + len(part)], part)
                last = i
        return env

    def curve(self, points):
        """Automation over the song: (bar, value) pairs."""
        bars, values = zip(*points)
        return np.interp(np.arange(self.n) / SR / self.bar + 1, bars, values)


def master(mix, low=30, air=0.35, drive=1.25, loud=-12.5, peak=0.85):
    """One loudness for every song. A slow leveller brings quiet bars within reach of the chorus, a soft clip holds the peaks."""
    mix = shape(mix, low, circular=True)
    mix = mix + air * shape(mix, 2500, None, 1, circular=True)
    mix /= np.sqrt(np.mean(mix ** 2))
    slow = np.sqrt(np.maximum(shape(mix ** 2, None, 0.5, 1, circular=True), 1e-4))
    mix = mix * np.clip(slow, 0.05, None) ** -0.5
    mix /= np.sqrt(np.mean(mix ** 2))
    knee = peak / max(drive, 0.5)                        # more drive, earlier saturation: the dirt is part of a rage song
    gain = 10 ** (loud / 20)
    for _ in range(12):                                  # the clip eats level: find the gain that still lands on the target
        out = peak * np.tanh(gain * mix / knee) / np.tanh(drive * 1.6)
        gain *= 10 ** (loud / 20) / np.sqrt(np.mean(out ** 2))
    return np.clip(out, -0.98, 0.98)


# ---------------------------------------------------------------- files

def write_wav(path, mix):
    import wave
    with wave.open(str(path), "wb") as w:
        w.setparams((1, 2, SR, 0, "NONE", ""))
        w.writeframes((mix * 32767).astype("<i2").tobytes())


def fix_serial(path, serial=0x4E45):
    """Encoders give every Ogg stream a random number. A fixed one keeps the pack's sha1 stable between builds."""
    table = []
    for i in range(256):
        r = i << 24
        for _ in range(8):
            r = ((r << 1) ^ 0x04C11DB7 if r & 0x80000000 else r << 1) & 0xFFFFFFFF
        table.append(r)
    data, i = bytearray(path.read_bytes()), 0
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
