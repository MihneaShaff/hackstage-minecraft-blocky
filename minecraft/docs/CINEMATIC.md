# Cinematic tours (presentation videos)

An in-game camera tour of the site, made to be screen-recorded with OBS as the project's presentation video. A cinematic is a list of **shots**. Each shot has a smooth camera move between anchors, text on screen (black cinema bars, titles, framed text boxes, a chapter tag) and timed actions: start a show, fire stage gear, spawn a dancing crowd or a stage host.

Code: `ro.nibiru.events.cinematic` (`CinematicService`, `CinematicSession`, `CinematicLoader`, `CameraTrack`, `Spline`, `Timeline`, `DancingCrowd`, `StageHost`, `Hud`, `PointsPopup`) · Files: `plugins/NibiruEvents/cinematics/*.yml` (copied on first start, like `shows/`) · Draft: [`cinematics/presentation.yml`](../plugins/nibiru-events/plugin/src/main/resources/cinematics/presentation.yml).

## Recording a take

1. **Server.** Upload the plugin and let it start once, so it copies `cinematics/presentation.yml`. After you edit the file, run `/ne reload`. Check it with `/ne cinematic list`: missing anchors show in red, and files that failed to load show the reason, including the shot.
2. **Resource pack.** Accept the server pack when you join. It carries the NPC skins, the fixture textures and the music, so it has to be the server pack (`resource-pack.mode` in `config.yml`, or the ItemsAdder pack on blocky, see [RESOURCE-PACK.md](RESOURCE-PACK.md)). If you decline it, NPCs show the default skin and the stage FX lose their textures.
3. **Minecraft video settings.**
   - Render distance 16 or more and simulation distance 10 or more, so the aerial shots don't show a fog wall and the dancers keep moving.
   - FOV 70 to 80. Higher looks fish-eyed on the stage.
   - Graphics *Fancy*, smooth lighting on, clouds off (they cut through the aerials).
   - Turn off *View Bobbing* and *Distortion Effects*. Set *Chat* to *Hidden* (Options, Chat Settings) so command replies don't end up in the video.
   - GUI scale 2 at 1080p keeps titles readable without covering the frame.
4. **HUD: press F1.** The cinematic draws everything it shows (the black bars, the framed text boxes, the titles, the chapter tag, the fades) with display entities in front of the camera, not in the game's HUD. F1 hides the HUD (boss bars from other plugins, the points counter, the action bar, chat) and keeps all of the cinematic's own picture. The layout assumes a 16:9 window and FOV 70; a wider FOV makes the bars thinner, never leaves a gap.
5. **World.** `/time set 13000` and `/weather clear` for a stable look. The draft also sets time and weather for the viewer only (actions `time` and `weather`) and resets them at the end. `/gamerule doDaylightCycle false` keeps the light identical between takes.
6. **OBS.** Canvas and output 1920x1080, 60 FPS. Use *Game Capture* (or *Window Capture* for the Minecraft window) and record to MKV, then remux to MP4. Encoder: NVENC/AMF/QuickSync at CQP 18-20, or x264 CRF 18. Cap Minecraft at 120 FPS or *Unlimited* with VSync on: the client glides the camera between server ticks, so a high client frame rate gives a smooth 60 FPS video.
7. **Play.** Stand anywhere and run `/ne cinematic play presentation`. Your game mode, position and flight are saved. After a short moment (about 0.2s) the camera takes over. At the end everything comes back. **SHIFT** or `/ne cinematic stop` stops it early. From the console, or to record on a second account: `/ne cinematic play presentation <player>`.
8. **One shot at a time.** `/ne cinematic shot presentation 3` plays only shot 3. Use it to re-record a single shot and cut it in the edit. Note: a crowd, host or show started by an earlier shot doesn't exist in a single-shot preview.

The camera, the on-screen layer, the NPCs and the stage gear fired by the cinematic are only for the viewer (`audience: viewer`, the default). Other players online see nothing, so you can record on the live server.

## Authoring shots

1. Fly to where the camera should be (creative or spectator), look where it should look and run **`/ne cinematic here`**. The plugin prints a keyframe line relative to the **nearest anchor**, for example:

   ```
   - {anchor: stage_front, offset: [-6.0, 5.0, 26.0], yaw: 172.5, pitch: 9.0}
   ```

   Click it to copy it. Paste it under a shot's `camera:`. `/ne cinematic here <anchor>` uses that anchor. `/ne cinematic here <cinematic>` picks the nearest anchor among those the cinematic already uses.
2. Add one line per position along the move: 2 to 4 keyframes per shot is usually enough. The camera passes through every keyframe on a smooth curve.
3. For a move that stays locked on a subject, replace `yaw`/`pitch` with `look-at: <anchor>` and `look-offset`. When every keyframe of a shot has `look-at`, the camera keeps tracking the (smoothed) target the whole time. For a circle around something, use `orbit:`.
4. `/ne reload`, then `/ne cinematic shot <id> <n>` to check it.

Everything is relative to anchors. When an anchor moves (`/ne anchor set <id>`), the shots that use it move with it. Never write raw coordinates.

## Format

```yaml
id: presentation                 # default: the file name
name: "NIBIRU in Minecraft - prezentare"
camera: entity                   # entity (smooth, default) or player (fallback, see below)
smoothing: 2                     # client-side glide between server ticks, in ticks (0-10)
bpm: 128                         # dancers' tempo when no show with music is running (default 120)
stop-shows: true                 # stop the shows this cinematic started when it ends
skippable: true                  # SHIFT stops the cinematic

shots:
  - id: scena                    # default: shot-<n>
    duration: 14s                # any duration format from SHOW-ENGINE.md (12, 12s, 1:05, 500ms)
    easing: ease-in-out          # linear | ease-in-out (default) | ease-in | ease-out, over the whole shot
    transition: cut              # cut (default) | glide: start from where the previous shot ended
    chapter: "<white>02</white> <gray>| Main Stage</gray>"   # small tag in a boss bar at the top; stays until changed, "" hides it
    camera:                      # keyframes; or `orbit:` instead
      - {anchor: crowd_center, offset: [-10, 6, 18], look-at: stage_center, look-offset: [0, 6, 0]}
      - {anchor: stage_front, offset: [-6, 5, 26], yaw: 175, pitch: 8, at: 14s}
    text:
      - {at: 1s, title: "<b>NIBIRU</b>", subtitle: "...", fade-in: 0.5s, stay: 3s, fade-out: 0.8s}
      - {at: 4s, lower: "<gray>Lower third</gray>", for: 4s, style: actionbar}   # or style: bossbar, color: pink
    actions:
      - {at: 0s, show: mega-demo}                       # audience: viewer (default) | world | all; loop: true
      - {at: 9s, show-stop: all}                        # or a show id; only shows this cinematic started
      - {at: 2s, fixture: flames, action: fire, pattern: chase, style: purple}   # like a show's fixture cue
      - {at: 2s, preset: ice-drop}                      # a preset from fixtures.yml
      - {at: 3s, points: 50, label: "Bulbuc Cola"}      # demo "+50 puncte NIBIRU" card, no real points
      - {at: 0s, crowd: {anchor: stage_front, offset: [14, -5, 15], count: 18, face: stage_center, keep: 3}}
      - {at: 0s, host: {anchor: stage_front, offset: [0, 0, -3], skin: dj_1, lines: ["Sus mainile!"]}}
      - {at: 7s, drop: "Sus mainile!"}                  # host: hands up, jump, line; crowd: everyone jumps
      - {at: 0s, sound: minecraft:ui.toast.in, volume: 0.8, pitch: 1}
      - {at: 0s, time: 18000}                           # viewer only: 0-24000, day, noon, sunset, night, midnight, sunrise
      - {at: 0s, weather: clear}                        # viewer only: clear | rain
```

### Camera

| Key | Meaning |
|---|---|
| `anchor` | An anchor from `zones.yml` (or a NibiruCore point, see [CORE-API.md](CORE-API.md)). |
| `offset` | `[right, up, forward]` in the anchor's frame, the same convention as `fixtures.yml` (`SimpleFixtureService.offset`). Stage anchors face the audience, so `forward` from `stage_front` goes into the crowd. |
| `yaw`, `pitch` | Where the camera looks. **`yaw` is relative to the anchor's facing**: 0 = the way the anchor faces, 180 = looking back at it. `pitch` is absolute: positive looks down, -90 to 90. |
| `look-at`, `look-offset` | Look at another anchor plus `[right, up, forward]` in that anchor's frame. Don't combine with `yaw`/`pitch`. |
| `at` | Seconds into the shot. Without it, keyframes are spread evenly from 0s to the end of the shot. With `transition: glide`, the previous shot's last pose is an implicit first keyframe at 0s, so the first written keyframe needs `at` > 0 (or no `at`). |

`orbit: {anchor, radius, height, from-angle, to-angle, look-at, look-offset}` circles the anchor at `radius` blocks and `height` blocks up. Angle 0 is in front of the anchor (its facing), 90 is to its right. `look-at` defaults to the orbit's anchor. It becomes one keyframe every 15 degrees, spread evenly over the shot. `glide` doesn't combine with `orbit`.

How it moves: position follows a Catmull-Rom curve through the keyframes (Hermite form, so unevenly timed keyframes still glide). The shot's easing is applied to time along the whole curve, so `ease-in-out` starts and stops softly. Yaw goes the short way round (170 to -170 turns 20 degrees, not 340). Shots that track a `look-at` compute the angle from the smoothed position to the smoothed target on every tick.

### Texts

| Entry | Shown as |
|---|---|
| `title` / `subtitle` | The big centred title and its subtitle, drawn in the picture, with `fade-in`, `stay`, `fade-out`. |
| `lower` | A framed text box (dark violet, semi-transparent) at the bottom of the picture, above the black bar, for `for` seconds (default 4s), fading in and out. `side: left` (default) or `right`. Use `<newline>` for a second line. |
| shot `chapter` | A small tag at the top left, under the bar. It stays until the next chapter. |

Nothing goes to the boss bar, the action bar or the title HUD. The picture opens from black and closes to black, and a cut to a far part of the site (more than 40 blocks) dips to black for about a second while the new place loads.

All texts are MiniMessage. Player-facing text is Romanian **without diacritics** (a unit test checks every resource file).

### Actions

| Action | Notes |
|---|---|
| `show: <id>` | Plays a show from `shows/` from now. `audience: viewer` (default) keeps its effects, music and time change on the viewer. `loop: true` loops it. With `stop-shows: true` it stops when the cinematic ends. |
| `show-stop: <id or all>` | Stops shows this cinematic started. |
| `fixture: <target or [targets]>` | `action`, `pattern` and any driver parameter, exactly like a `type: fixture` cue ([STAGE-FX.md](STAGE-FX.md)). Durations in beats (`4b`) use the running show's BPM, else `bpm`. |
| `preset: <name>` | A preset from `fixtures.yml`. |
| `points: <n>` | Only with `show-points: true` at the top of the file (default false). A "+n puncte" card with an optional `label`, a chime and a rise. It floats in front of the camera, or above `anchor` + `offset` (default `[0, 3, 0]`) when `anchor` is set. It's a demo: no points are given. |
| `crowd: {...}` | A dancing crowd (below). |
| `host: {...}` | A stage host / hype-man (below). |
| `drop: <line>` | The drop: every host raises its arms, jumps and says the line (or `drop: true` for no line). Every crowd jumps together. |
| `sound: <key>` | Plays to the viewer. `volume`, `pitch`. |
| `time`, `weather` | For the viewer only, reset at the end. |

**Crowd** (`crowd:`): `anchor`, `offset`, `count` (1-120, default 24), `layout: grid` (`rows`, default 4, `spacing`, default 1.8) or `scatter` (`radius`, default 8), `face: <anchor>` (what they watch, default the anchor's facing; the grid's front row is the one nearest to it), `skins` (pack skin names, default teens, artists, parents, staff), `energy` (0-1, how often each dancer moves on a beat, default 0.8), `bpm` (default: the running show's track, else the file's `bpm`, else 120), `seed` (same seed = same crowd in every take), `visible: viewer | all`, `keep`.

Each dancer gets one move: hops on 1 and 3, knee bounce, fist pump with a head bang, or a sway with small turns. Beats come from the clock: with a show running, beat 0 is the show's music start, so the dancing lands on the music. Dancers stand on the ground found up to 3 blocks above and 8 below their spot.

**Host** (`host:`): `anchor`, `offset`, `skin` (default `artist_1`), `name` (shown above the head), `face`, `walk` (blocks to each side, default 4), `pace` (one left-right-left cycle, default 8s), `lines` and `every` (one line in a speech bubble every 3.5s by default), `item` (in hand, `minecraft:id` or `minecraft:id@nibiru:model`), `raise-item` (held up on drops with the item use pose, default `minecraft:trident`; `""` for only the jump and arm swings), `visible`, `keep`.

`keep`: `shot` (default, removed when the shot ends), a number of shots (`keep: 3` = this shot and the next two) or `cinematic`.

## How it works

- **Camera, `entity` mode (default).** The viewer goes into spectator and spectates (`setSpectatorTarget`) an invisible, non-persistent `ItemDisplay` with no item, shown only to them. Every server tick the display is teleported to the next pose with `setTeleportDuration(smoothing)`. The client interpolates position and rotation between ticks, so the motion is smooth at any frame rate. On a cut, the teleport duration drops to 0 for the jump and returns right after, so shots don't blend into each other. The server keeps the spectator on the camera, so chunks and entities load around the camera, not around where the viewer started.
- **Camera, `player` mode (fallback).** The viewer (spectator) is teleported every tick, eyes on the pose. It works on any client, but players don't interpolate their own teleports, so it is 20 updates per second. Use it only if the spectated display doesn't follow rotation on a client version.
- **Time.** Every tick the session reads the clock (`EventClock`, `Instant`) and works out the shot and the time inside it. A slow tick fires late items on the next tick and never drifts. Tick counts are not used.
- **Coming back.** Game mode, position and flight are saved on the player before the cinematic starts. They are restored at the end, on SHIFT, `/ne cinematic stop`, quit, world change, `/ne reload` and plugin disable. On death they come back on respawn. After a crash, on the next join. If someone else changes the viewer's game mode mid-cinematic, it stops and keeps that choice.
- **Chunks.** While a shot plays, the chunks of that shot's camera path and the next shot's are loaded ahead of time (plugin chunk tickets, released behind). A far cut lands in loaded chunks and the camera entity can't be unloaded under the viewer. After a cut longer than 16 blocks the camera leaves the client's entity tracking range for a moment (display entities use the `misc` range, 32 blocks by default), and the client keeps looking from the forgotten entity; so the viewer is put back on the camera 0.1, 0.35, 0.7 and 1.1 s after such a cut (`setSpectatorTarget(null)` then the camera, which is not treated as SHIFT). If the camera entity still dies, a new one is made where the camera should be and the viewer is put back on it; that doesn't count as SHIFT.
The on-screen layer (black bars, chapter tag, fades, info texts, titles) is drawn **in the game's HUD** with the resource pack fonts `nibiru:cine` and `nibiru:cine_*` (since 0.6.4), so it is glued to the screen and never shakes. Display entities in front of the camera (0.6.1-0.6.3) always drifted a little against the camera.

| Piece | Drawn with | Where |
|---|---|---|
| Top black bar (44 px), chapter tag, fades | the name of a boss bar only the viewer sees | the boss bar line starts 3 px from the top; glyph ascents place the bar from the top edge, the chapter centred in it, and a full-screen black glyph in 5 opacities |
| Bottom black bar (44 px) and `lower` texts (max 3 lines, left or right, with a pink accent) | the action bar, re-sent every tick | its line starts 72 px above the bottom; the bar and the 1-3 lines are pushed down into the bottom 44 px |
| `title` | vanilla title (the subtitle line, 2x size, centre) | the title's `subtitle` becomes a centred caption in the bottom bar |

Every piece is followed by negative space, so each line has zero width and stays anchored at the screen centre; text widths come from vanilla `ascii.png` (table in `Hud.ADVANCE`). Side texts start 206 GUI px from the centre. **Record without F1** (F1 hides the HUD, and so the whole layer); set Chat to Hidden. The viewer's other boss bars are hidden during the tour and shown again after. The fonts live in `resourcepack/assets/nibiru/font/cine*.json` and `textures/font/cine/`.
- **Clean-up.** Crowds, hosts, bubbles, cards and the camera are tagged entities that are never saved with the world. Leftovers from a crash are removed when the plugin starts.

## Things to check in-game

- **Rotation in `entity` mode.** The camera must turn smoothly while spectating the display (shot 3 of the draft, the orbit, shows it best). If the client follows the position but turns in steps, or doesn't turn, set `camera: player` at the top of the file and tell the team which client version it was.
- **Cuts.** At a shot change, the picture must jump, not swoop.
- **Entity range.** Dancers far from the camera can pop in. Paper hides entities beyond `entity-tracking-range` in `spigot.yml` (often 48 to 64 blocks). Raise it for recording sessions, or start the shot closer to the crowd.
- **The draft's provisional anchors.** The brand corners and Hype Play anchors are estimates. If a shot shows a wall, re-aim it with `/ne cinematic here`, or move the anchor with `/ne anchor set` and every shot follows.
- **The Hype Play hall** has a low ceiling (the lounge is 4 blocks up). Keep the camera at most `up: 2.5` above `hp_hall`.

## The draft (`presentation.yml`)

| # | Shot | Length | What happens |
|---|---|---|---|
| 1 | `deschidere` | 12s | Aerial orbit over the site toward Arena A at sunset. Title "Festivalul, in Minecraft". |
| 2 | `scena` | 14s | Approach to the main stage. `mega-demo` starts, two crowds dance, the host walks the deck. |
| 3 | `drop` | 20s | Orbit in front of the stage. The show's drop at 17s: DROP title, the host's hands up, CO2. |
| 4 | `foh-runway` | 12s | From the FOH desk along the runway to the stage. The show stops at the end. |
| 5 | `brand-bulbuc` | 10s | Brand experiences title, a few visitors at the stand, the Bulbuc game. |
| 6 | `brand-opa-emagie` | 11s | From OPA! to eMagie: the brand games and Brand Quest. |
| 7 | `branduri-reale` | 14s | Real brands that already ran Minecraft activations with the team: LEGO, NVIDIA, Carrefour, Retele Electrice. Text only, no logos. |
| 8 | `hype-play` | 12s | Inside the Hype Play hall. |
| 9 | `sport` | 10s | Orbit over the football pitch: playable sports. |
| 10 | `food` | 9s | The food court: menu, price, click, non-alcoholic. |
| 11 | `tiroliana` | 9s | A ride down the west zipline. |
| 12 | `vip` | 9s | The west VIP deck. |
| 13 | `scena-centrala` | 11s | The central stage with its own show and a dancing crowd. |
| 14 | `puncte` | 14s | Points explainer: earn, log in on the site, convert into tickets, promenade access or discounts. |
| 15 | `final` | 14s | Night aerial over Arena A, fireworks, closing title. |

The game brands are the fictional parody brands from `brands.yml`. The festival's name doesn't appear in the video. Shot 7 names real brands as past work of the team (text only); keep it only with their agreement to be named.

## Commands

| Command | What |
|---|---|
| `/ne cinematic play <id> [player]` | Plays a cinematic for you or for an online player. |
| `/ne cinematic stop [player]` | Stops it and gives everything back. |
| `/ne cinematic list` | Cinematics with shot count, length and missing anchors, plus files that failed to load. |
| `/ne cinematic shot <id> <n>` | Plays only shot `n` (from 1). |
| `/ne cinematic here [anchor or cinematic]` | Prints a keyframe line for your eyes, relative to the nearest anchor. Click to copy. |

All of them need `nibiru.events.admin`. Analytics: `cinematic.start`, `cinematic.final`, `cinematic.oprit`.
