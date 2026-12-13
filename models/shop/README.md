# NEBUNIRU Shop models

Run `python3 models/shop/make.py` from the root with Pillow and NumPy installed. [Shop build and wearable settings](../../docs/SHOP-BUILD.md) cover the separate vanilla item generator and placement tests.

Load the BBModels in BetterModel. NibiruShop owns all placements in [shop.json](../../layouts/shop.json). Do not duplicate these in props.yml. The front is local −Z. Floor props stand on the bottom centre, panels attach at the bottom centre of the printed face, and the conveyor hangs six blocks below its ceiling. Sizes are approximate static extents in blocks, in local X, Y, Z order. See the linked previews for a player beside each model.

| Model | Size | Cubes | Motion | Copies | First anchor (x y z, yaw) |
|---|---|---:|---|---:|---|
| [shop_cabine](preview/shop_cabine.png) | 4.00 × 1.00 × 0.38 | 4 | fixed | 3 | 123.5 91 287.8, 180° |
| [shop_conveyor](preview/shop_conveyor.png) | 8.62 × 5.62 × 1.55 | 56 | idle | 1 | 137.5 88 268, 180° |
| [shop_desk](preview/shop_desk.png) | 4.75 × 1.12 × 0.38 | 4 | fixed | 1 | 128.5 84 256.5, 180° |
| [shop_foto](preview/shop_foto.png) | 3.00 × 1.00 × 0.38 | 4 | fixed | 1 | 123.5 84 285.8, 180° |
| [shop_hanger](preview/shop_hanger.png) | 19.88 × 8.38 × 0.62 | 6 | fixed | 1 | 137.5 91 244.8, 180° |
| [shop_mannequin](preview/shop_mannequin.png) | 1.12 × 2.00 × 1.12 | 19 | fixed | 2 | 121.5 81 249.5, 180° |
| [shop_mannequin_aqua](preview/shop_mannequin_aqua.png) | 1.12 × 2.00 × 1.12 | 19 | fixed | 2 | 129.5 81 249.5, 180° |
| [shop_mannequin_coral](preview/shop_mannequin_coral.png) | 1.12 × 2.00 × 1.12 | 19 | fixed | 2 | 125.5 81 249.5, 180° |
| [shop_neon](preview/shop_neon.png) | 21.25 × 3.38 × 0.38 | 4 | fixed | 1 | 137.5 87 245.8, 180° |
| [shop_photo](preview/shop_photo.png) | 6.00 × 3.75 × 0.25 | 1 | fixed | 1 | 123.5 80 289.8, 180° |
| [shop_poster](preview/shop_poster.png) | 4.38 × 4.38 × 0.25 | 1 | fixed | 1 | 128.5 81 239.7, 180° |
| [shop_poster_blue](preview/shop_poster_blue.png) | 4.38 × 4.38 × 0.25 | 1 | fixed | 1 | 146.5 81 239.7, 180° |
| [shop_rack_hats](preview/shop_rack_hats.png) | 1.50 × 2.56 × 1.00 | 23 | fixed | 3 | 127.5 80 264.5, 180° |
| [shop_rack_rail](preview/shop_rack_rail.png) | 3.25 × 2.06 × 0.88 | 39 | fixed | 5 | 146.5 80 258.5, 180° |
| [shop_rack_shelves](preview/shop_rack_shelves.png) | 3.12 × 2.62 × 0.88 | 46 | fixed | 3 | 155.5 80 256.5, 90° |
| [shop_rack_shoes](preview/shop_rack_shoes.png) | 3.12 × 2.62 × 0.88 | 58 | fixed | 3 | 120.5 80 256.5, -90° |
| [shop_reception](preview/shop_reception.png) | 4.75 × 1.88 × 1.12 | 25 | fixed | 1 | 128.5 80 257, 180° |
| [shop_rewards](preview/shop_rewards.png) | 9.25 × 1.50 × 0.38 | 4 | fixed | 1 | 137.5 86 284.8, 180° |
| [shop_slide](preview/shop_slide.png) | 4.00 × 1.00 × 0.38 | 4 | fixed | 1 | 152 90 276.5, 0° |
| [shop_up](preview/shop_up.png) | 3.00 × 1.00 × 0.38 | 4 | fixed | 1 | 122 84 263.5, 180° |
| [shop_wheel](preview/shop_wheel.png) | 5.50 × 5.69 × 1.19 | 15 | disc by plugin | 1 | 137.5 80 288.5, 180° |


The six window figures stay still. The plugin dresses invisible equipment stands on those same anchors, changing the display each day. The wheel has independent `frame`, `disc` and `pointer` bones. The five shirts ride a ten-second closed loop on `shop_conveyor`.
