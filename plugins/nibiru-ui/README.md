# NibiruUI

The in-game menus of NEBUNIRU WORLD: welcome window, main menu, live map, programme, passport, tour and the event bar.
A [core API](../../docs/CORE-API.md) module (`ui`), needs NibiruCore 0.4.0.

![Main menu](../../references/renders/ui-v1/hub.en.png)

It works like MeridianUI on Garden (screens in YAML, buttons that send checked actions, own art), but it draws with
Minecraft's own dialog windows plus a resource-pack font. MeridianUI's cursor canvas only links on Minecraft 26.3 and
this server stays on 26.4. Players without the pack get the same menus as plain text.

## For players
| Command | Opens |
|---|---|
| `/menu` (`/meniu`) | Main menu. Also on the Quick Actions key (G) and in the Esc menu |
| `/program` (`/programme`) | What is on now and next, with reminders |
| `/harta` (`/map`) | Map with your position, and the places |
| `/pasaport` (`/passport`) | 12 stamps, collected by walking up to places |

Romanian or English follows the player's game language; they can change it in Settings.

## For organizers
- **Backstage** (button in the main menu, permission `nibiru.ui.backstage`, default op): start, stop or move a show by 5 minutes,
  and announce to everyone. This changes the programme, the bar and the reminders. **It does not run the show itself**: that is
  the job of the events module.
- `/nibiru ui check` builds every screen and lists places with no floor to land on.
- `/nibiru ui reload` applies edits. If a file has mistakes it lists all of them and keeps the old menus.
- `/nibiru ui open <player> <screen>` shows a screen to someone.

## Edit the content
Files are in `plugins/NibiruCore/modules/ui/`:

| File | What |
|---|---|
| `festival.yml` | Places, attractions, tour, food and the programme. **The 8 acts are invented caricatures; their times and places are placeholders** |
| `menus.yml` | Welcome, main menu, games, food, help. Add your own menu here and open it with `open/<id>` |
| `lang/ro.yml`, `lang/en.yml` | Every other text |
| `config.yml` | When the welcome shows, event bar, reminder time, stamp distance |

Buttons can only do what `menus.yml` lists at the top (open, place, go, show, tour, roulette, close). The server checks each
click again, so nothing sent by a modified client runs a command or opens Backstage.

## Put it on the server
1. `./gradlew build` (JDK 25), then copy `build/libs/NibiruUI-<version>.jar` next to NibiruCore 0.4.0 and restart.
2. `/nibiru pack build` adds our art to the server pack and prints its sha1.
3. Host the zip. The repo is private, so either use any public file host or set `pack-host.enabled: true` in `config.yml`.
4. Put the address and sha1 in NibiruCore's `config.yml` (`resource-pack.url`, `sha1`) and reload.
5. `/nibiru ui check` should say `0 note(s)`.

The pack also restyles every vanilla button and the pink boss bar while it is loaded.

## Change the art
- `tools/icons.txt` holds the icons as ASCII drawings. `python3 tools/make_ui_pack.py` (needs Pillow) rebuilds the pack folder.
- `./gradlew test && python3 tools/render_ui.py --client <minecraft client.jar>` draws every screen to `build/ui-preview/` and
  fails if a text doesn't fit. Add `--size 427x240` for the default small window.
