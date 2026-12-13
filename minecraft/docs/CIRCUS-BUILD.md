# Big Top game contract

The games and the click reactions run in [NibiruCircus](CIRCUS.md).

[Models, bones and previews](../models/circus/README.md) · [Absolute layout](../layouts/circus.json)

Run `python3 models/circus/make.py` and `python3 models/circus/layout.py` from the root. Load the 15 bbmodels into BetterModel. Spawn one dummy per models entry at the supplied position and Bukkit yaw, scale 1. Start each available `idle` loop once. These are visual props. The plugin supplies seats, interactions and motion. No block edits. Keep the deck at Y 80 and the south aisle free.

## Space

`Landmarks.bigTop` has a mast occupying block X −258, Z 132 all the way up. The deck centre is (−257.5, 132.5) in XZ. Use the inclusive `play` box for a broad check, then stay within radius 21 and above the deck under the conical roof. `flight` bounds the game lane west of the mast. `door` is the only opening. Both `exit.*` points are just outside it. All points are [x, y, z, yaw] in blocks and degrees. The eight `spectator.*` marks face the action. The three `npc.*` marks include a ringmaster a block above the deck on the stand. Keep that NPC and the `record` winner on the podium supported with a display or marker.

## Flight

- Board at `cannon.entry`. Move the rider to `cannon.seat` inside the lip. The model faces north. The rig is `circus_cannon` → `circus_cannon_yaw` → `circus_cannon_pitch` → `circus_cannon_recoil` and `circus_cannon_smoke` (siblings). Both rotation axes share the vertical line through `cannon.pivot`. Rest pitch is already +45 degrees in Blockbench. Apply only aim deltas. The supplied seat and muzzle are for the resting pose. Rotate their offsets around the pivot along with the rig if aiming.
- Play `fire` once (0.9 s, automatic reset). At release use the rider centre at `cannon.muzzle`. For normalized progress t from 0 to 1, linearly interpolate the muzzle to `arc.target`, adding **25.5 × t × (1 − t)** to Y. This passes through `hoop.1`, `hoop.2`, `hoop.3` at t = 0.2, 0.5, 0.8. For each crossing interpolate the rider centre to the hoop Z plane and check XY distance ≤ 2. Award 1, 2, 3 respectively once per run.
- The stationary floating net has its top at Y 82.5. Score landing by horizontal distance from `arc.target`, gold ≤ 1 gives 3, pink ≤ 2 gives 2, cyan ≤ 3 gives 1, outside gives 0. Suggested total up to 9. Use the visual centre for scoring and account for mount height separately. Hold the rider for the landing effect, then return to clear deck. Keep off-course runs inside the lane or end early.

## Hammer

`hammer.player` faces the pad at `hammer.spot`. Select one of `hit_1`, `hit_2`, `hit_3` on `circus_hammer` from the strength result. Each lasts 1.6 s. The mallet hits at 0.45 s and the puck peaks at 0.75 s. Only level 3 moves the bell. Sync the chime there. Allow the reset before another swing.

Offline checks cover model lint, previews and roof clearance for the centre route. In client check seat and eye offsets, aim signs, lane limits, hoop and net visibility from both sides, hammer cues and both returns through the south door.

## Quiet beaches

[24 props and previews](../models/decor/README.md) · [60 placements](../layouts/decor.json)

Load these after [the coast](COAST.md). Use the same dummy placement rules. NibiruCircus adds a click reaction (a hop, a sound and one line), no collision. The gull, flag on the castle, telescope and treasure lid have an `idle` loop. The per-placement `note` explains the choice of spot for editors. Leave it out of player text. The empty points and boxes are intentional.

Run `python3 models/decor/make.py`, then `python3 models/decor/layout.py`. The latter samples the models including animation, converts their footprints to ShoreLife strand coordinates and checks the sand pockets against generated fixtures and the landing lane. Recheck the assumptions if Coast or ShoreLife changes.

- All six stretches are outside the original site, the district plots and the audience areas. The props face the walk from both sides, except telescopes looking out to sea. The old eastern seafront stays untouched.
- Coast distance is at most 35 here. The minimum shore width is 39 and all eastern placements beyond X 243 are south of the blend. The sand surface is at Y 79 throughout the selected pockets. They avoid the ridge interval or use explicit dune breaks. Model bases stand at Y 80.
- The check excludes boardwalks, lamp rows, palm trunks, bars, lifeguard stairs, piers, towel clusters and X 200–214 at Z 373–414. It assumes the generated coast. Check any later hand builds on the world copy before enabling the props.
