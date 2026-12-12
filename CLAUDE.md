# CLAUDE.md

NIBIRU in Minecraft (blocky): recreating the NIBIRU festival resort, then running it as an event and brand platform. Start with [README.md](README.md).

## Mandatory: document every change in `.md`
The team asked for this. **Every addition or change ships with `.md` documentation in the same commit:**
- a new system or feature gets a doc in `docs/`, or a new section in an existing one, linked from `README.md`;
- a changed behavior, YAML format or command updates its doc (`docs/SHOW-ENGINE.md`, `docs/EFFECTS.md`, `docs/EVENT-COMMANDS.md`, ...);
- every change gets an entry at the top of [TIMELINE.md](TIMELINE.md), in Romania time, written for organizers;
- server deploys are logged in [docs/SERVER.md](docs/SERVER.md).

## Layout
- `plugins/nibiru-core/`: NibiruCore, the build helpers (`/nibiru`, `/wp`, `/bp`, structure generators). Package `ro.nibiru.core`.
- `plugins/nibiru-events/`: NibiruEvents, the events module (`/ne`, also `/nibiru events`), registered as the core module `events` when NibiruCore is on the server (only package `ro.nibiru.events.core` touches the core API; it builds against `plugins/nibiru-core/api` through `includeBuild`). Modules `api` (`ro.nibiru.events.api`) and `plugin` (`ro.nibiru.events`). Design: [docs/EVENTS-MODULE.md](docs/EVENTS-MODULE.md).
- `resourcepack/`: the resource pack source, zipped by `plugins/nibiru-events` → `.\gradlew.bat packZip`.

## Build
- JDK 25 and Gradle through each plugin's wrapper: `.\gradlew.bat build` inside the plugin folder.
- NibiruEvents compiles against `paper-api 26.3.build.273-stable` (the server went back to 26.3 for ItemsAdder); NibiruCore against `26.4.build.64-alpha`. Both use `api-version '26.3'`.
- NibiruEvents has optional integrations: BetterModel (`compileOnly`, loaded by reflection only when the plugin is on the server) and ItemsAdder (it delivers the resource pack: `.\gradlew.bat itemsAdderContents`).

## Conventions
- Repo docs are in English. Players see text through MiniMessage.
- NibiruEvents: shows reference **anchors**, never coordinates. Time comes from the clock (`Instant`), not tick counts. Effects reach only the audience (per-player particles, `setVisibleByDefault(false)` entities).
- Don't change another teammate's plugin to fit yours. Integrate through APIs, events or config.
- Brand examples are fictional (`demo-*`). Real brands or artists need their agreement first.

## Words players see (organizers' request, 2026-12-13)
- The place is NEBUNIRU, a **resort** (`statiune`): never "festival", "NIBIRU" or "Beach, Please!" in chat, signs, menus, screens, models, NPC lines or the website.
- No diacritics in any text a player sees. Code names (`ro.nibiru`, `/ne`) stay.
- Plan, land and interfaces of the current update: [docs/RESORT-PLAN.md](docs/RESORT-PLAN.md).
