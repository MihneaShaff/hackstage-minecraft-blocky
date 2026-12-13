# NEBUNIRU coast and dawn

## Sky installation

Copy [the whole datapack](../datapacks/nibiru-resort/) into the world's datapacks directory. This includes the overworld dimension type from the vanilla 26.4 server with warm ambient light, peach fog, violet sky and rose clouds. Check for conflicting dimension overrides when upgrading. The resort biome colours the shallows turquoise. The datapack also replaces the day timeline: vanilla multiplies the light with a night blue until tick 730, which made sand and white blocks look lilac grey at sunrise. Ours gives warm daylight (#fff3d6) from tick 0 and keeps the sunrise sky. It is a copy of the 26.4 file with two tracks changed, so compare it again after a version upgrade.

Install the [sky models](../models/sky/README.md) under BetterModel/models and the updated NibiruCore jar. Merge these values into existing NibiruCore/config.yml before restarting (existing files keep their old noon setting).

```yaml
locked-time: 160
sky:
  enabled: true
  range: 176
  speed: 1.0
  scale: 2.5
```

Keep gamerules.advance_time false. Start the server, run `/nebuniru pack build` and distribute the new merged pack as usual. The four independent flights use BetterModel dummy trackers. Each ship moves every tick, checks viewers every half second and closes when nobody is in range. No chunks are kept loaded. Set BetterModel max-sight at least as high as sky.range if overriding its view distance default. Range is in blocks (32–320) speed scales the core wall clock (0.1–3) and scale is the size of the ships (0.5–5). `/nebuniru reload` applies changes. Set sky.enabled false before removing models. Without BetterModel the service stays off.

## Installing the two map layers

Use a quiet maintenance window and the configured build world. Keep the existing event overlays in place. The command sender needs `nibiru.admin`. Run each command separately and wait for `Gata.` before the next. Running either command during a job reports progress. Never run `gen site paste` on this map.

1. `/nebuniru gen coast paste` adds new blocks only to air, then sets the resort biome on void cells outside the old site. It includes the grass foundations for the four district plots. Build the new venues after this pass. Optional `/nebuniru gen coast preview` counts cells without placing blocks but loads and may generate empty chunks.
2. `/nebuniru recolor preview` counts matching blocks in the world. The bare command also previews.
3. `/nebuniru recolor paste` colours the existing ground and selected masonry in place. Rejoin to pick up any cached biome changes.

The beach street runs along Z 231–235. Its striped shelters and palms sit in surveyed gaps in the original meadow. The promenade passes east of the existing iron fence at X 191. The lanes at X 111–113, X 161–163 and Z 297–299 link the district plots. X 200–214, Z 373–414 stays plain sand and boardwalk for the zipline landing. Surface blocks are at Y 79, water at Y 78. The outer sea spans X −768…719 and Z −720…799, beyond 20 chunks from the beach on each side. The original eastern glass seawall stays in place. The far perimeter uses barriers to retain the water.

Recolouring reads real block states, including the arena overlay. The staggered sun pattern keeps existing coloured inlays. Look for pink around the arena and Hype Play, coral at the northern counters, gold in the centre and at the west entrance, purple in the planet gardens and blue along the marina. The allowlist rejects stateful blocks. Above ground it only runs on mapped facades and roofs. Both Hype Play floors remain intact. Fixed exclusions cover the original game and stage footprints. Recheck ResortPalette if an operator moves an attraction.

## Rollback

Each layer has its own backup under `plugins/NibiruCore/data/{coast,recolor}`. Keep the entire directories. Each compressed batch stores its world UUID, original and replacement values, and coordinates before writing. A second paste refuses to replace an active backup. On interruption use the matching restore. Restore checks the world and skips later edits that conflict with the saved replacement. It retains the backup for another attempt in that case. A clean restore archives the directory with a time suffix.

Restore newer venue builds first if removing the district. Run `/nebuniru recolor restore`, then `/nebuniru gen coast restore` to remove both layers. The first is independent and can also be used alone. Leave the resort datapack installed during rollback. Restore the original datapack and noon setting separately if reverting the sky.
