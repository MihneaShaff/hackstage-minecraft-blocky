# Arena A stage overlay

NibiruEvents replaces the generated main stage with a walkable block platform and public BetterModel displays. The overlay is opt-in. The generator stays in NibiruCore. The [fixture bodies](STAGE-FX.md#bettermodel-fixture-bodies) load separately, so a concert can use the rig before the overlay is built.

## Deploy

1. Build NibiruEvents with JDK 25 from `plugins/nibiru-events` using `.\gradlew.bat build --offline`. Install the plugin JAR from `plugin/build/libs/` on the server.
2. Copy the 13 files matching `models/stage*/*.bbmodel` from the [stage](../models/stage/) and [stagefx](../models/stagefx/) packs into `plugins/BetterModel/models/`. The two screen models already contain their vertical animation strips and frame timing. The adjacent PNG and metadata files are for inspecting or reusing the textures.
3. Run `/bm reload` and distribute the regenerated BetterModel assets through the [server resource pack](RESOURCE-PACK.md). No client mod is required. Without BetterModel, the block platform and show effects still work, but the stage pieces and fixture bodies are absent.
4. Check the runtime anchors in `plugins/NibiruEvents/zones.yml`. On an upgrade, merge the eight `model` entries from the [default fixtures](../plugins/nibiru-events/plugin/src/main/resources/fixtures.yml) into the existing file. Run `/ne reload` and check `/ne fixture list`.
5. Keep players off the stage during edits. Run `/ne stage build` and check `/ne stage status` until construction finishes. Check screen motion, lens direction and visibility for a second player joining after the build.

**After `/nibiru gen site paste`, run `/ne stage build` again.** The site generator puts the old stage blocks back. Respawning displays alone leaves those blocks in place.

## Admin commands

Requires `nibiru.events.admin`. The same commands are available under `/nibiru events stage` when the core module is connected.

| Command | Result |
|---|---|
| `/ne stage build` | Saves the original box, clears it, lays the floor, records the built state and spawns the pieces. A repeat build retains the original undo point. |
| `/ne stage status` | Reports the phase and block count during edits, the built state when idle, backup availability and the display count. |
| `/ne stage respawn` | Recreates the public displays for a built stage without replacing blocks. Useful after a BetterModel reload. |
| `/ne stage restore` | Removes the overlay displays, restores the saved box, resets the built flag and retires the backup after success. Fixture bodies remain managed by fixtures.yml. |

## Configuration

The plugin copies [stage.yml](../plugins/nibiru-events/plugin/src/main/resources/stage.yml) to `plugins/NibiruEvents/stage.yml` when missing. The following excerpt shows one fill and one piece.

```yaml
stage:
  built: false
clear:
  world: world
  min: [-65, 80, 126]
  max: [31, 108, 152]
floor:
  - {min: [-41, 84, 127], max: [6, 84, 146], block: minecraft:black_concrete}
pieces:
  - {id: arch, model: stage_truss_arch, anchor: stage_truss, offset: [0, -19, 0], yaw: 180}
```

- The service manages `stage.built`. When true, startup and `/ne reload` recreate displays without editing blocks. Wait for any running operation to finish before changing or reloading this file.
- `clear` uses inclusive integer world coordinates. [MainStage](../plugins/nibiru-core/plugin/src/main/java/ro/nibiru/core/gen/MainStage.java) spans local x −48…48, h 0…28 and d −24…2 including the projecting fascia. [Arena](../plugins/nibiru-core/plugin/src/main/java/ro/nibiru/core/gen/zones/Arena.java) maps these to X = −17 − x, Y = 80 + h, Z = 128 − d. The resulting 97 × 29 × 27 box contains 75,951 blocks. The plaza at Y 79, barriers starting at Z 125, satellite deck, front of house and service yard remain outside. A short centre fill joins the surviving runway.
- `floor` is an ordered list of inclusive boxes inside `clear`. Each `block` is a Bukkit block data string. Later entries cut the side stairs into the base and add wing supports. Players walk at Y 85.
- Each piece has a unique `id`, a `model` without the extension, a named `anchor`, an `offset` in blocks and an absolute Bukkit `yaw`. The fixture transform measures right, up and forward using the anchor yaw. At yaw 180 these mean +X, +Y and −Z. Moving anchors changes displays independently of the absolute block boxes.
- The 48-block deck uses `stage_front`, with wings for the wider pyro rows. The arch sits on plinths under `stage_truss`. Rear-mounted extensions carry the outer heads. Ten rear-facing cabinets form five risers under `fireworks_line` without changing blocks behind the stage. There are 20 stage displays and 30 fixture bodies with the shipped layout.

## Undo and recovery

The first build writes `plugins/NibiruEvents/data/stage-backup.dat` before clearing any blocks. It stores the world UUID, inclusive bounds, a palette of full block data strings and one index per block in gzip format. It preserves block states such as stair orientation. Inventories, sign text, other block entity data and entities are outside this format. Keep the edit volume free of any custom objects that require those data.

The service processes up to 4,096 positions per tick and allows one operation at a time. If an edit is interrupted after the snapshot is written, keep the backup in place. Run `/ne stage restore` to return to the original blocks or repeat `/ne stage build` with the same world and bounds. Restore uses the saved world and bounds even if the configured box has changed. A different build region requires restoring the original first. A failed operation is reported in the server log and stage status.

## Start-up order

BetterModel finishes loading its models after NibiruEvents starts. Since 0.3.1, stage pieces and fixture bodies whose model isn't loaded yet are retried after the server finishes starting: every 2 seconds, for up to 30 seconds. You don't need `/ne reload` after a restart any more. A model that is still missing after that is logged as `BetterModel: lipsește modelul …`.

The players' pack must contain BetterModel's assets. NibiruCore 0.4.0 serves only its `base` folder, so after `/bm reload` with new or changed models, copy `assets/bettermodel/` from `plugins/BetterModel/build.zip` into `plugins/NibiruCore/resourcepack/base/`, run `/nibiru pack build`, and update `resource-pack.sha1` ([SERVER.md](SERVER.md)). NibiruCore 0.4.1 can include that pack automatically (`resource-pack.include`).
