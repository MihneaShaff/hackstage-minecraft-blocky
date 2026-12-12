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
