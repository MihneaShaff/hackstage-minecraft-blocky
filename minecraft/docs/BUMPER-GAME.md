# Busculada and the big hammer

Two additions to the Lunapark: a bumper car game where you crash into cars and tourists, and a second, bigger "Bate clopotul".
The small bumper cars of the Lunapark ([RIDES.md](RIDES.md)) stay as they were.

![The arena from the Lunapark](img/busculada/outside.jpg)

## Where they are, and why there

| Building | Box (X, Z) | Command |
|---|---|---|
| **Busculada** | hall X -137..-102, Z -277..-253, stand to X -94, queue and podium to Z -245 | `/nebuniru gen busculada paste` |
| **The big hammer** | X -239..-230, Z -222..-209 | `/nebuniru gen ciocan paste` |

- **Busculada** stands on the lawn north-east of the rides, behind the Ferris wheel and the swing ride: the nearest free place that fits
  36 x 33 blocks. We compared a fresh copy of the live map and the test world with the new coast, block by block: the footprint holds
  grass and flowers only. No path, tree, bar, pier, brand stand or zipline deck is touched, and the birch at the corner keeps two blocks
  of air. The south edge follows the diagonal path without covering it.
- The paved plaza west of the Lunapark is larger, but the Transilvampira stand and the walkways are there.
- **The hammer** stands on the paving at the west entrance of the Lunapark, the side people come from. It only fills air above the paving.

`layouts/lunapark.json` keeps every spot the plugin needs. The command takes no position, both buildings have fixed coordinates, and
it makes a backup like the other generators. `LunaparkTest` holds the footprints, so a change that leaves the lawn fails the build.

## How to play Busculada
Right-click **Nea Busca**, the attendant at the green gate. Up to 8 players; NPC drivers take the empty cars.

| Key | What it does |
|---|---|
| W, A, S, D | The car drives where you look, like walking. S alone reverses |
| SPACE | Boost for 1.1 s, charged again after 4 s |
| Left click | Uses the power-up you carry |
| SHIFT | Get out |

1. **Waiting, 12 s.** It starts at once when all cars are taken.
2. **3, 2, 1, then 90 seconds.** The boards and the bar on top show the ranking and the time.
3. **Podium, 10 s.** The first three stand on it, NPCs too. Then the next round can start.

Who clicks during a round goes on a list and gets a car for the next one, if they are still near.

### Score
| Hit | Score |
|---|---|
| A car | 4 + 1.2 per block/s of speed, up to half more when you hit it from the side |
| A tourist | 10 + speed |
| The golden tourist (12 s, about every 18 s) | three times that |
| Horn | 8 for everyone it blows away, as one hit |
| Somebody slips on your oil | 12 |

- **Combo:** hits less than 3 seconds apart multiply, up to x5.
- Slower than 2 blocks/s is a nudge and scores nothing. Only the one who rams scores; head-on, both can.
- One pair of cars scores at most once in 0.8 s, so pushing somebody along the rail does not pay.

### Power-ups
Drive over one to pick it up; you carry one at a time.

| Power-up | Effect |
|---|---|
| **Claxon urias** | Pushes away cars and tourists within 7 blocks |
| **Bara cu arc** | 10 seconds: cars you hit fly twice as far and pay half more |
| **Balta de ulei** | A slick behind you for 12 seconds: whoever drives over it spins |

![A tourist sent flying](img/busculada/tourist_hit.jpg)

### It stays slapstick
Tourists with floaties, ice creams and cameras fly in an arc with a squeak, land, see stars, shake themselves and walk on. There is no
damage and no blood, and they cannot die. Real players on foot are never hit: the floor pushes them over the nearest rail, and after 4
seconds it sets them down at the exit.

### NEBUNIRU points
One point for every 200 score (a strong round scores about 3000), plus 5, 3 or 2 for the podium, **at most 15 a round, 3 rounds a day, 5 minutes apart**. Playing on for fun
is always possible. Points go through the points service behind `PointsBank`, so the daily cap of [POINTS.md](POINTS.md) holds too.

## The big hammer
Same rules as at the zipline tower ([ZIPLINES.md](ZIPLINES.md#the-two-games-fair)): right-click the attendant **Tata Ciocanel**, three blows, click when the
bar is at its green end. The tower is 28 blocks high. A mallet as tall as a player swings down, the puck climbs between two rows of lamps
that light up with it, and the bell on top swings when you hit it.

![The big hammer](img/busculada/hammer.jpg)

**The daily limit is shared:** three paid rounds a day in total, not three at each hammer.

A third hammer needs no code: a building, the points `<at>.play`, `.pad`, `.board` (and `.bell`) and the box `<at>.track` in
a layout that `Fair` loads, and an entry in `fair.yml`. The way `.pad` looks is the side the player stands on.

```yaml
striker:
  places:
    lunapark:
      at: lunapark.striker     # names of the points in layouts/
      open: true
      mallet: fair_mallet      # optional models
      puck: fair_puck_big
      bell: fair_bell
```
An older `fair.yml` without `places` gets both hammers with the values from the jar. A new place `<name>` is started by the life.yml
operator `op-fair-striker-<name>` (the zipline hammer keeps `op-fair-striker`).

## Every game starts at an attendant
![Nea Busca at the gate](img/busculada/attendant_gate.jpg)
![Tata Ciocanel at the big hammer](img/busculada/attendant_hammer.jpg)

Organizers' rule (2026-12-13): an action starts at a visible NPC, never at an invisible click spot. The keepers are life.yml operators
([ZONE-LIFE.md](ZONE-LIFE.md#operators-npcs-that-do-the-action)), the same system as the ride attendants:

| Game | Operator in `life.yml` | NPC |
|---|---|---|
| Busculada | `op-busculada` | Nea Busca, at the green gate |
| Big hammer (Lunapark) | `op-fair-striker-lunapark` | Tata Ciocanel, west of the pad. The generator leaves his cell (-236, 80, -213) without carpet, so he stays within reach |
| Hammer (zipline tower) | `op-fair-striker` | Gigi Ciocan |
| Balloons (zipline tower) | `op-fair-balloons` | Nea Fane Balon |

Their name says who they are and the label over the head says what a right click does (`Click dreapta: intra in masina`,
`Click dreapta: joaca`). They say their `closed` line while the game is closed. Names, skins, spots and lines: `life.yml`.

Checked in the 26.4 client (2026-12-13, adventure mode): a right-click on Nea Busca from 3 blocks puts the player in a car with the
countdown; a right-click on Tata Ciocanel starts a hammer round ([picture](img/busculada/hammer_round.jpg)) and the blows count.
On a server where the hammer was pasted before, paste it again and `/ne reload`: the old carpet under the keeper goes, and he comes
back to his spot (until then he stands 5 blocks away, out of reach).

## Settings and commands
`plugins/NibiruEvents/busculada.yml`: cars, tourists, speed, length of a round, power-ups, points, names of the NPC drivers.

| Command | What it does |
|---|---|
| `/ne rides status` | Also shows Busculada: built or not, asleep, waiting, round running |
| `/ne rides open busculada`, `close` | Opens or closes the game; riders get out first |
| `/ne rides reload` | Reads `busculada.yml` again |
| `/ne reload` | Also reads `fair.yml` again |

## Known issue
The lamps on the big hammer's tower should light up under the puck, only for the players near. On the test rig the server sends the
changes, but the client keeps the lamps dark. Everything else on the hammer works. The fallback would be glowing displays in front of
the lamps.

## How it works
- `rides/Busculada.java` is the game. The rules are in small classes without Minecraft in them, with tests: `Smash` (score, combo, boost),
  `SmashRound` (course of a round), `Tourist` (walk and flight), `BumperPhysics` (shared with the old ride).
- Cars, tourists, boards and effects exist only while somebody is within 60 blocks and the arena is built. Only those players get them.
  Nothing is saved, and quitting, `/ne rides reload` and switching the plugin off remove everything.
- Everything moves by the clock, not by counted ticks. Cars use the seats and the models of the old ride; a floatie rides on its tourist,
  so the two cannot drift apart.
- Without BetterModel the cars are coloured blocks and the game still works.
- With nobody playing, NPC cars drive slowly and the arena is quieter.

## Deploy
1. New NibiruCore and NibiruEvents jars. `busculada.yml` is written on the first start.
2. Copy `models/busculada/*.bbmodel`, `models/fair/*.bbmodel` and `models/rides/*.bbmodel` to `plugins/BetterModel/models/`, then rebuild
   the resource pack (`/bm reload`, `/nebuniru pack build`, new sha1).
3. `/nebuniru gen busculada paste` and `/nebuniru gen ciocan paste` (paste the hammer again if it is already there: it clears the carpet
   under the keeper now), then `/ne reload` so the keeper stands on his spot.
4. Nothing to copy for the keepers: operators missing from the server's `life.yml` (`op-busculada`, `op-fair-striker-lunapark`) come from
   the jar by themselves.
5. `/ne rides status` should say `busculada ... libera` or `doarme`. Play one round and strike the big hammer once.

## Rehearsal
1. Two players: one round together, then one quits in the middle of a round. An NPC takes the car.
2. A third player clicks during a round and gets a car in the next one.
3. Walk onto the floor on foot.
4. Use up the three paid rounds at one hammer; the other one should say the same.
