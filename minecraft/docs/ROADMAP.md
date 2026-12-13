# NIBIRU in Minecraft — roadmap

Scale: **1 block ≈ 1 m**. Orientation: **north = −Z**, and the Black Sea is to the **east (+X)**, matching the official map.

## Phase 0 — foundation ✅
- Void build server, anchor at 0 80 0, 26.4 server + 26.3 clients (ViaBackwards).
- NibiruCore helpers: `/spawn`, `/wp`, `/fs`, `/nv`, `/bp` (blueprint layers).
- References: official 2026 map (`plugins/NibiruCore/blueprints/`), render video (third-party, not kept in the repo; see `references/nibiru-render/DESCRIPTION.md`).

## Phase 1 — Beach, Please! main stage ✅
- ✅ v1 block-out generated (`/nebuniru gen mainstage`) and placed at 0 80 120: stage, truss wings, screens, B-stage, FOH, delay towers, barriers, lawn, side decks, service yard. Previews in `references/renders/`.
- Next: detail pass by hand (skirt graphics, lighting, LED content), night lighting, and checking against festival photos.
- Placed in Arena A (south of the site, facing north) per the official map.

## Phase 2 — site map ✅ (v1, 2026-12-12)
- `/nebuniru gen site paste`: whole site from the official map at 0.30 blocks/px (map px 2642,1250 = world 0,0), 764 × 516 blocks.
- Zones: Arena A, Central Stage B, Berăria C, The Fool D, Hype Play E (minigame arenas), Lunapark F + Ferris wheel, Planets G, Space Theatre I/V, ziplines J, sports O/P, roller rink Q, Food Corner 1–48, entrances + astronaut, beach, sea, wreck.
- Style rules: `docs/STYLE.md`. Generators are Bukkit-free (`gen/site`, `gen/zones`) and render offline with `Preview`.
- Next: hand detail passes per zone, night lighting, camping (north, outside the current bounds), interiors.

## Core API v1 ✅ (2026-12-12)
- NibiruCore is the project core; features are modules (separate plugins with `depend: [NibiruCore]`). Guide: [`docs/CORE-API.md`](CORE-API.md).
- Gradle split: `plugins/nibiru-core/api` (`ro.nibiru.core.api`, compileOnly for modules) + `plugin` (one jar, api bundled). Modules build against the api with `includeBuild`.
- Shared services: module lifecycle (`/nebuniru reload` reloads modules), points (`/wp` migrated from waypoints.yml), cuboid zones with enter/exit events, brands, telemetry (daily JSONL), per-module player data, one resource pack (`core|external|off`, ItemsAdder-ready), `/nebuniru` Brigadier subcommands, audience helpers, wall-clock scheduling.
- Next: define the 12 zone cuboids on the server (`/nebuniru zone define`), first module NibiruEvents on top, real pack assets + hosting.

## Phase 3 — life inside Nibiru (next)
- Minigames that fit the festival (ideas: crowd-surf parkour, DJ rhythm game, Ferris-wheel ride, beach volleyball, padel, zipline, roller rink, planet scavenger hunt).
- Food and drink: food-corner stalls with custom items (shaorma, pizza, langoși, churros, drinks), plus an economy for festival tokens.
- ✅ Menus and event bar (`plugins/nibiru-ui`): live since 2026-12-12. Next: final times and stages for the parody line-up in `festival.yml`,
  and a link to NibiruEvents so Backstage's Start also starts the show.
- Events: scheduled concerts with light shows at the stages. The engine for this is the events module below.

## Events module (NibiruEvents)
Runs in parallel with the build phases. Design: [EVENTS-MODULE.md](EVENTS-MODULE.md). A module of the NibiruCore core ([CORE-API.md](CORE-API.md)).

- ✅ 0.2.0 stage fixtures + music sync: flame jets, firework racks (9 shells, burst on the beat), CO2 jets, lasers (fans, sweeps, strobe), moving-head lights with real light on the floor, 9 patterns, shows written in bars and beats (`tracks.yml`), BetterModel bodies, ItemsAdder pack export, and the connection to NibiruCore 0.4.0 as the module `events` (points, zones, clock, telemetry, player data, pack, `/nebuniru events`). Builds against 26.3. 23 unit tests pass. Not tested on the server yet. Docs: [STAGE-FX.md](STAGE-FX.md), [MUSIC-SYNC.md](MUSIC-SYNC.md).
- ✅ 0.1.0 skeleton (`plugins/nibiru-events`): event schedule with warmup countdown and attendance, YAML show engine synced to the clock, 7 stage effects, zones and anchors, brand campaigns with rewards, JSONL analytics, base resource pack, and the `/ne` tools. Builds against 26.4. Unit tests pass.
- Next:
  - **First live test on blocky:** deployed and starts cleanly (2026-12-12). Still to do in-game: the checklist in [plugins/nibiru-events/README.md](../plugins/nibiru-events/README.md#first-test-on-blocky)), then host the resource pack.
  - **Anchors on the real stage:** the defaults are computed from the site generator (Arena A). Walk the stage and fine-tune `stage_front`, `stage_truss`, `fireworks_line` and the demo anchors with `/ne anchor set`.
  - **Artist reveal v1** for the demo: the real artist name, a licensed intro and drop audio, final flame/smoke art.
  - **Concert scenes:** build the space and ocean scenes the concert teleports to (they are placeholders in the void).
  - **Giant artist avatar:** a BetterModel rig driven by new cue types (`actor.spawn`, `actor.animate`). BetterModel is already wired in for fixture bodies.
  - **LED screens:** drive the generated stage screens from shows (map art or display entities).
  - **Real FX art and audio:** final flame/CO2/beam textures, recorded flame, CO2 and firework sounds, BetterModel bodies for moving heads and flame units.
  - **Core shaders (open):** emissive/additive blending for `nibiru:fx/*` in the pack, tested on 26.3 and 26.4 clients.
  - **Finish moving onto the core:** brands to `brands()`, the demo venue to the core zone `arena`, campaign zone objectives on the core's `ZoneEnterEvent`.
  - **Brand building blocks:** `COLLECT` pickups (hidden cans), `INTERACT` NPC stands, branded zones on the site map (Phase 2).
  - **Persistence:** move campaign progress and analytics to a database (SQLite → Postgres). Add a brand report export.
  - **Scale:** Velocity proxy + several show servers playing the same `startsAt` for big concerts. Add a reduced-FX tier for crowded runs.
  - **Festival tokens economy** (Phase 3 food stalls) as a campaign reward type.

## Open decisions
- Arena A was assumed to be the Beach, Please! stage. Say if it should move.
- Whitelist names / who gets op.
- Where to host the resource pack (GitHub Releases vs. a CDN).
- Which artist and brand go in the first public demo (real names need their agreement).
