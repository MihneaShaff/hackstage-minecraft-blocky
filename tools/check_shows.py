#!/usr/bin/env python3
"""Checks the act shows before they go on a server: python3 tools/check_shows.py [--timeline act-tigaia [--stage arena]]

NibiruEvents reports a wrong target or action only when the cue runs, in front of the audience. This reads the same files with
the same rules, plays every act on every stage of programme.yml and also checks what the engine does not: flash rate, how
much burns at once, and that nothing outlives the song. Needs PyYAML.
"""
import argparse
import pathlib
import re
import sys

import yaml

RES = pathlib.Path(__file__).resolve().parents[1] / "plugins/nibiru-events/plugin/src/main/resources"
BEAM = {"on", "off", "move", "sweep", "color", "dimmer", "strobe"}
ACTIONS = {"flame": {"fire", "hold", "off"}, "co2": {"blast", "off"}, "firework": {"launch", "comet", "mine", "off"}, "smoke": {"haze", "off"},
           "laser": BEAM | {"scan", "cone", "tunnel"}, "light": BEAM | {"flash"}, "sparkular": {"fountain", "off"}, "confetti": {"burst", "off"},
           "streamer": {"fire", "off"}, "water": {"fountain", "off"}}
SHELLS = {"peony", "chrysanthemum", "willow", "palm", "ring", "heart", "nibiru", "crossette", "strobe", "crackle", "salute"}
PATTERNS = {"all", "chase", "chase-back", "bounce", "alternate", "inside-out", "outside-in", "halves", "random"}
COLORS = {"classic", "white-hot", "white", "warm", "cold", "red", "orange", "amber", "yellow", "lime", "green", "cyan", "blue", "uv", "purple",
          "magenta", "pink", "nibiru", "gold"}
FLASHES = 3   # in any one second (WCAG 2.3.1)
FLAMES = 12   # jets burning at the same time
ROCKETS = 12  # shells in the air at the same time


def millis(raw, beat=500.0):
    if isinstance(raw, (int, float)):
        return raw * 1000.0
    text = str(raw).strip().lower().replace(" ", "")
    if m := re.fullmatch(r"(\d+(?:\.\d+)?)(?:b|beats)", text):
        return float(m[1]) * beat
    if re.fullmatch(r"\d+(\.\d+)?", text):
        return float(text) * 1000
    unit = {"ms": 1, "t": 50, "s": 1000, "m": 60000, "h": 3600000}
    parts = re.findall(r"(\d+(?:\.\d+)?)(ms|t|s|m|h)", text)
    if not parts or "".join(a + b for a, b in parts) != text:
        raise ValueError(f"not a duration: {raw!r}")
    return sum(float(a) * unit[b] for a, b in parts)


def beat_at(track, position):
    """Same reading as BeatGrid: 17, 17.3, 17.3.2, drop, drop 2.1."""
    text, bars = str(position).strip().lower(), 0
    if not text[0].isdigit():
        name, _, text = text.partition(" ")
        if name not in track["sections"]:
            raise ValueError(f"unknown section {name!r}")
        bars, text = track["sections"][name] - 1, text.strip() or "1"
    bar, beat, sixteenth = ([int(x) for x in text.split(".")] + [1, 1])[:3]
    if bar < 1 or not 1 <= beat <= 4 or not 1 <= sixteenth <= 4:
        raise ValueError(f"outside the grid: {position!r}")
    return ((bar - 1 + bars) * 4 + beat - 1 + (sixteenth - 1) / 4) * 60000 / track["bpm"]


def select(items, pattern, step):
    """Patterns.select, except random and halves, which take one fixture or one half."""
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
    if pattern == "halves":
        return items[:n // 2] if step % 2 == 0 else items[n // 2:]
    if pattern in ("inside-out", "outside-in"):
        k = step % ((n + 1) // 2)
        return [items[i] for i in {(n - 1) // 2 - k, n // 2 + k} if 0 <= i < n] if pattern == "inside-out" else [items[i] for i in {k, n - 1 - k}]
    return items[:1]


class Rig:
    def __init__(self, *files):
        self.fixtures, self.groups = {}, {}
        for file in files:
            data = yaml.safe_load(file.read_text())
            for name, row in (data.get("arrays") or {}).items():
                for i in range(row["count"]):
                    self.add(f"{name}-{i + 1}", row, [name])
            for name, one in (data.get("fixtures") or {}).items():
                self.add(name, one, [])

    def add(self, name, spec, extra):
        if name in self.fixtures:
            raise SystemExit(f"two fixtures are called {name}")
        self.fixtures[name] = spec["type"]
        for g in [*(spec.get("groups") or []), *extra]:
            self.groups.setdefault(g, []).append(name)

    def resolve(self, targets):
        chosen = set()
        for t in targets:
            found = [t] if t in self.fixtures else self.groups.get(t) or [f for f, k in self.fixtures.items() if k == t]
            if not found:
                raise ValueError(f"no such fixture or group: {t!r}")
            chosen.update(found)
        return [f for f in self.fixtures if f in chosen]


def fit(targets, stage):
    """StageFit: act-heads and so on become the stage's own fixtures; other names only count on the main stage."""
    out = []
    for t in targets:
        if t.startswith("act-"):
            out += (lambda v: v if isinstance(v, list) else [v])((stage.get("rig") or {}).get(t[4:], []))
        elif stage.get("main"):
            out.append(t)
    return out


def peak(spans):
    best = at = now = 0
    for t, d in sorted([(round(a), 1) for a, _ in spans] + [(round(b), -1) for _, b in spans]):
        now += d
        if now > best:
            best, at = now, t
    return best, at


def check_light(rig, stage, light):
    for f in rig.resolve(fit([light["target"]] if isinstance(light["target"], str) else light["target"], {**stage, "main": True})):
        if light["action"] not in ACTIONS[rig.fixtures[f]]:
            raise ValueError(f"{rig.fixtures[f]} has no {light['action']!r} (quote \"on\" and \"off\")")


def check(show, rig, stage, tracks):
    errors, track = [], tracks[show["music"]["track"]]
    beat = 60000 / track["bpm"]
    events, flashes, flames, rockets, used = [], set(), [], [], set()
    for number, cue in enumerate(show["cues"], 1):
        try:
            if cue["type"] != "fixture":
                raise ValueError("act shows use fixture cues only")
            at = beat_at(track, cue["beat"]) if "beat" in cue else millis(cue["at"])
            at -= millis(cue.get("lead", 0))
            every = cue["every-beats"] * beat if "every-beats" in cue else millis(cue.get("every", 0))
            count = int(cue.get("repeat", 1))
            if (count > 1) != (every > 0):
                raise ValueError("repeat and every-beats belong together")
            for value in [cue.get("color")] + list(cue.get("colors") or []):
                if value is not None and value not in COLORS and not re.fullmatch(r"#[0-9a-fA-F]{6}", str(value)):
                    raise ValueError(f"colour {value!r}")
            action, pattern = cue["action"], cue.get("pattern", "all")
            if pattern not in PATTERNS:
                raise ValueError(f"unknown pattern {pattern!r}")
            if cue.get("shell", "peony") not in SHELLS:
                raise ValueError(f"unknown shell {cue['shell']!r}")
            if action == "strobe":
                raise ValueError("no strobes in act shows")
            row = rig.resolve(fit(cue.get("targets") or [cue["target"]], stage))
            for f in row:
                if action not in ACTIONS[rig.fixtures[f]]:
                    raise ValueError(f"{rig.fixtures[f]} has no {action!r} (quote \"on\" and \"off\")")
            for step in range(count):
                t = at + step * every
                if t < 0:
                    raise ValueError("starts before the song")
                if row:
                    events.append((t, cue, step))
                for f in select(row, pattern, step):
                    used.add(f)
                    if action == "flash":
                        flashes.add(round(t))
                    elif action in ("fire", "hold") and rig.fixtures[f] == "flame":
                        flames.append((t, t + millis(cue.get("duration", "0.6s"), beat)))
                    elif action in ("launch", "comet", "mine"):
                        rockets.append((t, t + millis(cue.get("lead", "1.4s")) + 1000))
        except (ValueError, KeyError, TypeError) as e:
            errors.append(f"cue {number} ({cue.get('beat', cue.get('at'))} {cue.get('target')}): {e}")
    events.sort(key=lambda e: e[0])
    length = millis(track["length"])
    if events and events[-1][0] >= length:
        errors.append(f"last cue at {events[-1][0] / 1000:.2f} s, the song ends at {length / 1000:.2f} s")
    out = set(rig.resolve(fit(stage["dark"], {**stage, "main": True}))) if stage.get("dark") is not None else used
    if stage.get("main") and (left := {f for f in used - out if rig.fixtures[f] in ("light", "laser")}):
        errors.append(f"still lit after the song, add them to dark: {sorted(left)}")
    hz = max((sum(1 for b in flashes if a <= b < a + 1000) for a in flashes), default=0)
    if hz > FLASHES:
        errors.append(f"{hz} flashes within one second, the limit is {FLASHES}")
    burn, when = peak(flames)
    if burn > FLAMES:
        errors.append(f"{burn} flames at once at {when / 1000:.1f} s, the limit is {FLAMES}")
    if peak(rockets)[0] > ROCKETS:
        errors.append(f"{peak(rockets)[0]} shells in the air, the limit is {ROCKETS}")
    return errors, events, f"{length / 1000:5.1f} s {len(events):4} cues | flames {len(flames):3}, {burn:2} at once | fireworks {len(rockets):3} | flashes {len(flashes):2}, {hz}/s"


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--timeline", metavar="SHOW", help="also print every cue of this show with its time")
    parser.add_argument("--stage", default="arena")
    args = parser.parse_args()
    programme = yaml.safe_load((RES / "programme/programme.yml").read_text())
    tracks = yaml.safe_load((RES / "programme/tracks.yml").read_text())["tracks"]
    rig = Rig(RES / "fixtures.yml", RES / "programme/fixtures.yml")
    shows = {s["id"]: s for s in (yaml.safe_load(f.read_text()) for f in sorted((RES / "shows/programme").glob("*.yml")))}
    bad = 0
    for act, spec in programme["acts"].items():
        for show in [*spec["shows"], *([spec["encore"]] if spec.get("encore") else [])]:
            if show not in shows:
                print(f"FAIL {act}: no show {show}")
                bad += 1
        if not (RES / "screens" / spec["picture"]).is_file():
            print(f"FAIL {act}: no picture {spec['picture']}")
            bad += 1
    for name, stage in programme["stages"].items():
        for look in stage.get("calm") or []:
            for light in look:
                try:
                    check_light(rig, stage, light)
                except ValueError as e:
                    print(f"FAIL {name}, calm look: {e}")
                    bad += 1
    for show in shows.values():
        for name, stage in programme["stages"].items():
            errors, events, note = check(show, rig, stage, tracks)
            bad += len(errors)
            if errors or name == "arena":
                print(f"{'FAIL' if errors else 'ok  '} {show['id']:18} {name:12} {note}")
            for e in errors:
                print("    ", e)
            if args.timeline == show["id"] and args.stage == name:
                for t, cue, step in events:
                    print(f"  {t / 1000:6.2f} {cue['target']:12} {cue['action']:9} step {step}")
    print(f"{len(shows)} shows on {len(programme['stages'])} stages, {bad} problems")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
