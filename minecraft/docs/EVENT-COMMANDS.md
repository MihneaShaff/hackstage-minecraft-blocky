# `/ne` commands (NibiruEvents)

Root command: **`/ne`** (alias `/nevents`). We don't use `/nebuniru` because NibiruCore already owns it. Production tools default to `nibiru.events.admin` (op). The [FOH guide](FOH-CORRIDOR-RUNWAY.md) covers crew and operator permissions.

| Command | Who | What |
|---|---|---|
| `/ne brands` | Everyone | [Brand Quest](BRAND-EXPERIENCES.md) progress, distances, rules and daily records |
| `/ne brands stats` | Admin | Daily aggregate plays, visitors, average score and payouts |
| `/ne brands check` | Admin | Check the five booths: floor, game area, crowd space, walking route from the sign; problems with coordinates and the nearest clear spot ([details](BRAND-EXPERIENCES.md#checking-and-moving-a-booth-admin)) |
| `/ne brands move <brand> here` | Admin | Move a booth to where you stand, facing where you look; saves `brand_<brand>`, rebuilds the booth and checks it |
| `/ne report <brand\|all> [days \| --from AAAA-LL-ZZ --to AAAA-LL-ZZ]` | Admin | [Campaign report](BRAND-REPORTS.md) per brand: HTML and Markdown in `plugins/NibiruEvents/reports/<brand>/`, with an AI summary when a Claude API key is set |
| `/ne sports build`, `/ne sports status`, `/ne sports restore` | Admin | Open, inspect or restore the [sports courts](SPORTS.md) |
| `/ne food build`, `/ne food status`, `/ne food restore` | Admin | Open, inspect or restore [Food Corner](FOOD-COURT.md) |
| `/ne chess build`, `/ne chess status`, `/ne chess restore` | Admin | Open, inspect or restore the [giant chess board](CHESS-MAZE.md) (clears or restores ey's block pieces) |
| `/ne chess resign` | Everyone | Resign your game of giant chess, or leave the podium before it starts |
| `/ne maze build`, `/ne maze status`, `/ne maze restore` | Admin | Open, inspect or restore the [timed hedge maze](CHESS-MAZE.md) |
| `/ne rides status`, `/ne rides reload` | Admin | [Lunapark rides and roller rink](RIDES.md): state of each ride, or set riders down and re-read `rides.yml` and the anchors |
| `/ne rides open <ride>`, `/ne rides close <ride>` | Admin | Open or close one ride (`wheel`, `carousel`, `drop`, `bumper`, `coaster`, `swing`, `rink`, and the game [`busculada`](BUMPER-GAME.md)); closing sets its riders down at the exit |
| `/ne rides start wheel`, `/ne rides stop wheel` | Admin | Ferris wheel: [board at once, or emergency stop](RIDES.md#start-now-and-emergency-stop). Also as chat buttons after a right-click on the control desk |
| `/ne rides swap <ride\|all>`, `/ne rides restore <ride\|all>` | Admin | Replace a ride's generated blocks with its [3D models](RIDES.md#3d-models) (originals saved first), or put the blocks back |
| `/ne market build`, `/ne market status`, `/ne market restore` | Admin | Replace the old north, crescent and east stalls, inspect progress or restore [the original stalls](RESORT.md). |
| `/ne fences build`, `/ne fences status`, `/ne fences restore` | Admin | Install, inspect or remove [partner panels](RESORT.md) from `fences.yml` and restore the ground cover. |
| `/ne` | everyone | Help. |
| `/ne progress` | everyone | Your progress in the active campaigns. |
| `/scena`, `/scena urca`, `/scena iesi`, `/scena top` | everyone | [Your own show](YOUR-SHOW.md) on the main stage: page and queue, to the wings on your turn, out of it, best of the day. |
| `/ne scena status`, `on`, `off`, `stop`, `invite <player> [song]` | admin | Players' shows: who is on and who waits, open or close the stage for the public, end the show with a refund, give somebody a free turn. |
| `/ne program status`, `list`, `start <act>`, `skip <act>`, `stop [act]`, `next`, `on`, `off` | admin | The [artists of the timetable](PROGRAMME.md) on their stages. |
| `/ne moment list`, `start <id>`, `stop` | admin | [Sponsored moments](PROGRAMME.md#sponsored-moments) on the main stage. |
| `/ne events` | admin | Lists every event, run and current state, with a countdown. |
| `/ne event start <event> [seconds]` | admin | Adds a manual run starting in N seconds (default 10). The warmup countdown is included. |
| `/ne event cancel <event> <run>` | admin | Cancels a run and stops its show if it's LIVE. |
| `/ne show play <show>` | admin | **Rehearsal**: plays the show for everyone online, starting in 1s. |
| `/ne show stop` | admin | Stops every running show. |
| `/ne show list` | admin | Shows with cue count and length. |
| `/ne fx <effect>` | admin, player | Plays an effect 4 blocks in front of you, visible within 64 blocks. Tab completes effect ids. |
| `/ne anchor set <id>` | admin, player | Saves your position and facing as an anchor in `zones.yml`. With NibiruCore, it is also saved as the core point `events-<id>`. |
| `/ne anchor list` | admin | Lists anchor ids and where each one comes from (`zones.yml` or a core point). |
| `/ne zones` | admin | Lists zones and how many players are in each. |
| `/nebuniru events ...` | as `/ne` | With NibiruCore on the server, every `/ne` command is also there under `/nebuniru events` (same permissions). |
| `/ne fixture list` | admin | Lists the stage fixtures, their anchors (missing ones in red), BetterModel bodies and groups. |
| `/ne fixture <target> <action> [pattern]` | admin | Tests stage gear live for everyone in your world, for example `/ne fixture flames fire chase` or `/ne fixture heads sweep`. See [STAGE-FX.md](STAGE-FX.md). |
| `/ne foh play` or `/ne foh loop` | crew, operator, admin | Start the 30-second main stage rehearsal for Arena A, once or looping. |
| `/ne foh stop` | crew, operator, admin | Stop the unscheduled main stage demo. |
| `/ne foh blackout` | crew, operator, admin | Black out the shared fixture rig. Playback continues. |
| `/ne console` | operator, admin | In-game chest menu. Left-click a preset, quick action or group. Use the compass to go back. The red block blacks out all FX. |
| `/ne preset <name>` | admin | Fire a [named preset](STAGE-FX.md#presets-and-live-console), e.g. `/ne preset ice-drop`. Uses players in your world or online players in the fixtures’ worlds from the server console. |
| `/ne blackout` | admin | Cancels current FX, pending bursts and client lights. Later cues can fire again. Use `/ne show stop` to stop the timeline, including loops. |
| `/ne stage build` | admin | Restores the previous overlay backup, snapshots the complete footprint and installs the [Arena A overlay](STAGE-OVERLAY.md). Repeat after a site paste. |
| `/ne stage restore` | admin | Removes stage props and restores all saved areas. Archived backups remain on disk. |
| `/ne stage status` | admin | Shows progress, backup availability and active stage models. |
| `/ne stage respawn` | admin | Recreates the built stage's displays without editing blocks. |
| `/ne tracks` | admin | Lists the tracks in `tracks.yml` with BPM and sections ([MUSIC-SYNC.md](MUSIC-SYNC.md)). |
| `/ne cinematic play <id> [player]` | admin | Plays a [cinematic tour](CINEMATIC.md) for you or an online player (spectator camera; SHIFT stops it). |
| `/ne cinematic stop [player]` | admin | Stops a cinematic and restores game mode, position and flight. |
| `/ne cinematic list` | admin | Cinematics with shots, length and missing anchors, plus files that failed to load. |
| `/ne cinematic shot <id> <n>` | admin | Plays only shot `n` (from 1), to check or re-record it. |
| `/ne cinematic here [anchor\|cinematic]` | admin, player | Prints a keyframe line for where you look, relative to the nearest anchor. Click to copy. |
| `/ne reload` | admin | Stops active shows and FX. Reloads `config.yml`, brands, zones, fixtures, presets, stage layout, tracks, shows, campaigns, events and cinematics (running cinematics stop and viewers are restored). Recreates fixture bodies and built stage displays. |

Every new command goes in this table, in the same commit.

## Living site: points, intros, zone life, LED screens, activations

| Command | Who | What it does |
|---|---|---|
| `/ne puncte` | everyone | Your NIBIRU points and today's points ([POINTS.md](POINTS.md)) |
| `/ne puncte top` | everyone | Top 10 |
| `/ne site` (or `/ne cont`) | everyone | Your personal one-time link to the website ([POINTS.md](POINTS.md)) |
| `/ne hud on\|off` | everyone | Show or hide the top-left panel: logo, points, players online ([HUD.md](HUD.md)) |
| `/ne intro on\|off` | everyone | Zone intros on or off for yourself |
| `/ne puncte give <player> <±points>` | admin | Correct a balance (written to the ledger) |
| `/ne puncte export` | admin | CSV of all balances in `data/points/` |
| `/ne life check` | admin | List missing centres, invalid NPC homes, bad live positions and blocked paths. |
| `/ne backstage build`, `status`, `restore` | admin | Install, inspect or restore [backstage and the artist village](BACKSTAGE.md). The gate accepts `nibiru.events.artist` or crew access. |
| `/ne ziplines build`, `status`, `restore` | admin | Open, inspect or restore the two old [ziplines](ZIPLINES.md). Lines are in `ziplines.yml`, the games next to the tower in `fair.yml`. |
| `/ne spacetheatre build`, `status`, `restore` | admin | Open, inspect or restore the [planetarium](LANDMARKS.md). |
| `/ne fool build`, `status`, `restore` | admin | Open, inspect or restore [The Fool](LANDMARKS.md). |
| `/ne central build`, `status`, `restore` | admin | Open, inspect or restore [Central Stage](CENTRAL-STAGE.md). |
| `/ne vip build`, `status`, `restore` | admin | Open, inspect or restore both [VIP lounges](VIP.md). Guest access uses `nibiru.events.vip`. |
| `/ne beraria build`, `status`, `restore` | admin | Open, inspect or restore the [Beraria](BERARIA.md) overlay: three alcohol-free bars, the small concert stage with its house band, tables and guests. |
| `/ne trampoline build`, `status`, `restore` | admin | Open, inspect or restore the [trampoline park](TRAMPOLINES.md) in Hype Play: six model trampolines, climbing bounces, rings for points. |
| `/ne show play central-stage-demo` | admin | Run the 20-second central lighting rehearsal. |
| `/ne preset skyline` | admin | Fire a pink heart between two cyan chrysanthemums behind Arena A. |
| `/ne life list` | admin | Living zones, NPCs, active or not ([ZONE-LIFE.md](ZONE-LIFE.md)) |
| `/ne life intro <zone> [text]` | admin | Play a zone intro for yourself (`text` = without the camera) |
| `/ne life place <zone> <npc>` | admin | Move an NPC to where you stand; saved to `life.yml` |
| `/ne life respawn <zone>` | admin | Respawn a zone's NPCs |
| `/ne screen list` | admin | LED screens ([SCREENS.md](SCREENS.md)) |
| `/ne screen next <screen>` | admin | Next slide |
| `/ne screen flash <screen\|all> <#color>` | admin | One-second colour flash |
| `/ne screen text <screen\|all> <text>` | admin | A text for 10 seconds |
| `/ne hypeplay build` | admin | Save the original blocks and open the [Hype Play hall](HYPE-PLAY.md). |
| `/ne hypeplay status` | admin | Show the overlay, backup, model and game status. |
| `/ne hypeplay restore` | admin | Stop play and restore the saved blocks before moving anchors. |
| `/ne play <id>` | everybody | Play the game of the brand stand you are standing at |
| `/ne activation list` | admin | Brand activations ([ACTIVATIONS.md](ACTIVATIONS.md)) |
| `/ne activation test <id>` | admin | Start an activation game for yourself |
| `/ne activation reset <player>` | admin | Clear a player's cooldowns and daily counts |

## Resort biome and arena floor (0.7.2)

| Command | Who | What |
|---|---|---|
| `/ne biome paint [biome]` | admin | Paints a biome over the whole site; the default is `nibiru:resort`, from the `nibiru-resort` datapack ([BIOME.md](BIOME.md)) |
| `/ne biome status` | admin | Progress of a paint |
| `/ne arena build\|status\|restore` | admin | Repaves the sand-coloured main stage arena floor ([STAGE-OVERLAY.md](STAGE-OVERLAY.md#arena-floor-ne-arena-072)) |

| `/ne texts scan`, `/ne texts fix` | Admin | Finds and repairs old words (NIBIRU, festival) and diacritics in saved chunks and config files, with a backup ([TEXTS.md](TEXTS.md)) |
| `/ne blocks connect`, `/ne blocks status` | Admin | Connects glass panes, iron bars, fences and walls across the site ([BLOCK-CONNECTIONS.md](BLOCK-CONNECTIONS.md)) |
