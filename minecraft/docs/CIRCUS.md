# The Big Top and the beach scenes (NibiruCircus)

Plugin `plugins/nibiru-circus`, core module `circus`. Models and positions come from the modelling team: [contract](CIRCUS-BUILD.md), [Big Top models](../models/circus/README.md), [beach models](../models/decor/README.md), `layouts/circus.json`, `layouts/decor.json`.

## What a visitor can do

| Where | How | Points | Daily limit |
|---|---|---|---|
| **Human cannon** | Click *Tunarul Bum* next to the cannon and you are in the barrel. Look around to aim (gold dots show the way). Hold **SPACE** and let go for the power, or left-click twice. Drum roll, 3, 2, 1, BUM. | Hoops 1 + 2 + 3, landing 3 gold, 2 pink, 1 cyan. Up to 9 | 30 |
| **Hammer tower** | Click *Nea Ciocan*, then left-click (anywhere) when the white marker is in the gold zone. | Bell 2, and 1 more for every bell in a row (up to 5). Pink zone 1 | 15 |
| **Trapeze** | Click *Acrobata Lili*: you hang under the acrobat on the bar. Press **SPACE** (or left-click) at the lowest point to swing higher, for 24 seconds. | 1 to 3 by the highest swing | 6 |
| **Popcorn cart** | Click *Porumbita*, the seller. Free, every 45 seconds. | 1 | 1 |
| **Seal, bear, 60 beach scenes** | Click: they hop, make a sound and say a line. | none | |

- **Every game starts at a person you can see** (organizers' rule, 2026-12-13): no invisible click spots. Only the seal, the bear and the beach scenes answer a click on the model itself.
- In the games a click means the **left** button: with an empty hand, a right-click into the air never reaches the server (vanilla). The attendants answer both buttons.
- **SHIFT** leaves the cannon (before the shot) and the trapeze. Nobody gets hurt: a miss is a soft cartoon landing on the deck and there is no fall damage.
- The ringmaster, *Domnul Aplauze*, stands on his stand and comments on everything. Eight people in the audience follow the flight, cheer or shake their heads.
- The best cannon shot of the day stands on the podium, with the player's own skin. It starts empty every day at midnight, Romania time. A draw keeps the first one.
- The perfect shot is straight ahead, at 45 degrees, with the marker in the middle of the green zone.

Who stands where: the ringmaster, Porumbita and Nea Ciocan at the layout's `npc.*` points, Tunarul Bum at X -260.2 Z 147.6 (beside the cannon step, clear of the door aisle), Acrobata Lili at X -254.2 Z 129.2. The two visitors of NibiruEvents `life.yml` (`circ-public`, X -250.5) stand under the swing; the trapeze puts its riders down at X -254.6 Z 131.4, away from them.

## For organizers

| Command (`nibiru.admin`) | What |
|---|---|
| `/nebuniru circus` | Is somebody in the tent, how many models are shown, who plays |
| `/nebuniru circus check` | Looks at the real blocks under all 60 beach scenes and prints each bad place with the nearest good one |
| `/nebuniru circus check here <model>` | The same test for one model where you stand, facing your look (quarter turns), e.g. before moving a scene |
| `/nebuniru modules reload circus` | Puts players down, removes everything and starts again |

The check wants, for each scene: plain sand under it and 0.6 blocks around it, only air inside it, no door or gate within 4 blocks, no named point, other game or character next to it, no other scene, and nothing on the zipline landing (X 200..214, Z 373..414). Run it again after any building work on the beaches. To move a scene, add it to `MOVED` in `models/decor/layout.py`, run the script and build the plugin.

## How it works

- **Only near players.** Models are BetterModel dummies (packets). Each is made when somebody comes within 46 blocks (tent) or 60 blocks (beach) and closed when the last one leaves, and so are its animations. People, signs and click boxes of the tent exist while somebody is within 46 blocks of its middle.
- **Light in the tent.** The Big Top has no windows. Invisible light blocks (level 14, a 6 block grid at Y 85, only where there is air) are sent to the clients of the visitors inside, every 5 seconds; the world itself is not changed and they are taken back when a visitor leaves.
- **Nothing stays behind.** Entities are not saved with the world. Quit, death, reload and shutdown put the player on the deck and remove the rest. Popcorn never enters the inventory.
- **The flight is worked out when the cannon fires** (`Flight`), then read from the wall clock, so lag doesn't change the score. It is the contract's arc as a real throw: 2.3 seconds for the perfect shot, `25.5 x t x (1 - t)` over the straight line. Ropes keep the rider in the lane between the mast and the audience; the canvas only bumps the rider down.
- **Aim.** The barrel follows the look: 8 degrees to each side, 33 to 58 degrees up. `circus_cannon_yaw` and `circus_cannon_pitch` are turned by code, the seat and the muzzle with them.
- **Trapeze.** The swing bone of `circus_trapeze` is turned by code only (its `idle` is not played, or it would add to the ride): a slow sway when the bar is free, the rider's swing when somebody holds on. The rider sits on the model's bar, 89 model pixels (5.56 blocks) under the pivot, so the player and the painted acrobat move as one.
- **Points** go through `PointsBank` with the limits above, kept per player by the core (`daily.cannon` and so on). Without NibiruEvents the games run without points.
- **Without BetterModel** the games still work, without models.
- Lines, sounds, sizes of the clickable models: `src/main/resources/props.yml`. Record of the day: `plugins/NibiruCore/modules/circus/record.yml`.

Unit tests cover the arc, hoops, landing rings, lane and roof limits for every aim, the daily limit, hammer and trapeze: `gradlew build` in the plugin folder.

## Tested on the test rig (2026-12-13)

On the rig (`tools/rt`, the coast pasted first, NibiruEvents 0.7.11 for the points), with a real client, everything started from the attendants:

| | |
|---|---|
| ![Aim](img/circus/aim.jpg) In the barrel: the gold dots and the hint | ![BUM](img/circus/flight-bum.jpg) Third person, the shot |
| ![Hoop](img/circus/flight-hoop.jpg) Through hoop 3, +3 | ![Net](img/circus/net.jpg) *In plasa! 8 din 9*, +8 points |
| ![Hammer](img/circus/hammer.jpg) Bell on the hammer tower, +2 | ![Trapeze](img/circus/trapeze.jpg) On the trapeze bar, 26 degrees |
| ![Popcorn](img/circus/popcorn.jpg) Porumbita throws the popcorn, +1 | ![Duck](img/circus/decor-click.jpg) A click on the duck: hop, sound, one line |

Beach scenes as they stand on the pasted coast: [castle](img/circus/decor-castle.jpg), [crab band](img/circus/decor-crab-band.jpg), [dolphin](img/circus/decor-dolphin.jpg), [duck](img/circus/decor-duck.jpg), [sunbather](img/circus/decor-sunbather.jpg), [telescope](img/circus/decor-telescope.jpg). The check said `60 locuri, 0 de mutat`; [check-a](img/circus/check-a.jpg), [check-b](img/circus/check-b.jpg), [check-c](img/circus/check-c.jpg) show it, [tent](img/circus/tent.jpg) the lit tent.

Also tried in survival mode: three shots after the daily limit paid 7, then 0 and 0 (the limit of 30 holds), and a weak shot lands softly on the deck with full hearts.

Seen on the rig and worth knowing: the duck has a street lamp 2 blocks in front of it, so from that side a click hits the lamp; click it from the side. The rig's world is the test copy plus the pasted coast, not a copy of the live server, so run the check again on live.

## Install

1. `NibiruCircus-0.1.0.jar` into `plugins/` (Paper 26.4, needs NibiruCore; BetterModel and NibiruEvents optional).
2. `models/circus/*.bbmodel` and `models/decor/*.bbmodel` into `plugins/BetterModel/models/`.
3. Build the beaches first ([COAST.md](COAST.md)): the scenes stand on them.
4. Restart, then `/nebuniru pack build` and the usual pack step, because the new models are in the pack.
5. `/nebuniru circus check`. It should say `60 locuri, 0 de mutat`.
