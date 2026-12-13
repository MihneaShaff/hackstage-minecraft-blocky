# NibiruUI

The in-game menus of NEBUNIRU WORLD: welcome window, main menu, `/warp`, live map, programme, passport, tour and the event bar.
A [core API](../../docs/CORE-API.md) module (`ui`), needs NibiruCore 0.4.4.

![Main menu](../../docs/img/menus/hub.jpg)

Every menu is a full-screen page with its own mouse pointer, buttons and art. It is our own code: no MeridianUI, no mods,
no Minecraft windows. Works on 26.4 and on 26.3 clients. Players without the server's texture pack, and the one form where
you type (announce), get Minecraft's own dialog windows with the same content.

## For players
| Command | Opens |
|---|---|
| `/menu` (`/meniu`) | Main menu. Also on the Quick Actions key (G) and in the Esc menu |
| `/warp` (`/destinatii`) | Every destination on one page, grouped by neighbourhood; a click takes you there. `/warp beach` goes straight to a place |
| `/program` (`/programme`) | What is on now and next, with reminders |
| `/harta` (`/map`) | Map with your position, and the places |
| `/pasaport` (`/passport`) | 12 stamps, collected by walking up to places |

Move the mouse, click, **Shift goes back**. Romanian or English follows the player's game language; they can change it in Settings.

## For organizers
- **Backstage** (button in the main menu, permission `nibiru.ui.backstage`, default op): start, stop or move a show by 5 minutes,
  and announce to everyone. This changes the programme, the bar and the reminders. **It does not run the show itself**: that is
  the job of the events module.
- `/nebuniru ui check` builds every screen, lists places you can't land on and, apart from that, the ones still hidden because nothing is built there.
- `/nebuniru ui reload` applies edits. If a file has mistakes it lists all of them and keeps the old menus.
- `/nebuniru ui open <player> <screen>` shows a screen to someone.

Other plugins open pages in the same style: [docs/MENUS.md](../../docs/MENUS.md).

## Edit the content
Files are in `plugins/NibiruCore/modules/ui/`:

| File | What |
|---|---|
| `festival.yml` | Neighbourhoods, places, attractions, tour, food and the programme. **The 8 acts are invented caricatures; their times and places are placeholders** |
| `menus.yml` | Welcome, main menu, games, food, help. Add your own menu here and open it with `open/<id>` |
| `lang/ro.yml`, `lang/en.yml` | Every other text |
| `config.yml` | When the welcome shows, event bar, reminder time, stamp distance |

Buttons can only do what `menus.yml` lists at the top (open, place, go, show, tour, roulette, close). The server checks each
click again, so nothing sent by a modified client runs a command or opens Backstage.

**No diacritics, and the place is a resort**, never a festival: a test fails the build on both (`playersReadResortAndNoDiacritics`).

### Destinations (`/warp`)
![Warp page](../../docs/img/menus/warp.jpg)

```yaml
areas:                      # the frames of the page, in this order
  nou: {name: {ro: Cartierul nou, en: New quarter}, color: '#ffc21f'}
places:
  shop: {icon: pass, color: '#ff5fb0', area: nou, art: tshirt, at: [137.5, 80, 240.5, 0], name: {...}, about: {...}}
```
- `area` puts a place in a frame; without it the place is not on the page. `art` is a [card picture](../../docs/MENUS.md#pictures).
- `at` is x, y, z and yaw (0 south, 90 west, 180 north, -90 east). Change it and run `/nebuniru ui reload`, or add `point: <name>`
  and move the place with `/wp set <name>`.
- **A place with no block under it is hidden** from the page, the map and the menus, and nobody is sent there. The server looks
  again every minute, so a new building shows up by itself after it is pasted.
- The layout is automatic: 8 places to a row, 3 rows to a page, then arrows.
- The map picture ends at Z 230, so the new quarter in the south is on `/warp` but not on `/harta`.

### New texts on a running server
A new jar brings new texts. At every start and reload each file above is compared with the list of all versions we ever shipped
(`text-history.txt`):

| The file on the server | What happens |
|---|---|
| Never edited | Replaced by the new one, with a line in the log |
| Edited, older `file-version` | Stays. The log names it, and our new version is put in `modules/ui/new/` to compare with |
| Edited, current `file-version` | Stays |

After changing a text file in `src/main/resources` run `python3 tools/text_history.py` (the build fails without it). Raise
`file-version` when people with an edited file should hear about the change.

## Put it on the server
1. `./gradlew build` (JDK 25), then copy `build/libs/NibiruUI-<version>.jar` next to NibiruCore 0.4.4 and restart.
2. `/nebuniru pack build` adds our art to the server pack and prints its sha1.
3. Host the zip. The repo is private, so either use any public file host or set `pack-host.enabled: true` in `config.yml`.
4. Put the address and sha1 in NibiruCore's `config.yml` (`resource-pack.url`, `sha1`) and reload.
5. `/nebuniru ui check` should say `0 note(s)`.

The pack also restyles every vanilla button while it is loaded. With the pack, the programme bar ("Next ... / LIVE ...") is a line under the top-left panel in the panel's style (0.3.3, [HUD.md](../../docs/HUD.md)); without it, the pink boss bar.

## Change the art
- `tools/canvas_art.py` draws the sunrise, the sea, the ships, panels and buttons.
- `art/cards/*.png` are the card pictures (48 x 48); `tools/make_cards.py` draws ours.
- `tools/icons.txt` holds the icons as ASCII drawings. `python3 tools/make_ui_pack.py` (needs Pillow) rebuilds the pack folder.
- `./gradlew test && python3 tools/render_ui.py --client <minecraft client.jar>` draws every screen to `build/ui-preview/` and
  fails if a text doesn't fit. Add `--size 427x240` for the default small window.
- `tools/make_sprites.py` photographs our Blockbench models for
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

**Nothing in the shader may depend on `gl_VertexIndex`.** The game puts every quad of a frame in one shared buffer, so the first
corner of a quad can have any number, depending on what else is in view. Until 0.2.2 the shader took the corner from
`gl_VertexIndex & 3`: near the text displays of Hype Play the sky turned by 90 or 180 degrees and every tile lit up
([before](../../docs/img/menus/sky-bug-before.jpg), [after](../../docs/img/menus/sky-bug-after.jpg), [26.3](../../docs/img/menus/sky-bug-after-26.3.jpg), the same 24 head positions).
Now a picture that covers the window is centred on the canvas, so the sign of the position is the corner, and a hover picture
carries its width and height in the red and green of its text colour (`Sheet.draw`, `Sheet.cover`).

`Pages` lays the screens out, `Sheet` is the drawing board, `Text` measures text like the client. The shaders replace the
vanilla `core/text` of 26.4 and, through a pack overlay, of 26.3: **a new Minecraft version needs them checked again.**
