# Lunapark model placements

Run `python3 models/rides/make.py` with NumPy and Pillow. Use `--fast` to skip PNG renders.
All pieces use one bone named like the model. The table links to scale previews. Sizes are rotated-cube bounds at rest, rounded to 0.001 blocks.
A is the ride anchor from [the installation table](../../docs/RIDES.md). Coordinates are east, up, south. Default BetterModel yaw 180 preserves these axes. An authored north-facing vehicle takes its actual Bukkit yaw. Rotations below are right-handed in world space, applied about the model origin. Keep passenger displays invisible and synchronize their interpolation with the visuals.

## Wheel · 22 visual bodies + up to 40 occupied mounts

H = A + (0, 22.5, 0). Rotate only the rim. Use the same fractional steps (including base) as FerrisWheel. For gondola i, a = 1.5π + 2π(i − steps)/20. The hanger is H + 19(cos a, sin a, 0). Keep the cabin level, never inherit rim roll. The two hips face yaw −90. The unsuffixed cabin is pink. Alternate it with gold, ice and violet. Bottom hips are at world Y 82.1. Do not run NibiruProps' old wheel model, seats or swap concurrently. Reuse its saved originals or unswap before changing owner.

## Reversible replacements

From the repository root, `tools/rt sh 'bash models/rides/sample.sh'` runs individual Fun methods in isolation and exports their final non-air cells above the paving. Each swaps file follows NibiruProps Swap format. Only clear matching materials after persisting and reading back actual live states, including connections. Restore those saved states on removal. Keep originals per world. These are absolute positions for the default layout only. Never clear a bounding box. Keep the existing blocks if the pack is unavailable.

<!-- catalogue -->
| ID and preview | Origin | Axis / animation | Seat offsets (blocks) | X × Y × Z (blocks) | Cubes |
|---|---|---|---|---|---:|
| [rides_wheel_base](preview/rides_wheel_base.png) | A | fixed | — | 26.500 × 25.571 × 14.375 | 57 |
| [rides_wheel_rim](preview/rides_wheel_rim.png) | H | Z, −18° × steps | — | 38.556 × 38.556 × 4.156 | 432 |
| [rides_wheel_gondola](preview/rides_wheel_gondola.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_gondola_gold](preview/rides_wheel_gondola_gold.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_gondola_ice](preview/rides_wheel_gondola_ice.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_gondola_violet](preview/rides_wheel_gondola_violet.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
