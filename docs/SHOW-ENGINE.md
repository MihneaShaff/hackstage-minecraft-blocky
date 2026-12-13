# Show engine

A **show** is a timeline of **cues**: "at 0:35, flash the screen, fire the pyro, launch fireworks". Shows are YAML files in `plugins/NibiruEvents/shows/` (subfolders are fine). They reload with `/ne reload`.

Code: `SimpleShowService`, `ActivePlayback`, `ShowLoader`, `BuiltinCues`, `FixtureCues` · API: `ShowService`, `CueHandler`.

Shows can also be written in bars and beats against a track: see [MUSIC-SYNC.md](MUSIC-SYNC.md). Use `fixture` and `preset` cues to drive stage gear. See [STAGE-FX.md](STAGE-FX.md).

## File format

```yaml
id: artist-reveal-demo          # defaults to the file name
name: "Artist reveal - demo"
loop: false                     # true repeats the timeline until stopped
duration: 1:30                  # optional, always extends past the last cue
music:                          # optional: sync to a track from tracks.yml (MUSIC-SYNC.md)
  track: demo-128
  at: 1s

cues:
  - at: 0:35                    # when (see time formats)
    type: fx                    # what (see cue types)
    effect: nibiru:flame_jet    # ...the rest are the cue's parameters
    anchors: [pyro_left, pyro_right]
    height: 9
    repeat: 4                   # optional: fire 4 times...
    every: 1.5s                 # ...1.5s apart
    always: true                # optional: never skip, even when late

  - beat: drop 1.1              # instead of "at": a position in the track (needs music:)
    type: fixture
    target: flames
    action: fire
    repeat: 8
    every-beats: 0.5            # repeat on the beat grid
    lead: 0.2s                  # optional: start this much earlier
```

- Cues are sorted by `at`, so the order in the file doesn't matter.
- `repeat` and `every` (or `every-beats`) expand into separate cues at load time. Each copy gets a `_step` parameter (0, 1, 2...), which fixture patterns use.
- With `music:`, every cue also gets `_beat_ms` (the beat length), and cues with `lead` get `_lead_ms`. Names starting with `_` are reserved.
- Text fields use [MiniMessage](https://docs.advntr.dev/minimessage/format.html). `<player>` is the viewer's name in `message`/`actionbar`.

### Time formats

| Written | Means |
|---|---|
| `12` or `12.5` | seconds |
| `0:35.5` | minutes:seconds. Use the timestamps from the audio track. |
| `1m30s`, `2.5s`, `500ms`, `1h` | units |
| `40t` | game ticks (1 tick = 50 ms) |

## Playback and sync

- A playback has a `startsAt` instant. The current position is `(now − startsAt) / 50 ms`. When the server lags, the show catches up instead of drifting.
- When `startsAt` is in the future, the playback is **armed**: it waits, then fires cue 0 on time. Events arm their show at WARMUP.
- **Audience** is evaluated at every cue. For events it's everyone in the venue zone. For `/ne show play` rehearsals it's everyone online.

### Looping a show

Set `loop: true` at the top of the file. The default is `false`. The effective duration sets the loop length. Set it explicitly for a precise musical loop and leave room for the last cue. The loader always allows at least one 50 ms interval after the last cue. With no explicit duration it also allows for the track length.

Each lap starts on the original clock grid. Skipped laps after a long pause do not replay in a rush. The track stops at the boundary, then restarts at `music.at`. A metronome beat exactly at the track end belongs to the next lap. Pattern steps restart at zero. Held beams stay on across laps, so add a `blackout` near the end for a clean visual reset. `/ne show stop` ends playback; a show with a `time` cue resets the audience's sky when it ends or is stopped. A scheduled loop remains live until stopped or cancelled. Reload stops existing playbacks.

### Calling a preset

Define simultaneous actions under [presets in fixtures.yml](STAGE-FX.md#presets-and-live-console). The following cue fires the bundled flame and blinder chase on eight beats.

```yaml
- beat: build 1.1
  type: preset
  name: ignition
  repeat: 8
  every-beats: 1
```

### Catch-up rule

A cue later than `show.catch-up-window` (config, default `2s`) is **skipped**. That prevents a burst of 50 effects after a lag spike or a restart mid-show. Cues with `always: true` still run. Use it for anything that changes the player's state, such as `teleport` between scenes or `time reset`. The log reports how many cues were skipped when a show ends.

## Cue types

| Type | Parameters | Notes |
|---|---|---|
| `fx` | `effect` (id), `anchor` or `anchors: [..]`, plus any effect parameters | Runs an effect at each anchor for the audience. Effects and their parameters: [EFFECTS.md](EFFECTS.md). |
| `title` | `title`, `subtitle`, `fade-in` (0.5s), `stay` (3s), `fade-out` (0.5s) | Replaces any title on screen, including `screen_flash`. |
| `actionbar` | `text` | |
| `message` | `text` | Chat. Supports `<click:open_url:'...'>` for ticket links. |
| `sound` | `sound` (key), `volume` (1), `pitch` (1), `source` (`record`), `anchor` (optional) | Without `anchor` the sound plays "in the headphones"; with one it plays positionally. Sounds come from the [resource pack](RESOURCE-PACK.md#sounds). |
| `stopsound` | `sound` (optional) | Stops one sound, or every sound when no key is given. |
| `teleport` | `anchor`, `spread` (3) | Moves the audience to another scene (Fortnite-style transitions). **Use `always: true`.** |
| `time` | `value` (ticks: 6000 noon, 18000 midnight) or `reset: true` | Per-player sky time. The world and NibiruCore's locked noon stay untouched. |
| `command` | `command` | Runs a console command. With `{player}`, it runs once per audience member. This is the integration hook for other plugins. |
| `fixture` | `target` or `targets: [..]`, `action`, `pattern` (`all`), plus action parameters | Drives any of the ten fixture types. Actions, parameters and patterns: [STAGE-FX.md](STAGE-FX.md#cue). |
| `preset` | `name` | Runs a named list of fixture actions for the show audience. Repeat, beat length and lead apply to all rows. |
| `blackout` | none | Switches every fixture off. Also happens automatically when a show ends (`fixtures.blackout-on-show-end`). |

### Adding a cue type (Java)

```java
NibiruEvents.api().shows().registerCueHandler("bossbar", (cue, ctx) -> {
    String text = cue.requireString("text");
    ctx.audience().players().forEach(p -> /* ... */);
});
```

Document every new cue type in the table above.

## Writing a show: workflow

1. Sketch the beats against the track. Write the timestamps as `m:ss.s`.
2. Place the anchors on the build: `/ne anchor set pyro_left` while standing on the spot.
3. Test each effect alone: `/ne fx nibiru:flame_jet`.
4. Rehearse the whole show: `/ne show play <id>`. Stop it with `/ne show stop`. Edit the YAML, run `/ne reload`, repeat.
5. Schedule it as an event: [EVENTS.md](EVENTS.md).

Shows in `shows/programme/` belong to the [artists of the timetable](PROGRAMME.md): their targets `act-*` are parts of the rig of whatever stage the artist is on. Played with `/ne show play` those cues find nothing, so use `/ne program start <act>`.

## Demo shows

| Show | Length | What it shows off |
|---|---|---|
| `artist-reveal-demo` | 1:30 | Night sky, intro track, smoke and sweeping lasers as the teaser, a 5-4-3-2-1 countdown, then the **reveal**: white flash, artist name title, flame jets, firework barrage, confetti and spark fountains. Ends with a chat call to action carrying a ticket link. |
| `concert-demo` | 3:00 | Arena opening with lasers and pyro, then a fade to **space** (teleport), a fade to **ocean** (teleport), and a finale back in the crowd with fireworks and confetti. The scene anchors are placeholders until those scenes are built. |
| `main-stage-demo` | 0:30 | Roof, towers, pit, runway and live IMAG flashes. Includes strobes and 64 rehearsal clicks. [FOH controls](FOH-CORRIDOR-RUNWAY.md) can loop it. |
| `mega-demo` | 1:01 | All ten fixture types at 128 BPM. Haze and sweeps lead into a flame chase, a CO2 drop, paper and ribbons, cold sparks, water arcs and shaped fireworks. Includes strobe effects. |
| `pyro-demo` | 1:01 | The stage rig on a 128 BPM grid with a metronome: moving heads sweeping through the intro, a strobe that speeds up in the build, then the **drop** with CO2, flames, blinders, a fan laser and fireworks bursting on beat 1, a flame bounce on every beat, and a willow, crossette and salute finale. |
