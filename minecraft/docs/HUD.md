# The top-left panel (HUD)

Every player sees a small panel in the **top-left corner** of the screen: the NEBUNIRU wordmark, their own points and how many players are online. It replaces the old points counter at the top right, which covered the top of the full-screen menus. Since NibiruEvents 0.8.6 and NibiruUI 0.3.3 the resort's other bars are **lines under it, in the same style**: what is on next, event countdowns, sponsored moments, player shows, the Busculada timer.

![Panel, programme line and an event countdown at GUI scale 2](img/hud/hud2-countdown.png)

- **Points** change the moment they are earned or spent ([POINTS.md](POINTS.md)).
- **Online** changes when someone joins or leaves. It counts the players this player can see, so vanished staff and NPC players are not counted.
- The panel **hides** while a full-screen menu (NibiruUI) or a cinematic is on screen, and comes back afterwards.
- `/ne hud off` hides the panel for that player, `/ne hud on` brings it back. The choice is kept on the player. The lines under it stay; the first of them then moves up to the corner.
- **Without the resource pack** (declined or failed), players get one readable line centred at the top instead: `NEBUNIRU | ★ 1.250 puncte | ● 12 online`, on a thin white bar.

Code: `ro.nibiru.events.points.PointsHud` and `HudLine` (NibiruEvents 0.8.6), `ro.nibiru.ui.HudLine` and the shader (NibiruUI 0.3.3), the art in `resourcepack/assets/nibiru/{font/hud.json,textures/font/hud/}` (made by `tools/make_hud_textures.py`).

## Settings (`activations.yml`)

```yaml
points:
  hud:
    enabled: true            # false = nobody gets the panel
    online-label: "online"   # the word after the number of players
```

`hud.shift` from 0.8.3 and earlier is no longer read; you can leave it in the file.

## The lines under the panel
| Line | From | Shows |
|---|---|---|
| What is on next / live now | NibiruUI (programme) | the show, its stage, time left; the meter fills during the last hour, or with the show while it is live |
| Event countdown | NibiruEvents (`/ne events`) | event name, sponsor, time left, for players in the venue zone |
| Sponsored moment | NibiruEvents | brand and title, time left on the meter |
| Player show (Your Show) | NibiruEvents | the player, the song, the crowd's mood on the meter |
| Busculada | NibiruEvents | lobby countdown, then place, score and time left |

- Each line is the same plate as the panel, with the text in its own colours and a **meter** (32 px, pink) at the end that replaces the boss bar's progress bar.
- Lines stack 2 px apart, in the order they appeared. No bar, no line: there is never an empty plate.
- They **hide** with the panel while a menu or a cinematic is on screen and come back in the same order.
- A line is only re-sent when its text or its meter's pixel really changes, so a countdown that updates every tick sends one change a second ([no flicker in the burst test](#checked-in-the-client)).
- **Bars of other plugins** (not NibiruEvents or NibiruUI) stay centred at the top, as the game draws them.
- **Without the pack** each bar is its normal pink bar, centred.

![The same lines at GUI scale 4](img/hud/hud2-gui4.png)

## How it works

Vanilla Minecraft has no place in a corner of the HUD for a server to write into. The panel uses three things every 26.3 and 26.4 client already has:

1. **A personal boss bar per line.** Its name is the line. The bar is WHITE, and our pack makes the WHITE boss bar sprites transparent, so only the name shows. Only HUD lines use WHITE.
2. **A line of zero width.** The name is built from the `nibiru:hud` font: the plate, the logo and the texts, each followed by negative space (U+E010–E019 = −1 … −512 px), so the whole line measures 0. The game centres a boss bar name, so a line of zero width always starts **exactly in the middle of the screen**, at every GUI scale and window size. The server measures the texts with the default font's advance table (`hud-widths.properties`, a copy of NibiruUI's `widths.properties`; bold adds 1 px).
3. **The text shader moves it to the corner.** NibiruUI's `core/text.vsh` (the only text shader in the pack) checks every glyph drawn in the GUI. When its colour is a *HUD colour* and it sits in one of the first six boss bar rows, the shader moves it from the middle of the screen to 4 GUI px from the left. Boss bar rows are 19 px apart and HUD lines 15 (13 px plate, 2 px gap), so row *n* also moves by 4 − 4*n* px vertically: the panel lands 4 px from the top, the next line right under it. A HUD colour has every channel equal to 3 modulo 8 (`#FBFBFB`, `#FBD35B`, `#B3B3B3`); none of Minecraft's named colours is one, so chat, signs and other plugins' bars never move. The other lines keep their colours: every channel is moved to the nearest HUD value (at most 4 of 255, invisible). HUD lines draw without text shadows, because a shadow is drawn in a darker colour the shader would not recognise.
4. **Mirrors for NibiruEvents bars.** Features keep their own `BossBar` and change its name and progress as before; they show it with `PointsHud.show(player, bar)` instead of `player.showBossBar(bar)`. A player with the pack gets a personal WHITE copy drawn as a HUD line, updated through an Adventure bar listener; a player without it gets the original bar. NibiruUI builds its programme line itself with the same plate (`ro.nibiru.ui.HudLine`; the plugins don't depend on each other).

Why not the other ways:
- **Boss bar plus spaces only** (the old counter): the text can only be moved a fixed number of pixels from the middle. The corner is at a different distance for each window width and GUI scale, which the server doesn't know.
- **Scoreboard sidebar, action bar, title:** fixed places (right side, bottom, middle) that are also in use.
- **A shader alone** can't make text appear; it can only move what the server sends.

### Staying out of the way
- **Stage and event bars (PINK):** the panel is always the **first** boss bar. When it is shown, the player's other bars are taken off and put back after it. The panel's row is the top one (y 0–17), the next bar's name starts at y 22, so the panel never meets the stage's bars, even in narrow windows where a bar reaches the left side. While a menu or a cinematic covers the screen, the panel's name is emptied instead of removing the bar, so the bar keeps its row. A cinematic hides all bars and puts them back at its end in any order; the panel takes the first row back right after.
- **Chat** is at the bottom left and the **action bar** at the bottom centre, far from the panel. The only overlap is with chat *open* on a very small window (GUI height under about 130 px), as with any boss bar.
- **Full-screen menus:** NibiruUI sets the player metadata `nebuniru.fullscreen` while a menu is open. Any plugin that covers the whole screen can set the same key; the panel checks it every tick and blanks every NibiruEvents line. NibiruUI blanks its programme line itself. Blanking instead of removing keeps the order of the lines.

### Sizes (checked in the test client, 26.4, 1280 x 720)
At GUI scale 2 the panel is about 200 x 13 GUI px: `[logo] | (coin) 1.250 puncte | (dot) 1 online` on a see-through dark plate with a pink line underneath. It grows with the numbers: the plate is built from pieces of 1, 2, 4 ... 128 px, so it always fits the text exactly.

| GUI scale | What the client showed |
|---|---|
| 1 | [Panel 4 px from the corner](img/hud/hud-gui1.png), small and sharp; the event bar centred far to the right |
| 2 | [Panel top left](img/hud/hud-gui2.png), the PINK event bar one row lower in the middle, no overlap |
| 4 | [Panel takes about half the width](img/hud/hud-gui4.png); the PINK bar starts below it, still no overlap |
| any | [With a menu open](img/hud/hud-menu-open.png) the panel is gone; after closing it is back, and a `+25` showed at once (1.250 to 1.275) |

### Checked in the client
On 2026-12-13 at about 08:45, on a copy of the live map on the test server (26.4 client, 1280 × 720, NibiruEvents 0.8.6, NibiruUI 0.3.3, NibiruCore 0.5.4):
- [GUI 2](img/hud/hud2-countdown.png) and [GUI 4](img/hud/hud2-gui4.png): the panel, the programme line and an event countdown (`/ne event start concert-demo 120` at Arena A) stacked top left, meter filling.
- [A menu open](img/hud/hud2-menu-open.png): all three lines gone; after closing, all back in the same order.
- **Flicker:** 8 frames 150 ms apart while the countdown ticked from 1:18 to 1:15: every frame shows all lines whole. A line is only re-sent when its text changes.

Not checked in the client yet: the Busculada, sponsored moment and player show lines (same mirror code as the countdown), GUI scale 3 and other window sizes, a 26.3 client through ViaBackwards (the 26.3 shader overlay has the same code), a cinematic, and more than one player online (the count comes from the same join and quit handling).

## When something looks wrong
- **The panel shows a little right of the middle:** the shader didn't run. The pack is too old (rebuild it: `/nebuniru pack build`, then the new sha1 in the NibiruCore config), or the player uses a shader mod that replaces the game's shaders (Iris). The panel still works there, just not in the corner.
- **The panel is centred with a white bar under it:** the player has no pack (declined or failed). That is the fallback.
- **Its row is empty and the stage bar is lower:** a menu or cinematic is on screen for that player, or a plugin added a WHITE bar. Only HUD lines may use WHITE.
- **A NibiruEvents bar still shows pink in the middle:** that feature calls `player.showBossBar` directly; switch it to `PointsHud.show` / `PointsHud.hide`.
- **The numbers are a few pixels off the plate:** the client uses "Force Unicode Font", which has other letter widths.

## For developers
- To change the art: edit `tools/make_hud_textures.py`, run it from the repo root, and copy the advances it prints into `PointsHud` (`LOGO_W` …). `HudLayoutTest` checks the advances against the PNGs, that the line has zero width, and that every drawn piece has a HUD colour and no shadow.
- A new NibiruEvents bar: create a normal `BossBar`, show and hide it with `PointsHud.show(player, bar)` / `PointsHud.hide(player, bar)`, and change its name and progress as usual. The bar's colour and overlay don't matter for pack players.
- The shader part is in `plugins/nibiru-ui/tools/shaders/text.vsh` (`nb_hud`, `NB_HUD_LEFT`, `NB_HUD_TOP`, `NB_HUD_TIGHTEN`, `NB_HUD_ROWS`). After editing it, regenerate both copies (26.4 and `overlay_26_3`) with the `shaders()` step of `plugins/nibiru-ui/tools/make_ui_pack.py`.
