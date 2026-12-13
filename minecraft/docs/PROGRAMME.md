# The programme on stage

The acts of the daily timetable really perform: they walk on, sing their own song, talk to the crowd, bow and leave. Between acts the
stage stays softly lit. On the main stage a host also runs [sponsored moments](#sponsored-moments), and players can buy
[their own show](YOUR-SHOW.md).

## What happens on a stage

| | |
|---|---|
| ![50 de Bani on Arena A with the NPC crowd](img/programme/act-50-de-bani-crowd.jpg) | ![On the runway in the hook](img/programme/act-50-de-bani-runway.jpg) |
1. The hours come from NibiruUI: `festival.yml` (`shows:`) and `state.yml`, so Start and End in `/backstage` work here too. This module only
   reads them, again whenever the files change. The `place` there is the stage id here.
2. When an act goes live and somebody is near, the artist walks on from the wings, says hello and plays. Nobody within 80 blocks: the act rests
   and costs nothing. Who arrives later finds the artist already playing.
3. During the song the artist follows its sections: verse at the microphone, hook or drop out on the runway, break to the side; a DJ stays at
   the desk. Flames, lights and screens follow the bars of the song, the NPC crowd dances on the beat and jumps on the hooks.
   The screens carry the artist's picture while they are on, and go back to their own playlist as soon as the artist has left the deck.
4. Between two songs there are a few lines as a speech bubble and above the hotbar. Near the end of the slot comes the encore, if there is one,
   then a bow, a goodbye and the way back.
5. An organiser's show on Arena A goes first: the act leaves the stage and comes back after it.

| Stage id | Where | Size |
|---|---|---|
| `arena` | Arena A, anchor `stage_front` | full rig, LED screens, 26 NPCs |
| `centralstage` | Central Stage | its six fixtures, 12 NPCs |
| `beach`, `chess`, `foodcourt`, `ferriswheel`, `planets` | small travelling deck with two speakers, anchors `prog_*` | heads, sparks, paper, 8 NPCs |
| `disco` | next to Nibi at the silent disco | heard within 22 blocks, 6 NPCs |

Commands, for organisers:

| Command | Effect |
|---|---|
| `/ne program status` | what every stage does now and what comes next |
| `/ne program list` | the next 24 hours, what is on, what was skipped |
| `/ne program start <act>` | the act goes on now, for as long as the timetable gives it |
| `/ne program skip <act>` | ends it, or takes its next run out |
| `/ne program stop [act]` | bow and off; without an act, everybody |
| `/ne program next` | ends what is on and brings the next act of the timetable |
| `/ne program on`, `off` | follow the timetable or not. Remembered over restarts |

### Files in `plugins/NibiruEvents/programme/`
- `programme.yml`: `stages` (anchor, audience zone or radius, marks, way in, speaker, screens, `rig`, `kit`, crowd, calm looks) and `acts` (model,
  colours, `shows`, `encore`, what they say). An act the timetable has and the file doesn't gets `other-acts`.
- `fixtures.yml`: the small stages' lamps and sparks, added to the main `fixtures.yml`. `tracks.yml`: written by the composer script.
- `shows/programme/act-*.yml`: one show per song, in the format of [SHOW-ENGINE.md](SHOW-ENGINE.md).
- `arena.yml`: Arena A's own crowd and the music between the acts (below). `lightshows.yml`: the light shows of [Your show](YOUR-SHOW.md#light-shows).

An act's show names **parts of a rig**, not fixtures: `act-heads`, `act-wash`, `act-sparks`, `act-ice`, `act-fire`, `act-flash`, `act-laser`,
`act-sky`, `act-paper`. The stage's `rig` says what they are there; a part it doesn't have falls out. Fixtures of Arena A may be named too and
count only on Arena A. So one file plays on every stage, and moving an act in the timetable needs no other change.

`python3 tools/check_shows.py` checks every act show on every stage: unknown targets, sections the song doesn't have, more than 3 flashes a
second, more than 12 flames at once. Today: 0 problems, at most 2 flashes a second.

Don't use `dimmer` for a soft light: beams multiply the colour with it and look like dark smoke by day. Pick another colour.

## Arena A between the acts

Code: `ro.nibiru.events.arena.ArenaService`. Config: `programme/arena.yml` (one marked section, owned by this module).

- **The crowd lives there.** When a player comes within 96 blocks of the stage, about 60 NPCs appear in front of it: 46 packed towards
  the pit, 12 further back inside the funnel of bars, 4 of them on somebody's shoulders at the back. One in three holds up a light
  stick (end rod) or a phone. They dance to whatever plays: an act, a player's show or the music between the acts, cheer on the
  drops, and stand still during a sponsored moment or an organiser's show. They go 30 s after the last player has left. They don't
  walk and don't use pathfinding; a dance is a pose, a turn or a short hop.
- **They keep out of** the bridge (runway X −19…−15) and its end (B-stage), the way to the stage pass, the crew lane (X −30…−26), and
  two walkways (`keep-out` boxes). An act or a player's show on Arena A uses this crowd instead of bringing its own.
- **Music between the acts.** When no act, no player's show, no sponsored moment and no organiser's show is on, the nine songs of the
  programme play shuffled (each once before any again, never the same twice in a row), 0.8 s apart, for the players in the arena's
  audience zone (`mainstage`). The sound comes from the stage and fades with distance (16 × `volume` = 80 blocks). It stops at once
  when an act or show begins, and for a player who leaves the zone.
- **Late arrivals:** a sound can't start in the middle in Minecraft. Who walks in gets the song from the top on the next bar, in time
  with the crowd; in the last 15 s they wait for the next song, which starts for everybody at once.
- `/ne program status` ends with a line on the arena: how many people, what plays, how many light shows.

## Sponsored moments
A host runs on, the brand takes the screens, the crowd plays for points for about 20 seconds, the winners go on the screens, the host runs off.
20 to 40 seconds together. During an act it waits for the end of the song; the artist steps back and goes on afterwards.

| | |
|---|---|
| ![Bubble rain](img/programme/moment-rain.jpg) | ![Parcel cannon](img/programme/moment-cannon.jpg) |
| ![Crowd photo](img/programme/moment-photo.jpg) | ![Gold rain](img/programme/moment-gold.jpg) |
| ![A moment between two songs of an act](img/programme/moment-between-songs.jpg) | |

| Mechanic | The crowd | Settings |
|---|---|---|
| `rain` | walks into things that fall from the sky | `items`, `size`, `fall`, `per-second`, `length` |
| `cannon` | stands in the circle where the parcel will land | `items`, `flight`, `shot-every`, `length` |
| `photo` | strikes the pose before the flash: `jump`, `sneak`, `wave` | `shots` |

Everything is in `programme/moments.yml`; brands are ids of `brands.yml` and no brand is named in the code. `every: 15m` starts the next one by
itself while somebody is at the stage, `0` only by hand. Points: `points-each` per catch, at most `most` per player and moment, inside the daily
cap. Our five moments use the fictional brands of the resort.

`/ne moment list`, `/ne moment start <id>`, `/ne moment stop`. What it measured (runs, people there, people who played, catches, points) is a
section of [`/ne report <brand>`](BRAND-REPORTS.md).

## Songs
`tools/make_act_tracks.py` composes nine original loops (75-80 s each), one per act plus "Restul", the encore of 50 de Bani. Every sound is
computed (`tools/music/synth.py`), nothing is sampled and no melody is borrowed. Run it on the host, where numpy and libvorbis are:

```bash
tools/rt sh 'python3 tools/make_act_tracks.py --stats'          # all songs; --only tigaia,restul for some
```

It writes `resourcepack/assets/nibiru/sounds/music/act_*.ogg` (32 kHz mono, about 0.5 MB each, 4.6 MB together), their entries in
`sounds.json` and `programme/tracks.yml`. One table in the script holds tempo and sections, so shows and music can't disagree.

| Track | Style | BPM | Sections (first bar) |
|---|---|---|---|
| `act-wiz-cafealifa` | lo-fi with waves and a coffee spoon | 88 | intro 1, verse 5, hook 9, break 17, hook2 21, out 25 |
| `act-playboi-carti` | rage trap on a chess board | 150 | intro 1, verse 9, drop 17, break 33, drop2 37 |
| `act-tigaia` | boom-bap, a frying pan for a ride cymbal | 94 | intro 1, verse 3, hook 11, break 19, hook2 23 |
| `act-don-tolanit` | slow, sliding R&B | 72 | intro 1, verse 3, hook 11, break 15, hook2 17 |
| `act-lil-auzi` | minimal house; twice somebody takes your headphones off | 122 | intro 1, groove 9, drop 17, break 25, drop2 33 |
| `act-asap-imediat` | drill on a waiting-room clock | 142 | intro 1, verse 5, drop 13, break 29, drop2 33 |
| `act-50-de-bani` | orchestra and a cash register | 96 | intro 1, verse 5, hook 9, verse2 17, hook2 25 |
| `act-restul` | festival house, the encore | 128 | intro 1, build 5, drop 9, break 25, drop2 33 |
| `act-bad-bunica` | dembow with accordion and pot lids | 98 | intro 1, verse 5, hook 13, break 21, hook2 25 |

All choruses sit between -10.9 and -11.9 dB RMS, so no act is louder than another.

## Artists
`models/acts/` holds the eight acts and the host, see its [README](../models/acts/README.md).
