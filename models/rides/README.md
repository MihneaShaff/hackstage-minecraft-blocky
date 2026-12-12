# Lunapark model placements

Run `python3 models/rides/make.py` with NumPy and Pillow. Use `--fast` to skip PNG renders.
All pieces use one bone named like the model. The table links to scale previews. Sizes are rotated-cube bounds at rest, rounded to 0.001 blocks.
A is the ride anchor from [the installation table](../../docs/RIDES.md). Coordinates are east, up, south. Default BetterModel yaw 180 preserves these axes. An authored north-facing vehicle takes its actual Bukkit yaw. Rotations below are right-handed in world space, applied about the model origin. Keep passenger displays invisible and synchronize their interpolation with the visuals.

## Wheel · 22 visual bodies + up to 40 occupied mounts

H = A + (0, 22.5, 0). Rotate only the rim. Use the same fractional steps (including base) as FerrisWheel. For gondola i, a = 1.5π + 2π(i − steps)/20. The hanger is H + 19(cos a, sin a, 0). Keep the cabin level, never inherit rim roll. The two hips face yaw −90. The unsuffixed cabin is pink. Alternate it with gold, ice and violet. Bottom hips are at world Y 82.1. Do not run NibiruProps' old wheel model, seats or swap concurrently. Reuse its saved originals or unswap before changing owner.

## Reversible replacements

From the repository root, `tools/rt sh 'bash models/rides/sample.sh'` runs individual Fun methods in isolation and exports their final non-air cells above the paving. Each swaps file follows NibiruProps Swap format. Only clear matching materials after persisting and reading back actual live states, including connections. Restore those saved states on removal. Keep originals per world. These are absolute positions for the default layout only. Never clear a bounding box. Keep the existing blocks if the pack is unavailable.

## Coaster · 5 fixed + 4 train bodies + 8 mounts

Place all four track_arc models at A with yaw 180. They include 17 support columns, ties, a continuous illuminated circuit and gold chain up the lift. The station is separate. The default 135.314 m route uses the Java CoasterTrack table exported to track.txt (distance, x, y, z, Bukkit yaw, pitch, lift flag). Adjacent half-block chords share both end points on each rail, including the wrap. Gauge is 1 block. No per-tick track work.

For a custom layout, resample after changing TrackPoints or place track_segment between equal arc-length samples. Align −Z to the chord, stretch Z by chord length plus a little overlap (at least half the yaw change in radians on bends). Strong bends benefit from the baked method, which independently joins each rail. Stretch the optional support in Y by (rail height above ground − 7/16)/(4 − 7/16). Omit modular pieces when using the arcs.

P = A + track.point(track.distanceAt(t) − 2i). Use the front car only at i = 0. For exact upright seats on slopes use a display matrix with columns (−cos yaw, 0, −sin yaw), world up, and the negative unit track tangent, angles converted to radians. This shears the car on grades, keeping its wheels at local Y 0 on the tangent and hips exactly 0.55 vertically above P. If restricted to rigid rotation, rotate about the seat midpoint (translate by 0.55 up before rotation and −0.55 local Y after). This keeps riders aligned but wheel contact will be approximate on grades. The guards sit below eye level. Use the same two-tick interpolation as Seat.

## Carousel · 14 bodies + up to 12 mounts

Keep the ride floor at A (replace the block disc above paving). Rotate top and floor by −spinAngle around Y. Let a = 2πi/12 + π/12 + spinAngle. Place each mount model at A + (7 cos a, bob, 7 sin a), facing (−sin a, 0, cos a), Bukkit yaw degrees(a). Use the same non-negative bob as Carousel.seatAt, including its speed envelope. Local saddle top and idle pivot are both (0, 1.75, 0). The short rocking loop adds no passenger displacement. The pole slides behind the rider. Cycle through rose, sea crest, sun crown, winged unicorn and flamingo.

## Swing · 13 bodies + up to 12 mounts

Rotate the crown by −spinAngle about Y. For a = 2πi/12 + spinAngle, the pivot is A + (4 cos a, 13, 4 sin a). Start the chair vertical at that pivot. Roll locally around Z by −phi, then apply tangent yaw degrees(a) so local −X points out. Equivalently use Ry(π − a) Rz(−phi) on authored coordinates. phi = SwingRide.tilt(t), including atan2(2, 7) at rest. The cushion centre lands at radius 6, Y +6 at rest. Keep SwingRide's +0.05 world Y for hips. Its mount yaw currently stays 0, so set the initial rider heading along the tangent for the open side of the seat. No separate pole display.

## Drop tower · 2 bodies + up to 8 mounts

D = A + (0.5, 0, 0.5). The crown includes the full mast. Place the ring at D + (0, drop.at(t), 0). For i = 0…7, a = 2πi/8. Riders face radially outward. Ring seat tops rise from Y 80.6 to 116.6. Both models retain yaw 180.

## Bumpers · up to 8 bodies + 8 mounts

Place at A + (car.x, 0, car.z), yaw car.yaw. BumperCars.place is 0.5 above the model origin. Use the same model for NPCs without mounts. Base colour coral, then ice, gold, mint, pink. The pickup is built in, beneath the Y 85 grid. The bumper list removes only the generator's overlapping parked cars and end rods. Save their floor cells as BumperPhysics.blocked if retaining those obstacles and show parked cars there, or rebuild the arena scan after clearing to use an open arena. Never leave invisible collision cells.

## Rink · 1 body, no mounts

Use RollerRink.disco's top location and yaw for the mirror planet. Keep the six particle beams, paving, barrier and lamps. No blocks to clear.

<!-- catalogue -->
| ID and preview | Origin | Axis / animation | Seat offsets (blocks) | X × Y × Z (blocks) | Cubes |
|---|---|---|---|---|---:|
| [rides_wheel_base](preview/rides_wheel_base.png) | A | fixed | — | 26.500 × 25.571 × 14.375 | 57 |
| [rides_wheel_rim](preview/rides_wheel_rim.png) | H | Z, −18° × steps | — | 38.556 × 38.556 × 4.156 | 432 |
| [rides_wheel_gondola](preview/rides_wheel_gondola.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_gondola_gold](preview/rides_wheel_gondola_gold.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_gondola_ice](preview/rides_wheel_gondola_ice.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_gondola_violet](preview/rides_wheel_gondola_violet.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_coaster_car_front](preview/rides_coaster_car_front.png) | P | track frame | (±0.28, 0.55, 0) | 1.750 × 1.375 × 1.656 | 33 |
| [rides_coaster_car](preview/rides_coaster_car.png) | P | track frame | (±0.28, 0.55, 0) | 1.750 × 1.375 × 1.406 | 27 |
| [rides_track_segment](preview/rides_track_segment.png) | rail midpoint | −Z along chord | — | 1.562 × 0.656 × 1.000 | 5 |
| [rides_track_support](preview/rides_track_support.png) | foot at Y 80 | fixed, nominal rail +4 | — | 1.125 × 3.594 × 1.125 | 6 |
| [rides_track_arc_0](preview/rides_track_arc_0.png) | A | fixed, yaw 180 | — | 24.140 × 19.328 × 12.243 | 414 |
| [rides_track_arc_1](preview/rides_track_arc_1.png) | A | fixed, yaw 180 | — | 27.786 × 16.157 × 8.385 | 296 |
| [rides_track_arc_2](preview/rides_track_arc_2.png) | A | fixed, yaw 180 | — | 23.714 × 10.001 × 16.009 | 296 |
| [rides_track_arc_3](preview/rides_track_arc_3.png) | A | fixed, yaw 180 | — | 29.982 × 5.879 × 11.868 | 296 |
| [rides_coaster_station](preview/rides_coaster_station.png) | A + (26,0,0) | fixed | — | 3.844 × 6.000 × 9.375 | 33 |
| [rides_carousel_top](preview/rides_carousel_top.png) | A | −Y spin | — | 18.189 × 7.688 × 18.189 | 132 |
| [rides_carousel_floor](preview/rides_carousel_floor.png) | A | −Y spin | — | 17.562 × 7.953 × 17.562 | 82 |
| [rides_carousel_horse](preview/rides_carousel_horse.png) | foot + bob | tangent yaw, idle X 1.2 s | (0, 1.75, 0) | 1.000 × 7.750 × 2.617 | 34 |
| [rides_carousel_horse_wave](preview/rides_carousel_horse_wave.png) | foot + bob | tangent yaw, idle X 1.2 s | (0, 1.75, 0) | 1.000 × 7.750 × 2.617 | 37 |
| [rides_carousel_horse_sun](preview/rides_carousel_horse_sun.png) | foot + bob | tangent yaw, idle X 1.2 s | (0, 1.75, 0) | 1.000 × 7.750 × 2.617 | 36 |
| [rides_carousel_horse_star](preview/rides_carousel_horse_star.png) | foot + bob | tangent yaw, idle X 1.2 s | (0, 1.75, 0) | 1.000 × 7.750 × 2.617 | 37 |
| [rides_carousel_flamingo](preview/rides_carousel_flamingo.png) | foot + bob | tangent yaw, idle X 1.2 s | (0, 1.75, 0) | 1.000 × 7.750 × 2.252 | 24 |
| [rides_swing_top](preview/rides_swing_top.png) | A | −Y spin | — | 9.400 × 17.395 × 9.391 | 108 |
| [rides_swing_chair](preview/rides_swing_chair.png) | pivotAt | local −Z roll, tangent yaw | (0, −√53, 0) + 0.05 world Y | 1.125 × 7.624 × 1.000 | 14 |
| [rides_drop_tower_gondola](preview/rides_drop_tower_gondola.png) | D + lift | +Y, no yaw change | 8 × (4.3 cos a, 0.6, 4.3 sin a) | 9.600 × 1.938 × 9.600 | 104 |
| [rides_drop_tower_crown](preview/rides_drop_tower_crown.png) | D | fixed | — | 5.000 × 43.469 × 5.000 | 71 |
| [rides_bumper_car](preview/rides_bumper_car.png) | car floor | driver yaw | (0, 0.5, 0) | 1.438 × 4.969 × 1.438 | 37 |
| [rides_bumper_car_ice](preview/rides_bumper_car_ice.png) | car floor | driver yaw | (0, 0.5, 0) | 1.438 × 4.969 × 1.438 | 37 |
| [rides_bumper_car_gold](preview/rides_bumper_car_gold.png) | car floor | driver yaw | (0, 0.5, 0) | 1.438 × 4.969 × 1.438 | 37 |
| [rides_bumper_car_mint](preview/rides_bumper_car_mint.png) | car floor | driver yaw | (0, 0.5, 0) | 1.438 × 4.969 × 1.438 | 37 |
| [rides_bumper_car_pink](preview/rides_bumper_car_pink.png) | car floor | driver yaw | (0, 0.5, 0) | 1.438 × 4.969 × 1.438 | 37 |
| [rides_rink_disco](preview/rides_rink_disco.png) | A + (0,10,0) | Y, yaw 45°/s | — | 3.655 × 2.056 × 3.255 | 39 |
