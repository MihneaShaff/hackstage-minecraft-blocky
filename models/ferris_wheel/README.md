# NEBUNIRU observation wheel

| Model | Approx. size X × Y × Z (blocks) | Cubes | Bones | Loops |
|---|---|---:|---:|---|
| ferris_wheel | 40.7 × 41.4 × 14.6 | 721 | 22 | idle 60 s, fast 20 s |

Place at the old Fun zone wheel centre at ground level, facing north (−Z). The hub is 22 blocks up. The static `fw_base` includes the axle and both mascot faces. The single rotating `fw_wheel` carries all 20 cabins as direct children. Both loops use eight linear 45° segments with equal and opposite cabin rotations.

Run `python make.py` with NumPy and Pillow to rebuild the model and previews. The cabin detail isolates its bone. The other views show the assembled ride. The four idle views use seconds in their filenames.

## Passenger coordinates

Values are in blocks from the anchor at time zero. Each row gives the middle of the bench surface. For two seats add ±0.5 to X. Riders face −Z. Apply the model's placement transform after computing these coordinates. Adjust the rider entity offset separately for the mount type.

For cabin index i and elapsed seconds t, use θ = 2π(i/20 + t/period). The seat is at (19 sin θ, 22 − 19 cos θ − 1.875, 0.625). With a live bone transform use local offset (0, −1.875, 0.625) from its hanging pivot. Keep the offset vertical throughout the turn.

| Bone | X | Y | Z |
|---|---:|---:|---:|
| fw_car_00 | 0.0000 | 1.1250 | 0.625 |
| fw_car_01 | 5.8713 | 2.0549 | 0.625 |
| fw_car_02 | 11.1679 | 4.7537 | 0.625 |
| fw_car_03 | 15.3713 | 8.9571 | 0.625 |
| fw_car_04 | 18.0701 | 14.2537 | 0.625 |
| fw_car_05 | 19.0000 | 20.1250 | 0.625 |
| fw_car_06 | 18.0701 | 25.9963 | 0.625 |
| fw_car_07 | 15.3713 | 31.2929 | 0.625 |
| fw_car_08 | 11.1679 | 35.4963 | 0.625 |
| fw_car_09 | 5.8713 | 38.1951 | 0.625 |
| fw_car_10 | 0.0000 | 39.1250 | 0.625 |
| fw_car_11 | -5.8713 | 38.1951 | 0.625 |
| fw_car_12 | -11.1679 | 35.4963 | 0.625 |
| fw_car_13 | -15.3713 | 31.2929 | 0.625 |
| fw_car_14 | -18.0701 | 25.9963 | 0.625 |
| fw_car_15 | -19.0000 | 20.1250 | 0.625 |
| fw_car_16 | -18.0701 | 14.2537 | 0.625 |
| fw_car_17 | -15.3713 | 8.9571 | 0.625 |
| fw_car_18 | -11.1679 | 4.7537 | 0.625 |
| fw_car_19 | -5.8713 | 2.0549 | 0.625 |
