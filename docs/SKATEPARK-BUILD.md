# NEBUNIRU skatepark

## Riding contract

[Layout](../layouts/skate.json) and [surface](../layouts/skate-surface.bin) use absolute world metres. North is −Z. The grid covers every cell in X 95..185 and Z 124..228, including the reserved north-east corner. The first sample is centred at (95.125, 124.125). A row contains 364 samples, with 420 rows. There is no header or padding. For world position (x,z), take i = floor(4 × (x − 95)), j = floor(4 × (z − 124)). Reject indices outside the grid. At byte offset 3 × (364 × j + i), read a **little-endian signed short divided by 64** for absolute wheel contact Y and one unsigned byte for material.

| Byte | Meaning |
| --- | --- |
| 0 | floor, including flat decks, stair treads and manual pads |
| 1 | inclined or curved ramp |
| 2 | coping or pad edge |
| 3 | wall or pedestrian area, reject entry |
| 4 | outside, height unused |

Interpolate neighbouring centres on continuous slopes. Check height differences at vertical returns, drops and stairs before blending. Treat the independent named rail polylines as grind targets, with [x,y,z] points at the top centre and full width in metres. Elevated tubes leave a separate ground height underneath. Each path is an ordered loop of control points, with the first pose in points. Resample height along its segments. Points use [x,y,z,Bukkit yaw]. Boxes use [minX,minY,minZ,maxX,maxY,maxZ] with exclusive upper horizontal bounds. Static models belong to the park. The riding plugin should only create riders and equipment.

## Reproduce the survey

Install Pillow and NumPy. Run from the repository root. Java runs on the test host.

```sh
python3 models/skate/make.py --build
tools/rt sh 'cd plugins/nibiru-core && sh gradlew :plugin:classes && java -cp plugin/build/classes/java/main:plugin/build/resources/main ro.nibiru.core.gen.resort.skate.SkatePark /rig/skate.txt'
tools/rt get skate.txt /tmp/skate-blocks.txt
python3 models/skate/surface.py /tmp/skate-blocks.txt --export
python3 models/skate/surface.py /tmp/skate-blocks.txt
```

The Python builder writes the profile table consumed by the Java generator. Each row gives the model suffix, axis, first station, transverse start, width, base Y and successive rises at one-metre intervals. The survey independently intersects vertical rays with the saved model faces over the Java block dump, including slab and stair heights, then checks the decoded binary at all 152,880 cell centres. Narrow rails are also sampled along their centrelines every 1/16 m. Red marks errors over 1/8 m. This checks geometry at the samples, not interpolation across a discontinuity.

![Block and model surface beside the decoded binary](img/skate/survey.png)

## Graphics and equipment

The [model catalogue](../models/skate/README.md) lists dimensions, anchors, animation names and costs. Run `python3 models/skate/preview.py` after the survey to check the saved kit and regenerate [player-scale renders](../models/skate/preview). Running the survey alone leaves art and inventory files untouched.

![The eight deck card illustrations](img/skate/decks.png)

In reading order the deck IDs are `skate_board` (Orbit), then the same prefix with `_tide`, `_bolt`, `_kiss`, `_check`, `_bloom`, `_viper` and `_nova`. Each has a stationary deck and two animated axle groups called `front` and `rear`. Loop `roll` while moving. Wheels contact the model origin plane. The grip is 0.25 m above it. The cards use the same IDs in [NibiruUI](../plugins/nibiru-ui/art/cards). Each item uses `minecraft:item_model="nibiru:skate/<id>"` including `skate_helmet`, `skate_pads` and `skate_trophy`. For the wearable appearance set the equippable component's slot and asset_id to `head` and `nibiru:skate_helmet` or `legs` and `nibiru:skate_pads`.

VAL and ZBOR mark the waves and the pool, ROTI identifies the board counter and SUS marks the start tower. The five double-chevron inlays correspond to `skate.trick.1` through `skate.trick.5`.

## Installing and pasting

1. Build NibiruCore with `sh gradlew :plugin:build` under `plugins/nibiru-core`. Its jar embeds the layout and transition table. Give the riding plugin the matching JSON and binary pair.
2. Install the jar with FAWE or WorldEdit and BetterModel. Copy all 64 `models/skate/*.bbmodel` into `plugins/BetterModel/models/` and merge the skate files from `resourcepack/assets/nibiru/` into the corresponding folder under `plugins/NibiruCore/resourcepack/base/`. Restart, wait for BetterModel to finish and run `/nebuniru pack build`. Update the served pack and SHA-1, reload and reconnect.
3. Check `build-world`. Run `/nebuniru gen skate paste` once. The command checks for the 54 distinct static models before writing blocks. It saves a timestamped `skate-before-*.schem` and edits only explicit positions, including air for the pool and green belt. It persists `plugins/NibiruCore/skate.world` to restore displays automatically. A repeated paste replaces the trackers.
4. To roll back, run `/nebuniru gen skate hide` and restore the original backup with `//schem load <backup>` and `//paste -o` in the same world. The backup covers the bounding rectangle, so check for intervening edits. The bare command `/nebuniru gen skate` only saves a schematic. Direct schematic paste cannot distinguish untouched land from explicit air.

The fixed footprint is X 99..181, Z 128..224, excluding X 145..181 at Z 128..155. The north-east dome, counter approach, promenade and outer paths stay clear. Players enter at Y 80. The western start deck is Y 93, the floor of the deep end is Y 76. The display radius is 100 m from each anchor, refreshed every ten ticks. The maximum static budget is 58 single-bone placements with 239 cubes in total. Add three display bones per moving board.

The survey treats the start gate as an overhead span, its uprights as walls and the pedestrian stand and board hut as non-rideable. It checks every spawn and trick point, traces the NPC loops at intervals of at most 1/16 m and checks the endpoints of every grind segment. Export runs the audit before replacing the two files. Running without `--export` also rejects stale files.

The host dump contains 73,446 explicit writes. The largest measured difference is 0.0125 m at the raised chevrons, below the 0.125 m tolerance. The grind lines agree to six decimal places.
