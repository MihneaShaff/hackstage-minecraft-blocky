# The Big Top and the beach scenes (NibiruCircus)

Plugin `plugins/nibiru-circus`, core module `circus`. Models and positions come from the modelling team: [contract](CIRCUS-BUILD.md), [Big Top models](../models/circus/README.md), [beach models](../models/decor/README.md), `layouts/circus.json`, `layouts/decor.json`.

## What a visitor can do

| Where | How | Points | Daily limit |
|---|---|---|---|
| **Human cannon** | Click *Tunarul Bum* next to the cannon and you are in the barrel. Look around to aim (gold dots show the way). Hold **SPACE** and let go for the power, or click twice. Drum roll, 3, 2, 1, BUM. | Hoops 1 + 2 + 3, landing 3 gold, 2 pink, 1 cyan. Up to 9 | 30 |
| **Hammer tower** | Click *Nea Ciocan*, then click again (anywhere) when the white marker is in the gold zone. | Bell 2, and 1 more for every bell in a row (up to 5). Pink zone 1 | 15 |
| **Trapeze** | Click *Acrobata Lili*: you hang under the acrobat on the bar. Press **SPACE** (or click) at the lowest point to swing higher, for 24 seconds. | 1 to 3 by the highest swing | 6 |
| **Popcorn cart** | Click *Porumbita*, the seller. Free, every 45 seconds. | 1 | 1 |
| **Seal, bear, 60 beach scenes** | Click: they hop, make a sound and say a line. | none | |

- **Every game starts at a person you can see** (organizers' rule, 2026-12-13): no invisible click spots. Only the seal, the bear and the beach scenes answer a click on the model itself.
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
| `/nebuniru modules reload circus` | Puts players down, removes everything and starts again |

The check wants, for each scene: plain sand under it and 0.6 blocks around it, only air inside it, no door or gate within 4 blocks, no named point, other game or character next to it, no other scene, and nothing on the zipline landing (X 200..214, Z 373..414). Run it again after any building work on the beaches. To move a scene, add it to `MOVED` in `models/decor/layout.py`, run the script and build the plugin.

## How it works

- **Only near players.** Models are BetterModel dummies (packets). Each is made when somebody comes within 46 blocks (tent) or 60 blocks (beach) and closed when the last one leaves, and so are its animations. People, signs and click boxes of the tent exist while somebody is within 46 blocks of its middle.
- **Nothing stays behind.** Entities are not saved with the world. Quit, death, reload and shutdown put the player on the deck and remove the rest. Popcorn never enters the inventory.
- **The flight is worked out when the cannon fires** (`Flight`), then read from the wall clock, so lag doesn't change the score. It is the contract's arc as a real throw: 2.3 seconds for the perfect shot, `25.5 x t x (1 - t)` over the straight line. Ropes keep the rider in the lane between the mast and the audience; the canvas only bumps the rider down.
- **Aim.** The barrel follows the look: 8 degrees to each side, 33 to 58 degrees up. `circus_cannon_yaw` and `circus_cannon_pitch` are turned by code, the seat and the muzzle with them.
- **Points** go through `PointsBank` with the limits above, kept per player by the core (`daily.cannon` and so on). Without NibiruEvents the games run without points.
- **Without BetterModel** the games still work, without models.
- Lines, sounds, sizes of the clickable models: `src/main/resources/props.yml`. Record of the day: `plugins/NibiruCore/modules/circus/record.yml`.

Unit tests cover the arc, hoops, landing rings, lane and roof limits for every aim, the daily limit, hammer and trapeze: `gradlew build` in the plugin folder.

## Install

1. `NibiruCircus-0.1.0.jar` into `plugins/` (Paper 26.4, needs NibiruCore; BetterModel and NibiruEvents optional).
2. `models/circus/*.bbmodel` and `models/decor/*.bbmodel` into `plugins/BetterModel/models/`.
3. Build the beaches first ([COAST.md](COAST.md)): the scenes stand on them.
4. Restart, then `/nebuniru pack build` and the usual pack step, because the new models are in the pack.
5. `/nebuniru circus check`. It should say `60 locuri, 0 de mutat`.
