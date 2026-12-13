# Food Corner

![Lemonade queue and lit boards from the promenade](img/food/path.png)

The row faces north across the promenade from the original stalls. Its first counter is `food_row` at **-123.5, 80, -166.5** in world. Each next counter is five blocks east. Each open counter spans 4.5 blocks under a striped awning and a string of warm lights. The illuminated boards use the names, sprites and prices of the eight [menu entries](../plugins/nibiru-events/plugin/src/main/resources/food.yml). [See the complete lineup](img/food/lineup.png).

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

Right-click the counter, lit menu board or vendor and left-click the centre item. The price is fictional. The receipt always shows zero paid. All items are edible at full hunger and all drinks are alcohol-free. Coffee gives 15 seconds of Speed I. A full inventory prevents delivery. Each player can take one serving every 30 seconds, up to 12 per day across all stalls. Each first taste of the day earns up to two [points](POINTS.md) per stall.

## Queues and tables

![A departing customer, the line and a shaded picnic table](img/food/tables.png)

Three guests line up at each of Burger, Kurtos and Lemonade. Approach on the east side of the counter to skip the line. The guests wait for five to seven seconds at the first waypoint, leave with the stall item, then clear their hands at the last waypoint and return to the queue. Four picnic tables sit six blocks north of the stalls, each with a parasol, bin, planter and a standing guest who eats at the end of the table.

The top-level `food-row` section of [life.yml](../plugins/nibiru-events/plugin/src/main/resources/life.yml) is a temporary LifeService area. FoodCourt registers it when the displays appear and closes it on departure or restore. Keep it outside `areas`. The separate `foodcourt` scene to the east stays active independently. For a route with `pickup`, supply a vanilla item and optional model using the same syntax as `item`. The first path point is the counter and the last is the back of the line. Keep the exit lane at least one block away from the waiting guests. Paths without `pickup` keep their normal three-second pause at every waypoint.

The previews use the shipped models and simplified mannequins with pack skins. They illustrate a moment in the loop and omit floating text and the surrounding site.

## Installation and changes

1. Deploy the updated NibiruEvents jar. Install the nine `food_*.bbmodel` files from [grounds](../models/grounds/) in BetterModel. Regenerate its pack and distribute it with the base pack from `packZip`. The latter contains eight item definitions, models and sprites under `assets/nibiru/`.
2. Replace `life.yml` or merge its top-level `food-row` section. Existing installations can keep `zones.yml` and `food.yml`. For a new installation include `food_row` in `zones.yml` with yaw 180. Keep the menu order aligned with the queue positions. Each quoted entry follows `burger | Burger | 28 lei`. Keep the eight IDs unique and prices between 1 and 999 whole lei. After menu edits update the repository copy and run `python models/grounds/make.py --food` with Pillow and NumPy to refresh printed boards and previews. Redistribute the changed models.
3. Run `/ne reload` and check `/ne food status` with `nibiru.events.admin`. Only run `/ne food build` if unbuilt. The backed-up pavement footprint is unchanged. Test the cook of each stall (the only click target: no invisible boxes over the counter, the cook turns to the nearest guest), the receipt, inventory space, custom textures and cooldown. Check the signs and lighting after dark.
4. Keep `data/food/original.bin` for the pavement backup and `data/food/limits.yml` for allowances. Run `/ne food restore` before moving the row. This closes open menus, removes props and restores the original paving.
5. Stand near the row and run `/ne life check` (expect zero problems) and `/ne brands check` (expect all OK). Watch a full rotation at each busy stall. Verify customers leave with the correct item, guests eat at all four tables and the east side stays accessible. Leave the 56-block display radius and return to check cleanup and respawn.
