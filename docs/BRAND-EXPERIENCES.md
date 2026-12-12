# Brand Quest

Start at any promoter. Click the booth, read the one-line rule and wait for the three tones. One visitor plays per booth for 40 seconds. Only the player sees the controls. The booth flashes its colour for the crowd. Stay within 12 blocks to finish. A final flash, sound and copyable slogan close the round.

Use `/ne brands` for today's personal bests, top three per booth, distance and coordinates. Hover for the rules. Finish with a positive score at each booth to collect up to **50 bonus points once per festival day**. Progress survives restarts. Replay during cooldown for a better record. All payouts share the [daily points cap](POINTS.md), initially 300.

| Fictional brand | How to score | Target | Max points | Paid rounds/day | Cooldown |
|---|---|---:|---:|---:|---:|
| Bulbuc Cola | Click when a full bottle crosses the centre. Clicking early, late or on an empty bottle costs one. | 12 | 30 | 3 | 10 min |
| Banca Transilvampira | Collect gold, then click the vault before the fangs strike. Only deposits count. | 38 | 40 | 2 | 15 min |
| eMagie | Match each arriving parcel to a coloured bin. Every fourth consecutive match scores double. | 25 | 35 | 3 | 10 min |
| Ladita | Drop a swinging crate over the top crate. Five aligned drops finish a tower and earn two extra. | 15 | 35 | 3 | 10 min |
| OPA! | Stand, crouch or look up as instructed. Hold the new pose for the flash. Ten shots. | 8 | 25 | 3 | 10 min |

## Walking route

![Five crossroads signs](img/brands/lineup.png)

All positions use world Y 80. The booth and sign columns give X, Z. Prefix each suffix with `brand_` or `route_` respectively. Yaw is the direction the booth faces (towards its players and crowd).

| Suffix | Booth | Yaw | Sign | Why here |
|---|---|---:|---|---|
| transilvampira | -277.5, -223.5 | 180 | -290.5, -238.5 | On the entrance walk, the first open paving after the gate. Smooth stone floor, nothing in the way. |
| bulbuc | -53.5, -164.5 | 180 | -53.5, -178.5 | Paved plaza under the Food Corner walk. Everyone going to eat passes the sign. |
| ladita | 50.5, -167.5 | 0 | 40.5, -158.5 | Plaza between Food Corner and the z -155 path, out of the crescent stalls. |
| emagie | 124.5, 36.5 | 0 | 118.5, 46.5 | By the north road to Arena A, outside the Hype Play hall. |
| opa | 157.5, 68.5 | 90 | 147.5, 62.5 | On the east path (x 130 to 200), with room for the photo crowd. |

The previous spots were picked by eye and were not all on open paving. The new ones were checked on the generated site map (2026-12-12) with the same rules as `/ne brands check` below: every booth has 0 problems and a walkable route from its sign. On a live server the map can differ, so run the check after moving anything.

## Checking and moving a booth (admin)

| Command | What it does |
|---|---|
| `/ne brands check` | Checks the five booths. For each: OK, or the number of problems and up to six of them with block coordinates, the walking distance from its route sign, and the nearest clear spot (click it to get a `/tp` command). |
| `/ne brands move <brand> here` | Moves a booth to where you stand, facing where you look (rounded to 90 degrees). `<brand>` is `bulbuc`, `demo-bulbuc` or the activation id. Saves the `brand_<brand>` anchor in `zones.yml`, rebuilds the booth, its sign and screen, respawns its promoter, then runs the check for it. |

The check looks at three rectangles in front of the anchor (right = to the booth's right, forward = towards the visitors):

| Area | Right | Forward | Height | Rule |
|---|---|---|---:|---|
| Booth (`stand`) | -3..3 | -3..0 | 5 | Solid floor, nothing at feet or above up to 5 blocks |
| Game area (`joc`) | -3..3 | 1..4 | 2 | Walkable: full floor, feet and head free, no hazard floor |
| Crowd (`public`) | -4..4 | 5..8 | 2 | Walkable, as above |

The approach test walks from the route sign to the game area (steps of one block, up or down one block allowed, at most 96 blocks away). "nu se poate ajunge pe jos de la indicator" means the sign and booth are not connected by a walkable path. The suggested spot is the nearest anchor (within 16 blocks, same height or one block up/down) where all three rectangles pass. Promoters and other NPCs of the `corner-<brand>` zone follow the anchor; the sign stays where it is, so move it with `/ne anchor set route_<brand>` if it ends up far away.
## Opening and reporting

1. Install the [festival booths](../models/festival/) and five [route models](../models/grounds/) in BetterModel. Run `/bm reload` and deliver its merged pack with the NibiruEvents pack.
2. On upgrades merge the shipped brand and route anchors in `zones.yml`, the five entries in `activations.yml`, the promoters in `life.yml` and the playlists in `screens.yml`. Preserve the existing activation IDs for campaigns and limits. Copy updated artwork from `screens/brands/` because existing images are preserved. Run `/ne reload` outside a show. See [activation commands](ACTIVATIONS.md).
3. Check both stage map screens during a break. The 12-second now-playing slot rotates the five brands between sets. A running set or show cue takes priority.
4. Use `/ne brands stats` with `nibiru.events.admin`. Share only `data/brands/report-YYYY-MM-DD.yml`. It counts completed rounds including zero scores and unpaid replays, unique players, average percentage of target capped at 100%, and actual booth points. The quest bonus is separate. Abandoned rounds are excluded. Keep `players-YYYY-MM-DD.yml` private because it holds names, UUIDs, records and quest claims.
