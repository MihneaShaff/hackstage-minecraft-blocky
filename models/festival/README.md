# Festival booths and play equipment

Run `python models/festival/make.py` with Pillow and NumPy. It imports the badge art from `tools/make_brand_art.py`. Each model has one fixed bone and no animations. The plugin supplies the screen changes and moving game pieces. See the [previews](preview/).

Copy the 14 `.bbmodel` files to `plugins/BetterModel/models/`, restart or reload BetterModel and regenerate the served pack. Use the supplied IDs. The base is the centre of the floor at Y 0, with the front along negative Z in model space. The plugin uses each booth anchor or station yaw. Dimensions below are approximate clearance in blocks, width by height by depth.

| Model | Clearance | Cubes | Location |
|---|---|---|---|
| stand_bulbuc | 7 × 5 × 3 | 23 | Soda bar |
| stand_transilvampira | 7 × 5 × 3 | 25 | Vault |
| stand_emagie | 7 × 5 × 3 | 25 | Parcel desk |
| stand_ladita | 7 × 5 × 3 | 25 | Produce stall |
| stand_opa | 7 × 5 × 3 | 31 | Camera studio |
| hp_arcade | 1.3 × 2.2 × 1.1 | 12 | Three cabinets |
| hp_claw | 1.3 × 2.2 × 1.1 | 12 | Claw |
| hp_hoop | 1.9 × 2.7 × 1.3 | 13 | Outdoor court |
| hp_photo | 1.3 × 2.2 × 1.1 | 10 | Photo |
| hp_football | 2.8 × 1.4 × 1.9 | 26 | Two-player table |
| hp_dance | 2.6 × 1.9 × 2.7 | 19 | Dance pad |
| hp_vr | 1.3 × 1.8 × 1.8 | 7 | Two seats |
| hp_prizes | 2.7 × 1.4 × 0.9 | 9 | Prize desk |
| hp_console | 2.7 × 1.8 × 0.9 | 9 | Two consoles |

Allow extra space behind the booth for the rear map face. See [Activations](../../docs/ACTIVATIONS.md) and [Hype Play](../../docs/HYPE-PLAY.md).
