# Events module (NibiruEvents)

The runtime layer of NIBIRU in Minecraft. NibiruCore ([`plugins/nibiru-core`](../plugins/nibiru-core/)) is the core: today it helps us **build** the site, and next it will expose an API for modules. NibiruEvents ([`plugins/nibiru-events`](../plugins/nibiru-events/)) is the first module and makes the site **live**: concerts, artist announcements and brand campaigns run on the stages we build.

> **Modular core:** until the NibiruCore API exists, NibiruEvents runs as a standalone plugin with its own zones, brands, analytics and resource pack delivery. It will hand those over to the core and plug in through the API. Plan and proposed API: [CORE-API-NEEDS.md](CORE-API-NEEDS.md).

## Why: Nibiru as a brand platform

The real Nibiru (Costinești, 2026) works like a content platform as much as a resort. Partner brands run venues and activations there. Festival brands (GALAXIA, NEBULA X, RETROGRADE...) fill the calendar, Center Stage runs nightly shows, and creators film content on site. We bring that model into Minecraft:

- **Brands** run campaigns on the server: branded zones, challenges, collectibles, rewards. Every campaign is measured.
- **Artists** get live moments, like the concerts in Fortnite (Travis Scott *Astronomical*, 2020) and Roblox (Lil Nas X, 2020). That covers countdowns, a synchronized show, scene transitions, pyro and an in-game reward for everyone who was there.
- **The build stays independent.** Shows refer to named **anchors** such as `pyro_left`, never to raw coordinates. The map can change without rewriting a single show.

## Architecture

```mermaid
flowchart LR
    subgraph yaml["plugins/NibiruEvents/ (YAML)"]
        EV[events.yml] --> ES
        SH[shows/*.yml] --> SS
        ZO[zones.yml] --> ZS
        BR[brands.yml] --> BS
        CA[campaigns.yml] --> CS
        FI[fixtures.yml] --> FS
        ST[stage.yml] --> OS
        TR[tracks.yml] --> SS
    end
    ES[Event service<br/>schedule + lifecycle] -->|LIVE at startsAt| SS[Show engine<br/>clock-synced cues]
    SS -->|fx cue| FX[Effect registry<br/>single-shot effects]
    SS -->|fixture cue, on the beat| FS[Stage fixtures<br/>flames, fireworks, CO2,<br/>lasers, lights]
    FS -.bodies.-> BM[[BetterModel<br/>optional]]
    OS[Arena A stage overlay] -.pieces.-> BM
    OS -->|anchors| ZS
    FS -.models, textures, sounds.-> RP
    SS -->|anchors, audience| ZS[Zone service<br/>zones + anchors]
    ES -->|attendance| CS[Campaign service<br/>objectives + rewards]
    ZS -->|ZoneEnterEvent| CS
    ES & SS & ZS & CS --> AN[(Analytics<br/>JSONL per day)]
    FX -.textures, fonts, sounds.-> RP[[resourcepack/]]
```

| Module | Path | Role |
|---|---|---|
| `api` | `plugins/nibiru-events/api` | Public interfaces and records (`NibiruEvents.api()`). Brand minigames and other plugins depend only on this. |
| `plugin` | `plugins/nibiru-events/plugin` | The Paper plugin. It implements the services, ships default configs and demo shows, and registers `/ne`. |
| resource pack | `resourcepack/` (repo root) | Animated FX textures, tinted beam and light-cone models, the full-screen flash font, brand logo glyphs, sounds and cosmetics. Can be delivered through ItemsAdder. |

## With NibiruCore: the `events` module

NibiruCore 0.4.0 ([CORE-API.md](CORE-API.md)) is the core, and NibiruEvents plugs into it as the module **`events`**. When NibiruCore is on the server, NibiruEvents registers itself at start-up. Without it, NibiruEvents runs on its own files as before, so nothing breaks if the core is missing or older.

| Core service | What NibiruEvents does with it | Setting (`config.yml` → `core:`) |
|---|---|---|
| `modules()` | Registers `events`; `/nebuniru modules` lists it. `/nebuniru reload` also reloads our YAML. | `enabled` |
| `points()` | An anchor can live in the core's points as `events-<anchor>` (for example `/wp set events-stage_front`). That point wins over `zones.yml`. `/ne anchor set` saves to both. An anchor missing everywhere else falls back to a core point with the same name (`arena`, `beach`, …). `/ne anchor list` shows where each one comes from. | `point-prefix` |
| `zones()` | A show or event can target a core zone (for example `arena`) when `zones.yml` has no zone with that id. | — |
| `clock()` | Shows and events run on the core clock, so its `clock.offset` (rehearsals) applies to them too. Analytics keep the real time. | `use-core-clock` |
| `telemetry()` | Every analytics line is also sent to the core as `events.<name>` (for example `events.show.pornit`). Our own `analytics/*.jsonl` keep working. | `telemetry` |
| `playerData()` | At the end of a show, every viewer gets `stats.shows_seen`, `stats.last_show` and `shows.<id>.seen` in the namespace `events` (for NibiruUI's passport, for example). | `player-stats` |
| `resourcePack()` | When the core's pack mode is `core` or `external`, the core owns the one server pack and NibiruEvents never sends its own. Our assets (`assets/nibiru/...`) are already in the repo's `resourcepack/`, which is the core's base pack. | — |
| `commands()` | The whole `/ne` tree is also available as `/nebuniru events ...`. `/ne` stays. | — |

Not moved yet, on purpose:

- **Zones in `zones.yml`** still work, and the `mainstage` zone of the demos lives there. To use the core's `arena` instead, set `venue: arena` in `events.yml` (or the show's audience zone) once the core zone exists on the server.
- **Brands and campaigns** stay in NibiruEvents for now. The core's `brands()` is the next candidate.
- **Zone enter/exit for campaigns** still comes from our own zones.

Code: `ro.nibiru.events.core` (`CoreBridge`, `EventsModule`). It is the only package that refers to the core API. The plugin loads it by reflection, and only when NibiruCore is enabled. The core API comes from `plugins/nibiru-core/api` through Gradle `includeBuild`, with no publish step, and is never shaded into our jar.

## Design rules

1. **The clock is the source of truth.** Event state and show position come from `Instant.now()` compared with `startsAt`, not from counting server ticks. Two servers given the same `startsAt` play the same cue at the same moment, which matters if we ever shard a concert across servers. Lag does not drift the show.
2. **Late cues are skipped, not stacked.** If the server lags or restarts mid-show, cues later than `show.catch-up-window` (default 2s) are dropped. Cues marked `always: true`, such as scene teleports, still run.
3. **Effects reach only the audience.** Particles are sent per player, and display entities use `setVisibleByDefault(false)` with `showEntity` for the audience. Two shows in two zones never mix.
4. **Anchors, not coordinates.** Shows say `anchor: pyro_left`. Builders move anchors in-game with `/ne anchor set pyro_left`.
5. **Content lives in YAML, code lives in Java.** Show designers edit YAML and run `/ne reload`. New cue types and effects get registered from Java, by this plugin or by other plugins through the API.
6. **We measure from day one.** Zone dwell time, attendance per run, campaign progress and pack acceptance all go to `analytics/*.jsonl`. That data becomes the brand report.

## Documentation map

| Topic | Doc |
|---|---|
| Events: lifecycle, `events.yml`, multiple runs, countdown, attendance | [EVENTS.md](EVENTS.md) |
| Show engine: YAML format, time formats, every cue type | [SHOW-ENGINE.md](SHOW-ENGINE.md) |
| NibiruCore API (the core every module plugs into) | [CORE-API.md](CORE-API.md) |
| Stage fixtures: flames, fireworks, CO2, lasers, lights, patterns, BetterModel | [STAGE-FX.md](STAGE-FX.md) |
| Arena A stage overlay, model deployment, block backup and restore | [STAGE-OVERLAY.md](STAGE-OVERLAY.md) |
| Music sync: tracks, bars and beats, sections, `lead`, metronome | [MUSIC-SYNC.md](MUSIC-SYNC.md) |
| Effects: single-shot effects and their parameters, how to add one | [EFFECTS.md](EFFECTS.md) |
| Brands, campaigns, rewards, analytics | [BRANDS-CAMPAIGNS.md](BRANDS-CAMPAIGNS.md) |
| Resource pack: structure, placeholders, sounds, fonts, hosting | [RESOURCE-PACK.md](RESOURCE-PACK.md) |
| Cinematic tours for the presentation video: shots, camera, crowd, host, recording | [CINEMATIC.md](CINEMATIC.md) |
| `/ne` commands | [EVENT-COMMANDS.md](EVENT-COMMANDS.md) |
| Building and running the plugin | [../plugins/nibiru-events/README.md](../plugins/nibiru-events/README.md) |

## Status

- **0.2.0** adds the stage fixtures, music sync and the connection to NibiruCore 0.4.0 as the module `events`. It builds against Paper API 26.3 (build 273), since the server is back on 26.3 for ItemsAdder, and its 23 unit tests pass (time parsing, show loading, beat grid, patterns, fixture placement, core telemetry names, show clock).
- **Deployed on blocky (2026-12-12, 15:49 Romania time):** clean start on Paper 26.4, module `events` enabled in NibiruCore, all fixtures placed ([SERVER.md](SERVER.md#deploy-log)). The in-game checks (beam direction, light on the floor, pyro-demo timing) are still to do, following the checklist in [`plugins/nibiru-events/README.md`](../plugins/nibiru-events/README.md#first-test-on-blocky).
- The demo anchors sit on the main stage in Arena A (front lip centred at -17 80 128, from the site generator). The scene anchors `scene_space` and `scene_ocean` are placeholders in the void.
- Next steps: [ROADMAP.md](ROADMAP.md#events-module-nibiruevents).

## Living site

The module also makes the site feel alive: NPCs and zone intros ([ZONE-LIFE.md](ZONE-LIFE.md)), LED screens ([SCREENS.md](SCREENS.md)), and brand activations that pay NIBIRU points ([ACTIVATIONS.md](ACTIVATIONS.md), [POINTS.md](POINTS.md)). An activation counts for campaigns as `INTERACT` with the activation id as target.
