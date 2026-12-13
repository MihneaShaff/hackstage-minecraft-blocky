# Lunapark rides and roller rink

The amusement park (Lunapark, zone F) and the roller rink (zone Q) were decoration only. NibiruEvents now runs seven rides on top of ey's generated structures (`Fun.java` in NibiruCore, unchanged): Ferris wheel, carousel, drop tower, bumper cars, roller coaster, swing ride and roller skating. Each ride has two looks. With the **block look** nothing in the world changes and everything a ride adds is a display entity that exists only while someone rides. With the **model look** ([below](#3d-models)) the generated blocks are put aside and 3D models stand there all the time.

Code: `plugins/nibiru-events/plugin/src/main/java/ro/nibiru/events/rides/`. Settings: `plugins/NibiruEvents/rides.yml`. Tests: `RidesTest`.

## Installing on a live server

1. Install the new NibiruEvents jar. `rides.yml` is written to the data folder on the first start if it is missing.
2. Merge these anchors into the installed `zones.yml` (the plugin never overwrites an existing file). Each one is the centre of ey's structure at standing height (Y 80, fixed world axes, yaw ignored):

   | Anchor | X | Y | Z | Structure (`Fun.java`) |
   |---|---:|---:|---:|---|
   | `ride_wheel` | -159.5 | 80 | -235.5 | `ferrisWheel(s, -160, -236)` |
   | `ride_carousel` | -203.5 | 80 | -213.5 | `carousel(s, -204, -214)` |
   | `ride_drop` | -225.5 | 80 | -239.5 | `dropTower(s, -226, -240)` |
   | `ride_bumper` | -185.5 | 80 | -203.5 | `bumperCars(s, -186, -204)` |
   | `ride_coaster` | -204.5 | 80 | -257.5 | `coaster(s, -205, -258)` |
   | `ride_swing` | -127.5 | 80 | -225.5 | `swingRide(s, -128, -226)` |
   | `ride_rink` | -268.5 | 80 | -71.5 | `rollerRink(s, -269, -72)` |

3. Run `/ne reload` (or `/ne rides reload` if only `rides.yml` changed), then `/ne rides status`. Every ride should say `deschisa` (open). A ride with a missing anchor or a bad section is listed in red with the reason.

## How a ride works

- **Boarding.** Each ride has an attendant NPC beside its entrance arch, west of the queue rails, with the ride's label over the head (`Click dreapta: urca`). Right-click the attendant to board; it says its start line ("Centura pusa? Hai sus!"), or its closed line while the ride is closed (`/ne rides close`). The attendants are the operators `op-<ride>` in `life.yml` ([ZONE-LIFE.md](ZONE-LIFE.md#operators-npcs-that-do-the-action)): they appear when a player is within 40 blocks and only while the ride is loaded. Survival, adventure and creative players can ride (organizers test in creative; flight is switched off when seated). Spectators cannot. Every refusal says why on the action bar: too far, spectator, closed, ride running (with the seconds until the next one), full, already on another ride.
- **Seat.** The rider sits on an invisible or decorated block display. The plugin moves it every tick to a position computed from the clock (seconds since the ride started, never tick counts). The client interpolates over two ticks, so the movement is smooth.
- **Getting off.** SHIFT takes you off at any time. The rider stays seated until the next tick, then is set down on the ride's exit, on solid ground (`Walkable`), never mid-air. The exit is a nearby clear spot or, if the whole area is blocked, world spawn. The same happens at the end of the ride, on `/ne rides close`, reload and plugin disable. Fall distance is reset all the time while riding.
- **Disconnects and crashes.** Quitting sets you down on the exit before the save. The exit is also stored on the player while riding, so after a crash the player lands at the exit on the next join.
- **Audience.** Seats, cars, cabins, poles and the disco ball are hidden by default and shown to players within `audience` blocks (64) and to the riders. Sounds and particles are sent per player.
- **Cleanup.** Seats are removed when the rider leaves. Trains, NPC cars and the disco ball are removed when the last rider leaves. Everything is non-persistent and tagged `rides`; reload and disable remove leftovers.

## The rides

| Ride | Id | How it works |
|---|---|---|
| Ferris wheel | `wheel` | 20 gondolas on a 19-block radius around the hub 22.5 blocks up. The wheel advances one gondola per step: 2 s stop, then an eased 2.5 s move, so a full turn takes 90 s. Board the gondola at the bottom during a stop (two places per gondola, with a coloured glass cabin around them for everyone else). You get off when your gondola comes back to the bottom after one turn. At the top the action bar shows a short line. The wheel only turns while someone rides and stops at a boarding stop. |
| Carousel | `carousel` | 12 wool horses on poles at radius 7, between ey's block horses. A 12 s boarding window opens with the first rider, then 45 s: spins up over 5 s, turns at 0.5 rad/s, horses bob out of step, and a short waltz plays on note blocks with music notes rising from the horses. |
| Drop tower | `drop` | 8 seats around the mast, facing out. Eased 16 s lift to 36 blocks, 5 s hold with the view on the action bar and a 3-2-1 title countdown, free fall (g) to 10 blocks, then a magnetic brake (about 2.6 g) that stops exactly at the base with a hiss and a puff of cloud. No fall damage. |
| Bumper cars | `bumper` | Click the entrance to get a car on a free spot of the arena. Drive with W/S (throttle and reverse) and A/D (steering), read from the player's input. SPACE honks. Cars bounce off the arena walls, off ey's parked block cars (scanned from the world at load) and off each other, with a knock, a bump sound and sparks. With fewer than 4 drivers, NPC cars join, wander and chase drivers. Players walking in the arena get pushed aside. A session lasts 120 s, with a countdown in the last 10 s. |
| Roller coaster | `coaster` | A 4-car train (2 riders per car) on ey's track. The ellipse and hill profile are sampled from `Fun.coaster` and smoothed into a spline over the block steps. Chain lift at 3.5 blocks/s with clatter, then the speed comes from the height (v = sqrt(v_lift^2 + 2 g drop), minus friction, 3 to 15 blocks/s), braking into the station. Two laps of 135 blocks, about 35 s. The action bar shows the lap and the speed in km/h. |
| Swing ride | `swing` | 12 chairs on chains from pivots at radius 4, 13 blocks up, resting on ey's block chairs (radius 6). 45 s run: as the top spins up to 1 rad/s, the chairs fly outward and up and tilt with their chains (tan(tilt) = omega^2 R / g, up to about 42 degrees: radius 8.9, 1.6 blocks higher than at rest). |
| Roller rink | `rink` | See below. |

### Roller rink

The rink's barrier has no gap, so the plugin acts as the gate. Click Roxana Rotila, the attendant at the north gate (`Click dreapta: ia patinele`), to get skates. You are placed inside at the north end of the track.

- **Skates:** a +35% speed boost and an ice floor sent only to the skater. The client slides on it; nobody else sees the floor change. Both go away as soon as you leave the rink: past the north gate (click Roxana to give the skates back, or just walk out of the 17.5-block circle), by teleport or flight, by disconnecting, or on reload. The ice is re-sent every 5 s in case the client reloads the chunk.
- **Laps:** one full turn around the centre on the orange track, in either direction, timed with the clock. Cutting through the infield or leaving the track restarts the lap. Laps under 6 s are ignored. The action bar shows the lap number, the current time, your best lap and the record of the day.
- **Points:** 3 points per valid lap, at most 10 laps per player per day. Beating the existing record of the day pays a 10-point bonus once per player per day. The [global daily cap](POINTS.md) also applies. Limits are in `data/rides/limits.yml`, the daily records in `data/rides/rink-records.yml`.
- **Disco:** while anyone skates, a turning sea-lantern disco ball floats 10 blocks above the centre, six coloured light beams sweep the floor, and a 124 BPM note block beat (kick, hat, bass, chimes) plays for skaters and spectators within 40 blocks.

## `rides.yml`

```yaml
proximity: 40     # entrances exist only with a player this close
audience: 64      # who sees seats, cars and effects
rides:
  wheel:
    name: Roata panoramica
    anchor: ride_wheel        # anchor in zones.yml
    open: true                # optional; /ne rides open|close changes it until the next reload
    entrance: [0, 0, -2]      # offsets [x, y, z] = east, up, south, in blocks, from the anchor
    exit: [3, 0, -2]
    ...
```

Common keys: `name`, `anchor`, `open`, `entrance`, `exit`, and for cycle rides `boarding` (seconds the boarding window stays open after the first rider). Per ride:

| Ride | Keys (defaults) |
|---|---|
| `wheel` | `hub` [0, 22.5, 0], `radius` 19, `gondolas` 20, `seats-per-gondola` 2, `hang` 1.4, `dwell` 2, `move` 2.5 |
| `carousel` | `seats` 12, `radius` 7, `seat-height` 1.75, `run` 45, `ramp` 5, `speed` 0.5 rad/s, `bob` 0.45, `beat` 0.42 s |
| `drop` | `centre` [0.5, 0, 0.5], `seats` 8, `radius` 4.3, `seat-height` 0.6, `height` 36, `lift` 16, `pause` 5, `brake-height` 10 |
| `bumper` | `arena` [-8, -5, 8, 5] (floor blocks: min x, min z, max x, max z), `drivers` 8, `npc-cars` 4, `max-speed` 7, `session` 120 |
| `coaster` | `radius-x` 26, `radius-z` 11, `cars` 4, `spacing` 2, `seat-height` 0.55, `laps` 2, `lift-speed` 3.5, `max-speed` 15, `min-speed` 3, `friction` 0.02, `brake` 4 |
| `swing` | `seats` 12, `pivot-radius` 4, `pivot-height` 13, `rest-radius` 6, `rest-height` 6, `run` 45, `ramp` 8, `speed` 1.0 rad/s |
| `rink` | `inside` [0, 0, -13], `radius` 17.5 (leaving it removes the skates), `floor-radius` 15, `track-inner` 8.5, `track-outer` 15.6, `speed-boost` 0.35, `ice-block` packed ice (`none` disables sliding), `min-lap` 6, `points-per-lap` 3, `daily-laps` 10, `record-bonus` 10, `ball-height` 10, `bpm` 124 |

If ey's structures move, move the anchor (`/ne anchor set ride_<id>` standing at the new centre at ground level, then `/ne rides reload`). The offsets follow it.

## Admin commands

Permission `nibiru.events.admin`.

| Command | What |
|---|---|
| `/ne rides` or `/ne rides status` | Every ride: open or closed, state (free, boarding, running, riders), look (blocks or models), anchor block, or the reason it is inactive |
| `/ne rides reload` | Sets every rider down at their exit, reads `rides.yml` and the anchors again |
| `/ne rides close <ride>` | Sets the riders down and refuses boarding (`... e inchisa acum`); the label says `Inchis momentan` |
| `/ne rides open <ride>` | Opens it again |
| `/ne rides swap <ride\|all>` | Saves the ride's generated blocks and puts its [3D models](#3d-models) there instead |
| `/ne rides restore <ride\|all>` | Takes the models down and puts the saved blocks back |

## In-game checks

1. `/ne rides status` lists seven open rides.
2. Walk up to each entrance: the attendant and the label appear from 40 blocks. Right-click the attendant in survival and creative. In spectator, the refusal appears on the action bar.
3. Ferris wheel: board, check the stop-and-go turn, the top message, the return to the bottom after about 90 s, and that a second player can board while the wheel stops. SHIFT at the top lands you on the station deck.
4. Carousel and swing ride: two players board within the window. Check the spin-up, bobbing horses, music and the chairs flying out. Check the landing at the exit.
5. Drop tower: countdown titles, the fall, the soft stop, and no damage.
6. Bumper cars: drive, reverse, steer, honk, and hit an NPC car and the parked block cars. Walk into the arena on foot and get pushed.
7. Coaster: the lift clatter, both laps, speed on the action bar, and the stop at the station.
8. Roller rink: take the skates, slide, do a lap (`Tura in ...`, points), cut through the middle (`Ai taiat prin mijloc`), and leave through the inside gate. Confirm the speed is back to normal and the floor looks orange again.
9. Disconnect while riding the wheel near the top, then reconnect: you are on the station deck.
10. `/ne rides swap all`, then ride each one: hips on the seat, the model moves with you, nothing jumps at the end. `/ne rides restore all` brings the block look back.
11. `/ne rides close wheel` while riding: you land at the exit. `/ne reload` with riders: everyone lands.

## 3D models

The [41 Blockbench models](../models/rides/README.md) give every ride real cars, horses, gondolas, chairs, rails, masts and canopies, plus a named entrance arch. The seats, the timing and all commands stay the same.

Pictures from the test server, 2026-12-13:

| | Outside | Riding |
|---|---|---|
| Ferris wheel | ![Wheel](img/rides/wheel.jpg) | ![Riding the wheel](img/rides/wheel-riding.jpg) |
| Roller coaster | ![Coaster](img/rides/coaster.jpg) | ![Riding the coaster](img/rides/coaster-riding.jpg) |
| Carousel | ![Carousel](img/rides/carousel.jpg) | ![Riding the carousel](img/rides/carousel-riding.jpg) |
| Chair swings | ![Swings](img/rides/swings.jpg) | ![Riding the swings](img/rides/swings-riding.jpg) |
| Whole fairground | ![Blocks, before the swap](img/rides/before.jpg) blocks | ![Models, after the swap](img/rides/after.jpg) models |

### Switching a ride to its models

1. Copy `models/rides/*.bbmodel` to `plugins/BetterModel/models/`, run `/bm reload`, and put BetterModel's assets in the players' pack ([RESOURCE-PACK.md](RESOURCE-PACK.md)).
2. Run `/ne rides swap <ride>` or `/ne rides swap all`. It saves the ride's blocks, clears them and puts the models up.
3. Check `/ne rides status`. A ride on models says `modele (n)`, n being the number of models standing.

`/ne rides restore <ride|all>` takes the models down and puts the exact old blocks back.

| State | What players see |
|---|---|
| Blocks not swapped | The block look, as before. This is what a server gets after installing the jar: nothing is swapped at startup. |
| Swapped, BetterModel has the models | The models. They come back by themselves after a restart or `/bm reload`. |
| Swapped, but BetterModel or a model is missing | The ride still runs, with block displays as seats and without the big structure. Status names what is missing. Install it, or restore the blocks. |

The rink has no blocks in the way, so its arch and mirror planet appear as soon as BetterModel has them.

### What a swap may touch

- Only the cells in [`models/rides/swaps/<ride>.txt`](../models/rides/swaps/) (packed in the jar), and only while the cell still holds the material from the list. Paving (Y 79), the bumper hall and everything teammates built nearby stay.
- The live states are written to `plugins/NibiruEvents/data/rides/swaps/<world id>/<ride>.txt` and read back **before** the first block changes. That file also marks the ride as swapped: keep it with the server backup.
- Restore only fills cells that are still empty. If something else was built there it stays, and the command says how many cells it skipped. The used copy is kept as `<ride>.txt.restored`.
- If the server crashes right after a swap and the old blocks are back, run the same swap again: it finishes the job.
- The lists hold world positions, so a swap is refused if the ride's anchor moved. It is also refused if `rides.yml` changed a size the models were built for (wheel radius, track radii, chair chains and so on), if a model is missing, or if the ride's blocks are not there.

Don't run NibiruProps' own wheel swap at the same time. Use its `unswap` first.

### How the models move

- A ride model is one bone, so it is shown as one item display with the item BetterModel made for it. The ride moves that display in the **same server tick** as the seats, from the same clock time and with the same two-tick interpolation, so riders never drift out of their seats. No BetterModel tracker runs.
- Code: `Scene` (the models of a ride), `Pose` (how a model is turned), `RideModels` and `BetterModelBodies` (reading the items, loaded by reflection), `RideSwap` (blocks), `RideSite` (default anchors and gates). Each ride says which models it has in `models()`, places them in `build()` and moves them in `pose(t)`.
- **Coaster:** on a grade the car is sheared, not tipped: its floor follows the rail and its backrests stay upright, like the riders. Tipped backrests would cover the riders' eyes on the way down.
- **Carousel and swings:** the next run starts where the last one stopped. If everybody gets off in the middle of a run, the ride slows down instead of jumping back. The drop tower and the coaster finish their run empty.
- **Bumper cars:** the NPC cars stay parked in the hall between sessions. An NPC car makes room for each driver, and the driver's own car stays in the hall when they get off, so the hall never empties. After a swap the old parked block cars are no longer obstacles.
- With models, riders face the way their seat faces when they sit down. They can look around freely after that.
- Models have no collision: players can walk through the wheel's legs and the rails.
