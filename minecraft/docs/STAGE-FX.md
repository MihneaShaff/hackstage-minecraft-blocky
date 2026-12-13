# Stage FX for vanilla clients

Run `/ne show play mega-demo` for a 61-second tour of the rig. The first second sets the sky and haze. The metronome then marks 32 bars at 128 BPM. The drop is at 31 seconds. The demo disc is a placeholder, so judge the timing against the clicks. The show includes strobes and bright flashes.

On an existing server, merge the new arrays, fixtures and presets from [fixtures.yml](../plugins/nibiru-events/plugin/src/main/resources/fixtures.yml) into `plugins/NibiruEvents/fixtures.yml`. Install the [updated pack](RESOURCE-PACK.md), check the anchors with `/ne fixture list` and run `/ne reload`. The plugin copies missing demo files on startup. It keeps existing YAML edits.

[Animated frame samples](img/fx/flipbooks.png) · [Dye swatches](img/fx/tints.png) · [Beam and gobo masks](img/fx/optics.png)

A fixture is one piece of stage gear. It sits at a named anchor, belongs to groups and takes actions from a show, a preset or the operator console. Shows use the [music grid](MUSIC-SYNC.md). All ten types work without client mods.

Code: `plugins/nibiru-events/plugin/src/main/java/ro/nibiru/events/fixture/` · API: `ro.nibiru.events.api.fixture` (`FixtureService`, `FixtureDriver`) · Config: `plugins/NibiruEvents/fixtures.yml`.

> The single-shot effects (`fx` cue: `nibiru:flame_jet`, `nibiru:laser`...) still exist and are covered in [EFFECTS.md](EFFECTS.md). Fixtures replace them for real shows: they have state (a laser stays on and moves), they belong to groups, and they follow the music.

## How it looks real

| Technique | Used for | Why |
|---|---|---|
| Animated sprites from our pack (`ItemDisplay` that always faces the camera, client-side movement and growth) | flame body, CO2 cloud, smoke | The client interpolates motion and plays the flipbooks. |
| Display models tinted with `dyed_color` and lit at full brightness (15/15) | laser beams, light cones, lens glow | Near-white pixel ramps take dye tints. Full brightness makes the beam look emissive at night. |
| Volumetric cone: four crossed planes in each of two layers | moving-head beams | Looks like a light beam in haze from most angles. |
| Rotation-only interpolation (beam models start at their source) | `move`, `sweep` | Beams turn smoothly around the fixture, the way a moving head does, and never "slide". |
| Beam clipping (ray trace) | lasers, lights | A beam stops at the first solid block: on the floor, on a wall, on the crowd's ground. |
| **Real light** from a client-side `light` block (sent only to the audience) | flames, lights | A flame jet lights the stage around it. A spot lights the floor where it lands, and the light follows the beam. The world on the server stays unchanged. |
| Directional particles (count 0 = the client moves the particle) | flame sparks, CO2 jet, firework stars | One packet per directional particle, and the client runs the motion. |
| Vanilla firework explosions on hidden entities | firework shells | The client simulates the stars, and each vanilla explosion uses one entity. The custom comet, flash and expanding shell also count against the existing FX limits. Willow, ring and crossette add our own particles on top. |
| Speed of sound | flame, CO2, firework sounds | Each player hears the boom after `distance / 343 m/s`. The back of the crowd sees the burst before they hear it, like at a real festival. |
| Custom sounds in the pack (`nibiru:fx.*`) | all | They point at vanilla sounds for now. Real recordings go in with the same keys ([RESOURCE-PACK.md](RESOURCE-PACK.md#sounds)). |
| BetterModel (optional) | the body of the gear: moving-head yoke, flame unit, laser box | Blockbench models with animations. See [BetterModel](#bettermodel-fixture-bodies). |

Everything visual goes to the **audience only**: per-player particles, entities with `setVisibleByDefault(false)`, and light blocks sent per player. Two shows in two venues don't mix. BetterModel bodies are the exception, because they are stage equipment that everyone sees.

### About shaders

The server can't force a shader pack on players. What we do instead:

- **Now:** full-bright display entities, translucent pixel ramps and real light blocks. That covers most of the "glow at night" look without any client mod.
- **Players with Iris + a shader pack** (Complementary, BSL...) get bloom and volumetric fog on top for free, since our beams are ordinary translucent geometry.
- **Later (open):** core shader overrides inside the resource pack, for example an emissive or additive blend for `nibiru:fx/*` textures. Core shaders change between Minecraft versions and a broken one breaks rendering for everyone, so this needs a test on both 26.3 and 26.4 clients first.

## `fixtures.yml`

```yaml
arrays:                       # a row of identical fixtures between two points
  flames:
    model: fx_flame_unit
    type: flame
    anchor: stage_front
    count: 6                  # -> flames-1 ... flames-6, and a group "flames"
    from: [-30, 0, 1]         # [right, up, forward] from the anchor, in blocks
    to: [30, 0, 1]
    groups: [front, pyro]
    height: 8                 # any other key = default parameter for its actions

fixtures:                     # single fixtures
  laser-center:
    type: laser
    anchor: stage_truss
    offset: [0, 2, 0]
    groups: [truss]
    color: cyan
    beams: 12
    spread: 70
    model: fx_laser_head                  # optional BetterModel body
    # animations: {"on": spin, "off": park}
```

- **Position = anchor + offset.** `offset` is `[right, up, forward]` in the anchor's frame: forward is where the anchor faces (its yaw), right is the right hand when looking that way. If the stage moves, move the anchor with `/ne anchor set <id>` and the whole rig follows. No coordinates live in shows.
- **Targets** in shows and commands: a fixture id (`flames-3`), a row or group (`flames`, `front`, `truss`), a type (`flame`, `laser`...) or `all`. Order = order in the file, which is what `chase` and `bounce` follow.
- Write `"on"` and `"off"` in quotes in YAML. Unquoted, YAML reads them as `true` and `false`.

The original Arena A rig has 6 flame jets and 4 CO2 jets on the stage front, 5 firework racks behind the stage, 4 lasers + 1 fan laser + 8 moving heads on the top truss, and 2 blinders facing the crowd. It also has two paper cannons (`paper`), two ribbon cannons (`ribbons`), two smoke machines (`wings`), two spark fountains (`sparks`) and four water jets (`fountains`).

## Arena A festival rig

`fixtures.flip-beam-models: true` is the default in `config.yml` because the 26.x client renders ItemDisplay item models turned 180 degrees.

Run `/ne show play main-stage-demo` as admin for a 30-second rehearsal for everyone online. [FOH](FOH-CORRIDOR-RUNWAY.md) offers the same rehearsal for the mainstage audience. Warn viewers about short strobe bursts. The demo flashes both IMAG screens on bar nine. Keep the existing 600 global and 150 per-burst display limits. The default configuration now has **138 fixtures** including six on [Central Stage](CENTRAL-STAGE.md). With both stages built, 70 have BetterModel bodies.

| Group | Targets | Suggested actions |
|---|---|---|
| `top` | `roof-heads`, `roof-wash`, `roof-flash`, both crowns | `on`, `sweep`, `off` |
| `towers` | `west-crown`, `east-crown` | `sweep`, `color` |
| `strobes`, `roof-blinders` | Six roof flash banks | `strobe`, `flash` |
| `bottom` | `footlights`, `deck-wash`, `underlip`, `floor-beams`, `pit-wash`, `underpass` | `on`, `flash` |
| `wash`, `beams` | Paired roof and deck rows | `on`, `dimmer`, `move` |
| `uplights`, `bars` | Footlights and under-lip bars respectively | `flash` with `alternate` or `inside-out` |
| `pit` | `pit-wash`, `underlip` | `on`, `color` |
| `runway` | `underpass` lights, `runway-sparks`, `b-sparks`, `runway-ice`, `runway-fire` | Use `off` across the group. Target the light, fountain, blast and fire rows individually. |
| `foh` | `worklights` | `on`, `off` |

The [overlay upgrade](STAGE-OVERLAY.md) merges missing rows when building the legacy Arena A preset. Existing `truss`, `front`, `pyro` and other show targets remain available. The 17 new arrays use `stage-only: true`. They appear in the fixture list at all times. Their 90 fixtures respond only with the expanded overlay built. Restore stops these effects and removes their 34 BetterModel bodies.

## Light-show playlist (Your show)

`programme/lightshows.yml` holds the light shows a player's show on Arena A draws from: seven today, shuffled without repeats. They are
written with the rig parts of [PROGRAMME.md](PROGRAMME.md) (`act-heads`, `act-laser`...) and the presets below (`midnight`, `ignition`,
`ice-drop`, `parade`, `skyline`), on the song's sections and beats. Format and list: [YOUR-SHOW.md](YOUR-SHOW.md#light-shows). A pulse with
a flash or a preset needs at least two beats between two firings.

## Presets and live console

Add a top-level `presets` section to `fixtures.yml`. Each name contains a list of simultaneous fixture actions. Use letters, digits, hyphens and underscores for names.

```yaml
presets:
  rose:
    - {target: flames, action: fire, pattern: bounce, style: pink, duration: 0.75b}
    - {targets: [paper, ribbons], action: burst, colors: [pink, gold], count: 18}
```

Run `/ne preset rose` once or add a cue to a show.

```yaml
- {beat: drop, type: preset, name: rose, repeat: 4, every-beats: 2}
```

Each row gets the same audience, beat length, lead and pattern step. Presets start all their rows together. Use separate cues for a delay between rows. The bundled presets are `midnight`, `ignition`, `ice-drop` and `parade`.

`/ne console` opens a chest menu for players with `nibiru.events.operator` or `nibiru.events.admin`. Left-click a star for a preset or a gear icon for an immediate action. Open a chest icon for the actions of each type in a group. Use the compass to go back and the arrows to change pages. The red block blacks out the rig immediately. The timeline keeps running, so later cues can relight it. Use `/ne show stop` to stop playback.

Live commands use the operator’s world as the audience. A server-console preset uses online players in the fixtures’ worlds. For a venue audience, use a scheduled show.

## Cue

```yaml
- beat: drop 1.1              # or at: 0:45
  type: fixture
  target: flames              # or targets: [flames, co2]
  action: fire
  pattern: chase              # optional, default all
  repeat: 8                   # optional: 8 steps...
  every-beats: 0.5            # ...one every half beat
  height: 10                  # overrides the fixture's default

- beat: outro 7.1
  type: blackout              # everything off (also happens when a show ends)
```

### Patterns

At step N of a repeated cue (`repeat` + `every-beats`), the pattern picks which fixtures fire:

| Pattern | Step 0, 1, 2... (6 fixtures) |
|---|---|
| `all` | all six every step |
| `chase` | 1, 2, 3, 4, 5, 6, 1... |
| `chase-back` | 6, 5, 4... |
| `bounce` | 1→6→1 (ping-pong) |
| `alternate` | odd ones, even ones, odd... |
| `inside-out` | middle pair, then outward |
| `outside-in` | outer pair, then inward |
| `halves` | left half, right half... |
| `random` | one at random (the same every rehearsal, so the show is repeatable) |

## Fixture types and actions

Durations accept every show time format, plus **beats**: `2b` = two beats of the show's track, `0.5b` = an eighth note. Without a track, 1 beat = 0.5 s (120 BPM). Colors are hex (`#ff4fd8`) or stage names: `white`, `warm`, `cold`, `red`, `orange`, `amber`, `yellow`, `lime`, `green`, `cyan`, `blue`, `uv`, `purple`, `magenta`, `pink`, `nibiru`, `gold`.

Use blocks for distances and degrees for angles. On a cannon, `tilt: 0` points up and positive tilt leans forward. `yaw` turns that direction relative to the anchor. Beams use `pitch` instead, with positive values aimed down. Set defaults on the fixture and override them in a cue or preset. `off` cancels a fixture’s running effects.

### `flame` — flame jet

| Action | What |
|---|---|
| `fire` | A burst, 0.6 s by default |
| `hold` | A held flame, 3 s by default |

Choose `style` from `classic` (orange), `orange`, `blue`, `green`, `purple`, `pink` or `white-hot`. An explicit `color` overrides the style. A tapered outer column surrounds a pale core, with a short light flash, sparks and a closing puff.

Adjust `height` (7), `width` (2.5), `duration`, `tilt` (0), `yaw` (0), `intensity` (1, range 0–2), `model` (`nibiru:fx/flame`), `smoke-model` (`nibiru:fx/smoke`), `sound` (`nibiru:fx.flame_burst`), `volume` (4), `light` (15, the real light level at the jet).

### `co2` — CO2 jet

| Action | What |
|---|---|
| `blast` | A white, hissing column that leaves a cold fog at the base |

Parameters: `duration` (1.2s), `height` (9), `intensity` (1, range 0–2), `tilt` (0), `yaw` (0, sideways turn), `model` (`nibiru:fx/co2`), `sound` (`nibiru:fx.co2`), `volume` (5).

### Cannons, fog, water and sparks

| Type | Actions | Controls and defaults |
|---|---|---|
| `confetti` | `burst` or `fire` | `colors: [pink, cyan, purple, gold, white]`, `count` 72, `spread` 7 blocks, `height` 10, `tilt` 14, `yaw` 0, `duration` 6s. Paper tumbles and falls at slightly different speeds. |
| `streamer` | `fire` or `burst` | Same controls as confetti, with `count` 18 and `duration` 7s. Ribbons unroll during launch. |
| `smoke` | `fog`, `haze` or `puff` | `density` 1 (0–2), `duration` 10s, `radius` 9. `low: true` spreads a thick bank along the ground. `haze` defaults to `low: false` for lighter clouds that drift up through the lights. |
| `water` | `jet` or `arc` | `height` 7, `tilt` 0 for a column or 24 for an arc, `yaw` 0, `width` 0.65, `duration` 3s, optional `color` tint. The arc lands at nozzle height. Allow room for the splash and up to 0.8s for the last water to land. |
| `sparkular` | `fountain` or `fire` | `height` 5, `duration` 3s, `tilt` and `yaw` 0, `intensity` 1 (0–2). Cold sparks rise and fall with a repeating crackle. |

In an array, `count` is the number of fixtures. Use `pieces` for the default number of confetti pieces or ribbons per cannon. A cue’s `count` always controls pieces per cannon. Cannons, water and sparks also accept `sound` and `volume`.

### `firework` — firework rack

| Action | What |
|---|---|
| `launch` | A rocket climbs, slowing near the top, and bursts as a `shell` |
| `comet` | The climb only, ending in sparks |
| `mine` | A cone of stars thrown straight from the ground |

Parameters: `shell` (`peony`, `chrysanthemum`, `willow`, `palm`, `ring`, `heart`, `nibiru` (pink star and ring), `crossette`, `strobe`, `crackle`, `salute`), `shape` (a vanilla shape, `BALL`/`BALL_LARGE`/`STAR`/`BURST`/`CREEPER`, overrides the shell), `height` (40 for launches; the main stage rack uses 36), `forward` (blocks toward the anchor's facing, default 0; the main stage rack uses 30, so bursts hang over the front edge of the stage instead of behind the roof), `diameter` (34, clamped to 20 through 40), `flight`, `color` or `colors: [..]`, `fade`, `trail`, `flicker`, `spread` (random horizontal offset of the burst), `volume`.

**Bursting on the beat:** add `lead: 1.4s` to the cue. The show starts the launch 1.4 s early, and the rack uses that lead as its flight time, so the shell bursts exactly on the `beat:` you wrote.

### Custom sky bursts

![Six burst silhouettes](img/fx/bursts.png)

Run `/ne preset skyline` at night and watch from 60 and 120 blocks out. The five racks behind Arena A launch past the roof to about Y 168.5. Each rocket leaves a bright comet trail. A short white core opens into a full-bright, audience-only sprite that expands, falls and fades alongside the vanilla explosion and delayed sound. Willow falls 13 blocks over three seconds. Other shapes drop five blocks over 2.1 seconds. Display view range is 8. Check server entity tracking and client render distance if the back rows lose the effect.

```yaml
- {at: 6s, type: fixture, target: fireworks-3, action: launch, shell: heart, color: pink, diameter: 38, lead: 1.4s}
```

Use `peony`, `chrysanthemum`, `willow`, `crossette`, `ring` or `heart`. The first colour tints the custom sprite. Willow defaults to gold. An explicit `shape` selects a vanilla explosion. Rebuild the eight flipbooks with `python tools/make_bursts.py` (Pillow and NumPy), then run `packZip` and distribute the updated pack. Both `mega-demo` and `main-stage-demo` include sky bursts.

### `laser`

Each ray has a bright core, a wider halo and a spot at the first solid block. A look stays on after its motion finishes. Use `off` to extinguish it. Angles, beam count and colour can be set on the look itself.


| Action | What |
|---|---|
| `on` | Turn on. `color` (green), `beams` (1–32), `spread` (fan width in degrees; 50 when beams > 1), `yaw` (0 = straight at the audience), `pitch` (3, positive = down), `length` (90), `width` (0.07), `glow` (outline, off), `time` (move into position over this time) |
| `fan` | Spread `beams` (10) across `spread` (50 degrees). |
| `sheet` | Dense flat fan. Defaults to 24 beams, 90 degrees wide and `pitch: 1`. Aim it just over the crowd. |
| `tunnel` or `cone` | Rotate a ring around the aim axis. `spread` is the full opening angle (24), `period` one turn (4b), `duration` 8b. |
| `scan` | Start a new sweeping look. Accepts the same motion settings as `sweep`. |
| `off` | Turn off |
| `move` | Move smoothly to `yaw` / `pitch` / `spread` in `time` (1b) |
| `sweep` | Swing between `from-yaw`/`to-yaw` and `from-pitch`/`to-pitch`; one pass = `period` (2b), for `duration` (8b) |
| `color` | Change `color` instantly |
| `strobe` | Blink with `rate` (0.25b) for `duration` (2b) |

### `light` — moving head / spot / blinder

Use `on`, `off`, `move`, `sweep`, `color` and `strobe` as above. Set `gobo: true` on `on` to break the outer cone into stripes. Use `action: dimmer` with `dimmer` between 0 and 1 to change brightness, or set it alongside `color` or `on`. Use `flash` (a short full blast for `time`, 0.25b; on a light that is off, it switches back off afterwards). Defaults: `color` cold white, `pitch` 40, `length` 40, `width` 7 (cone diameter at the end), `lens` (1.2, size of the glowing lens). `light` (12) sets the light level on a block hit and `0` turns it off, as for blinders aimed at the crowd.

## Commands

| Command | What |
|---|---|
| `/ne fixture list` | All fixtures, their anchor (red if missing) and model, plus the groups |
| `/ne fixture <target> <action> [pattern]` | Test a fixture live, for everyone in your world: `/ne fixture flames fire`, `/ne fixture heads on`, `/ne fixture lasers sweep` |
| `/ne preset <name>` | Fire a named preset. |
| `/ne console` | Open the live controls in game as operator or admin. |
| `/ne blackout` | Stop active FX and clear the client lights. |

## BetterModel: fixture bodies

[BetterModel](https://github.com/toxicity188/BetterModel) shows Blockbench models (`.bbmodel`) with animations, using display entities and its own generated resource pack. We use it for the **bodies** of the gear. The effects themselves (beams, flames) stay ours.

Copy the [six fixture models](../models/stagefx/README.md) into `plugins/BetterModel/models/` and run `/bm reload`. Follow [Stage overlay deployment](STAGE-OVERLAY.md#install-and-rebuild) for pack delivery and upgrades. Merge the model keys into any existing `fixtures.yml`, then run `/ne reload`.

| Fixture array or ID | Model | Action clips in addition to idle |
|---|---|---|
| flames | `fx_flame_unit` | fire, hold |
| co2 | `fx_co2_jet` | blast |
| fireworks | `fx_firework_rack` | launch |
| lasers, laser-center | `fx_laser_head` | on, strobe |
| heads | `fx_moving_head` | on, sweep, strobe |
| blinder-left, blinder-right | `fx_blinder` | on, flash |

Models with a resolvable anchor loop `idle` once mounted. The original 30 fixture bodies appear at load, even with the overlay off. Reload closes the previous trackers before creating replacements. Players joining the world also see the bodies.

Actions play the clip with the same name unless remapped with a fixture's `animations` map. For example, a custom model can specify `animations: {"on": spin, "off": park}`. The clips for `on`, `sweep`, `strobe` and `hold` loop until replaced or stopped by `off`. Other action clips play once.

The integration loads only when BetterModel is enabled (`softdepend`). Compiled against `bettermodel-bukkit-api` 3.8.0 (`DummyTracker` at the fixture's position). Without BetterModel, or with a missing model, the effects still work: the log warns once and the body is simply absent.

## Performance and cleanup

- All built-in fixtures and single shots share **600 live FX entities**. Each fixture action can own at most **150**. At the limit the rig omits extra pieces or whole rays. Existing displays keep their slots until removed. Stage scenery and optional BetterModel bodies are separate.
- A laser uses three displays per ray, including a reserved hit dot. A moving head uses two per ray plus one lens. Both allow 1–32 rays. A flame uses 4–12 pairs of segments, then a smoke puff. CO2 recycles cloud displays during long blasts. A fog bank uses up to 28 sprites and a water arc up to 32. Sparks use per-player particles.
- Client interpolation fills in motion between clock samples. The cost of particles and tracking still grows with the audience. Rehearse with the intended crowd size, and favour chases over repeated full rows.
- Blackout, explicit show stop, content reload and plugin disable clear running animations, delayed launches, displays and client light blocks. Natural show completion also clears the rig unless `fixtures.blackout-on-show-end` is false. A show with a `time` cue gives the audience the server's sky back when it ends, also when `/ne show stop` cuts it before its own reset cue (0.8.3; before, the sky stayed dark). Already emitted particles and short sound samples finish on the client.

## Adding a fixture type (Java)

Implement `FixtureDriver` and register it for a type. This also lets another module replace a built-in driver:

```java
NibiruEvents.api().fixtures().registerDriver(FixtureType.LASER, new MyLaserDriver());
```

Document the new actions in this file.

## Natural FX textures and the glow shader

### Textures (live)
Flames, CO2, smoke and mist use **high-resolution flipbooks** made by `tools/make_fx_hires.py`: 64×64 pixels, 32 frames each. Preview: [docs/img/fx/natural.png](img/fx/natural.png).
- **Original art:** everything is generated here from simulated turbulence (tileable fractal noise, domain warp, light from above). No third-party textures are used. Mods like StageExperience are "All Rights Reserved": we may not ship their textures to players without the author's written permission.
- **Seamless loop:** the noise scrolls up by exactly one period per loop.
- **Fire in two layers:**
  - `flame.png` is the body, in greyscale, tinted per colour style (`color:` / `style:`);
  - `flame_core.png` is the white-hot core, which is never tinted. A blue or purple flame keeps a white centre, as real fire does.
- **Flat two-sided models:** the textures sit on a flat quad (`models/item/fx/*.json`) instead of `item/generated`, which would extrude every pixel at 64 px and be much heavier.
- **Script order:** run `make_fx_textures.py` first, then `make_fx_hires.py`, which overwrites flame, co2, smoke, mist and their models.

### How the fire uses the flipbook
`FlameDriver` draws each burst with **3 large sprites**, not a stack of small ones:
- a main body, a narrower mirrored inner one, and a short, wide base;
- billboard `VERTICAL`, so the flame stays upright from every side;
- the three sway out of step, so they never look like copies.

The tongues and the white-hot core come from the 64 px animation itself. Embers, sparks and the smoke puff at the end are added on top. CO2 works the same way: the textured cloud puffs (2 per tick) carry the look, and only a little snow sparkle comes from vanilla particles.

### Glow shader (in the server pack)
The overlays `resourcepack/nibiru_fx_glow_104` (26.4) and `resourcepack/nibiru_fx_glow_97` (26.3) replace the vanilla `item` core shader. They are declared in `resourcepack/pack.mcmeta`, and other client versions get nothing. Each one is built from that client version's own shader.

On FX items only, it adds:
- heat shimmer;
- flicker;
- a hotter white core;
- softer glowing edges;
- full emissive colour.

**How it finds our items.** NibiruEvents gives every FX item a tint whose low 3 bits per channel are 5, 2 and 6 (`fx/ShaderMarker`, at most 7/255 of colour change, invisible). The shader reacts only to that marker, so every other item renders exactly as vanilla does. Turn the marker off with `fixtures.shader-marker: false` in `config.yml`.

**What vanilla clients can't do.** Bloom across the screen, true additive blending and heat distortion of the scene behind the fire are client-side rendering features of mods. A resource pack can't do them.

**Check before every change to the shader.** A broken core shader makes clients drop the whole server pack. `tools/validate_shaders.py` compiles our shader on the local GPU in every variant the game builds (plain, alpha cutout, glint, the OIT passes):
```powershell
python -m pip install --user moderngl
python tools/validate_shaders.py <vanilla shaders folder> resourcepack/nibiru_fx_glow_104/assets/minecraft/shaders/core item
```
- The vanilla shaders folder is `assets/minecraft/shaders/` extracted from that version's client jar. Those are Mojang's files: don't commit them.
- Each variant must print `OK`, or `SAME`: some OIT passes need defines only the game injects, so they also fail for vanilla on a desktop driver. Any `FAIL` blocks the change.
- After a deploy, join once and look at flames, CO2, held items, item frames and the GUI. If the screen goes pink or black, set the overlays aside (remove them from `pack.mcmeta`), rebuild the pack, and read the client's `logs/latest.log`.
The shader files are modified copies of Mojang's vanilla shaders. Resource packs normally ship these, under Minecraft's usage guidelines.
