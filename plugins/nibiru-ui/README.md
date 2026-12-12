# NibiruUI

The in-game menus of NEBUNIRU WORLD: welcome window, main menu, live map, programme, passport, tour and the event bar.
A [core API](../../docs/CORE-API.md) module (`ui`), needs NibiruCore 0.4.1. NibiruEvents and BetterModel are optional: they bring show control to life.

![Main menu](../../references/renders/ui-v2/hub.png)

Every menu is a full-screen page with its own mouse pointer, buttons and art. It is our own code: no MeridianUI, no mods,
no Minecraft windows. Works on 26.4 and on 26.3 clients. Players without the server's texture pack, and the one form where
you type (announce), get Minecraft's own dialog windows with the same content.

## For players
| Command | Opens |
|---|---|
| `/menu` (`/meniu`) | Main menu. Also on the Quick Actions key (G) and in the Esc menu |
| `/program` (`/programme`) | What is on now and next, with reminders |
| `/harta` (`/map`) | Map with your position, and the places |
| `/pasaport` (`/passport`) | 12 stamps, collected by walking up to places |

Move the mouse, click, **Shift goes back**. Romanian or English follows the player's game language; they can change it in Settings.

## For organizers
- **Backstage** (button in the main menu, permission `nibiru.ui.backstage`, default op): start, stop or move a programme entry
  by 5 minutes, and announce to everyone. An entry with `show: <id>` in `festival.yml` also starts that show on stage, by the
  clock or by hand.
- **Show control** (first page of Backstage, or a right-click on the light desk): pick a show, START, STOP, BLACKOUT, short
  looks, and a manual desk for flames, CO2, fireworks, lasers, lights, strobes and the LED screens. See
  [SHOW-CONTROL.md](../../docs/SHOW-CONTROL.md).
- `/nibiru ui desk` makes the block you look at the light desk.
- `/nibiru ui show [id]`, `/nibiru ui stop` and `/nibiru ui screens <animation>` do the same from chat or console.
- `/nibiru ui check` builds every screen and lists places with no floor to land on.
- `/nibiru ui reload` applies edits. If a file has mistakes it lists all of them and keeps the old menus.
- `/nibiru ui open <player> <screen>` shows a screen to someone.

## Edit the content
Files are in `plugins/NibiruCore/modules/ui/`:

| File | What |
|---|---|
| `festival.yml` | Places, attractions, tour, food and the programme. **The 8 acts are invented caricatures; their times and places are placeholders** |
| `menus.yml` | Welcome, main menu, games, food, help. Add your own menu here and open it with `open/<id>` |
| `desk.yml` | Show control: which shows, looks, colours and buttons, and what each button fires |
| `lang/ro.yml`, `lang/en.yml` | Every other text |
| `config.yml` | When the welcome shows, event bar, reminder time, stamp distance |

Buttons can only do what `menus.yml` lists at the top (open, place, go, show, tour, roulette, close). The server checks each
click again, so nothing sent by a modified client runs a command or opens Backstage.

## Put it on the server
1. `./gradlew build` (JDK 25, and `-PbetterModelJar=<BetterModel 3.9 jar>` if it isn't where `build.gradle.kts` looks), then copy `build/libs/NibiruUI-<version>.jar` next to NibiruCore 0.4.1 and restart.
2. `/nibiru pack build` adds our art to the server pack and prints its sha1.
3. Host the zip. The repo is private, so either use any public file host or set `pack-host.enabled: true` in `config.yml`.
4. Put the address and sha1 in NibiruCore's `config.yml` (`resource-pack.url`, `sha1`) and reload.
5. `/nibiru ui check` should say `0 note(s)`.

The pack also restyles every vanilla button and the pink boss bar while it is loaded.

## Change the art
- `tools/icons.txt` holds the icons as ASCII drawings. `python3 tools/make_ui_pack.py` (needs Pillow) rebuilds the pack folder.
- `./gradlew test && python3 tools/render_ui.py --client <minecraft client.jar>` draws every screen to `build/ui-preview/` and
  fails if a text doesn't fit. Add `--size 427x240` for the default small window.
- `tools/canvas_art.py` draws the panels, buttons and scenery. `tools/make_sprites.py` photographs our Blockbench models for
  the menus, so a changed model needs one run of it. `make_ui_pack.py` packs both.

## How the full-screen menus work
1. `Canvas` sends text displays to one player only, at their eyes. Nothing is added to the world.
2. They carry text opacity 253. The pack's text shader (`tools/shaders/`) draws anything with that mark flat on the screen,
   480 x 270 units, whatever the window size, GUI scale or field of view. Sky light picks an effect (hover, pulse, float,
   animation), block light its parameter.
3. The player sits on an invisible seat, so turning the head is moving the mouse. The shader reads the camera for the pointer
   and the hover looks, so they follow without lag; the server reads the same angles for clicks.
4. The client is told it is in spectator mode, which hides the hand and hotbar and still reports clicks. The server keeps the
   real game mode, position and input, and ignores movement from the menu.
5. Teleports, damage, death, a game mode change or quitting close the page and put everything back.

`Pages` lays the screens out, `Sheet` is the drawing board, `Text` measures text like the client. The shaders replace the
vanilla `core/text` of 26.4 and, through a pack overlay, of 26.3: **a new Minecraft version needs them checked again.**
