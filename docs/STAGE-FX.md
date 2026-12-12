# Stage FX: flames, fireworks, CO2, lasers, lights

The festival rig in Minecraft. Every piece of stage gear is a **fixture**: a flame jet, a firework rack, a CO2 jet, a laser, a moving-head light. Fixtures sit on the stage through anchors. Shows fire them on the beat of the music ([MUSIC-SYNC.md](MUSIC-SYNC.md)) with patterns, the way a lighting desk does.

Code: `plugins/nibiru-events/plugin/src/main/java/ro/nibiru/events/fixture/` · API: `ro.nibiru.events.api.fixture` (`FixtureService`, `FixtureDriver`) · Config: `plugins/NibiruEvents/fixtures.yml`.

> The single-shot effects (`fx` cue: `nibiru:flame_jet`, `nibiru:laser`...) still exist and are covered in [EFFECTS.md](EFFECTS.md). Fixtures replace them for real shows: they have state (a laser stays on and moves), they belong to groups, and they follow the music.

## How it looks real

| Technique | Used for | Why |
|---|---|---|
| Animated sprites from our pack (`ItemDisplay` that always faces the camera, client-side movement and growth) | flame body, CO2 cloud, smoke | Artist-drawn textures instead of vanilla particles. The client animates them at 60+ FPS. |
| Display models tinted with `dyed_color` and lit at full brightness (15/15) | laser beams, light cones, lens glow | One white texture works in any color. Full brightness makes the beam look emissive at night. |
| Volumetric cone: 5 crossed planes with a soft gradient texture | moving-head beams | Looks like a light beam in haze from most angles. |
| Rotation-only interpolation (beam models start at their source) | `move`, `sweep` | Beams turn smoothly around the fixture, the way a moving head does, and never "slide". |
| Beam clipping (ray trace) | lasers, lights | A beam stops at the first solid block: on the floor, on a wall, on the crowd's ground. |
| **Real light** from a client-side `light` block (sent only to the audience) | flames, lights | A flame jet lights the stage around it. A spot lights the floor where it lands, and the light follows the beam. The world on the server stays unchanged. |
| Directional particles (count 0 = the client moves the particle) | flame core, CO2 jet, firework stars | One packet per particle, and the client runs the motion. |
| Vanilla firework explosions on hidden entities | firework shells | The client simulates the stars, so a big burst costs one entity. Willow, ring and crossette add our own particles on top. |
| Speed of sound | flame, CO2, firework sounds | Each player hears the boom after `distance / 343 m/s`. The back of the crowd sees the burst before they hear it, like at a real festival. |
| Custom sounds in the pack (`nibiru:fx.*`) | all | They point at vanilla sounds for now. Real recordings go in with the same keys ([RESOURCE-PACK.md](RESOURCE-PACK.md#sounds)). |
| BetterModel (optional) | the body of the gear: moving-head yoke, flame unit, laser box | Blockbench models with animations. See [BetterModel](#bettermodel-fixture-bodies). |

Everything visual goes to the **audience only**: per-player particles, entities with `setVisibleByDefault(false)`, and light blocks sent per player. Two shows in two venues don't mix. BetterModel bodies are the exception, because they are stage equipment that everyone sees.

### About shaders

The server can't force a shader pack on players. What we do instead:

- **Now:** full-bright display entities, translucent gradient textures and real light blocks. That covers most of the "glow at night" look without any client mod.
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

The default rig (anchors in `zones.yml`, Arena A): 6 flame jets and 4 CO2 jets on the stage front, 5 firework racks behind the stage, 4 lasers + 1 fan laser + 8 moving heads on the top truss, and 2 blinders facing the crowd.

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

### `flame` — flame jet

| Action | What |
|---|---|
| `fire` | A burst, 0.6 s by default |
| `hold` | A held flame, 3 s by default |

Parameters: `height` (7), `duration`, `tilt` (degrees toward the audience, 0), `model` (`nibiru:fx/flame`), `smoke-model` (`nibiru:fx/smoke`), `sound` (`nibiru:fx.flame_burst`), `volume` (4), `light` (15, the real light level at the jet).

### `co2` — CO2 jet

| Action | What |
|---|---|
| `blast` | A white, hissing column that leaves a cold fog at the base |

Parameters: `duration` (1.2s), `height` (9), `tilt` (0), `yaw` (0, sideways turn), `model` (`nibiru:fx/co2`), `sound` (`nibiru:fx.co2`), `volume` (4).

### `firework` — firework rack

| Action | What |
|---|---|
| `launch` | A rocket climbs, slowing near the top, and bursts as a `shell` |
| `comet` | The climb only, ending in sparks |
| `mine` | A cone of stars thrown straight from the ground |

Parameters: `shell` (`peony`, `chrysanthemum`, `willow`, `palm`, `ring`, `crossette`, `strobe`, `crackle`, `salute`), `shape` (a vanilla shape, `BALL`/`BALL_LARGE`/`STAR`/`BURST`/`CREEPER`, overrides the shell), `height` (40), `flight`, `color` or `colors: [..]`, `fade`, `trail`, `flicker`, `spread` (random horizontal offset of the burst), `volume`.

**Bursting on the beat:** add `lead: 1.4s` to the cue. The show starts the launch 1.4 s early, and the rack uses that lead as its flight time, so the shell bursts exactly on the `beat:` you wrote.

### `laser`

| Action | What |
|---|---|
| `on` | Turn on. `color` (green), `beams` (1–32), `spread` (fan width in degrees; 50 when beams > 1), `yaw` (0 = straight at the audience), `pitch` (3, positive = down), `length` (90), `width` (0.07), `glow` (outline, off), `time` (move into position over this time) |
| `off` | Turn off |
| `move` | Move smoothly to `yaw` / `pitch` / `spread` in `time` (1b) |
| `sweep` | Swing between `from-yaw`/`to-yaw` and `from-pitch`/`to-pitch`; one pass = `period` (2b), for `duration` (8b) |
| `color` | Change `color` instantly |
| `strobe` | Blink with `rate` (0.25b) for `duration` (2b) |

### `light` — moving head / spot / blinder

The same actions as the laser, plus `flash` (a short full blast for `time`, 0.25b; on a light that is off, it switches back off afterwards). Defaults: `color` cold white, `pitch` 40, `length` 40, `width` 7 (cone diameter at the end), `lens` (1.2, size of the glowing lens). `light` (12) is the real light level where the beam lands; `0` turns it off, as for blinders aimed at the crowd.

## Commands

| Command | What |
|---|---|
| `/ne fixture list` | All fixtures, their anchor (red if missing) and model, plus the groups |
| `/ne fixture <target> <action> [pattern]` | Test a fixture live, for everyone in your world: `/ne fixture flames fire`, `/ne fixture heads on`, `/ne fixture lasers sweep` |
| `/ne blackout` | Everything off |

## BetterModel: fixture bodies

[BetterModel](https://github.com/toxicity188/BetterModel) shows Blockbench models (`.bbmodel`) with animations, using display entities and its own generated resource pack. We use it for the **bodies** of the gear. The effects themselves (beams, flames) stay ours.

Copy the [six fixture models](../models/stagefx/README.md) into `plugins/BetterModel/models/` and run `/bm reload`. Follow [Stage overlay deployment](STAGE-OVERLAY.md#deploy) for pack delivery and upgrades. Merge the model keys into any existing `fixtures.yml`, then run `/ne reload`.

| Fixture array or ID | Model | Action clips in addition to idle |
|---|---|---|
| flames | `fx_flame_unit` | fire, hold |
| co2 | `fx_co2_jet` | blast |
| fireworks | `fx_firework_rack` | launch |
| lasers, laser-center | `fx_laser_head` | on, strobe |
| heads | `fx_moving_head` | on, sweep, strobe |
| blinder-left, blinder-right | `fx_blinder` | on, flash |

Every model with a resolvable anchor appears as soon as the fixtures load and loops `idle`. Reload closes the previous trackers before creating replacements. Players joining the world also see the bodies. The stage overlay can be off.

Actions play the clip with the same name unless remapped with a fixture's `animations` map. For example, a custom model can specify `animations: {"on": spin, "off": park}`. The clips for `on`, `sweep`, `strobe` and `hold` loop until replaced or stopped by `off`. Other action clips play once.

The integration loads only when BetterModel is enabled (`softdepend`). Compiled against `bettermodel-bukkit-api` 3.8.0 (`DummyTracker` at the fixture's position). Without BetterModel, or with a missing model, the effects still work: the log warns once and the body is simply absent.

## Performance

- Particles: about 5–7 packets per tick per viewer while a flame or CO2 jet runs. Six flames firing together for 0.6 s with 200 players is about 50k small packets. Prefer `chase` over `all` for long sequences.
- Beams are entities that stay alive while on: 1 per beam, plus 1 lens per light. The demo rig at full power is about 40 entities.
- Real light blocks: one block change per fixture per move, per viewer. Strobes don't touch light blocks.

## Adding a fixture type (Java)

Implement `FixtureDriver` and register it for a type. This also lets another module replace a built-in driver:

```java
NibiruEvents.api().fixtures().registerDriver(FixtureType.LASER, new MyLaserDriver());
```

Document the new actions in this file.
