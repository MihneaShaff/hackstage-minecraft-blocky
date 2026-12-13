# Resort biome

The world is a superflat void (`server.properties`: `level-type=flat`, biome `minecraft:the_void`). Grass and leaves take their colour from the biome, and the void's colours look grey and dull. The `nibiru:resort` biome gives them a brighter, livelier green.

## What it is
- Datapack [`datapacks/nibiru-resort`](../datapacks/nibiru-resort): one biome, `data/nibiru/worldgen/biome/resort.json`, in the 26.4 biome format (data pack format 129).
- Grass `#b4ff5e`, leaves `#9cff48` (the first version, `#7fd04b`/`#5fc435`, still looked pale in game), water `#29d5db`, [sunrise sky](COAST.md). No mob spawns, no weather, no features, so nothing grows or spawns by itself.

## Installing it on a server
1. Copy the folder to `world/datapacks/nibiru-resort/`, then restart. The log says `Found new data pack file/nibiru-resort, loading it automatically`. Biomes are registered only at startup.
2. Run **`/ne biome paint`** (admin). It paints `nibiru:resort` over the whole site (X -368..447, Z -304..255, Y 48..207, 1785 chunks), a few chunks per tick. Chunks that were never generated are skipped. `/ne biome status` shows progress.
3. Players who still see the old colours rejoin.

## Undoing it
Run `/ne biome paint minecraft:the_void`. Any registered biome works the same way: `/ne biome paint minecraft:plains`, for example.

Before you remove the datapack, paint the site back to a vanilla biome. If you skip this, the server falls back to a default biome for the painted cells.

## Changing the colours
Edit `grass_color`/`foliage_color` in `resort.json`, upload it, restart. The painted cells already point at `nibiru:resort`, so no repaint is needed. The grass and leaf textures are grey and darken the tint, so pick tints brighter than the colour you want on screen.
