# Ziplines and the games corner

| Line | START standing block | SOSIRE standing block | Cable above the decks | Length, ride |
|---|---|---|---|---|
| `west` | -143, 97, -84 | -80, 87, -24 | 1.5 | 88 m, about 9 s |
| `east` | 124, 99, -186 | 210, 87, -80 | 1.5 | 137 m, about 13 s |
| `beach` | 207, 104, 262 | 207, 88, 400 | 2.75 | 139 m, about 13 s |

Right-click the attendant on the start deck (Sorin Ham on the beach tower, Vali Cablu and Marcel Coarda on the old towers), or the harness that hangs at START. One rider per line. The ride speeds up with the drop, from 6 up to 16 blocks per second, and
brakes to 3 before the landing deck. Creative players can ride, spectators cannot; every refusal says why on the action bar.
Sneak to finish early. However a ride ends (end of the line, sneak, change of mode, quit, crash) the player stands on the landing deck, or
on world spawn if the whole deck is blocked. After a landing it takes 15 seconds before the same player can board again.

## Where the rider sits (fixed on 2026-12-13)
![Before and after: from the side, third person, first person](img/zipline/before-after.jpg)

Top row before, bottom row after. What was wrong:
1. The seat was 1.45 under the cable with the player's feet 1.06 under it, so the body sat **inside the carriage** with the head above the
   cable, and the carriage filled the first-person view.
2. The trolley and the player were two separate things: the trolley was teleported, the player was pushed along by velocity. They drifted
   up to 0.64 blocks apart.
3. The harness of the model hung below the player instead of around them, and the position came from counted ticks.

Now:
- `models/venues/make.py` builds `ride_trolley` around a **seated player**: the origin is the rider's hips, the cable is 31 units (1.94
  blocks) above, the grab bar is where the hands of a seated player are, two straps pass beside the head.
- One empty item display moves along the cable. The model is attached to it, and an invisible marker armour stand on it carries the player
  (the client only keeps the body straight on a living vehicle). The client moves the whole stack as one, so trolley and rider cannot
  separate: in every sample, on both clients, all five entities have the same coordinates.
- The clock decides the position (`ZipRun`). After a lag spike the ride catches up gently, at most 0.02 s per tick.
- On the two old lines the cable is only 1.5 above the decks and a seated rider needs 2.1. There the harness waits just off the edge of the
  deck and the ride ends just before the landing deck. With `height: 2.2` or more it waits above the deck.

![Start, middle and end: east, then west from the side and from the front](img/zipline/start-middle-end.jpg)

## Lines are YAML: `plugins/NibiruEvents/ziplines.yml`
```yaml
lines:
  beach:
    start: [207, 104, 262]   # block the player stands on, middle of a free 5 x 5 deck
    end: [207, 88, 400]
    height: 2.75             # cable above both decks
    rope: true               # we draw the cable; the old lines have one from the map generator
    venue: ziplines          # optional: only open while this overlay is built
```
`/ne reload` applies changes. A line without `venue` opens as soon as there is a solid block under `start`. Keep 2.1 blocks free under the
cable, 0.7 to each side. A line has to go down and be at least 16 blocks long.

The two old lines still belong to the `ziplines` overlay (ladders, cleared corridor, signs): `/ne ziplines build`, `status`, `restore`.
Their blocks did not change, and a test holds them to that.

## The games corner, X 164..230, Z 236..296
`/nebuniru gen zipline paste` builds it, with a backup (`gen/resort/zipline/ZiplineCorner`). Coordinates are fixed, the origin is 0 0 0.

1. **Tower.** A rainbow staircase winds twice around a glass water lift; the deck is at 104. The open side of the deck is above a pool.
2. **Landing** on the beach, 8 blocks up, with stairs down both sides. X 200..214, Z 373..414 has to stay free (see [COAST.md](COAST.md)).
   The line flies down the lane between two brand pavilions; a test checks it against the brand plaza's blocks.
3. **Balloon gallery** and 4. **high striker**, with rule boards.

What the plugin has to know (play spots, boards, where balloons fly) is in `layouts/zipline.json`, bundled in the NibiruEvents jar.

## The two games (`fair`)
| | How to play | Points |
|---|---|---|
| **Sparge baloanele** | Right-click Nea Fane Balon, behind the east end of the counter. 30 seconds, every click is a dart (on the counter too). Balloons sway in three rows, a golden one runs along the top | 1 each, golden 3, at most 15 a round |
| **Bate clopotul** | Right-click Gigi Ciocan, east of the pad. Three blows: click when the bar is at its green end; the bar swings faster each time | Bell 5, then 3, 2 or 1, at most 15 a round |

- **There are two hammers:** this one and a bigger one at the Lunapark ([BUMPER-GAME.md](BUMPER-GAME.md#the-big-hammer)). Same rules, one
  daily limit for both. `striker.places` in `fair.yml` lists them. The big one has its own keeper, Tata Ciocanel (`op-fair-striker-lunapark` in `life.yml`).
- One player at a time, the others see the round. Walking more than 6 blocks away ends it.
- Points go through the points service behind `PointsBank`, so the daily cap of [POINTS.md](POINTS.md) holds. On top of it each game pays **3
  rounds a day, at least 5 minutes apart**. Playing on for fun is always possible.
- A click is judged against what the player saw: their ping and the glide of the displays are taken into account.
- Numbers and the words on the boards: `plugins/NibiruEvents/fair.yml`, then `/ne reload`. `enabled: false` switches the games off.
- Entities exist only while somebody is within 48 blocks and the corner has been pasted. Models: [`models/fair`](../models/fair/README.md).

## Deploy
1. New NibiruCore and NibiruEvents jars. `ziplines.yml` and `fair.yml` are written on the first start.
2. Copy `models/venues/ride_trolley.bbmodel` and `models/fair/*.bbmodel` to `plugins/BetterModel/models/`, then rebuild the resource pack
   (`/bm reload`, `/nibiru pack build`, new sha1).
3. After the coast: `/nebuniru gen zipline paste`.
4. `/ne ziplines status` should still say `activ`. Ride all three lines, play both games once.

## Checked so far (2026-12-13)
- **Seen in the 26.4 client:** the rider on `west` and `east`, by the rider and by a second player, at the start, middle and end; normal
  end, sneak and quit; no block within reach of the rider on either line (1,580 cells).
- **Only unit tests, not yet seen in the client** (no free test slot): the tower with its stairs and water lift, the `beach` line, the
  landing and both games. Look first at: the bubble column after the paste, the board texts fitting their boards, the size of the mace,
  and the feel of the hit timing.

## Rehearsal
Two players: queue rejection, sneak in mid-air, quit and rejoin in mid-air, the second player watching from the side.
