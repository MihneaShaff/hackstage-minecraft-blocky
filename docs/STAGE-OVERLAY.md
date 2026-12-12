# Arena A main stage

[Audience view](img/stage/front.png) · [Plan with crew route](img/stage/top.png) · [FOH and access](FOH-CORRIDOR-RUNWAY.md) · [Model catalogue](../models/stage2/README.md)

![NIBIRU stage, viewed from the crowd](img/stage/front.png)

The 149-block stage faces north. The deck starts at Z 127 with walking height 85. Four lattice towers carry screen stacks and line arrays. The tallest crowns reach Y 121, with heads above them inside the 44-block envelope. Three nested illuminated frames support a text-free planet, orbit and sunburst. From the crowd you see the fascia, portal and upper band, then the tower panels and recessed orbital wall. The two live [map screens](SCREENS.md) face north in front of the inner towers.

## Emblem and site title

The `stage_nova` model includes the upper truss, two hangers and a 22 by 5 block LED face centred near **-16.5, 113.8, 129.25**. The portal origin sits two blocks behind `stage_front`. Its four-second idle animation moves two glints and a gold moon. Replace the old model and regenerate the BetterModel pack. Between sets the IMAG screens rotate [brand spots](BRAND-EXPERIENCES.md). Use the updated demo show and screen playlists on existing servers.

In `stage.yml`, `stage.hide-site-title` defaults to `true`. Build and reload of a complete overlay check for the generator's “PLAJA, TE ROG!” text display at **-16.5, 114, 121.5**, accepting accented and legacy spellings. Before removal the plugin saves its entity snapshot, world and orientation to `data/site-title.txt`. Keep that file with the block backup. `/ne stage restore` or setting the switch to `false` and reloading returns the saved display once. An existing match prevents duplication. If staff already removed the display, no backup or replacement is created. Check console warnings if the title cannot be saved or returned.

## Install and rebuild

1. Build with JDK 25 from `plugins/nibiru-events` using `.\gradlew.bat build --offline` and `.\gradlew.bat packZip --offline`. Install the JAR from `plugin/build/libs/` and distribute the [base resource pack](RESOURCE-PACK.md).
2. Copy the 32 `.bbmodel` files from [stage](../models/stage/), [stagefx](../models/stagefx/) and [stage2](../models/stage2/) into `plugins/BetterModel/models/`. They embed the artwork and timing. Run `/bm reload` and distribute the regenerated BetterModel assets separately. Without BetterModel, blocks, interactions and maps work but the scenery and equipment bodies are missing.
3. For a running expanded stage, follow the [wing upgrade](FOH-CORRIDOR-RUNWAY.md#live-upgrade). For the original preset keep the live `stage.yml` and the entire `data/` folder. Take the arena out of use for the edit. The first **admin** `/ne stage build` recognizes the old world preset by its 97 × 29 × 27 bounds, 20 pieces, deck and truss arch. It archives the five live YAML files under `stage-v1-*`, replaces the stage layout, adds missing anchors, screens, fixture arrays and demo artist, then reloads content. This reload stops shows. Existing named rig entries win. Review the archived layout if you customized that preset.
4. For a different custom layout, merge the [stage plan](../plugins/nibiru-events/plugin/src/main/resources/stage.yml), new anchors, arrays, screens and track metadata yourself, preserving `stage.built`. Run `/ne reload`, check `/ne anchor list` for core overrides and run `/ne stage build`. Loading YAML alone never rebuilds the blocks.
5. Check `/ne stage status` for phase progress, footprint count, backup and model count. Wait until idle before reloading or pasting. Use `/ne stage respawn` to refresh scenery and controls. After a site paste run **build** again. Use `/ne stage restore` to recover the original blocks, including the generator's block delay towers and bar rows ([Plaza delay towers](#plaza-delay-towers)). This also removes the two IMAG displays, interactive controls, chase and 34 expansion fixture bodies. The original 30 bodies stay mounted.

## Backstage access

Build the independent [backstage overlay](BACKSTAGE.md) after the stage. Its stairs meet the two outer deck edges at Y 85, Z 148 to 150. The rear wall and fireworks remain intact. Restore backstage first to avoid leaving elevated approaches to an absent deck.

## Inclusive world bounds

| Area | Min X Y Z | Max X Y Z | Blocks | Added to union |
|---|---|---|---:|---:|
| Stage | −91 80 126 | 57 123 152 | 177,012 | 177,012 |
| Pit | −91 80 120 | 57 86 125 | 6,258 | 6,258 |
| Runway, B-stage and old rails | −25 80 97 | −9 87 126 | 4,080 | 3,230 |
| Covered landing return | -25 80 87 | -22 82 87 | 12 | 12 |
| Runway stair roof | -26 84 99 | -26 84 101 | 3 | 3 |
| Crew corridor | −30 80 87 | −26 83 120 | 680 | 660 |
| FOH and stairs | −31 80 70 | −6 95 86 | 7,072 | 7,072 |
| West palm crowns | −90 85 124 | −76 93 157 | 4,590 | 885 |
| East palm crown | 43 85 116 | 54 90 125 | 720 | 576 |
| Delay tower, west outer | −74 79 79 | −66 94 85 | 1,008 | 1,008 |
| Delay tower, west inner | −39 79 79 | −31 94 85 | 1,008 | 903 |
| Delay tower, east inner | −3 79 79 | 5 94 85 | 1,008 | 1,008 |
| Delay tower, east outer | 32 79 79 | 40 94 85 | 1,008 | 1,008 |
| Bar rows, west, stage corner to FOH | −62 80 83 | −41 80 119 | 814 | 814 |
| Bar rows, west, FOH to plaza | −77 80 66 | −40 80 82 | 646 | 610 |
| Bar rows, east, stage corner to FOH | 7 80 83 | 28 80 119 | 814 | 814 |
| Bar rows, east, FOH to plaza | 6 80 66 | 43 80 82 | 646 | 610 |

The union contains **202,468** positions (0.7.6: the closed tunnel and its 15 extra positions are gone). The first upgrade restores 75,951 old positions. Subsequent rebuilds restore the union saved by the previous build: 195,693 positions on a server last built before the delay towers were added, 202,468 after the towers (202,483 only on 0.7.6 builds made with the removed tunnel). Each build then samples and clears the union and makes **25,879** ordered block writes across **25,500** distinct positions, including six air openings at the FOH stairs. Batches visit up to 4,096 positions per tick and defer additional cold chunk loads.

`clear` and optional `areas` define the backup and clearing volumes. Every `floor` row must fit one input box. Later fills win. `pieces` use a unique ID, model ID, anchor, right/up/forward offset and absolute yaw. At yaw 180 these axes are +X, +Y and −Z. Anchor changes move displays independently of block coordinates. Keep the 80 scenery placements aligned with the blocks. Rear cabinet risers use displays only at `fireworks_line`. The expanded wings replace sections of the side palm rows. The surface at Y 79, VIP decks and service tents are outside the edit, except the four delay tower pads.

## Plaza delay towers

The site generator (NibiruCore, read only) pastes its main stage block-out into Arena A with `MainStage.build(true)` (`zones/Arena.java`, world X = −17 − x, Y = 80 + h, Z = 128 − d). Two parts of it stood in the plaza, outside the overlay's earlier bounds:

- **Block delay towers.** `MainStage.delayTower` (lines 283–300), called at x = ±18 and ±53, d = 46. World centres are X −70, −35, 1 and 36 at Z 82. Each has a 7 × 7 grey concrete pad at Y 79, four black ballast blocks at Y 80, iron-bar legs and braces from Y 80 to 92, an iron-block crown at Y 93–94, bar arms with end rods at Y 90–91 and a black five-block "array" at Z 84, Y 86–90, on an iron chain.
- **Funnel bar rows.** `MainStage.barrierRun` (lines 302–318), single unconnected iron bars at Y 80, with an access gap every 15 blocks. They run from the stage corners (X −65 and 31, Z 125) to the FOH sides (X −40 and 6, Z 82), then out to X −77 and 43, Z 66. The parts in the pit and the runway rows were already inside the overlay.

The eight extra `areas` rows cover all of them. Build saves every block in those boxes (Y 79 pads included), clears them, then fills each tower spot with a 9 × 7 smooth stone plinth at Y 79 and a closed ring of connected iron bars at Y 80 (corners use the matching two-sided states). The funnel rows get no replacement: the pit barrier at Z 120 and its side returns already close the stage front. Restore puts the generator's towers, pads and bar rows back exactly.

Twelve pieces stand on the plinths, mirrored about the stage centre line (stage_front right offsets ±18 and ±53, forward 46): a [stage_delay](../models/stage2/README.md) goalpost truss at up −5, a `stage_line_array` hung under its header at up −0.22, forward 46.375, and a `stage_sub_stack` between its legs at up −4.75. Everything faces north, like the main hangs.

On a live server with `built: true`, keep the file and merge by hand: append the eight `areas` rows, the 36 `floor` rows under "Delay tower plinths" and the 12 `pieces` rows that start with `delay` from the shipped [stage.yml](../plugins/nibiru-events/plugin/src/main/resources/stage.yml). Copy `stage_delay.bbmodel` to BetterModel and run `/bm reload`. After `/ne reload`, `/ne stage status` shows "necesită build / restore" because the footprint no longer matches the saved copy. Then run `/ne stage build`: it restores the previous copy, saves the larger union and rebuilds. The block count in the status line rises by 6,775.

## Recovery

- The legacy `data/stage-backup.dat` stays intact. A rebuild validates the active NBS1 data and world UUID, restores **all** old parts, then samples the disjoint union into a fresh `data/stage-<uuid>/` directory. Only after the last part succeeds does it atomically publish `data/stage-active` and begin clearing. Each gzip part holds the world UUID, bounds, palette of block data strings and indices, including air and stair orientation.
- Restore uses saved bounds even after a plan change. Successful restore retires the pointer with the value `restored`. Old generations remain on disk. Keep the pointer, directories and original file together. A missing part, invalid checksum or missing pointer alongside generation folders needs investigation before editing.
- If interrupted, retain all files and retry build or restore. The editing flag suppresses FOH and displays during recovery. If no first snapshot has been published, clearing has not started. Stage-only screens, fixtures and gates wait for a completed matching build.
- The snapshot covers block data. It cannot restore entities, inventories or sign contents. Sampling rejects block entities before clearing. Keep custom objects and other edits out of the volume. Rehearse restore on a copy of the world first.

## Rehearsal checklist

On a world copy, start with the live preset and its backup. Build twice, then restore and compare the block states with the original generator output or your pre-overlay copy. Check the palm crowns, satellite rails, FOH stairs, delay tower pads and funnel bar rows as well as the stage. Confirm that the legacy backup hash stays unchanged. Build again and walk the [crew route](FOH-CORRIDOR-RUNWAY.md). Check the existing site text display near Z 121.5 against the upper band. The overlay leaves site entities alone.

## Start-up order

BetterModel finishes loading its models after NibiruEvents starts. Since 0.3.1, stage pieces and fixture bodies whose model isn't loaded yet are retried after the server finishes starting: every 2 seconds, for up to 30 seconds. You don't need `/ne reload` after a restart any more. A model that is still missing after that is logged as `BetterModel: lipsește modelul …`.

The players' pack must contain BetterModel's assets. NibiruCore 0.4.0 serves only its `base` folder, so after `/bm reload` with new or changed models, copy `assets/bettermodel/` from `plugins/BetterModel/build.zip` into `plugins/NibiruCore/resourcepack/base/`, run `/nebuniru pack build`, and update `resource-pack.sha1` ([SERVER.md](SERVER.md)). NibiruCore 0.4.1 can include that pack automatically (`resource-pack.include`).

## Arena floor (`/ne arena`, 0.7.2)

ey's generator laid a sand-coloured floor across the main stage arena (sandstone, cut and smooth sandstone, birch planks; X -86..52, Z 42..159, Y 79). `/ne arena build|status|restore` is a venue overlay. It repaves that layer with the resort plaza paving (smooth stone, calcite, polished andesite, the same as around the central stage), but **only where the block is still part of that sand mix**. The swirl, the palm roundels and everything set into the ground stay as they are. It skips the four delay tower footprints, which belong to this stage overlay. The backup in `data/venues/arena.gz` restores every cell it read.
