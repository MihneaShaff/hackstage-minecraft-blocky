# NEBUNIRU Shop

[Layout](../layouts/shop.json) uses absolute block coordinates and degrees. The north door opens onto the beach street. Floor levels are 80 and 87. The reception point is the clerk behind the counter. Each rack point is the customer position facing the merchandise. Mannequin points are on the window plinths. The shop plugin should spawn each entry in `models` once and use the existing wheel tracker to animate the disc.

## IRL Rewards

The wheel faces north at (137.5, 80, 288.5), yaw 180. Its spindle is 46/16 above the anchor. Rotate `disc` around local Z. Viewed from the front, sector zero starts at twelve under the separate `pointer`. Clockwise at 36 degree intervals the baked sectors read -10%, -20%, -30%, -40%, -50%, -80%, -99%, PUNCTE, MERCH, INCA O DATA. No text entities needed. Index n lands with a counterclockwise turn of n × 36 degrees from rest. The animation `turn` only gives BetterModel a keyframe every tick, so the plugin's rotation of `disc` is drawn; keep it.

Regenerate with `python3 models/shop/make.py` (Pillow and NumPy). [Wheel preview](../models/shop/preview/shop_wheel.png).

## Construction

`/nebuniru gen shop` saves the schematic. `/nebuniru gen shop paste` backs up the destination and pastes the blocks at the fixed origin (137, 80, 247). Keep this plot clear, as the core paste ignores air. Never repeat over a different revision without restoring the previous backup first. BetterModel props and the rewards NPC come from the layout consumer separately.

The ground floor opens onto the reception queue on the west, a central runway, the photo booth in the southwest and the wheel to the south. The west stairs climb south to the gallery. Enter the east flume at its south end. All three changing capsules look north over the rear bridge.

[Floor check](img/shop/plan.png) shows the street at the top and the upper floor at right. Gold marks show which way to face at each rack. Blue dots locate the three fitting rooms. Cream dots mark other layout points. Reproduce from the root with the following commands.

```sh
tools/rt sh 'G=plugins/nibiru-core/plugin/src/main/java/ro/nibiru/core/gen; javac -d /tmp/shop "$G/Canvas.java" "$G/resort/shop/Shop.java" models/shop/ShopPreview.java && java -cp /tmp/shop ShopPreview > /rig/blocks.txt'
tools/rt get blocks.txt /tmp/shop-blocks.txt
python3 models/shop/check.py /tmp/shop-blocks.txt
tools/rt sh 'cd plugins/nibiru-core && bash gradlew :plugin:build'
```

The check bounds every emitted block and flood-fills two-block clear paths from the street, allowing height changes on stairs. Mannequins and the wheel sit on display stands and are intentionally excluded.

## Wearables

Run `python3 models/shop/merch.py` for item definitions, textured meshes, equipment layers and [14 transparent 48 px cards](img/shop/cards.png). The card key is the full item path without the namespace. These use vanilla components and work independently of BetterModel.

| item_model (prefix every entry with `nibiru:`) | Slot | Worn display |
|---|---|---|
| merch_bucket_hat, merch_cap, merch_sunglasses, merch_headphones | head | head scale 1.6, zero shift and rotation, omit asset_id |
| merch_glow_crown, merch_alien_antennae, merch_cat_ears, merch_star_visor | head | same head transform |
| merch_planet_hoodie, merch_floatie, merch_bumbag | chest | equippable.asset_id equals item_model |
| merch_backpack, merch_towel_cape, merch_flag | chest | same asset_id rule, art on back |

The chest slot uses the vanilla humanoid layer, including the straps and back panels. The full 3D meshes are for hand, inventory and displays. Back pieces share the chest slot. Use a neutral base such as paper. For example, on a test player:

```mcfunction
item replace entity @s armor.head with paper[item_model="nibiru:merch_cap",equippable={slot:"head"}]
item replace entity @s armor.chest with paper[item_model="nibiru:merch_backpack",equippable={slot:"chest",asset_id:"nibiru:merch_backpack"}]
```

## Display integration

The [model list](../models/shop/README.md) includes size, cube count, motion, anchor and a preview for every BetterModel asset. Install all 21 in BetterModel and use the matching layout in NibiruShop. For a test with an older plugin bundle, place the generated layout at `plugins/NibiruCore/modules/shop/layout.json`. Remove that override once the plugin bundles this revision.

The 14 rack points face their display from two blocks away. The route check also tests the last step to each display and the reflection position 1.8 blocks ahead of each mirror point. The mannequins stay aligned with the shop's equipment stands so new outfits can appear in the windows. The two optional head pieces are `cat_ears` and `star_visor` in the catalogue, with the usual `merch_` prefix for the model and card.
