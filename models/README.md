# 3D models

Blockbench models for NEBUNIRU, shown in-game by BetterModel 3.9.0 (Paper 26.4) through item displays. No client mods.
Every model is written in Python with [`tools/bbkit.py`](../tools/bbkit.py): change the script, run it, get a new `.bbmodel`.

- [Festival booths and Hype Play furniture](festival/README.md) include 14 BetterModel models and previews.

## Layout
```
models/<pack>/make.py          builds every model of the pack and its previews
models/<pack>/<id>.bbmodel     goes to plugins/BetterModel/models/ on the server
models/<pack>/preview/*.png    renders, with a 1.8 m person for scale
models/<pack>/README.md        table: id, size in blocks, cubes, animations, where it goes, how to anchor it
```
Python needs `numpy` and `pillow`.

## In-game checks

[Client screenshots](preview-ingame/) show all 41 models on Paper 26.4 build 64 with BetterModel 3.9.0. The figures beside the entrance, palms and beach furniture are player-sized mannequins. The whack shots show the models and their animations in isolation.

- BetterModel's generated ZIP declares resource pack formats up to 97. The 26.4 client uses 104. For local testing, accept the compatibility warning when enabling the ZIP.
- A BetterModel dummy tracker at Bukkit yaw 180° faces north. Use that yaw to place the models with the local offsets given here. At yaw 0° the front faces south, so both horizontal offsets reverse.
- On the test server with seven chunks of view distance, the wheel stopped animating at 56 blocks with the default `max-sight: -1`. Setting `max-sight: 112` restored motion at 60 blocks. Check this distance from the longest approach to the ride.

## Rules
- 16 units = 1 block. The model stands on y = 0 with its anchor at the origin. Its front faces north (−Z).
- Ids and bone names: lowercase `a-z0-9_`, unique across packs, prefixed as the pack README says.
- Every visible thing hangs on a bone. One bone = one entity per viewer, so bones are only for parts that move, plus one for the
  rest. Props that are placed many times should have 1 bone.
- Cube budget: small prop 5–60, big prop up to 150, landmark up to 900. Build silhouettes from fewer, better cubes.
- Look: the Minecraft texture rules below. They are not optional, and `save()` prints every rule it can measure as broken.
- No two faces in the same plane (z-fighting): offset by at least 0.1.
- Palette: pink `#ff5fb0`, magenta `#e03ac8`, purple `#8a3ffc`, deep purple `#2a1548`, orange `#ff8a3d`, gold `#f5b014`,
  cyan `#43e0ff`, white `#f5f1ea`, steel `#8d93a6`, wood `#b98a55`.
- Parody only: no real festival, artist or brand names or logos. Our names: NEBUNIRU, PLAJĂ, TE ROG!. The mascot is a purple planet with
  a gold ring, sunglasses and a grin (`plugins/nibiru-ui/art/mascot.png`).
- `light=15` on cubes that glow (bulbs, neon, screens).
- Animations: name the always-on one `idle`. Loops must end on the pose they start from.

## Minecraft texture rules
Mojang has no public guide, so these come from the [Blockbench Minecraft Style Guide](https://www.blockbench.net/wiki/guides/minecraft-style-guide)
and from measuring 25 vanilla 26.4 textures (4-11 tones each, 10-30 % single pixels on blocks, shadows shifted in hue).

1. **One pixel size.** 16 texels = 1 block everywhere, 1 texel = 1 unit. Never stretch a texture. No cube thinner than 1 unit.
2. **Few tones.** 5 per colour, dark to light. Shadows colder and more saturated, lights warmer and paler, in even steps.
   `ramp(color)` does this. Never shade by adding the same number to R, G and B.
3. **No noise, no smooth gradients, no pillow shading, no banding.** Texture is clusters of 2-6 pixels that show the material:
   boards, grain, stitches, bark. Every mark must mean something.
4. **Light from above.** Top rows lighter, bottom rows darker, the top of an object clearly brighter than its underside.
5. **Shape from the model, detail from the texture.** As few cubes as still read. Small details (rivets, seams, buttons, letters) are
   painted. Leaves, grass, chains and nets are flat planes with fully transparent pixels, not many small cubes.
6. **Slants are rotated cubes, not stairs.** Round things are one box, or as few as possible. Rotated segments only where the shape is the
   point (the rim of the Ferris wheel, the mascot's ring).
7. **Pixels are opaque or fully transparent.** Nothing in between.

In code: `m.paint("deck", "planks", "#b98a55")`, then use `"deck"` on any cube. Every face gets its own texture at the right size. Kinds:
`planks`, `metal`, `painted`, `fabric`, `stone`, `bark`, `leaves`, `neon`. Awnings: `m.stripes("awning", "fabric", [pink, white], 4)`.
Signs and faces: draw a PIL image at exactly the size of the face, with `uv="fit"`.
