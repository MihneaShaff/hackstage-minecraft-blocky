# Food Corner

![The eight counters and garden furniture](img/food/lineup.png)

The new row faces north across the promenade from the original stalls. Its first counter is `food_row` at **-123.5, 80, -166.5** in world. Each next counter is five blocks east. Four picnic sets with festoon lights and bins sit six blocks north of the row.

| Counter | X | Display price |
|---|---:|---:|
| Burger | -123.5 | 28 lei |
| Pizza | -118.5 | 18 lei |
| Langos | -113.5 | 16 lei |
| Kurtos (chimney cake) | -108.5 | 22 lei |
| Ice cream | -103.5 | 12 lei |
| Lemonade | -98.5 | 14 lei |
| Smoothie | -93.5 | 19 lei |
| Coffee | -88.5 | 10 lei |

Right-click the counter or vendor and left-click the centre item. The price is fictional. The receipt always shows zero paid. All items are edible at full hunger and all drinks are alcohol-free. Coffee gives 15 seconds of Speed I. A full inventory prevents delivery. Each player can take one serving every 30 seconds, up to 12 per day across all stalls. Each first taste of the day earns up to two [points](POINTS.md) per stall.

## Installation and changes

1. Install the nine `food_*.bbmodel` files from [grounds](../models/grounds/) in BetterModel. Regenerate its pack and distribute it with the base pack from `packZip`. The latter contains eight item definitions, models and sprites under `assets/nibiru/`.
2. Merge `food_row` into `zones.yml` and check `food.yml`. Each quoted entry follows `burger | Burger | 28 lei`. Keep the eight IDs unique and prices between 1 and 999 whole lei. After menu edits update the repository copy and run `python models/grounds/make.py` with Pillow and NumPy to refresh printed boards and previews. Redistribute the changed models.
3. Run `/ne reload` then `/ne food build` with `nibiru.events.admin`. Check `/ne food status`. Test both click targets, the receipt, inventory space, custom textures and cooldown. Check the signs and lighting after dark.
4. Keep `data/food/original.bin` for the pavement backup and `data/food/limits.yml` for allowances. Run `/ne food restore` before moving the row. This closes open menus, removes props and restores the original paving.
