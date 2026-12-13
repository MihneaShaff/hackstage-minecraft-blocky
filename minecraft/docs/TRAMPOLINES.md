# Trampoline park (Hype Play)

![Trampolines, rings and the rules board](img/trampoline/lineup.png)

The trampoline park in Hype Play (zone E), next to the HYPE PLAY totem. It covers ey's flat slime pads (`Fun.trampolines`) with a NibiruEvents overlay, so ey's generator is untouched. `/ne trampoline restore` puts his pads back.

## What players see
- **Six round trampolines** in two rows, each in its own colour: pink, cyan, gold, lime, orange, purple. They are BetterModel models (`tramp_<colour>`) with a black mat, a padded rim and steel legs. The mat is one block above the floor. Players step up on the quartz slabs on any of the four sides.
- **A glowing ring** (`tramp_ring_<colour>`) floats over each trampoline and turns slowly. The rings get higher from trampoline to trampoline: pink is easy, purple sits more than 11 blocks above the mat.
- A soft-play floor with safety mats round every bed, a low padded wall with entrances north (facing the totem) and south, lit corner posts, a light over every bed and a rules board at the north entrance.
- **The instructor** walks the aisle between the two rows and explains the rules. A kid cheers next to the gold trampoline (`trampoline-crew` in `venue-staff.yml`, anchor `trampoline`).

## How it plays
1. Step onto a mat: it throws you up.
2. **Each bounce goes higher**, up to 6 levels, as long as you land within 2.6 s of the last bounce. Heights above the mat: 3.1, 4.4, 5.9, 7.6, 9.4 and 11.4 blocks. The action bar shows the level and your rings.
3. **SHIFT** when you land stops you. Walk off, or stand up to bounce again.
4. **Go up through a ring** (your chest crosses it from below, inside the ring) and it counts, with a sound and sparkles. Ring *n* needs bounce level *n*: pink at level 1, purple at level 6.
5. **All six rings** within 2 minutes: title "Toate inelele!" and 3 points. Your first ring of the day gives 1 point. Each reward is paid once a day per player (`data/trampoline/limits.yml`).

There is no fall damage in the park or within 8 blocks round it. Bounce sounds and cloud puffs reach players within 24 blocks. Ring sparkles reach the players near the ring, and the ring sound only the jumper.

## Layout

| Part | Where |
|---|---|
| Park, wall included | x 84..108, z 33..52; floor at y 79, players at y 80 |
| Walkway kept for the burger counter (`MarketPlan`, x 110..112) | x 109 |
| Trampolines (centre column) | z 39: x 89 pink, 96 cyan, 103 gold; z 47: x 103 lime, 96 orange, 89 purple |
| Bed (barrier, players stand at y 81) | 5 x 5 without the corners, y 80 |
| Rings above the mat | 3.6, 5, 6.4, 8, 9.8, 11.6 |
| Entrances | x 94..98 in the north (z 33) and south (z 52) walls |
| Crew anchor `trampoline` | 96.5, 80, 43.5 (the aisle between the rows) |

The park was moved 3 blocks west of ey's pads so the burger counter keeps room for its queue. ey's floating "TRAMPOLINE" text stays where he put it.

## Commands

| Command | What it does |
|---|---|
| `/ne trampoline build` | Saves the area, builds the park, spawns the models and the crew |
| `/ne trampoline status` | Active or not, backup present |
| `/ne trampoline restore` | Puts ey's pads back from the backup |

## Install
1. Copy `models/trampoline/*.bbmodel` flat into `plugins/BetterModel/models` (13 models).
2. Restart, then `/nebuniru pack build` and set the new sha1 in `plugins/NibiruCore/config.yml`. Restart again.
3. Add the `trampoline` anchor to the live `zones.yml` and the `trampoline-crew` block to the live `venue-staff.yml`. Both ship in the jar.
4. Run `/ne trampoline build`, then `/ne life check`.

## Code
- `venue/TrampolinePlan.java`: blocks, beds and model placements.
- `venue/Trampolines.java`: bounce levels, rings, points, no fall damage.
- `TrampolineTest` checks that:
  - every point of every mat has a bed under it;
  - ring *n* needs exactly bounce level *n*, simulated with vanilla gravity and drag;
  - the bounce and ring rules hold;
  - the models exist;
  - the crew stands on real floor.
- `VenueOverlapTest` keeps the park off the other overlays.
- Models: `python models/trampoline/make.py` writes the 13 `.bbmodel` files and the previews in `models/trampoline/preview` and `docs/img/trampoline`.
