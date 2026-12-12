# 3D models

Blockbench models for NEBUNIRU, shown in-game by BetterModel 3.9.0 (Paper 26.4) through item displays. No client mods.
Every model is written in Python with [`tools/bbkit.py`](../tools/bbkit.py): change the script, run it, get a new `.bbmodel`.

## Layout
```
models/<pack>/make.py          builds every model of the pack and its previews
models/<pack>/<id>.bbmodel     goes to plugins/BetterModel/models/ on the server
models/<pack>/preview/*.png    renders, with a 1.8 m person for scale
models/<pack>/README.md        table: id, size in blocks, cubes, animations, where it goes, how to anchor it
```
Python needs `numpy` and `pillow`.

## Rules
- 16 units = 1 block. The model stands on y = 0 with its anchor at the origin. Its front faces north (−Z).
- Ids and bone names: lowercase `a-z0-9_`, unique across packs, prefixed as the pack README says.
- Every visible thing hangs on a bone. One bone = one entity per viewer, so bones are only for parts that move, plus one for the
  rest. Props that are placed many times should have 1 bone.
- Cube budget: small prop 5–60, big prop up to 150, landmark up to 900. Build silhouettes from fewer, better cubes.
- Look: Minecraft-friendly pixel art. 1 texel = 1 unit on props. Shading painted into the texture (darker towards the bottom, edge
  highlights, 3–5 tones per colour). No smooth gradients, no photo textures, no flat single-colour faces on large surfaces.
- No two faces in the same plane (z-fighting): offset by at least 0.1.
- Palette: pink `#ff5fb0`, magenta `#e03ac8`, purple `#8a3ffc`, deep purple `#2a1548`, orange `#ff8a3d`, gold `#f5b014`,
  cyan `#43e0ff`, white `#f5f1ea`, steel `#8d93a6`, wood `#b98a55`.
- Parody only: no real festival, artist or brand names or logos. Our names: NEBUNIRU, PLAJĂ, TE ROG!. The mascot is a purple planet with
  a gold ring, sunglasses and a grin (`plugins/nibiru-ui/art/mascot.png`).
- `light=15` on cubes that glow (bulbs, neon, screens).
- Animations: name the always-on one `idle`. Loops must end on the pose they start from.
