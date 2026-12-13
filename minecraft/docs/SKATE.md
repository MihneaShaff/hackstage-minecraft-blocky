# Skatepark: riding, tricks, shop and NPC skaters

Plugin `plugins/nibiru-skate` (module `skate` of NibiruCore). The park itself, its models and the measured surface are described in
[SKATEPARK-BUILD.md](SKATEPARK-BUILD.md). What players see is in Romanian.

| | |
|---|---|
| ![The board shop at Bogdan's counter](img/skate/shop.jpg) | ![Riding, with an NPC skater on the quarter pipe](img/skate/riding.jpg) |
| ![A 50-50 on the flat rail: combo, multiplier and balance bar](img/skate/grind.jpg) | ![The start of the 60 second run on the mega ramp](img/skate/run-start.jpg) |

Client test of 0.1.1 on the test server (keys held by the test client). Every pose, drawn without a game:

![Every pose of a rider, seen from both sides](img/skate/poses.png)

## For guests

Walk into the skatepark and a board appears in your hotbar. Right-click with it and you are riding. While you ride the board is under your feet, so it leaves your hand (a small mouse holds its place in the hotbar: any click pushes); it comes back when you step off. The borrowed board (Orbita) is free
for everybody. When you leave the park the board goes back by itself.

| Keys | On the ground | In the air |
|---|---|---|
| `W` | push; in a ramp it pumps, so you gain speed | hold: Melon (with `CTRL`: Nosegrab) |
| `S` | brake | hold: Indy (with `CTRL`: Tailgrab) |
| `A` / `D` | carve; on a rail or in a manual keep your balance | spin: 180, 360, 540 |
| `SPACE` | hold to crouch, let go for an ollie | flip: alone Kickflip, `A` Heelflip, `D` 360 Flip, `S` Pop Shove-it, `W` Impossible |
| `CTRL`, or `W` + `S` | manual | |
| mouse | turning away from the direction of travel steers; looking back does not | look around |
| `SHIFT` | step off | step off |
| `F5` | see yourself on the board | |
| left or right click | a kick: up to 2.2 m/s more on the flat, one every 0.28 s, never faster than `W` | kept for 0.2 s, so a click just before landing counts |

- **Out of a ramp** you fall back into it. Keep `W` pressed and you go up onto the deck instead.
- **Grind:** land on a rail, a ledge or the edge of the pool, moving along it. The board sets itself: 50-50, 5-0 (`S` held), Nosegrind
  (`W` pressed) or Boardslide (board across the rail). `SPACE` jumps off.
- **You fall** if you land sideways, too hard, in the middle of a flip or still holding the board, if you lose your balance, or if you hit
  a wall fast. After about a second you are back on the board at your last flat spot.
- **Combo:** points add up, and each *different* trick adds one to the multiplier (up to x10). The same trick again pays half, then a
  third. The score is yours after 1.1 seconds of clean riding; a fall loses it. A manual between two tricks keeps the combo alive.
- **60 second run:** start on the painted marker on top of the mega ramp (`/skate cursa` takes you there). The clock starts when you leave
  the marker. Each of the other painted markers is worth 500 once per run. A combo that is still alive at the end counts.
- **The score board** on the stand shows the three best combos and runs of the day.

### The shop

Click Bogdan (he turns to you and says a line), or type `/skate`. The counter has no invisible click box any more. Seven boards, a helmet and pads, paid with resort points, plus the free board. What you buy
stays yours and shows in `/inventar`. Helmet: you get up faster after a fall (0.85 s instead of 1.3 s). Pads: you survive harder landings.
Boards only change the look.

### Controls panel

![The controls panel at GUI scale 2](img/skate/panel-gui2.jpg)
![The controls panel at GUI scale 3](img/skate/panel-gui3.jpg)

While you are on a board, the right side of the screen shows the controls: push (`W` or a click), carve, ollie, grind, step off and
the 60 second run. It goes away when you step off. `/skate ui` hides it for good (and brings it back).

- It is the game's own sidebar, so it keeps its place and size at every GUI scale and window size: away from the HUD in the top
  left corner, the points bar at the top and the trick line above the hotbar.
- The rider gets a scoreboard of their own for the ride and their old one back afterwards; the teams of the main scoreboard are
  copied, so name tags look the same. If another plugin already shows a sidebar to that player, it stays and the panel is skipped.
- The key pictures are the font `nibiru:skate_keys` (`resourcepack/assets/nibiru/font/skate_keys.json`, drawn by
  `plugins/nibiru-skate/tools/make_keys.py`). Without the pack they show as squares; the words still read.

### Clicks while riding

A click is a kick and nothing else: no hit, no block, no shop and no other plugin's menu, in any game mode and under WorldGuard.
While riding, the board's place in the hotbar holds an item that is invisible in the hand (`nibiru:skate/push`, a mouse in the
hotbar), because the game only tells the server about a right click into the air when something is in the hand.

## For organizers

`plugins/NibiruCore/modules/skate/config.yml`, then `/nebuniru modules reload skate`:

| Key | Default | What |
|---|---|---|
| `world` | `world` | where the park stands |
| `camera-follow` | `true` | the camera turns with the board on `A` / `D` |
| `max-riders` | 16 | players on boards at the same time |
| `points.score-per-point` | 1500 | trick score for one resort point |
| `points.daily` | 40 | most points a day from tricks; the resort's daily cap applies too |
| `points.record-bonus` | 10 | once a day for beating the best combo, once for the best run |
| `run.seconds`, `run.marker-score` | 60, 500 | the timed run |
| `prices.*` | 40 to 200 | shop prices |
| `npcs` | `true` | the skaters that ride by themselves |

Records are in `records.yml` next to it (14 days kept). Commands for players: `/skate`, `/skate placa`, `/skate cursa`, `/skate ui`.
Telemetry: `skate.ride`, `skate.run`, `skate.buy`, `skate.points`.

## NPC skaters

Before this plugin nobody skated here: no NPC of `life.yml`, `venue-staff.yml` or any plugin stands at the old bowl (the closest ones, at
the sports courts, play ball). So there is exactly one skater per `skate.npc.*` path of `layouts/skate.json`: Vlad Trotuar, Mara Rotila and
Radu Balustrada. They follow the surface with the same gravity as players, push on the flat, hop down the stairs, get air and do flips and
grabs. They exist only while somebody is within 36 blocks of the park.

## How it works

- **The surface comes from the design.** The build copies `layouts/skate.json` and `skate-surface.bin` into the jar; there are no
  coordinates in the code. After a change of geometry, rebuild this plugin. The tests ride the real park, so a ramp that can't be ridden
  fails the build.
- **Edges stay sharp.** Heights are blended only between samples that can be one slope; a tower side or a stair is an edge, not a steep
  hill. The survey marks the narrow tops of the two jump lips as wall; riders who arrive at their level or above may cross them.
- **Physics** (`Board`, no Bukkit): fixed steps of 1/120 s fed with real time, so the ride is the same at 20 or 10 TPS. Gravity 13 m/s²,
  top speed 14 m/s. A jump that would end past its landing slope is shortened by up to 40%.
- **The rider** (`Figure`, `Pose`): one invisible display moves; the board, the eight body parts and the player sit on it, so nothing lags
  behind. The real player is invisible and looks out from just above the figure's head. The game can only show a *seated* passenger, and
  it would swing the legs of a walking NPC, which is why the body is made of parts we can pose.
- **Skins** (`Skin`): four item models with one small square per skin pixel, coloured through `custom_model_data`. A visitor's own skin
  works without a shader or a pack rebuild. The server reads it from Mojang's texture server; without one the guest gets a resort skin.
- **Who sees it:** players within 72 blocks. Entities are never saved, and they are removed on quit, reload and disable.
- **Only the core API is needed.** `Menus`, `PointsBank` and `Rewards` are looked up when used. Without NibiruUI the shop opens as clickable
  chat lines; without NibiruEvents the free board still works.

## Install

1. NibiruCore with the skatepark generator; the `skate_*` models in `plugins/BetterModel/models/`; `/nebuniru gen skate paste`.
2. `resourcepack/assets/nibiru` (folders `items/skate`, `models/item/skate`, `textures/item/skate`, `textures/font/skate` and the file
   `font/skate_keys.json`) into the pack base.
3. `NibiruSkate-<version>.jar` into `plugins/`, restart, `/nebuniru pack build` (the plugin adds its four body models by itself), then serve
   the new pack as usual.
4. NibiruUI built after `art/cards/skate_*.png` were added, so the shop shows the boards.

Until the blocks are there, the plugin refuses to start a ride and says the park is still being built.

## Tested in the game (0.1.1, 2026-12-13)

On the test server with a 26.4 client whose keys were held by a script: right-click mounts; W pushes to 32 km/h and drops into the
pool; A carves and the camera follows; SPACE held and let go gives an Ollie; an ollie onto the flat rail gives Ollie + 50-50 with the
balance bar; hitting a curb fast is a fall ("Ai intrat in bordura!", the combo is lost) and the board is back at the last flat spot a
second later; `/skate cursa` puts you on the start marker, the clock starts when you roll off and stops after 60 s; the day's record
board updates and the record bonus is paid; SHIFT leaves and the board is back in the hotbar; clicking Bogdan opens the shop with all
boards, helmet and pads. 0.1.1 fixed the one thing that looked wrong: the held board floated next to the rider.

Rolling back down a ramp the camera keeps looking the way you went up (you ride fakie). Turn the mouse to look ahead; looking back
towards the direction of travel never steers.

## Tests

`./gradlew build` in `plugins/nibiru-skate` (through `tools/rt`). `PREVIEW=poses.png ./gradlew test --tests '*PosePreview*'` draws the
picture above without a game; `TRACE=1` prints every test ride.
