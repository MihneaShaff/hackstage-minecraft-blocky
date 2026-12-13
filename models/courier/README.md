# eMagie courier kit

Run `python3 models/courier/make.py` from the root with Pillow, NumPy and PyYAML. Copy the six bbmodels to BetterModel and rebuild the merged pack. [Previews](preview/) show the bag from behind and the counter from the front. Each model has one static bone, anchors at bottom centre, and faces local -Z. The delivery plugin owns movement, collision and placement.

| ID | Width, height, depth in sixteenths | Cubes | Placement |
|---|---|---|---|
| courier_backpack | 20,19,12 plus tabs | 18 | Same yaw as wearer. At scale 1, use feet +0.55 Y and 0.60 blocks behind the torso. Star parcel faces out on +Z. |
| courier_parcel_small | 12,9,8 | 6 | Light envelope box |
| courier_parcel_medium | 18,13,12 | 6 | Standard taped box |
| courier_parcel_fragile | 16,16,12 | 6 | Red glass stamp on both ends |
| courier_dispatcher_desk | 44,30,16 | 14 | Allow 3 x 1 blocks. Keep the queue on the printed side. |
| courier_parcel_shelf | 46,50,15 | 44 | Allow 3 x 1 blocks and four blocks of height. The empty slot faces the customer. |

`courier_backpack_worn` is the same backpack with its origin at the wearer's feet (9 up, 9 behind). BetterModel hangs it on the player and it turns with the body. Run `python3 models/courier/worn.py` after every change to the backpack.

`python3 models/courier/cards.py` draws the menu pictures of the tours, `courier_*.png` in `plugins/nibiru-ui/art/cards`. The game: [COURIER.md](../../docs/COURIER.md).
