#!/usr/bin/env python3
"""Checks the shows of a stage before they go on a server: python3 tools/check_shows.py [shows/arena] [--timeline show-id]

NibiruEvents reports a wrong target or a wrong action only when the cue runs, in front of the audience. This reads the same
files with the same rules and also checks what the engine does not: flash rate, a clean ending, and how much burns at once.
Uses fixtures.yml of the stage when it is there, else the rows the shows were written for. Needs PyYAML.
"""
import argparse
import pathlib
import random
import re
import sys

import yaml

# The rows of Arena A that the shows may rely on. fixtures.yml has to offer at least these.
ROWS = {"flames": ("flame", 10), "flames-wings": ("flame", 6), "co2": ("co2", 8), "co2-dj": ("co2", 2), "fireworks": ("firework", 9),
        "lasers": ("laser", 8), "lasers-floor": ("laser", 6), "heads": ("light", 16), "heads-side": ("light", 8),
        "heads-floor": ("light", 8), "blinders": ("light", 4), "strobes": ("light", 6), "spots-foh": ("light", 2)}
SINGLES = {"laser-center": "laser"}
BEAM = {"on", "off", "move", "sweep", "color", "strobe"}
ACTIONS = {"flame": {"fire", "hold", "off"}, "co2": {"blast", "off"}, "firework": {"launch", "comet", "mine", "off"},
           "laser": BEAM, "light": BEAM | {"flash"}}
SHELLS = {"peony", "chrysanthemum", "willow", "palm", "ring", "crossette", "strobe", "crackle", "salute"}
PATTERNS = {"all", "chase", "chase-back", "bounce", "alternate", "inside-out", "outside-in", "halves", "random"}
SCREENS = {"idle", "bars", "wave", "drop", "off"}  # the models also have "strobe", which is faster than 3 flashes a second
TYPES = {"fixture", "flash", "screens", "headline", "blackout", "time", "fx", "title", "actionbar", "message", "sound", "stopsound"}
FLASHES = 3   # in any one second (WCAG 2.3.1)
FLAMES = 16   # jets burning at the same time: the whole rig


def millis(raw, beat=500.0):
    if isinstance(raw, (int, float)):
        return raw * 1000.0
    text = str(raw).strip().lower().replace(" ", "")
    if m := re.fullmatch(r"(\d+(?:\.\d+)?)(?:b|beats)", text):
        return float(m[1]) * beat
    if re.fullmatch(r"\d+(\.\d+)?", text):
        return float(text) * 1000
    if m := re.fullmatch(r"(\d+):(\d{1,2}(?:\.\d+)?)", text):
        return int(m[1]) * 60000 + float(m[2]) * 1000
    unit = {"ms": 1, "t": 50, "s": 1000, "m": 60000, "h": 3600000}
    parts = re.findall(r"(\d+(?:\.\d+)?)(ms|t|s|m|h)", text)
    if not parts or "".join(a + b for a, b in parts) != text:
        raise ValueError(f"not a duration: {raw!r}")
    return sum(float(a) * unit[b] for a, b in parts)


def beat_at(track, position):
    """Same reading as BeatGrid: 17, 17.3, 17.3.2, drop, drop 2.1. Counted from the start of the sound file."""
    text, bars = str(position).strip().lower(), 0
    if not text[0].isdigit():
        name, _, text = text.partition(" ")
        if name not in track["sections"]:
            raise ValueError(f"unknown section {name!r}")
        bars, text = track["sections"][name] - 1, text.strip() or "1"
    bar, beat, sixteenth = ([int(x) for x in text.split(".")] + [1, 1])[:3]
    per_bar = track.get("beats-per-bar", 4)
    if bar < 1 or not 1 <= beat <= per_bar or not 1 <= sixteenth <= 4:
        raise ValueError(f"outside the grid: {position!r}")
    return millis(track.get("offset", 0)) + ((bar - 1 + bars) * per_bar + beat - 1 + (sixteenth - 1) / 4) * 60000 / track["bpm"]


def select(items, pattern, step):
    """Patterns.select, except random, which takes any one fixture."""
    n = len(items)
    if n == 0 or pattern == "all":
        return items
    if pattern == "chase":
        return [items[step % n]]
    if pattern == "chase-back":
        return [items[n - 1 - step % n]]
    if pattern == "bounce":
        p = step % (2 * n - 2) if n > 1 else 0
        return [items[p if p < n else 2 * n - 2 - p]]
    if pattern == "alternate":
        return items[step % 2::2]
    if pattern in ("inside-out", "outside-in"):
        k = step % ((n + 1) // 2)
        pair = ((n - 1) // 2 - k, n // 2 + k) if pattern == "inside-out" else (k, n - 1 - k)
        return [items[i] for i in sorted(set(pair))]
    if pattern == "halves":
        half = (n + 1) // 2
        return items[:half] if step % 2 == 0 else items[half:]
    return [random.Random(step).choice(items)]


class Rig:
    def __init__(self, stage):
        self.fixtures, self.groups = {}, {}
        file = stage / "fixtures.yml"
        self.source = file if file.exists() else "the agreed rows, no fixtures.yml yet"
        if file.exists():
            raw = yaml.safe_load(file.read_text())
            # NibiruEvents reads the single fixtures first, then the rows. Patterns walk them in that order.
            for name, f in (raw.get("fixtures") or {}).items():
                self.add(name, f["type"], self.member(f))
            for name, row in (raw.get("arrays") or {}).items():
                for i in range(row.get("count", 1)):
                    self.add(f"{name}-{i + 1}", row["type"], self.member(row) + [name])
        else:
            for name, kind in SINGLES.items():
                self.add(name, kind, [])
            for name, (kind, count) in ROWS.items():
                for i in range(count):
                    self.add(f"{name}-{i + 1}", kind, [name])

    @staticmethod
    def member(f):
        return list(f.get("groups") or []) + ([f["group"]] if "group" in f else [])

    def add(self, name, kind, groups):
        self.fixtures[name] = kind
        for g in dict.fromkeys(groups):
            self.groups.setdefault(g.lower(), []).append(name)

    def resolve(self, targets):
        chosen = set()
        for t in targets:
            if t in self.fixtures:
                found = [t]
            else:
                found = list(self.fixtures) if t == "all" else self.groups.get(t.lower()) or [f for f, k in self.fixtures.items() if k == t]
            if not found:
                raise ValueError(f"no such fixture or group: {t!r}")
            chosen.update(found)
        return [f for f in self.fixtures if f in chosen]

    def missing(self):
        short = [f"{n}: wanted {c} x {k}, found {len(self.groups.get(n, []))}" for n, (k, c) in ROWS.items() if len(self.groups.get(n, [])) < c]
        return short + [f"{n}: missing" for n in SINGLES if n not in self.fixtures]


def peak(spans):
    """Most spans that overlap at one moment, and when."""
    best = at = now = 0
    for t, d in sorted([(round(a), 1) for a, _ in spans] + [(round(b), -1) for _, b in spans]):
        now += d
        if now > best:
            best, at = now, t
    return best, at


def check(file, rig, tracks):
    show, errors = yaml.safe_load(file.read_text()), []
    music = show.get("music")
    track = tracks.get(music["track"]) if music else None
    if music and not track:
        return show, [f"unknown track {music['track']!r}"], [], ""
    start = millis(music.get("at", 0)) if music else 0
    beat = 60000 / track["bpm"] if track else 500.0
    events, flashes, flames, rockets = [], set(), [], []
    for number, cue in enumerate(show["cues"], 1):
        try:
            kind = cue["type"]
            if kind not in TYPES:
                raise ValueError("type not allowed here")
            if "beat" in cue and not track:
                raise ValueError("uses beat: without music:")
            at = start + beat_at(track, cue["beat"]) if "beat" in cue else millis(cue["at"])
            at -= millis(cue.get("lead", 0))
            every = cue["every-beats"] * beat if "every-beats" in cue else millis(cue.get("every", 0))
            count = int(cue.get("repeat", 1))
            if (count > 1) != (every > 0):
                raise ValueError("repeat and every belong together")
            for value in [cue.get("color")] + list(cue.get("colors") or []):
                if value is not None and not re.fullmatch(r"#[0-9a-fA-F]{6}", str(value)):
                    raise ValueError(f"colour {value!r} is not #rrggbb")
            for key in ("duration", "time", "period", "flight", "rate"):
                if key in cue:
                    millis(cue[key], beat)
            if kind == "screens" and cue.get("show") not in SCREENS:
                raise ValueError(f"screens have no {cue.get('show')!r} (quote \"off\")")
            if kind == "headline" and any(set(cue.get(k) or ("ro", "en")) != {"ro", "en"} for k in ("title", "subtitle")):
                raise ValueError("needs ro and en")
            row, action, pattern = [], None, cue.get("pattern", "all")
            if kind in ("fixture", "flash"):
                if pattern not in PATTERNS:
                    raise ValueError(f"unknown pattern {pattern!r}")
                action = "flash" if kind == "flash" else cue["action"]
                row = rig.resolve(cue.get("targets") or [cue["target"]])
                for f in row:
                    if action not in ACTIONS[rig.fixtures[f]]:
                        raise ValueError(f"{rig.fixtures[f]} has no {action!r} (quote \"on\" and \"off\")")
                if cue.get("shell", "peony") not in SHELLS:
                    raise ValueError(f"unknown shell {cue['shell']!r}")
                if kind == "fixture" and action != "off" and (action in ("strobe", "flash") or any(f.startswith(("strobe", "blinder")) for f in row)):
                    raise ValueError("strobes and blinders only through the flash cue: it skips players who turned effects off")
            for step in range(count):
                t = at + step * every
                if t < 0:
                    raise ValueError("starts before the show")
                events.append((t, kind, cue))
                for f in select(row, pattern, step):
                    if action == "flash":
                        flashes.add(round(t))
                    elif action in ("fire", "hold"):
                        flames.append((t, t + millis(cue.get("duration", "0.6s" if action == "fire" else "3s"), beat)))
                    elif action in ("launch", "comet", "mine"):
                        rockets.append((t, t + millis(cue.get("flight", cue.get("lead", "1.4s")), beat)))
        except (ValueError, KeyError, TypeError) as e:
            errors.append(f"cue {number} ({cue.get('beat', cue.get('at'))} {cue.get('type')}): {e}")
    events.sort(key=lambda e: e[0])
    length = millis(show["duration"]) if "duration" in show else events[-1][0] + 1000
    if track and length < start + millis(track["length"]):
        errors.append("ends before the music does")
    if events[-1][0] >= length:
        errors.append(f"last cue at {events[-1][0] / 1000:.2f} s, the show ends at {length / 1000:.2f} s")
    # The cues that run even when the server was late: they leave the stage the way the show found it.
    tail = [(k, c) for t, k, c in events if t >= length - 2500 and c.get("always")]
    if not any(k == "blackout" for k, _ in tail):
        errors.append("no blackout with always: true in the last 2.5 s")
    if any(k == "time" for _, k, _ in events) and not any(k == "time" and c.get("reset") for k, c in tail):
        errors.append("moves the sun but never gives it back (time, reset: true, always: true)")
    hz = max((sum(1 for b in flashes if a <= b < a + 1000) for a in flashes), default=0)
    if hz > FLASHES:
        errors.append(f"{hz} flashes within one second, the limit is {FLASHES}")
    burn, when = peak(flames)
    if burn > FLAMES:
        errors.append(f"{burn} flames at once at {when / 1000:.1f} s, the limit is {FLAMES}")
    note = f"{int(length // 60000):2}:{length % 60000 / 1000:04.1f} {len(events):5} cues | flames {len(flames):3}, {burn:2} at once | " \
           f"fireworks {len(rockets):3}, {peak(rockets)[0]:2} in the air | flashes {len(flashes):3}, {hz}/s"
    return show, errors, events, note


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("stage", nargs="?", default="shows/arena", type=pathlib.Path)
    parser.add_argument("--timeline", metavar="SHOW", help="also print every cue of this show with its time")
    args = parser.parse_args()
    tracks = (yaml.safe_load((args.stage / "tracks.yml").read_text()) or {}).get("tracks", {})
    rig = Rig(args.stage)
    print(f"rig: {rig.source} ({len(rig.fixtures)} fixtures)")
    bad = rig.missing()
    for line in bad:
        print("  MISSING", line)
    bad = len(bad)
    for file in sorted((args.stage / "shows").glob("*.yml")):
        show, errors, events, note = check(file, rig, tracks)
        bad += len(errors)
        print(f"{'FAIL' if errors else 'ok  '} {show['id']:15} {note}")
        for e in errors:
            print("    ", e)
        if args.timeline == show["id"]:
            for t, kind, cue in events:
                rest = {k: v for k, v in cue.items() if k not in ("at", "beat", "type", "repeat", "every", "every-beats")}
                print(f"  {int(t // 60000)}:{t % 60000 / 1000:05.2f} {kind:9} {rest}")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
