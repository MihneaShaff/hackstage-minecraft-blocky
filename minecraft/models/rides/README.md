# Lunapark model placements

Run `python3 models/rides/make.py` with NumPy and Pillow. Use `--fast` to skip PNG renders.
Each piece has a root bone named like the model. Only the wheel panel and cabinet have child bones. The table links to scale previews. Sizes are rotated-cube bounds at rest, rounded to 0.001 blocks.
A is the ride anchor from [the installation table](../../docs/RIDES.md). Coordinates are east, up, south. Default BetterModel yaw 180 preserves these axes. An authored north-facing vehicle takes its actual Bukkit yaw. Rotations below are right-handed in world space, applied about the model origin. Keep passenger displays invisible and synchronize their interpolation with the visuals.

## Wheel · 22 visual bodies + up to 40 occupied mounts

H = A + (0, 22.5, 0). Rotate only the rim. Use the same fractional steps (including base) as FerrisWheel. For gondola i, a = 1.5π + 2π(i − steps)/20. The hanger is H + 19(cos a, sin a, 0). Keep the cabin level, never inherit rim roll. The two hips face yaw −90. The unsuffixed cabin is pink. Alternate it with gold, ice and violet. Bottom hips are at world Y 82.1. Do not run NibiruProps' old wheel model, seats or swap concurrently. Reuse its saved originals or unswap before changing owner.

### Wheel station · 3 additional trackers, 11 bones and one text display

All three stand on Y 0 and face north (−Z) at yaw 180. Suggested positions in blocks relative to A are **panel (−6, 0, −6.5)**, **cabinet (−8, 0, −6.5)** and **counter (+6.5, 0, −6.5)**. These sit north of the platform rails at Z −4.875 and outside the arch span (X ±4.75). Keep the central queue at Z −6, boarding at (0, 0, −2) and the exit at (+3, 0, −2) clear. Allow a block in front of the cabinet for its open door.

- **rides_wheel_panel** has a 1.53-block-wide sloping desk, indicators at +1.266 and a striped shade reaching +2.188. The `lever` pivots at (7, 17, −3) in sixteenths. Its authored tilt is −30° at stop and +30° at run. Apply **local X offsets 0° / +60°** or play the matching `stop` / `run` clip (0.3 s, hold last pose, replace the previous clip). Drive `needle` around local Z from 0° at zero speed through +90° at half speed to +180° at full speed.
- **Lamp state** uses `lamp_green`, `lamp_amber` and `lamp_red` from left to right as seen from the north. Each child is just the lit lens. Show it for on, hide it to expose the dark lens on the root. All three are visible in the file for inspection. Set visibility at spawn and on state changes.
- **rides_wheel_cabinet** has a fixed door open 37.5°. Loop `idle` (6 s) to vibrate `cabinet_coil`, blink `cabinet_lamp` twice and flash `cabinet_spark` once. The preview shows the spark.
- **rides_wheel_counter** is static, with 23 lit bulbs. The unobstructed screen is **2 × 1.125 blocks**, centred at **(0, 2.5, −0.1875)**, normal **(0, 0, −1)**. In model units it spans X −16…16, Y 31…49 at Z −3. Centre the countdown glyphs at (0, 2.5, −0.203125) in blocks, 1/64 block in front of the glass. Use a fixed north-facing text display with a transparent background.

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

## Gates · two extra bodies per ride, plus one shared booth

Gate origins are relative to A, oriented north unless indicated. The sign starts at +3.25, above the 2.35 high interaction label. Keep the existing interaction and exit positions. Place one queue_rails at the same yaw, 2 blocks forward of each gate, with the path down local Z. Place the shared ticket_booth at (−178.5, 80, −225.5), yaw 180. These are decorative, without collisions or new purchase requirements.

| Gate | X | Y | Z | Yaw |
|---|---:|---:|---:|---:|
| wheel | 0 | 0 | −4 | 180 |
| coaster | 31.5 | 0 | 2 | −90 |
| carousel | 0 | 0 | −9.5 | 180 |
| swing | 0 | 0 | −8 | 180 |
| drop | 0.5 | 0 | −5.5 | 180 |
| bumper | 0 | 0 | −7 | 180 |
| rink | 0 | 0 | −18 | 180 |

Budget counts visible model bones, excluding existing UI labels and interaction entities. Use audience culling for the complete assembly and close trackers on unload. Keep clock-driven bodies independent of idle animations.

<!-- catalogue -->
| ID and preview | Origin | Axis / animation | Seat offsets (blocks) | X × Y × Z (blocks) | Cubes |
|---|---|---|---|---|---:|
| [rides_wheel_base](preview/rides_wheel_base.png) | A | fixed | — | 26.500 × 25.571 × 14.375 | 57 |
| [rides_wheel_rim](preview/rides_wheel_rim.png) | H | Z, −18° × steps | — | 38.556 × 38.556 × 4.156 | 432 |
| [rides_wheel_gondola](preview/rides_wheel_gondola.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_gondola_gold](preview/rides_wheel_gondola_gold.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_gondola_ice](preview/rides_wheel_gondola_ice.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_gondola_violet](preview/rides_wheel_gondola_violet.png) | hanger | upright, yaw 180 | (0, −1.4, ±0.3) east | 2.500 × 2.817 × 2.438 | 23 |
| [rides_wheel_panel](preview/rides_wheel_panel.png) | desk foot | run / stop, 0.3 s | — | 1.625 × 2.188 × 1.243 | 36 |
| [rides_wheel_cabinet](preview/rides_wheel_cabinet.png) | cabinet foot | idle, 6 s | — | 1.094 × 2.000 × 1.301 | 39 |
| [rides_wheel_counter](preview/rides_wheel_counter.png) | post foot | fixed | — | 2.500 × 3.489 × 0.750 | 36 |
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
| [rides_arch_wheel](preview/rides_arch_wheel.png) | gate wheel | fixed | — | 9.500 × 5.468 × 0.812 | 25 |
| [rides_arch_coaster](preview/rides_arch_coaster.png) | gate coaster | fixed | — | 8.000 × 5.468 × 0.812 | 25 |
| [rides_arch_carousel](preview/rides_arch_carousel.png) | gate carousel | fixed | — | 5.812 × 5.468 × 0.812 | 25 |
| [rides_arch_swing](preview/rides_arch_swing.png) | gate swing | fixed | — | 6.250 × 5.468 × 0.812 | 25 |
| [rides_arch_drop](preview/rides_arch_drop.png) | gate drop | fixed | — | 9.250 × 5.468 × 0.812 | 25 |
| [rides_arch_bumper](preview/rides_arch_bumper.png) | gate bumper | fixed | — | 5.812 × 5.468 × 0.812 | 25 |
| [rides_arch_rink](preview/rides_arch_rink.png) | gate rink | fixed | — | 6.750 × 5.468 × 0.812 | 25 |
| [rides_ticket_booth](preview/rides_ticket_booth.png) | booth foot | fixed | — | 3.750 × 4.000 × 2.625 | 16 |
| [rides_queue_rails](preview/rides_queue_rails.png) | lane centre | fixed | — | 2.750 × 1.156 × 3.375 | 22 |
