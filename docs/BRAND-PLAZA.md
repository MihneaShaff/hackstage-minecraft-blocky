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
