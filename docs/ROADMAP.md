# NIBIRU in Minecraft — roadmap

Scale: **1 block ≈ 1 m**. Orientation: **north = −Z**, and the Black Sea is to the **east (+X)**, matching the official map.

## Phase 0 — foundation ✅
- Void build server, anchor at 0 80 0, 26.4 server + 26.3 clients (ViaBackwards).
- NibiruCore helpers: `/spawn`, `/wp`, `/fs`, `/nv`, `/bp` (blueprint layers).
- References: official 2026 map (`plugins/NibiruCore/blueprints/`), render video (`references/nibiru-render/render.mp4`).

## Phase 1 — Beach, Please! main stage ✅
- ✅ v1 block-out generated (`/nibiru gen mainstage`) and placed at 0 80 120: stage, truss wings, screens, B-stage, FOH, delay towers, barriers, lawn, side decks, service yard. Previews in `references/renders/`.
- Next: detail pass by hand (skirt graphics, lighting, LED content), night lighting, and checking against festival photos.
- Placed in Arena A (south of the site, facing north) per the official map.

## Phase 2 — site map ✅ (v1, 2026-12-12)
- `/nibiru gen site paste`: whole site from the official map at 0.30 blocks/px (map px 2642,1250 = world 0,0), 764 × 516 blocks.
- Zones: Arena A, Central Stage B, Berăria C, The Fool D, Hype Play E (minigame arenas), Lunapark F + Ferris wheel, Planets G, Space Theatre I/V, ziplines J, sports O/P, roller rink Q, Food Corner 1–48, entrances + astronaut, beach, sea, wreck.
- Style rules: `docs/STYLE.md`. Generators are Bukkit-free (`gen/site`, `gen/zones`) and render offline with `Preview`.
- Next: hand detail passes per zone, night lighting, camping (north, outside the current bounds), interiors.

## Core API v1 ✅ (2026-12-12)
- NibiruCore is the project core; features are modules (separate plugins with `depend: [NibiruCore]`). Guide: [`docs/CORE-API.md`](CORE-API.md).
- Gradle split: `plugins/nibiru-core/api` (`ro.nibiru.core.api`, compileOnly for modules) + `plugin` (one jar, api bundled). Modules build against the api with `includeBuild`.
- Shared services: module lifecycle (`/nibiru reload` reloads modules), points (`/wp` migrated from waypoints.yml), cuboid zones with enter/exit events, brands, telemetry (daily JSONL), per-module player data, one resource pack (`core|external|off`, ItemsAdder-ready), `/nibiru` Brigadier subcommands, audience helpers, wall-clock scheduling.
- Next: define the 12 zone cuboids on the server (`/nibiru zone define`), first module NibiruEvents on top, real pack assets + hosting.

## Phase 3 — life inside Nibiru (next)
- Minigames that fit the festival (ideas: crowd-surf parkour, DJ rhythm game, Ferris-wheel ride, beach volleyball, padel, zipline, roller rink, planet scavenger hunt).
- Food and drink: food-corner stalls with custom items (shaorma, pizza, langoși, churros, drinks), plus an economy for festival tokens.
- 🟡 Menus and event bar (`plugins/nibiru-ui`): built and tested locally, not on the server yet. Next: final times and stages for the parody line-up in `festival.yml`,
  a place to host the pack, and a link to NibiruEvents so Backstage's Start also starts the show.
- Events: scheduled concerts with light shows at the stages.

## Open decisions
- Arena A was assumed to be the Beach, Please! stage. Say if it should move.
- Whitelist names / who gets op.
