# Resort food counters and partner fences

![North-up site plan with orange counters and cyan fences](img/resort-map.png)

The plan shows the generated site with the old stalls removed. The eight-counter [Food Corner](FOOD-COURT.md) remains a separate overlay. Beraria stays under its own management. The reserved rectangle X −288 through −224, Z −200 through −112 is excluded.

## Install

1. Deploy NibiruEvents and the base pack. Install the nine `food_*` models from [grounds](../models/grounds/) and all seven printed panels shown below from [backstage](../models/backstage/) in BetterModel. The two additions are `bs_bank` and `bs_energy`. Rebuild and distribute the merged pack. The frame geometry and PNG prints are inputs to `python models/backstage/make.py` with bbkit and Pillow.
2. Install [fences.yml](../plugins/nibiru-events/plugin/src/main/resources/fences.yml) and merge the six `fence_*` anchors from [zones.yml](../plugins/nibiru-events/plugin/src/main/resources/zones.yml). Check the existing football, basketball, padel_south and food_row anchors, all eight food IDs and all seven demo brands. Keep the existing life, food and brand files if current. Run `/ne reload`.
3. Use `nibiru.events.admin` in the generated site world (`venues.world`, default `world`). With the areas empty, run `/ne market build`, wait for `/ne market status` to report active, then run `/ne fences build` and check `/ne fences status`. Keep the backups and wait for each edit to finish before reloads or pastes.

## Market

The labels 1–48 correspond to 77 generated structures across the three runs. The overlay matches the individual deck, kitchen, counter, roof and awning blocks, repaves the decks and saves matching text displays separately. Other materials such as later parasols stay in place. Protected block entities stop edits. Only empty generator fixtures at their expected cells qualify for removal. Check any reported obstruction before retrying.

Counter centres use the following block X and Z at Y 80. The models sit half a block into each coordinate.

| Area | Counter positions | Facing |
| --- | --- | --- |
| North | Coffee (−138, −187), pizza (−75, −187), langos (−12, −187), gelato (58, −187) | South |
| Crescent | Burger (−46, −80), kurtos (4, −111), smoothie (44, −98), coffee (25, −95) | West, north, north, south |
| East | Lemonade (133, −90), pizza (133, −55), gelato (133, −20) | West |
| Hype Play approaches | Burger (111, 46), lemonade (152, 124) | East, west |
| Central approach | Langos (161, −143) | East |

Shaded tables stand at (111, 53) and (152, 132). Each open stall has an awning, bulbs, a lit board and a vendor. Click the vendor, board or counter, then the centre item. Prices from `food.yml` are fictional. Orders share the Food Corner receipt, daily allowance, cooldown and tasting rewards. Follow the Food Corner model rebuild instructions after changing printed prices.

## Partner panels

![Seven double-sided mesh prints](img/resort-panels.png)

The 39 panels flank the entrance, screen the north service building, follow the outer sports and Hype Play walls, mark two zipline landings and run along the south and southeast edges. The bars provide collision. The printed covers and market props appear within 56 blocks.

Restore before editing. Append a row under `panels` using this format (the example is already installed).

```yaml
  - {anchor: fence_entry, offset: [8, 0, -13], yaw: 0, brand: demo-energy}
```

Add the integer world X, Y, Z offsets (each −512 to 512) to the anchor's floored block coordinates. Anchor yaw has no effect. This example starts at (−310, 80, −259). Yaw 0 or 180 extends eight blocks toward +X. Yaw 90 or −90 extends toward +Z. Leave three blocks of height above solid ground. Use 1–256 non-overlapping rows and the exact printed brand IDs in the shipped file. Only air, short grass, ferns and leaf litter can be replaced. Check all eight cells for routes, doorways, game boundaries and model-only stands before building.

## Verify and recover

Walk both Hype Play doors, sports gates, brand stands, landing exits and the central stage approach. Check the lit boards at night, orders from both overlays, inventory full, cooldown, departure and return with a second distant player. Run `/ne life check` (zero problems) and `/ne brands check` (all OK). Reload and repeat.

Use `/ne fences restore` or `/ne market restore` before moving a layout or regenerating the site. Keep `data/venues/{market,fences}.gz`, their `.live` completion markers and `data/venues/market-signs/` together. An interrupted edit with a backup requires restore. Restore writes the original positions even after configuration changes and can undo later edits there. Verify the old signs and stalls, original ground cover and unchanged adjacent overlays on a copy of the world.
