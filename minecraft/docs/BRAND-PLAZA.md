# NEBUNIRU • Piata de branduri

This is an additional district. Keep all five original booths, anchors, routes, games, demo IDs and art. The short IDs below identify the new pavilions. Match the first five to their existing campaigns by adding `demo-`.

| Identity sheet | Landmark | Stage model |
|---|---|---|
| [Bulbuc Cola](img/brands2/bulbuc.png) | Bottle fountain | `brand_bulbuc_drop` |
| [Banca Transilvampira](img/brands2/transilvampira.png) | Vault castle | `brand_transilvampira_drop` |
| [eMagie](img/brands2/emagie.png) | Parcel depot | `brand_emagie_drop` |
| [Ladita](img/brands2/ladita.png) | Fruit crate | `brand_ladita_drop` |
| [OPA!](img/brands2/opa.png) | Camera phone | `brand_opa_drop` |
| [AloLO](img/brands2/alolo.png) | Signal crab | `brand_alolo_drop` |
| [Talpici](img/brands2/talpici.png) | High top | `brand_talpici_drop` |
| [VinAcu](img/brands2/vinacu.png) | Taxi | `brand_vinacu_drop` |
| [Puf de Plaja](img/brands2/puf.png) | Sunscreen slide | `brand_puf_drop` |
| [IncaUnu](img/brands2/incaunu.png) | Movie projector | `brand_incaunu_drop` |

## Data for game and show authors

Run `python3 tools/brand_plaza.py` then `python3 tools/brand_layout.py` with Pillow, NumPy and PyYAML. [brands.yml](../layouts/brands.yml) maps `brands.<id>` to name, colours (ink, signature, foil), slogan, mascot, voice, pattern, stage prop and art relative to the Events screens folder. NibiruEvents extracts missing PNGs from its jar. To update installed art, copy the new screens/plaza directory over the old one before reloading. The 32, 96 and 192 px transparent logos come from original 32 px masters.

Use the 288 x 160 title and short strips on either 9 x 5 side screen. Set screen fps to 2 for movement. Each 8-frame strip runs four seconds at 2 fps. Keep the 3 x 2 interior walls single-sided and use static art there to limit map traffic.

```yaml
playlist:
  - {type: image, file: plaza/emagie-title.png, duration: 8s}
  - {type: frames, file: plaza/emagie-pulse.png, frames: 8, fps: 2, duration: 4s}
  - {type: frames, file: plaza/emagie-parade.png, frames: 8, fps: 2, duration: 4s}
```

[brands.json](../layouts/brands.json) uses absolute block centres and yaw. The north row reads west to east in table order, then the south row reads west to east. Each `<id>.door` faces in, `.desk` is the promoter, `.queue.1` through `.queue.4` run from the counter to the back of the line, `.play` faces the rear wall, `.screen` is the centre of its bottom row facing the audience and `.photo` looks out. Boxes are inclusive. `.play` reserves 9 x 9 x 5 clear blocks. The two rows open into the same pedestrian square.

## Building the square

Use `/nebuniru gen brands paste` once in the resort world. Its fixed origin is 172 80 336, including when a sender supplies coordinates, so the paste stays on the assigned plot. WorldEdit saves a timestamped backup. Use `/nebuniru gen brands` for the schematic only. A second paste skips air and cannot remove old construction. Restore the backup before replacing a changed structure.

The pavement runs right to the four boundaries. Follow the cyan lanes past the umbrellas to the illuminated central drum. Bulbuc has glass tasting tanks beneath a suspended burst of cola. The bank's four spires frame a toothed vault with a gold reserve under the windows.

### Rehearsal

From the repository root, export the actual canvas on the test host, then check it locally. The checker accepts an optional count of completed pavilions for incremental work.

```sh
tools/rt sh 'g=plugins/nibiru-core/plugin/src/main/java/ro/nibiru/core/gen; mkdir -p /tmp/bp build && javac -d /tmp/bp "$g"/Canvas.java "$g"/resort/brands/*.java tools/BrandDump.java && java -cp /tmp/bp BrandDump > build/plaza.tsv'
python3 tools/preview_brands.py
```

The check floods the plot from its north boundary at standing height, verifies floor coverage and all door, queue, promoter, play and portrait routes, then checks the 405 free cells per court and the backing and clearance of all six frame positions. The offline render omits models and approximates glass as solid.

eMagie's opening lid holds three parcels and a luminous star. The belt down the east wall carries packages past the playing floor and a return belt faces the street. The separate [courier kit](../models/courier/README.md) includes the wearable bag and dispatcher furniture. Ladita's orchard rises through a strapped produce crate with a striped valance and two rows of produce bins.

OPA! uses twin lens barrels and a star flash on the plaza side, with a pixel sunset on the reverse and light strips beside the court. Across the square, AloLO's crab router has eye stalks, twin signal arcs and four signal bars along each interior wall.

Talpici's white laces climb a raised tongue above sprint lanes and sample shoes. The VinAcu taxi has a luminous roof pin, checked belt, wheel hubs and two facing bench rows.

The [stage props](img/brands2/drops.png), [signs and spinning drum](../models/brands/README.md) use the same masters as the identity sheets. The ten throwables are separate from the permanent scenery. Each needs one display during flight.

Puf de Plaja's crimped tube wears sunglasses. Climb the ladders behind its west wall at X 185–186, Z 369 and step north onto the paired blue-ice lanes. IncaUnu has two film reels, a glowing projector lens, perforated light strips and tiered seats beside the court. Compare [all ten facades](img/brands2/architecture.png).

## Installation and runtime

1. Build NibiruCore and NibiruEvents. The Events jar bundles the layout and art. Copy the [brand](../models/brands) and [courier](../models/courier) bbmodels into BetterModel/models and start the server with the updated jars. Rebuild and distribute the merged pack with `/nebuniru pack build` and the normal pack deployment procedure.
2. Check that the Events setting `venues.world` and Core setting `build-world` refer to the resort. Paste from its console. The twenty sign and photo displays are tied to the doorway lights. The drum uses the central pearlescent block. Each disappears on undo. Keep entrances and the central marker intact.
3. Approach the back of a court to light its `plaza-<id>` screen. The default card uses six single-sided frames and six reusable maps, allocated when the wall is first visited. The wall is active within 20 blocks, capped by screen view distance. An explicit matching screens.yml entry replaces this default. Model visibility is limited to 56 blocks and reuses the Events fixture system. The model layer is optional. No old stand, campaign, or player progress is relocated.

## Game pitches for the activation team

All ten are built: [PLAZA-GAMES.md](PLAZA-GAMES.md).

These are proposed rounds. The published play box is level in each case. Use temporary lights or particles over the tiles, restore any changes, and use the screen for the public score.

| Court | Round | Stream payoff |
|---|---|---|
| Bulbuc, 45 s | Follow bubbles from the two tasting tanks and jump when their shadows meet on the floor. | Every clean pop fills the neck. A full bottle sets off both jets. |
| Transilvampira, 50 s | Copy the vault dial's sequence on four pads. The fangs give one beat of warning before a reversal. | Each correct turn lights a spire. The fourth opens a shower of coins. |
| eMagie, 45 s | Read the stamp as a parcel passes the belt. Carry its colour to the right sorting lane, walking fragile loads. | A perfect load releases the star from the lid and launches the delivery count. |
| Ladita, 50 s | Relay produce from the side bins to the matching squares before the awning changes colour. | The team grows a giant fruit tower. One rotten fruit makes it wobble. |
| OPA!, 40 s | Match the frame corners on the floor, then freeze as the twin lenses flash. | The wall reveals a contact sheet of successful poses and comic misses. |
| AloLO, 45 s | Pass a pulse between the crab's left and right signal bars by standing on the lit route. | Miss a relay and the eyes blink. Complete a chain to light both arcs. |
| Talpici, 45 s | Trace the crossing laces between sprint lanes. Touch each eyelet in order before the next colour arrives. | A luminous knot forms above the runners, then snaps tight on the final beat. |
| VinAcu, 50 s | Pick up fares from the benches and navigate around moving traffic tiles to the correct hub. | Spectators see the fare streak climb the roof pin as the taxi fills. |
| Puf, 55 s | Race from the rear ladders down the ice lanes and return through the cap to shelter on the shaded tile. | Each saved beachgoer adds a ray to Pufi's sunglasses. The last shade patch fits two. |
| IncaUnu, 50 s | Read two reels of short symbol sequences and cross to the missing frame when the shutter closes. | Each solved cut adds a frame to the reel. The last cut plays a rapid recap. |

The checker also resolves the 21 fixed model files, verifies each entrance light and the central marker, checks all ten prop references and inspects all 60 artwork files. Every eight-frame strip must contain eight distinct frames. The final canvas has 49,798 non-air blocks.
