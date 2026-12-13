# eMagie courier gear

`python models/courier/make.py` (needs Pillow and NumPy) writes the BetterModel files and previews, and stops on any rule break of [TEXTURE-STYLE.md](../../docs/TEXTURE-STYLE.md). `python models/courier/cards.py` writes the four menu pictures `courier_*.png` into `plugins/nibiru-ui/art/cards`. The game that uses them: [COURIER.md](../../docs/COURIER.md).

| Model id | Size in blocks | Cubes | Animation | Where |
|---|---|---:|---|---|
| `courier_backpack` | 1 x 1 x 1.1 | 12 | none | On a courier's back |
| `courier_parcel_small` | 0.5 x 0.4 x 0.5 | 1 | none | In front of who gets it, for 3 seconds |
| `courier_parcel_medium` | 0.9 x 0.6 x 0.75 | 1 | none | Same |
| `courier_parcel_fragile` | 0.75 cube | 1 | `idle`: a nervous wobble | Same |

**For a nicer backpack:** keep the id and the origin. The origin is the floor between the wearer's feet, the wearer looks north (-Z), the shoulders are at y 24 and the back at z +2. The box starts at z +3 so it also clears a jacket. Minecraft bends the upper body when sneaking, the model doesn't: leave some room under the box.

![Backpack](preview/courier_backpack.png)
![Straps](preview/courier_backpack_front.png)
