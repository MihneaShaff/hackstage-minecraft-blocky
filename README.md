<img src="assets/icon.svg" width="64" height="64" alt="">

# NIBIRU in Minecraft — blocky

Hackathon project: recreating the **NIBIRU** festival resort (Costinești, home of *Beach, Please!*) in Minecraft, starting with the Beach, Please! main stage, then the full site map, minigames, food and activities.

On top of the build, NIBIRU becomes an **event platform**. Brands run campaigns inside it, and artists get live moments there: announcements and concerts in the style of Fortnite and Roblox, with pyro, smoke, lasers and scene transitions.

- **Timeline for organizers:** [TIMELINE.md](TIMELINE.md)
- **Roadmap:** [docs/ROADMAP.md](docs/ROADMAP.md)
- **Server state and deploy log:** [docs/SERVER.md](docs/SERVER.md)
- **Core API for modules:** [docs/CORE-API.md](docs/CORE-API.md)
- **Events module (concerts, artist reveals, brand campaigns):** [docs/EVENTS-MODULE.md](docs/EVENTS-MODULE.md)
- **Stage FX, operator console and beat-synced presets:** [docs/STAGE-FX.md](docs/STAGE-FX.md) · [docs/MUSIC-SYNC.md](docs/MUSIC-SYNC.md)
- [Backstage, artist village and partner fence](docs/BACKSTAGE.md)
- [Working ziplines](docs/ZIPLINES.md) / [Central Stage](docs/CENTRAL-STAGE.md) / [Arena A VIP lounges](docs/VIP.md)
- [docs/BIOME.md](docs/BIOME.md): the brighter green resort biome (datapack, `/ne biome paint`).
- [docs/BLOCK-CONNECTIONS.md](docs/BLOCK-CONNECTIONS.md): `/ne blocks connect` joins glass panes, iron bars, fences and walls.
- [Space Theatre and The Fool](docs/LANDMARKS.md)
- **Living site (NPCs and zone intros, LED screens, brand activations, NIBIRU points):** [docs/ZONE-LIFE.md](docs/ZONE-LIFE.md) · [Hype Play hall](docs/HYPE-PLAY.md) · [docs/SCREENS.md](docs/SCREENS.md) · [docs/ACTIVATIONS.md](docs/ACTIVATIONS.md) · [docs/POINTS.md](docs/POINTS.md)
- **Cinematic tour for the presentation video (camera shots, titles, dancing crowd, stage host, OBS recording guide):** [docs/CINEMATIC.md](docs/CINEMATIC.md)
- **[Arena A stage overlay](docs/STAGE-OVERLAY.md)** · [Stage wings, closed FOH tunnel and runway](docs/FOH-CORRIDOR-RUNWAY.md) · [Festival models](models/stage2/README.md) · [Stage pieces](models/stage/README.md) · [Fixture bodies](models/stagefx/README.md) · [Texture style rules](docs/TEXTURE-STYLE.md)

## Server
Paper 26.4 + ViaBackwards (26.4 and 26.3 clients), void world, anchor at `0 80 0`.

## Festival activities

- [Brand Quest and the five signature games](docs/BRAND-EXPERIENCES.md) · [Campaign reports per brand (`/ne report`, AI summary)](docs/BRAND-REPORTS.md)
- [Football, basketball and padel with human or NPC opponents](docs/SPORTS.md)
- [Giant chess (real rules, NPC opponent) and the timed hedge maze](docs/CHESS-MAZE.md)
- [Food Corner stalls and free orders](docs/FOOD-COURT.md)
- [Lunapark rides (Ferris wheel, carousel, drop tower, bumper cars, roller coaster, swing ride) and the roller rink](docs/RIDES.md)

## Repo layout
| Path | What |
|---|---|
| `plugins/nibiru-core/` | NibiruCore, the project core: build helpers, world setup, generators and the module API. Build: `./gradlew build` (JDK 25) → `plugin/build/libs/NibiruCore-<version>.jar` |
| `plugins/nibiru-core/api/` | `ro.nibiru.core.api`: interfaces, records and events that modules compile against (`compileOnly`) |
| `plugins/nibiru-core/plugin/` | The implementation (commands, generators, services); its jar bundles the api classes |
| `plugins/nibiru-events/` | NibiruEvents module (by Askarion), built on the core API: events, show engine synced to music, stage fixtures (flames, fireworks, CO2, lasers, lights), brand campaigns; command `/ne`. Build: `./gradlew build` (JDK 25). See [its README](plugins/nibiru-events/README.md) |
| `plugins/nibiru-ui/` | NibiruUI module: welcome window, menus, live map, programme, passport, event bar. [README](plugins/nibiru-ui/README.md) |
| `resourcepack/` | Source of the one server resource pack (base for `/nebuniru pack build`) |
| `references/` | Render video, maps and descriptions used as build references |
| `docs/` | Roadmap, server notes, style guide, [core API](docs/CORE-API.md), events module docs |
| `tools/render_schem.py` | Render a `.schem` to front/top PNG previews (no dependencies) |
| `tools/generate-placeholder-textures.ps1` | Regenerate the placeholder FX textures in `resourcepack/` (overwrites them) |
| `tools/make_fx_textures.py` | Rebuild stage FX textures, models, item definitions and [contact sheets](docs/img/fx/) with Pillow. Older placeholder generators overwrite these assets. |

## Documentation rule
Every addition or change ships with its `.md` documentation in the same commit, plus a line in [TIMELINE.md](TIMELINE.md). New systems get a doc in `docs/`, and changed formats or commands update their existing doc.

Created in [T3 Code](https://t3.codes).
