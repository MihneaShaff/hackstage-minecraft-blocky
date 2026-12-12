# NIBIRU style guide for Minecraft 26.x (1 block = 1 m)

## 0. Workflow rules (how professional teams work)
1. **Big to small, in order:** silhouette, then depth, then palette, then texture, then detail. Block out each build in one placeholder block (wool), and add the palette only once the forms read well. WesterosCraft's "placeholder, then paint" method works this way, and BlockWorks doesn't place large projects block by block. [W1][B1]
2. **Gradients, not splatter.** Random speckling "rarely looks good" and gives a "smallpox" look. Order each palette from light to dark and only let neighbouring steps touch. Group them in irregular *clusters* that vary in size, never in rows or horizontal bands ("sandwiching"). [C1][W1]
3. **Put wear where water and feet go:** bases, under sills, eaves, corners, waterlines, path centres. Keep it restrained. [W1][C1]
4. **Colour budget:** about 60% base, 30% secondary, 10% accent. (This is a general design rule [H1]; the per-material splits below are my own synthesis.)
5. **Large ground areas:** use FAWE noise so patches clump, not per-block random, e.g. `//set #simplex[5][70%sand,20%sandstone,10%gravel]`. Weights are relative. [F1][WE1]
6. **No straight natural lines longer than about 7 blocks.** This applies to shorelines, path edges, beds and hills, not to buildings. Make terrain at least 2 layers deep. [M1]
7. **Depth minimum is 3 planes on every facade:** the structural frame (+1), the infill (0) and the glazing or openings (−1). Put a vertical element every 4–6 blocks and a horizontal band at every floor (floor-to-floor = 4 blocks). Roofs overhang 1–2 blocks. [M2][M3][G1]
8. **Scale check:** doors 2 high, counters and handrails 1 high, stall frontage 3–5 m, Ferris wheel 40 blocks. Check silhouettes from the crowd's eye height and from 100 m away.

## 1. Palettes (vanilla 26.x ids)

**Promenade paving: cool, modern pavers**
| Block | % |
|---|---|
| smooth_stone | 35 |
| polished_diorite | 25 |
| calcite | 20 |
| light_gray_concrete | 10 |
| polished_andesite | 10 |
- Curbs and edges are 1 block of `polished_andesite` or `polished_tuff`.
- Add a cross-band every 10–12 blocks: a `polished_tuff` line, or a brand inlay (see accents).
- Wear: lay a darker cluster (`polished_andesite`) down the walking centre, and at stall fronts and benches.
- Warm variant: `smooth_sandstone` 45 / `cut_sandstone` 25 / `sandstone` 20 / `birch_planks` 10.

**Sand and beach**
| Zone | Mix |
|---|---|
| Dunes / dry upper beach | sand 80, sandstone 10, smooth_sandstone 5, white_concrete_powder 5 (keep powder ≥2 blocks from water) |
| Wet band (2–4 blocks at the waterline) | sand 55, sandstone 25, gravel 10, smooth_sandstone 10 |
| Shallows (0–3 deep) | sand 70, gravel 15, clay 10, sandstone 5; seagrass on about 30% in clumps |
| Deep (>4) | gravel 40, sand 25, clay 25, mud 10; kelp below 5 deep |
- Dune plants: `short_dry_grass`, `tall_dry_grass`, `dead_bush`, `bush`, on about 15% of tiles, in clusters.
- Shorelines step down in a gradient (stone, then andesite/gravel, then sand), never as a hard edge. [BB1]

**Grass and lawn**
- Natural lawn: grass_block 85, moss_block 7, coarse_dirt 4, rooted_dirt 2, podzol 2.
- Topping: short_grass on 20% of tiles, tall_grass 3%, fern 2%, and flowers 2–4% in drifts (`wildflowers`, `leaf_litter` under trees).
- Manicured resort lawn: grass_block 95 + moss_block 5, short_grass 5%.
- Edges where grass meets path: a 1–2 block band of `coarse_dirt`/`rooted_dirt`. Grass can't spread back onto coarse dirt. [M1]
- Biome tint changes grass colour, so set one biome over the whole site.

**Stage steel and truss**
- Deck: `black_concrete` 60, `polished_blackstone` 25, `polished_deepslate` 15.
- Fascia: `deepslate_tiles` 50, `smooth_basalt` 25, `black_concrete` 25.
- Box truss: 2×2 columns of `iron_bars` (they join into lattice faces), with a node of `iron_block` or `smooth_stone_slab` every 4–6 blocks.
- Rigging: build a "mother grid" about 14–15 blocks above the deck. [P1]
- Hoists: `iron_chain` drops, with `heavy_core` as the motor.
- Line arrays: stacks of `polished_deepslate` cabinets with `iron_bars` or waxed oxidised `copper_grate` grilles. [Y5][MP1]
- LED walls: one layer of `magenta_`/`purple_`/`cyan_stained_glass` in front of `sea_lantern` or froglights, framed in black.
- Sky beams: a beacon under the stage topped with brand-coloured stained glass.

**White modern facades**
- Field: white_concrete 50, smooth_quartz 25, calcite 15, polished_diorite 10. Use the mix only as clusters at the base and under sills. Keep large fields mostly `white_concrete` so they read as clean.
- Frames: `quartz_pillar`, plus `smooth_quartz_slab`/`smooth_quartz_stairs` for cornices and sills.
- Shadow gaps: recessed `light_gray_concrete` lines every 4–5 blocks.
- Glazing: `glass_pane` or `light_gray_stained_glass_pane`, set back 1 block.
- Louvres: `birch_trapdoor`/`bamboo_trapdoor`.
- Contrast: `gray_concrete` or `polished_tuff` plinths. [M4]

**Wood decks and boardwalk**
- Mix *by board rows* (runs of 3–6 along the plank direction), not per block. Order light to dark: pale_oak_planks 30, birch_planks 30, stripped_birch_wood 15, oak_planks 25.
- Joists and edge: `stripped_spruce_log` / `spruce_slab`.
- Piles: `stripped_spruce_log`, with a `mangrove_roots` or `mud_bricks` band at the waterline.
- Rails: `spruce_fence` + `spruce_slab` cap, or `iron_chain` rope rails.

**Reed and thatch roofs** (stuf is the local reed)
- Body: hay_block (horizontal axis) 55, stripped_bamboo_block 20, bamboo_block 10, dried_kelp_block 15. Run `dried_kelp_block` as a *drip gradient* toward eaves and valleys. [C1]
- Eaves: `bamboo_mosaic_stairs`/`bamboo_mosaic_slab`, 2 blocks thick, with a 1–2 block overhang.
- Ridge: `stripped_bamboo_block` laid along the ridge. [T1]
- Reed screens and beach-bar shades: `bamboo_fence`, `scaffolding`, `bamboo_block`.

**Festival accents** (10% max, at eye level and on the skyline)
- Pink/magenta: `magenta_concrete`, `pink_concrete`, `magenta_wool`, `cherry_planks`, `cherry_leaves` (pink planting), `pearlescent_froglight` (pink-purple light).
- Purple: `purple_concrete`, `purpur_block`, `amethyst_block`, `purple_stained_glass`.
- Cyan/teal: `cyan_concrete`, `light_blue_concrete`, `prismarine`, `warped_planks`, waxed oxidised copper, `soul_lantern` (blue light).
- Pattern inlays: `magenta_glazed_terracotta`, `cyan_glazed_terracotta`.
- Give each zone one dominant accent and one partner colour (e.g. main stage magenta+cyan, food court pink+purple).

**Water edges**
- Quay: `smooth_stone` top, `stone_bricks` face, a `mossy_stone_bricks`/`mossy_cobblestone` band 0–1 above water, and a `tuff`/`andesite` rubble toe.
- Pools: `white_concrete` floor, `light_blue_concrete`/`cyan_terracotta` walls, `smooth_quartz_slab` coping, `sea_lantern` underwater every 6 blocks.
- Natural edge: use the sand table above. Waterlog slabs and stairs at the edge to soften it.

## 2. Palm tree recipe
Video references: [Y1][WH1].
1. **Height** 8–14 blocks. Plant in clusters of 2–3 different heights, and never repeat the same tree side by side.
2. **Trunk:** `jungle_wood` (bark on all sides). Shift 1 block sideways every 3–4 blocks of height, and lean toward the sea or away from neighbours. Optional root flare of `jungle_trapdoor`/`mangrove_roots` at the base.
3. **Crown:** one `jungle_wood` knot. Hang 2–4 `cocoa` (coconuts) on the trunk just below it.
4. **Fronds:** 6–8 spokes, 4–6 leaves long. Each one rises 1, runs out 2, then drops 1 for every 1–2 blocks outward. Make some longer and lower so it looks windblown.
5. **Leaves:** `jungle_leaves[persistent=true]` (set persistent, or they decay). Mix in about 20% `oak_leaves` for a second green.

## 3. Food stall recipe (about 4×3 m, 4 high)
Based on [BW1], upgraded.
- **Frame:** `stripped_birch_log` posts, or a white kiosk shell in `white_concrete`/`smooth_quartz`.
- **Counter:** 1 high, from `barrel`s or `birch_planks` with `spruce_trapdoor` fronts, topped with `smooth_quartz_slab`.
- **Back wall:** `smoker`, `campfire` (smoke), and shelves with goods.
- **Awning:** a sloped run of alternating brand-colour + `white_wool`, edged with `*_carpet`, with a `banner` valance on the front edge. Give each stall a different colour pair.
- **Sign:** a `*_hanging_sign` on `iron_chain`, with glow ink and dyed text. Menu wall of `glow_item_frame`s holding food items.
- **Light:** `lantern` hanging under the awning, plus a hidden `light[level=12]` inside the canopy.
- **Beer garden seating:**
  - Picnic tables: a 3-long `spruce_slab` top on `spruce_fence` legs, with `spruce_stairs`/trapdoor benches.
  - Parasols every 2 tables: a fence pole with a 3×3 wool cap.
  - Leave 3-wide aisles and a full 1-block grid of crowd space.

## 4. Lighting
- **Spawning:** in Java, hostile mobs spawn only at block light 0, so any light ≥1 stops them. Aim for at least 7 on walkways. [L1]
- **Spacing:** level-15 sources about 12–14 blocks apart keep everything ≥7, since light drops 1 per block.
- **Light values** [L2]:
  - 15: `sea_lantern`, froglights, `lantern`, `glowstone`, `shroomlight`, `copper_bulb`
  - 14: `end_rod`
  - 10: `soul_lantern`
  - 7: `glow_lichen`
  - Sea pickles give 6–15, but only when waterlogged.
- **Hide the source, show the light:**
  - Invisible `light[level=N]` blocks in canopies and trees.
  - Sources under carpet, behind leaves, or under trapdoors and slabs.
  - Froglights inside lamp housings.
  - `end_rod` lines as LED strips. [Y6][HL1]
- **Warm vs cool:**
  - Warm (`lantern`, `shroomlight`) for food and the beer garden.
  - Cool white (`sea_lantern`, `end_rod`) for stages and pools.
  - Brand colour from `pearlescent_froglight`, `soul_lantern`, and lights behind stained glass.
- **String lights (vanilla):**
  - Run horizontal `iron_chain` between posts, sagging 1 block mid-span.
  - Drop a short vertical chain with a hanging `lantern` every 3–4 blocks.
  - Glowing `cave_vines` (with berries) hung under leaves work as fairy lights.
  - Paste with physics off (FAWE) so hanging blocks stay put.

## Sources
- [C1] Conquest Reforged, "Gradienting your Builds": https://www.conquestreforged.com/guides/gradients
- [W1] WesterosCraft, Fundamentals: Gradients: https://westeroscraft.com/docs/building/fundamentals/gradients
- [M1] Minecraft.net, "Tutorial: tips for landscaping and terraforming" (BlueNerd): https://www.minecraft.net/en-us/article/tutorial--tips-for-landscaping-and-terraforming
- [M2] Minecraft.net, Grian mega-builds: https://www.minecraft.net/en-us/article/how-do-mega-builds
- [M3] Minecraft.net, "Make your houses better": https://www.minecraft.net/en-us/article/make-your-houses-better
- [G1] Grian (YouTube): https://www.youtube.com/grian; "How to Add Depth to Your Builds (1.16 Building Tips)": https://www.youtube.com/watch?v=YBEbhxYZjsQ
- BdoubleO100, "Build Texture Breakdown :: Building with BdoubleO #5": https://www.youtube.com/watch?v=EHRCJM3hiZI
- GoodTimesWithScar, "Hermitcraft 4 – World Tour of My Massive Landscaping Jobs": https://www.youtube.com/watch?v=B-AyVcaDGz8; "Garden Landscape with Custom Trees and Lawn": https://www.youtube.com/watch?v=CqQyO828KQY
- [B1] Windows Central, on BlockWorks: https://www.windowscentral.com/minecraft-showcase-heres-how-company-blockworks-accomplishes-magic-inside-minecraft
- [F1] FAWE Patterns: https://intellectualsites.gitbook.io/fastasyncworldedit/command-utilities/patterns
- [WE1] WorldEdit Patterns: https://worldedit.enginehub.org/en/latest/usage/general/patterns/
- [L1] https://minecraft.wiki/w/Light; [L2] https://minecraft.wiki/w/Light-emitting_blocks
- [P1] Planet Minecraft, "How to make a custom concert stage": https://www.planetminecraft.com/blog/how-to-make-a-custom-concert-stage/
- [Y5] "How to build a Concert/Festival Stage in Minecraft": https://m.youtube.com/watch?v=UbqryAf9-cY
- [MP1] MC Planner Event Stage: https://www.mc-planner.com/schematics/event-stage
- [Y1] "How to Build a Palm Tree in Minecraft – Tutorial + Download": https://www.youtube.com/watch?v=1Ph8IZjryq8
- [WH1] wikiHow palm trees: https://kiwix.lema.org/wikihow_en_maxi_2023-03/Make-Palm-Trees-in-Minecraft
- [BW1] Blockwerk market stall: https://blockwerkmc.de/en/builds/market-stall/
- [T1] Hay-thatch jungle house: https://minecrafttools.wiki/guides/jungle-house-build
- [BB1] BlockBlend terrain gradients: https://blockblend.app/guides/minecraft-terrain-gradients
- [M4] Sportskeeda, modern house: https://www.sportskeeda.com/minecraft/how-build-modern-house-minecraft
- [Y6] "Hidden Lantern Lighting": https://www.youtube.com/watch?v=xXh1xDZutOw; [HL1] https://experimental-gameplay.org/builds/minecraft-interior-lighting-design
- [H1] HGTV, 60-30-10 rule: https://www.hgtv.com/decorating/color/what-is-the-60-30-10-rule

---
**Limits of this research:**
- **Percentages are mine.** The sources say *how* to mix (gradients, clusters, no splatter) but almost never give ratios. The only published numbers I found were BlockBlend's terrain steps. The tables above are my own synthesis of those methods.
- **Some pages were never opened.** Minecraft.net and Planet Minecraft blocked or timed out, so [M1]–[M3] and [P1] come from search snippets only. I saw titles and descriptions of the YouTube videos, not the videos themselves.
- **Two video attributions are unconfirmed.** The uploader of the "Add Depth" video wasn't shown, so it may not be Grian's. The Scar "Garden Landscape" video's channel also needs checking.
- **No primary material found for several teams:** Varuna, Arcadian, Blockception, Gamemode One, Noxcrew, SheepGMod and Fiercecraft.
- **Mechanics to check in-game first:** a lantern hanging under a horizontal `iron_chain`, and the `copper_lantern` light level.
