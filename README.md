<img src="assets/icon.svg" width="64" height="64" alt="">

# NIBIRU in Minecraft — blocky

Hackathon project: recreating the **NIBIRU** festival resort (Costinești, home of *Beach, Please!*) in Minecraft, starting with the Beach, Please! main stage, then the full site map, minigames, food and activities.

- **Timeline for organizers:** [TIMELINE.md](TIMELINE.md)
- **Roadmap:** [docs/ROADMAP.md](docs/ROADMAP.md)
- **Server state and deploy log:** [docs/SERVER.md](docs/SERVER.md)

## Server
Paper 26.4 + ViaBackwards (26.4 and 26.3 clients), void world, anchor at `0 80 0`.

## Repo layout
| Path | What |
|---|---|
| `plugins/nibiru-core/` | NibiruCore plugin (build helpers). Build: `./gradlew build` (JDK 25) |
| `references/` | Render video, maps and descriptions used as build references |
| `docs/` | Roadmap, server notes |
| `tools/render_schem.py` | Render a `.schem` to front/top PNG previews (no dependencies) |

Created in [T3 Code](https://t3.codes).
