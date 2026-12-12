# NEBUNIRU Shop

[Layout](../layouts/shop.json) uses absolute block coordinates and degrees. The north door opens onto the beach street. Floor levels are 80 and 87. The reception point is the clerk behind the counter. Each rack point is the customer position facing the merchandise. Mannequin points are on the window plinths. The shop plugin should spawn each entry in `models` once and use the existing wheel tracker to animate the disc.

## IRL Rewards

The wheel faces north at (137.5, 80, 288.5), yaw 180. Its spindle is 46/16 above the anchor. Rotate `disc` around local Z. Viewed from the front, sector zero starts at twelve under the separate `pointer`. Clockwise at 36 degree intervals the baked sectors read -10%, -20%, -30%, -40%, -50%, -80%, -99%, PUNCTE, MERCH, INCA O DATA. No text entities needed. Index n lands with a counterclockwise turn of n × 36 degrees from rest.

Regenerate with `python3 models/shop/make.py` (Pillow and NumPy). [Wheel preview](../models/shop/preview/shop_wheel.png).

## Construction

`/nebuniru gen shop` saves the schematic. `/nebuniru gen shop paste` backs up the destination and pastes the blocks at the fixed origin (137, 80, 247). Keep this plot clear, as the core paste ignores air. Never repeat over a different revision without restoring the previous backup first. BetterModel props and the rewards NPC come from the layout consumer separately.

The ground floor opens onto the reception queue on the west, a central runway, the photo booth in the southwest and the wheel to the south. The west stairs climb south to the gallery. Enter the east flume at its south end. All three changing capsules look north over the rear bridge.

[Floor check](img/shop/plan.png) shows the street at the top and the upper floor at right. Dots mark layout points. Reproduce from the root with the following commands.

```sh
tools/rt sh 'G=plugins/nibiru-core/plugin/src/main/java/ro/nibiru/core/gen; javac -d /tmp/shop "$G/Canvas.java" "$G/resort/shop/Shop.java" models/shop/ShopPreview.java && java -cp /tmp/shop ShopPreview > /rig/blocks.txt'
tools/rt get blocks.txt /tmp/shop-blocks.txt
python3 models/shop/check.py /tmp/shop-blocks.txt
tools/rt sh 'cd plugins/nibiru-core && bash gradlew :plugin:build'
```

The check bounds every emitted block and flood-fills two-block clear paths from the street, allowing height changes on stairs. Mannequins and the wheel sit on display stands and are intentionally excluded.
