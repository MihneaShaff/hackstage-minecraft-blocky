# NEBUNIRU texture audit

Baseline `427fb35` covers 374 models in 21 packs and 116 PNGs. Run
`python3 tools/texture_audit.py` with NumPy and Pillow. Use `--all` for every
file, including effects, and `--sheets /tmp/resort-proofs` to rebuild the
contact sheets with a 1.8 m figure and inventory grey behind the sprites.

## Findings in priority order

- **Player text.** Replaced the old event slogan on both sides of
  `nebuniru_entrance` with **BINE ATI VENIT**. The moving NEBUNIRU letters,
  192 × 24 welcome panel, flags and gate clearance are unchanged.
- **Arcade.** `whack_cabinet` reads DA-I LA CAP! without the accent. Its
  planet patch is drawn at 19 × 14 instead of shrinking the menu artwork.
- **Food board.** Removed the comma under the S in LANGOS on `fur_menu`.
  The chalk icons and five-pixel lettering still fit all four rows.
- **Density.** 820 faces on 13 models used rounded UV spans on inset boxes.
- **Colour and surface.** 1,566 white texels in 11 models, plus 25 dense
  checker patterns in ten models over the bbkit single-pixel limit.
- **Placeholders.** `item/cosmetic/demo_cap` and `font/logos/demo_energy`
  have 39 and 93 partially transparent pixels. Both come from
  `tools/generate-placeholder-textures.ps1` and have no Python source.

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
