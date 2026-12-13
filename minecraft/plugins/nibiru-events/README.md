# NibiruEvents plugin

The events module: events, the show engine synced to music, stage fixtures (flames, fireworks, CO2, lasers, lights), zones and anchors, brand campaigns and analytics. Overview and design: [docs/EVENTS-MODULE.md](../../docs/EVENTS-MODULE.md).

## Build

Requires **JDK 25**. Gradle 9.7.1 comes through the wrapper, the same version NibiruCore uses. The build also compiles NibiruCore's API from `../nibiru-core/api` (Gradle `includeBuild`), so build from a full checkout of the repo.

```powershell
cd plugins/nibiru-events
.\gradlew.bat build                # compile + unit tests -> plugin/build/libs/NibiruEvents-<version>.jar
.\gradlew.bat packZip              # resource pack -> build/resourcepack/nibiru-pack.zip (+ .sha1)
.\gradlew.bat itemsAdderContents   # the same assets for ItemsAdder -> build/itemsadder/contents/nibiru/
```

It compiles against `paper-api 26.3.build.273-stable`: the `blocky` server went back to 26.3 so ItemsAdder can run. `api-version: '26.3'` matches NibiruCore.

Optional integrations, all `softdepend`:

| Plugin | What we use it for | How |
|---|---|---|
| **BetterModel** | Animated bodies for stage gear (moving-head yokes, flame units) | `compileOnly io.github.toxicity188:bettermodel-bukkit-api:3.8.0`. The adapter class is loaded by reflection only when BetterModel is enabled, so NibiruEvents also starts without it. [STAGE-FX.md](../../docs/STAGE-FX.md#bettermodel-fixture-bodies) |
| **ItemsAdder** | Delivers the one server resource pack, with our assets inside | `itemsAdderContents` + `resource-pack.mode: itemsadder`. [RESOURCE-PACK.md](../../docs/RESOURCE-PACK.md#with-itemsadder-one-pack-for-the-whole-server) |
| **NibiruCore** | The core. NibiruEvents registers as its module `events`: shared points and zones, clock, telemetry, player data, the one server pack, `/nibiru events` | Built against `plugins/nibiru-core/api` through `includeBuild` (settings.gradle.kts), `compileOnly`, never shaded. Only `ro.nibiru.events.core` uses it, loaded by reflection. [EVENTS-MODULE.md → With NibiruCore](../../docs/EVENTS-MODULE.md#with-nibirucore-the-events-module) |

## Layout

```
api/      ro.nibiru.events.api   public interfaces + records (other plugins depend on this)
          ...fixture             FixtureService, FixtureDriver, Fixture, FixtureAction
          ...music               BeatGrid, Track, MusicService
plugin/   ro.nibiru.events       Paper plugin (services, /ne, default YAML, demo shows)
          ...fixture             drivers: flame, co2, firework, laser, light; patterns; real light blocks
          ...fixture.model       shared BetterModel adapter for fixture and stage displays
          ...stage               Arena A layout, batched edits and block backups
          ...core                NibiruCore module "events" (the only code that touches the core API)
          ...music               tracks.yml
```

The plugin jar bundles the `api` classes, so there is a single jar to deploy.

## Runtime files (`plugins/NibiruEvents/`)

| File | Docs |
|---|---|
| `config.yml` | timezone, catch-up window, warmup announcements, fixtures (blackout on show end, beam model flip), NibiruCore link (`core:`), resource pack mode + URL, analytics |
| `events.yml` | [EVENTS.md](../../docs/EVENTS.md) |
| `shows/*.yml` | [SHOW-ENGINE.md](../../docs/SHOW-ENGINE.md) |
| `fixtures.yml` | [STAGE-FX.md](../../docs/STAGE-FX.md) |
| `stage.yml` | [Arena A overlay](../../docs/STAGE-OVERLAY.md), built flag, clear box, floor and anchored pieces |
| `data/stage-backup.dat` | Compressed original block states for `/ne stage restore`, created by the first build |
| `tracks.yml` | [MUSIC-SYNC.md](../../docs/MUSIC-SYNC.md) |
| `zones.yml` | zones + anchors (the stage rig sits on `stage_front`, `stage_truss`, `fireworks_line` in Arena A) |
| `brands.yml`, `campaigns.yml` | [BRANDS-CAMPAIGNS.md](../../docs/BRANDS-CAMPAIGNS.md) |
| `life.yml` | NPCs, scenes and zone intros: [ZONE-LIFE.md](../../docs/ZONE-LIFE.md) |
| `screens.yml`, `screens/` | LED screens and their images: [SCREENS.md](../../docs/SCREENS.md) |
| `activations.yml` | brand activations and the points settings: [ACTIVATIONS.md](../../docs/ACTIVATIONS.md), [POINTS.md](../../docs/POINTS.md) |
| `data/points/` | balances, the points ledger, website link codes |
| `data/life-seen.yml`, `data/activation-plays.yml`, `data/screen-maps.yml` | intros seen, paid plays, map ids of the screens |
| `data/campaign-progress.yml` | saved campaign progress |
| `analytics/*.jsonl` | [BRANDS-CAMPAIGNS.md#analytics](../../docs/BRANDS-CAMPAIGNS.md#analytics) |

The defaults are copied on first start and never overwritten after that. After an upgrade, new files (like `fixtures.yml`, `tracks.yml`, `shows/pyro-demo.yml`) appear on their own, but **changed defaults in existing files don't**. For 0.2.0, the anchors in `zones.yml` moved to Arena A: delete the old `zones.yml` (or copy the `anchors:` block from the jar) before testing.

## First test on blocky

Deployed on 2026-12-12 (see [SERVER.md](../../docs/SERVER.md)): steps 1–2 passed (clean start, `events` module enabled, 30 fixtures). Steps 3–5 still need someone in-game. The checklist:

1. Take a server backup, as with every deploy in [SERVER.md](../../docs/SERVER.md). Then drop `NibiruEvents-0.2.0.jar` into `plugins/` and restart.
2. The console should show `NibiruEvents pornit. Efecte: 7, tipuri de cue: 11. NibiruCore: Modulul 'events' e activ in NibiruCore 0.4.0.` and no errors, plus `Echipamente de scena: 30 (...)` and `Piese incarcate: 1`. `/nibiru modules` should list `events` as enabled, and `/nibiru events` should answer like `/ne`.
3. In game, as op, at the main stage, at night (`/time set night` or `/ne show play pyro-demo` sets it per player):
   - `/ne fixture list`: no anchor in red.
   - `/ne fixture flames fire chase`, `/ne fixture co2 blast`, `/ne fixture fireworks launch`.
   - `/ne fixture heads on`, then `/ne fixture heads sweep`, then `/ne fixture lasers on`, then `/ne blackout`.
   - **Check the beam direction.** Beams must start at the truss and go toward the crowd. If they go backwards (into the stage), set `fixtures.flip-beam-models: true` in `config.yml` and restart.
   - Check that the floor lights up where the moving heads land.
   - `/ne show play pyro-demo` runs the whole demo with a metronome. The flames should land on the ticks.
   - `/ne fx nibiru:flame_jet`, `/ne show play artist-reveal-demo`, `/ne event start artist-reveal-demo 20` as before.
4. Resource pack: either host `nibiru-pack.zip` (`mode: self`, set `url` + `sha1`), or with ItemsAdder copy `build/itemsadder/contents/nibiru` to `plugins/ItemsAdder/contents/`, run `/iazip` and set `mode: itemsadder`. Run `/ne reload`, rejoin, and repeat step 3. Without the pack, beams and cones show as missing-texture blocks.
5. BetterModel (optional): put a `.bbmodel` in `plugins/BetterModel/models/`, set `model:` on a fixture, `/ne reload`, then `/ne fixture <id> on`.
6. Log the deploy in [SERVER.md](../../docs/SERVER.md) and the result in [TIMELINE.md](../../../TIMELINE.md).
