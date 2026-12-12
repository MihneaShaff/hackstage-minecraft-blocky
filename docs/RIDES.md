# Lunapark rides and roller rink

The amusement park (Lunapark, zone F) and the roller rink (zone Q) were decoration only. NibiruEvents now runs seven rides on top of ey's generated structures (`Fun.java` in NibiruCore, unchanged): Ferris wheel, carousel, drop tower, bumper cars, roller coaster, swing ride and roller skating. No blocks are changed. Everything a ride adds is a display entity that exists only while someone rides.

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

- **Boarding.** Each ride has an entrance: a click target with a floating label (`Click dreapta: urca`). It spawns only while a player is within `proximity` blocks (40). Right-click within 5 blocks to board. Survival, adventure and creative players can ride (organizers test in creative; flight is switched off when seated). Spectators cannot. Every refusal says why on the action bar: too far, spectator, closed, ride running (with the seconds until the next one), full, already on another ride.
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

The rink's barrier has no gap, so the plugin acts as the gate. Click the gate north of the rink (`Click dreapta: ia patinele`) to get skates. You are placed inside at the north end of the track.

- **Skates:** a +35% speed boost and an ice floor sent only to the skater. The client slides on it; nobody else sees the floor change. Both go away as soon as you leave the rink: through the inside gate (click it to give the skates back), by teleport or flight, by disconnecting, or on reload. The ice is re-sent every 5 s in case the client reloads the chunk.
- **Laps:** one full turn around the centre on the orange track, in either direction, timed with the clock. Cutting through the infield or leaving the track restarts the lap. Laps under 6 s are ignored. The action bar shows the lap number, the current time, your best lap and the record of the day.
- **Points:** 3 NIBIRU points per valid lap, at most 10 laps per player per day. Beating the existing record of the day pays a 10-point bonus once per player per day. The [global daily cap](POINTS.md) also applies. Limits are in `data/rides/limits.yml`, the daily records in `data/rides/rink-records.yml`.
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
| `/ne rides` or `/ne rides status` | Every ride: open or closed, state (free, boarding, running, riders), anchor block, or the reason it is inactive |
| `/ne rides reload` | Sets every rider down at their exit, reads `rides.yml` and the anchors again |
| `/ne rides close <ride>` | Sets the riders down and refuses boarding (`... e inchisa acum`); the label says `Inchis momentan` |
| `/ne rides open <ride>` | Opens it again |

## In-game checks

1. `/ne rides status` lists seven open rides.
2. Walk up to each entrance: the label appears from 40 blocks. Right-click it in survival and creative. In spectator, the refusal appears on the action bar.
3. Ferris wheel: board, check the stop-and-go turn, the top message, the return to the bottom after about 90 s, and that a second player can board while the wheel stops. SHIFT at the top lands you on the station deck.
4. Carousel and swing ride: two players board within the window. Check the spin-up, bobbing horses, music and the chairs flying out. Check the landing at the exit.
5. Drop tower: countdown titles, the fall, the soft stop, and no damage.
6. Bumper cars: drive, reverse, steer, honk, and hit an NPC car and the parked block cars. Walk into the arena on foot and get pushed.
7. Coaster: the lift clatter, both laps, speed on the action bar, and the stop at the station.
8. Roller rink: take the skates, slide, do a lap (`Tura in ...`, points), cut through the middle (`Ai taiat prin mijloc`), and leave through the inside gate. Confirm the speed is back to normal and the floor looks orange again.
9. Disconnect while riding the wheel near the top, then reconnect: you are on the station deck.
10. `/ne rides close wheel` while riding: you land at the exit. `/ne reload` with riders: everyone lands.

## BetterModel assets for the ride renderer

The [ride catalogue](../models/rides/README.md) gives model IDs, dimensions, seat transforms, preview images and reversible swaps. These assets require a renderer in NibiruEvents. Loading the files by itself does not change any ride. The new wheel uses the ride clock, a fixed base, a separate rim and 20 level cabins with east-facing benches. Transfer swap ownership from NibiruProps before enabling it.

The coaster pack includes the default spline baked into four fixed bodies, a station, two car types and alternate modular track parts. Re-export the path and regenerate the arcs when the layout changes. The coaster swap removes the old pavilion as well as rails, supports and parked cars.

The carousel replacement includes the raised block deck in its swap. The new disc is a visual surface 0.25 blocks above paving, with the original 1.75 block seat height and 0 to 0.45 block lift. Remove the old wool and end rod displays when showing the mounts.

The chair swing uses one rotating crown with a patterned mast and twelve pivoted chair models. SwingRide controls the outward tilt. Each chair contains its own pair of cutout chains.

The drop tower swap covers both the iron lattice and the parked ring. The replacement mast and beacon are one fixed body. Move the complete eight-seat ring vertically with RideMath.Drop.

For bumper cars, decide whether to retain parked obstacles before constructing BumperCars. The optional car swap leaves the hall intact. Powered cars carry their own roof contact and pennant.

The roller rink uses a single rotating mirror planet at the existing light source. Its swap file is intentionally comment-only. The rink gate and ice overlay remain functional without block edits.

Seven named arches, reusable paired rails and one shared BILETE kiosk are visual additions. Their offsets are in the [placement guide](../models/rides/README.md). Boarding still uses the existing interaction targets.
