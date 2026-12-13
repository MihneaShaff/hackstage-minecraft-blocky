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
