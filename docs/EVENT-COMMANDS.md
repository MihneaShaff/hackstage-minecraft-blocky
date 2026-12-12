# `/ne` commands (NibiruEvents)

Root command: **`/ne`** (alias `/nevents`). We don't use `/nibiru` because NibiruCore already owns it. Production tools need `nibiru.events.admin` (default: op).

| Command | Who | What |
|---|---|---|
| `/ne` | everyone | Help. |
| `/ne progress` | everyone | Your progress in the active campaigns. |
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
| `/nibiru events ...` | as `/ne` | With NibiruCore on the server, every `/ne` command is also there under `/nibiru events` (same permissions). |
| `/ne fixture list` | admin | Lists the stage fixtures, their anchors (missing ones in red), BetterModel bodies and groups. |
| `/ne fixture <target> <action> [pattern]` | admin | Tests stage gear live for everyone in your world, for example `/ne fixture flames fire chase` or `/ne fixture heads sweep`. See [STAGE-FX.md](STAGE-FX.md). |
| `/ne blackout` | admin | Switches every fixture off. |
| `/ne stage build` | admin | Backs up the original stage, clears the configured box and installs the [Arena A overlay](STAGE-OVERLAY.md). Repeat after a site paste. |
| `/ne stage restore` | admin | Removes the overlay and restores the saved blocks. |
| `/ne stage status` | admin | Shows progress, backup availability and active stage models. |
| `/ne stage respawn` | admin | Recreates the built stage's displays without editing blocks. |
| `/ne tracks` | admin | Lists the tracks in `tracks.yml` with BPM and sections ([MUSIC-SYNC.md](MUSIC-SYNC.md)). |
| `/ne reload` | admin | Reloads `config.yml`, brands, zones, fixtures, stage layout, tracks, shows, campaigns and events. Recreates fixture bodies and built stage displays. |

Every new command goes in this table, in the same commit.
