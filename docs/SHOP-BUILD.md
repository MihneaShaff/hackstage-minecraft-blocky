# NEBUNIRU Shop

[Layout](../layouts/shop.json) uses absolute block coordinates and degrees. The north door opens onto the beach street. Floor levels are 80 and 87. The reception point is the clerk behind the counter. Each rack point is the customer position facing the merchandise. Mannequin points are on the window plinths. The shop plugin should spawn each entry in `models` once and use the existing wheel tracker to animate the disc.

## IRL Rewards

The wheel faces north at (137.5, 80, 288.5), yaw 180. Its spindle is 46/16 above the anchor. Rotate `disc` around local Z. Viewed from the front, sector zero starts at twelve under the separate `pointer`. Clockwise at 36 degree intervals the baked sectors read -10%, -20%, -30%, -40%, -50%, -80%, -99%, PUNCTE, MERCH, INCA O DATA. No text entities needed. Index n lands with a counterclockwise turn of n × 36 degrees from rest.

Regenerate with `python3 models/shop/make.py` (Pillow and NumPy). [Wheel preview](../models/shop/preview/shop_wheel.png).
