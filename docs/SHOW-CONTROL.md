# Show control

How the main stage show is started, controlled and changed. Shows are played by NibiruEvents; the page, the LED screens and
the flash limit are part of [NibiruUI](../plugins/nibiru-ui/README.md) 0.3.0.

## Run a show
1. Open `/menu` > **Backstage** > **Show control**, or right-click the light desk at the FOH.
2. Press **START**. `arena-main` runs by itself for 3:24 and leaves the stage dark and the sky as it was.
3. **STOP** ends it at any moment: music, lights, fire and night sky.

The page is a desk along the bottom of the screen. An open menu looks south, so at the FOH you see the stage above it.

| Button | What it does |
|---|---|
| Show name | Chooses what START plays. Click for the next one |
| Opener, Drop, Calm, Finale, Break | Short looks, one click. They replace each other, never a running show |
| BLACKOUT | Everything off now. The show goes on with its next cue |
| Flames, CO2, Rockets | One pass over the row in the chosen pattern and colour |
| Lasers, Lights, Floor | On until the next click |
| Strobes | Six slow flashes |
| Last row | What the LED screens play |

Everyone with the permission `nibiru.ui.backstage` shares the same desk. From the console: `/nibiru ui show [id]`,
`/nibiru ui stop`, `/nibiru ui screens <idle|bars|wave|drop|off>`.

## Let the programme start it
Give an entry in `festival.yml` the key `show: arena-main`. The show then starts when the entry goes live, and also with
**Start now** in Backstage. Once per run. If another show is already playing, that one stays. The bundled programme does this
for the Arena A headliner at 21:30 **every day**: remove the key if you don't want that. A server that already has a
`festival.yml` keeps its own, so there the key has to be added by hand.

## Install
1. Copy `shows/arena/shows/*.yml` to `plugins/NibiruEvents/shows/`.
2. Merge the entry of `shows/arena/tracks.yml` into `plugins/NibiruEvents/tracks.yml`. Without it `arena-main` doesn't load.
3. Put the sound in the pack: copy `shows/arena/pack/assets/nibiru/sounds/music/` and **merge** the one key of its
   `sounds.json` into the pack's `assets/nibiru/sounds.json`. Replacing that file would silence all effects.
4. `/ne reload`, then `/nibiru ui check`: it names every show, LED screen or light desk that is missing.
5. Look at the light desk and run `/nibiru ui desk`. It has to be a solid block or a barrier, the game reports no click on a
   bare model. The spot is the core point `showdesk`.

## What the shows expect from the stage
Rows in `fixtures.yml`, numbered from one end to the other:

| Type | Rows |
|---|---|
| flame | `flames` 10, `flames-wings` 6 |
| co2 | `co2` 8, `co2-dj` 2 |
| firework | `fireworks` 9 |
| laser | `lasers` 8, `lasers-floor` 6, `laser-center` |
| light | `heads` 16, `heads-side` 8, `heads-floor` 8, `blinders` 4, `strobes` 6, `spots-foh` 2 |

The angles assume that anchors face the audience. `heads-1` to `heads-8` mirror `heads-9` to `heads-16`.
`spots-foh` need their own aim in `fixtures.yml` (they point at the stage, from the other side).

LED screens are found by name: every BetterModel model called `stage_screen_*`, whoever places it. Nothing to configure.

## Change or add a show
`python3 tools/check_shows.py` (needs PyYAML) reads the shows like the engine does and fails on unknown rows, actions and
sections, on more than 3 flashes a second, on more than 16 flames at once and on a show that doesn't clean up.
`--timeline arena-main` prints every cue with its time.

Three cue types come from NibiruUI, next to those of NibiruEvents:

```yaml
- {beat: drop 1.1, type: screens, show: drop}                          # idle, bars, wave, drop, off
- {beat: outro 3.1, type: headline, title: {ro: Mulțumim!, en: Thank you!}, subtitle: {ro: "...", en: "..."}, stay: 4}
- {beat: drop 1.1, type: flash, targets: [blinders, strobes], time: 1b, color: "#fff0d0"}
```

A new show needs no restart: `/ne reload` and it is in the list. Give it a proper name in `desk.yml`.

## The music
"Plajă pe Nibiru" is our own: `python3 tools/make_show_track.py` (numpy, soundfile) synthesises it from code, with no samples
and no borrowed melody. 128 BPM, 3:19. The same table writes the arrangement and `tracks.yml`, so the cues can't drift from the
music. Change the script, run it, then run `check_shows.py`.

## Flashing lights
- Every flash, from a show or from the desk, passes one gate: at most 3 a second, and none for players who turned
  "Sounds and titles" off in Settings. They get no titles either.
- The engine's own `strobe` action and the `strobe` animation of the screens go around that gate. Our shows don't use them.
- Flames, lasers and firework bursts come from NibiruEvents and reach everybody.
