# Your show on the main stage

A player pays 500 points to "Paza scenei" at the end of the bridge, waits their turn, walks up the bridge and plays one whole song on Arena A, under a light show drawn from a playlist. The flames, the smoke, the lights and the screens are on their hotbar. NPCs gather, real viewers cheer, and at the end there is a score out of 100, a tip and the list of the best shows of the day.

Everything is in [`programme/yourshow.yml`](../plugins/nibiru-events/plugin/src/main/resources/programme/yourshow.yml). The code is the package `ro.nibiru.events.openstage`.

![The stage manager's page with the three instruments](img/programme/yourshow-page.jpg)

## For the player

1. Right-click **Paza scenei**, the NPC on the plaza in front of the end of the bridge (−14, 80, 95.5), or write `/scena`. Pick an instrument (guitar, microphone, DJ desk) and one of the nine songs of the programme. Picking the song pays 500 points and joins the queue. Not enough points: the NPC says how many are missing.
2. When the stage is free the player is called: title, bell, chat, and the screens say `URMEAZA` with their name and the face of their skin. They have 75 seconds to come. A right click on Paza scenei puts them on the end of the bridge (B-stage); they walk the bridge to the deck. Whoever is still standing by the pass goes up by themselves; `/scena urca` does the same from anywhere. The bridge and the crew lanes let exactly this player through for that time.
3. The host announces them, the kit replaces their hotbar, the crowd of Arena A cheers. Then the song starts, with the light show drawn for it.
4. After the song: score, stars, tip, place of the day (and their record of the day, when this show was weaker). They get their own things back and land in front of the stage. `Topul zilei` clicked during the score opens once they are down, because the walk off the stage would close the page.

| | |
|---|---|
| ![Songs of the programme, with level](img/programme/yourshow-songs.jpg) | ![Called: the gate opens for this player](img/programme/yourshow-gate.jpg) |
| ![Guitar on the mark: dots, meter, countdown](img/programme/yourshow-pass.jpg) | ![Microphone](img/programme/yourshow-mic.jpg) |
| ![DJ desk, on the step behind the console](img/programme/yourshow-dj.jpg) | ![Best shows of the day](img/programme/yourshow-top.jpg) |

The DJ console of Arena A is taller than a player. The desk's `rise: 1` puts the DJ on a one-block step behind it that only their own client gets (barrier blocks sent to that player, refreshed every tick for the first second and every half second after; nothing is built in the world). While on it they may "fly" for the server; a double jump is refused, and the step is taken away with the kit.

Viewers in front of the stage get a line in the action bar when the song starts: a click in the air cheers (hearts over their head, +1 on the meter).

| Slot | What it does | Cooldown |
|---|---|---|
| 1 | Plays a note. Click when the yellow dot lights up | one per beat |
| 2 | Flames, pink flames, sparks | 4 s |
| 3 | CO2 | 5 s |
| 4 | Confetti | 9 s |
| 5 | Lasers | 8 s |
| 6 | Colour of the whole rig | 3 s |
| 7 | Name and calls on the LED screens | 6 s |
| 8 | Jump, spin, slide, bow | 1.5 s |
| 9 | Leaves the stage (two clicks) | |

`/scena` page or place in the queue, `/scena urca` to the wings when it is your turn, `/scena iesi` out of the queue or off the stage, `/scena top` best shows of the day.

## For organisers

| Command | Effect |
|---|---|
| `/ne scena status` | who is on, who waits, why the stage is busy |
| `/ne scena on`, `off` | opens or closes the stage for the public; `off` refunds everybody in the queue. Remembered over restarts |
| `/ne scena stop` | ends the show that is on and refunds it |
| `/ne scena invite <player> [song]` | a free turn, for example as a prize |

A player's show starts only when no act is on and none is due within `margin` (4 minutes), no sponsored moment runs and no organiser's show runs or is about to. While it runs, acts and moments wait (`ProgrammeService.hold`). An organiser's show that starts anyway wins at once and the player is refunded.

## Light shows

Every show draws the next light show of `programme/lightshows.yml`: shuffled, each once before any again, never the same twice in a row. The player reads its name in chat. Seven are shipped:

| Id | Name | What |
|---|---|---|
| `clasic` | Clasic | the looks Your show had before the playlist, sparks in the drop |
| `neon-val` | Neon pe val | cyan and pink, faster sweeps in the drop, heads changing colour every 2 beats, confetti on the hook |
| `foc-si-gheata` | Foc si gheata | flames on every second beat in hook and drop, CO2 every 8, preset `ignition` every 16 |
| `lasere-la-miezul-noptii` | Lasere la miezul noptii | night sky, lasers by section, presets `midnight` and `ice-drop` |
| `parada` | Parada de confetti | confetti every 8 beats, preset `parade`, "PARADA!" on the screens |
| `disco-retro` | Disco retro | heads change colour on every beat of hook and drop (colour, not flash) |
| `artificii` | Cer de artificii | night sky, fireworks every 8 beats in the drop, preset `skyline` on the hook |

A show has `looks` (at the start of a section, by the start of its name), `pulses` (on the song's beat grid: `in` sections, `every` beats, `offset`, then `lights`, a `preset` of `fixtures.yml` or a `screen` slide, and `colors` to go through one per pulse), `sky: night` and `end` (after the blackout when the song ends). Because they use sections and beats, every show fits every song. When the song ends or the show stops for any reason, the stage goes dark and the sky comes back for everybody who had night.

**Photosensitivity:** a pulse with a flash or a preset needs `every: 2` or more, and no `repeat`; otherwise the file is refused at load (`/ne reload` says why). Together with the player's own tools that stays under three flashes a second.

## Score

The crowd meter starts at 25 of 100 and falls by itself: 1 a second plus 2 % of what it has.

| Action | Meter |
|---|---|
| Note within 90 ms of the beat / 170 ms / later | +3.5 / +2 / -1.5 |
| Effect or pose on the beat / off the beat | +5 / +1.5 |
| First use of an effect | +3 |
| A real viewer hits the air (once every 1.5 s each) | +1 |

Only the first click around a beat counts, so hammering the button lands early every time. From 135 BPM up every second beat counts. The judge subtracts the player's ping, because they hear the song a ping late and their click arrives a ping later.

Score = 55 x average meter (80 is full) + 25 x accuracy + 20 x different effects used + up to 10 for cheers, at most 100. Stars: 85 five, 70 four, 50 three, 25 two. Tip = `tip-most` x score / 100, inside the daily cap of [POINTS.md](POINTS.md). With price 80 and tip 60 even a perfect show costs 20 points. Leaving early scales the score by the part played.

## What can go wrong, and what happens then

| Case | Things | Points |
|---|---|---|
| Does not come in 75 s, `/scena iesi` or quits before the song | own things back | refunded |
| Quits, dies, flies away or leaves during the song | own things back, at the latest at the next join; after a quit on the deck they come back between the people, not on the stage | not refunded |
| Organiser's show, `/ne scena stop`, `/ne reload`, shutdown, an error | own things back | refunded |
| Server crash | the inventory is on disk (`data/yourshow-things/`) before the kit is handed out and comes back at the next join | refunded at start from `data/yourshow.yml` |

During the show the player cannot drop, move, pick up, place, break, hurt or be hurt. Jumping into the crowd ends back on the mark.

## File format

- `settings.deck` is `[right from, right to, forward from, forward to]` seen from the anchor `stage_front`, `exit` is an offset from it.
- `manager` is an area as in `venue-staff.yml` (the stage pass, in a marked section). `board` is the end of the bridge, `[right, up, forward]` from `stage_front`: when called, a click on the stage pass (or `/scena urca`) puts the player there; standing by the pass when called, they go up by themselves after 2 s.
- `instruments`: `hold` is an item (`minecraft:<id>` or `minecraft:paper@nibiru:prop/<model>`), `mark` a place of stage `arena` in `programme.yml`, `art` the picture in the menu, `sound` what a hit plays, `tuned` whether it follows the song's key, `rise` (0 to 2) blocks the player stands above the mark on a step only they see.
- `songs`: ids of `programme/tracks.yml`; `key` is the root of a minor pentatonic scale that fits the tune, so every note sounds right.
- `looks`: lights that run by themselves, by the start of the section's name; `other` for the rest. Used only when `lightshows.yml` is empty.
- `tools`: at most six. Each has `variants` (lists of fixture actions, with the rig parts of [PROGRAMME.md](PROGRAMME.md)) or `screens` (slides of [SCREENS.md](SCREENS.md), `{name}` is the player). Cooldowns are at least 1 s.
- **Photosensitivity:** a tool with a `flash` needs a cooldown of 2 s or more and no `repeat`, otherwise the file is refused. One player can cause at most one flash every 2 seconds; the limit of the show is three a second.

## For other plugins

- Pages go through the core's `Menus` (`ro.nibiru.events.core.CorePages`). Without NibiruCore, or while nothing draws menus, the same pages are clickable chat lines (`Pages.CHAT`).
- `AccessZones.pass(player, true)` lets one player through the backstage gate and the crew lanes. Whoever gives a pass takes it back.
- Analytics: `scena.bilet` (price, instrument, song) and `scena.show` (score, stars, song, instrument, tip, viewers).
- The face on the screens comes from the player's skin on `textures.minecraft.net`, fetched off the main thread; without one the name stands alone.
