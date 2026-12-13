# Music sync

Shows can be written **on the music**, in bars and beats like in a DAW, instead of in seconds. The engine turns every position into an exact time from the track's tempo, so a flame chase on every beat stays on the beat for the whole song.

Code: `ro.nibiru.events.api.music` (`BeatGrid`, `Track`, `MusicService`), `ShowLoader` · Config: `plugins/NibiruEvents/tracks.yml`.

## `tracks.yml`

```yaml
tracks:
  demo-128:
    name: "Demo 128 BPM"
    artist: demo-orbit              # optional, used on the IMAG side screens
    sound: nibiru:music.demo_128     # sound key in the resource pack
    bpm: 128
    offset: 0ms                      # where bar 1, beat 1 sits in the audio file
    beats-per-bar: 4
    length: 1m
    sections: {intro: 1, build: 9, drop: 17, outro: 25}   # name -> first bar
```

Get `bpm`, `offset` and the sections from the artist's project file, or measure them in a DAW (Ableton, FL Studio, Reaper): put the audio on the grid, find the first downbeat, and note where the drops start. `offset` covers silence or a beat-less intro at the start of the file.

The songs of the [programme](PROGRAMME.md#songs) are in `programme/tracks.yml`, written by `tools/make_act_tracks.py`. They are added to these; an id that exists in `tracks.yml` wins.

## In a show

```yaml
music:
  track: demo-128
  at: 1s                 # when the track starts, in show time (gives clients a moment)
  volume: 1              # optional
  source: record         # optional: sound category
  metronome: true        # optional: a tick on every beat, for rehearsals

cues:
  - beat: drop 1.1       # bar 1 of the "drop" section, beat 1
    type: fixture
    target: flames
    action: fire
    pattern: bounce
    repeat: 32
    every-beats: 1       # one step per beat (0.5 = eighth notes, 0.25 = sixteenths)
```

- The track itself starts automatically at `music.at`, as a `sound` cue.
- **Positions:** `17` (bar 17), `17.3` (bar 17, beat 3), `17.3.2` (second sixteenth of that beat), `drop` (start of the section), `drop 2.3` (bar 2 of the section, beat 3). Everything counts from 1, as in a DAW.
- `at:` and `beat:` can be mixed in one show.
- **`every-beats`** repeats a cue on the grid. Each step is computed from the grid in milliseconds, never added up from rounded ticks, so there's no drift after 100 beats.
- **`lead`** starts a cue early, for anything with travel time. With `lead: 1.4s`, a firework launches 1.4 s before the beat and bursts on it ([STAGE-FX.md](STAGE-FX.md#firework--firework-rack)).
- Fixture parameters can be written in beats: `duration: 2b`, `period: 1b`, `rate: 0.25b`.
- Stopping a show (`/ne show stop`, or an event cancelled) also stops its track for the audience.

With the Arena A overlay built, the [runway edges](FOH-CORRIDOR-RUNWAY.md) follow the same grid. The generated track sound cue stores `_music_ms` so the chase can account for pre-roll without relying on the metronome.

## How tight is the sync?

- Shows run on the clock (`Instant`), not on tick counts. Server lag doesn't make the show drift. A late cue fires as soon as possible, or is skipped beyond the catch-up window ([SHOW-ENGINE.md](SHOW-ENGINE.md#catch-up-rule)).
- Cue times are rounded to the server tick (50 ms), so the error is up to ±25 ms. That is below what people notice between sound and light (about ±40 ms).
- Audio and visuals reach each player through the same connection, so a player with 150 ms of ping gets both 150 ms late and **still sees them in sync**.
- Limit: Minecraft can't start a sound from the middle. A player who joins after the track started doesn't hear it until the next show. Events arm their show at WARMUP, so the audience is in place before the track starts.

## Checking sync without the final track

The demo track points at a vanilla music disc that isn't at 128 BPM, so it can't be used to judge sync. Use `metronome: true`: a hi-hat tick on every beat, higher on beat 1. If the flames land on the ticks, the show is right. Then swap the real track into `sounds.json` and set its `bpm`/`offset`.
