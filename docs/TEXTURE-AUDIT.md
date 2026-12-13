# NEBUNIRU texture audit

Checked **374 models in 21 packs and 116 resource-pack PNGs** against
[the style rules](TEXTURE-STYLE.md). All 374 saved models pass bbkit lint.
The comparison starts at `427fb35`. The update changes 102 models and
two paper sprites. Five possible seams and two placeholder PNGs remain.

| Check | Before | After |
|---|---:|---:|
| Signs with old wording or diacritics | 3 | 0 |
| Faces off the 16-texels-per-block grid | 820 | 0 |
| Models failing bbkit lint | 10 | 0 |
| Dense checker swatches above 35% isolated pixels | 25 | 0 |
| Opaque pure white texels in solids | 1,701 | 0 |
| Possible conflicts between coplanar faces | 284 | 5 |
| Partly transparent pixels outside light, water and screen effects | 132 | 132 |
| Pure black solid texels, out-of-bounds UVs, sub-unit boxes, oversized sprites | 0 | 0 |
| Large unlit flat faces, over-32-colour swatches, smooth ramps detected | 0 | 0 |

## Remaining findings

| Asset | Kind | faces | uv | bounds | thin | size | alpha | black | white | flat | noise | palette | ramp | pairs |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| font/logos/demo_energy | font | 0 | 0 | 0 | 0 | 0 | 93 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| item/cosmetic/demo_cap | item | 0 | 0 | 0 | 0 | 0 | 39 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| rides/rides_swing_chair | model | 68 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 |
| shop/shop_rack_rail | model | 234 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 |
| rides/rides_coaster_car_front | model | 198 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 |
| 374 models + 116 PNGs | excl. effects | 58191 | 0 | 0 | 0 | 0 | 132 | 0 | 0 | 0 | 0 | 0 | 0 | 5 |

- **Placeholder art.** The bolt logo and cap have soft edges. Both come
  from `tools/generate-placeholder-textures.ps1`. No Python generator
  was available, so neither file was edited. All 374 models had Python
  sources, including the legacy equipment exported with a Java fallback.
- **Possible flicker.** The sleeve edges on `shop_rack_rail`, both sides
  of `rides_swing_chair` and the front trim on `rides_coaster_car_front`
  overlap by fractions of a texel after masking. Removing another pixel
  could expose a gap. Changing dimensions would affect the shipped geometry.
  These are review candidates. No client test or deployment was performed.
- **Effects.** The checker reports 29 images separately with `--all`.
  Nineteen light, gas, firework and water textures use transparency or
  bright cores for the show. Ten flash and cinematic overlays use screen
  colours and opacity for fades. Keep those functional properties. The
  style guide explicitly allows soft volumetric FX. Treating the other
  optical effects and full-screen overlays separately is an audit decision.

## Player-facing text

The entrance now says **BINE ATI VENIT** on both sides. The moving
NEBUNIRU letters, 192 × 24 welcome panel, flags and clearance remain.
The cabinet says **DA-I LA CAP!** and the chalkboard says **LANGOS**.
The cabinet planet is drawn at 19 × 14 pixels. The board keeps its
five-pixel chalk letters and four rows of icons.

## Backstage

Rebaked the seven cabin models (`bs_aura`, `bs_kito`, `bs_luma`, `bs_nori`,
`bs_rivo`, `bs_sola`, `bs_vela`), `bs_cases` and `bs_rider`. Keeping the
shipped 0.1-unit clearances while clipping UVs to the actual face fixes
40 spans. The bbkit metal palette removes 1,548 pure white texels.
`Model.save(..., repaint=True)` checks the existing cube transforms and
keeps the original UUIDs, bones and animation tracks on these legacy files.

## Equipment

The shared `stagefx` painter now uses pairs of tread marks on rubber and
short perforations on grilles. The old full-face checker was intentional
dither, but up to an entire panel could alternate every pixel. Rebuilt
`fx_blinder`, `fx_co2_jet`, `fx_firework_rack`, `fx_flame_unit`,
`fx_laser_head` and `fx_moving_head` together to keep the feet consistent.
Eight over-dithered fixture textures now pass bbkit.

Applied that shared painter to `stage_deck`, `stage_dj_booth`,
`stage_line_array` and `stage_sub_stack`. Nine large swatches fall below
the noise limit. The line array shares its grille with the subs. Its
original fractional lift was preserved using the repaint option.

`stage_backline`, `stage_call`, `stage_decks` and `stage_road` now sample
their exact inset dimensions. This removes the other 780 UV mismatches.
Use `models/stage2/wings.py` for these four. The legacy Java fallback
rounds the spans again. `stage_delay` also gets the lighter tread on its
ballast plate, clearing two noisy swatches.

`ride_trolley`, `venue_juice` and `venue_stack` use the same feet and
speaker grilles. Their six dense swatches were the last over the limit.

## Boulevard

The second lines on `burger_king_kong_sign`, `dunkin_donkey_sign`, `kmc_sign`
and `saorma_cosmica_sign` were half as tall as the main names. Both lines
now use 14-pixel capitals. Replaced six pure white icing pixels per copy
on the Donkey sign, `dunkin_donkey_menu` and `food_kiosk_dunkin_donkey`.
The generator read food data and sprites from the food plugin branch
(`5b9c7c3`) in a temporary directory. The source sprites are unchanged.

## Coplanar faces

On `ferris_wheel` each cabin side shared its last pixel row with the
floor. Made that row transparent on both side prints and kept the dark
trim immediately above. This cleared 40 conflicting face pairs across
20 cabins without moving the cars. The audit compares overlapping
opaque samples and skips matching colours and covered samples.

`stage_spire`, `stage_wing`, `stage_canopy` and `stage_lane` had 36 pairs,
including truss tops under the roof caps. The opt-in bbkit
`mask_seams()` cuts only whole texels behind a flush opaque face on the
same bone. The solid cap wins over mesh. Neither box moves.

The shop now paints the planet at native resolution on `shop_photo`,
`shop_poster` and `shop_poster_blue`. Removed 69 overlaps on
`shop_conveyor`, all three mannequins and all four racks. The ends of
two sleeves cross the rail posts partway through a texel. Cutting out
that whole pixel would leave a hole, so those two remain for review.

The rides pass cleared 85 of 88 competing pairs, including station
posts, car trim, saddle panels and track feet. It also masks a covered
join on the ticket booth. Three fractional contacts remain on the
swing chair sides and front coaster car.

The crossbar on `stage_truss_arch` now stops at each solid bracket (three pairs).

The webbing and spreader on `ride_trolley` now meet without six competing patches.

The speaker housings and gate feet on `nebuniru_entrance` now cover six shared patches cleanly.

The five older partner stands share a masked plinth seam. This removes eleven pairs including the parcel counter.

On the original food street, masked the awning brackets on eight counters and the garden table joins (21 pairs).

The base of `burger_king_kong_mascot` had two patches under the arms. The arm texture now owns both.

## Paper sprites

The stage confetti and eight streamer frames use a warm ivory rim in
place of 135 pure-white pixels. These are solid paper, so the checker
includes them even though they live in the effects directory. The
animation timing, silhouette, tint settings and 16 × 16 frame size stay.

## Inspection and reproduction

Run `python3 tools/texture_audit.py` with NumPy and Pillow. Use `--all`
to include clean rows and effects. Add `--sheets docs/img/texture-audit`
to regenerate the sheets. Model sheets show a 28.8-unit (1.8 m) figure.
Each cell fits the model and figure together. Texture sheets use inventory
grey and show the first frame of long strips.

Models [1](img/texture-audit/models-1.png) · [2](img/texture-audit/models-2.png) · [3](img/texture-audit/models-3.png) · [4](img/texture-audit/models-4.png) · [5](img/texture-audit/models-5.png)

Textures [1](img/texture-audit/textures-1.png) · [2](img/texture-audit/textures-2.png)

- **Density.** Checked 56,768 non-degenerate textured model faces and
  1,423 faces on 28 item atlases. Compared both axes with the same unit
  grid across packs, allowing 0.00001 unit for floating-point rounding.
  This catches uniform density changes between neighbours as well as
  stretches within one model. Only flat items use the 16 × 16 sprite rule.
  The other files are 24 sprites, 33 skins and equipment layers, two font
  graphics and the 29 effects above.
- **Pixels.** Counted each used UV rectangle once per frame, excluding
  padding. Nine embedded strips have eight frames each. Noise follows
  bbkit on solid rectangles at least 8 × 8. Flat means a single opaque
  colour at least 6 × 6 without emission. The ramp check looks for seven
  small consecutive changes in luminance in the same direction. Short
  bands, multi-colour graphics and intentional lens highlights need an eye.
- **Seams.** The pairs column counts differing opaque samples at the
  same depth on unrotated faces of one bone, after checking nearer faces
  in that direction. It uses the first frame and tests patches at least
  one unit across. It cannot certify moving, angled or cross-model joins.
  Separately sampled the centres and near the corners of 32,069 masked
  texels against the covering geometry. None exposed a gap. Compared the
  exported JSON with the baseline after excluding UVs, atlas dimensions
  and image data. All other fields matched, including UUIDs, transforms,
  anchors, bones, light levels and animations.
- **Visual review.** Inspected the sheets, close-ups of printed faces and
  generator text for blur, pillow shading, legibility, scale and prohibited
  words. No further clear examples stood out. The 5–7 pixel menu and
  wheel labels are for close reading. Large rooftop mascots, sky vehicles
  and the shop hanger are landmarks. The mannequins fit the equipment
  stands. No rescaling was warranted. The code namespace, historical
  pack names and `veg_palm_festival` are internal. Text in the pictures
  is checked by eye, with no automatic OCR or distance guarantee.

## Changed models

- **backstage (9)** `bs_aura`, `bs_cases`, `bs_kito`, `bs_luma`, `bs_nori`, `bs_rider`, `bs_rivo`, `bs_sola`, `bs_vela`

- **entrance (1)** `nebuniru_entrance`

- **ferris_wheel (1)** `ferris_wheel`

- **festival (5)** `stand_bulbuc`, `stand_emagie`, `stand_ladita`, `stand_opa`, `stand_transilvampira`

- **food10 (7)** `burger_king_kong_mascot`, `burger_king_kong_sign`, `dunkin_donkey_menu`, `dunkin_donkey_sign`, `food_kiosk_dunkin_donkey`, `kmc_sign`, `saorma_cosmica_sign`

- **furniture (1)** `fur_menu`

- **grounds (9)** `food_burger`, `food_coffee`, `food_garden`, `food_gelato`, `food_kurtos`, `food_langos`, `food_lemonade`, `food_pizza`, `food_smoothie`

- **rides (34)** `rides_arch_bumper`, `rides_arch_carousel`, `rides_arch_coaster`, `rides_arch_drop`, `rides_arch_rink`, `rides_arch_swing`, `rides_arch_wheel`, `rides_bumper_car`, `rides_bumper_car_gold`, `rides_bumper_car_ice`, `rides_bumper_car_mint`, `rides_bumper_car_pink`, `rides_carousel_flamingo`, `rides_carousel_horse`, `rides_carousel_horse_star`, `rides_carousel_horse_sun`, `rides_carousel_horse_wave`, `rides_coaster_car`, `rides_coaster_car_front`, `rides_coaster_station`, `rides_drop_tower_crown`, `rides_queue_rails`, `rides_swing_chair`, `rides_swing_top`, `rides_ticket_booth`, `rides_track_arc_0`, `rides_track_arc_1`, `rides_track_arc_2`, `rides_track_arc_3`, `rides_track_support`, `rides_wheel_gondola`, `rides_wheel_gondola_gold`, `rides_wheel_gondola_ice`, `rides_wheel_gondola_violet`

- **shop (11)** `shop_conveyor`, `shop_mannequin`, `shop_mannequin_aqua`, `shop_mannequin_coral`, `shop_photo`, `shop_poster`, `shop_poster_blue`, `shop_rack_hats`, `shop_rack_rail`, `shop_rack_shelves`, `shop_rack_shoes`

- **stage (5)** `stage_deck`, `stage_dj_booth`, `stage_line_array`, `stage_sub_stack`, `stage_truss_arch`

- **stage2 (9)** `stage_backline`, `stage_call`, `stage_canopy`, `stage_decks`, `stage_delay`, `stage_lane`, `stage_road`, `stage_spire`, `stage_wing`

- **stagefx (6)** `fx_blinder`, `fx_co2_jet`, `fx_firework_rack`, `fx_flame_unit`, `fx_laser_head`, `fx_moving_head`

- **venues (3)** `ride_trolley`, `venue_juice`, `venue_stack`

- **whack (1)** `whack_cabinet`
