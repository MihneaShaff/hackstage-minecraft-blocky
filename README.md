<img src="assets/icon.svg" width="64" height="64" alt="">

# NIBIRU in Minecraft — blocky

Hackathon project: recreating the **NIBIRU** festival resort (Costinești, home of *Beach, Please!*) in Minecraft, starting with the Beach, Please! main stage, then the full site map, minigames, food and activities.

- **Timeline for organizers:** [TIMELINE.md](TIMELINE.md)
- **Roadmap:** [docs/ROADMAP.md](docs/ROADMAP.md)
- **Server state and deploy log:** [docs/SERVER.md](docs/SERVER.md)
- **Core API for modules:** [docs/CORE-API.md](docs/CORE-API.md)

## Server
Paper 26.4 + ViaBackwards (26.4 and 26.3 clients), void world, anchor at `0 80 0`.

## Repo layout
| Path | What |
|---|---|
| `plugins/nibiru-core/` | NibiruCore, the project core: build helpers, world setup, generators and the module API. Build: `./gradlew build` (JDK 25) → `plugin/build/libs/NibiruCore-<version>.jar` |
| `plugins/nibiru-core/api/` | `ro.nibiru.core.api`: interfaces, records and events that modules compile against (`compileOnly`) |
| `plugins/nibiru-core/plugin/` | The implementation (commands, generators, services); its jar bundles the api classes |
| `plugins/nibiru-events/` | NibiruEvents module (shows and events, by Askarion; not in the repo yet), built on the core API |
| `plugins/nibiru-ui/` | NibiruUI module: welcome window, menus, live map, programme, passport, event bar. [README](plugins/nibiru-ui/README.md) |
| `resourcepack/` | Source of the one server resource pack (base for `/nibiru pack build`) |
| `references/` | Render video, maps and descriptions used as build references |
| `docs/` | Roadmap, server notes, style guide, [core API](docs/CORE-API.md) |
| `tools/render_schem.py` | Render a `.schem` to front/top PNG previews (no dependencies) |

Created in [T3 Code](https://t3.codes).
