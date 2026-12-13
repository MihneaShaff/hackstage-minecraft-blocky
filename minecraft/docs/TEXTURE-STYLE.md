# Texture and model style (Minecraft look)

Rules for every texture and Blockbench model we make (stage gear, stage pieces, props), so they sit next to vanilla blocks without looking foreign. They add to the repo's model rules in [models/README.md](../models/README.md) (units, palette, cube budget, bones), which still apply.

Sources (read on 2026-12-12; all are community guides, Mojang publishes no official texture style guide):
- [Blockbench: Minecraft Style Guide](https://www.blockbench.net/wiki/guides/minecraft-style-guide)
- [Faithful: 32x texturing guidelines](https://docs.faithfulpack.net/pages/textures/f32-texturing-guidelines) (built on the style of Mojang's former art director)
- [Wanderers of the Rift: art guidelines](https://wanderers-of-the-rift.github.io/wotr-docs/docs/art/style-guide/Art%20Guidelines)

## Resolution and pixel density
- **1 texel = 1 model unit = 1/16 block.** A face 32 units wide gets 32 texture pixels. Never stretch or squash a texture. Use box UV, or `uv="tile"` in `tools/bbkit.py` with materials as large as the biggest face.
- Item sprites (flat `item/generated`): 16×16, transparent background.
- **No mixels.** Never paint at a higher resolution and scale down, and never use model elements thinner than 1 unit. If a detail doesn't fit the 16-per-block grid, drop the detail.
- Lines and outlines are 1 px wide.

## Palette and colour ramps
- Pick the **midtone** first, then add one shadow and one highlight. Add more only if needed: **3–5 tones per colour**, about **10 colours per texture** at most.
- **Hue-shift** the ramp: shadows go towards blue or purple, highlights towards yellow or orange. Don't only change the brightness.
- Keep a transition tone between very dark and very light pixels.
- Use the project palette from [models/README.md](../models/README.md#rules) for accents (pink, magenta, purple, orange, gold, cyan). Stage metal is graphite and steel, not pure black.
- Check sprites against inventory grey (`#8b8b8b`).

## Light and shading
- Light comes from the **top-left** (sprites) and **from above** (models). Top faces are lightest, sides are medium, bottom faces are darkest. Paint this into the textures.
- Outlines are clearly darker than the midtone, but **never pure black**, and they follow the light too: darker at the bottom.
- **Forbidden:** pillow shading (rings around the centre), pancake shading (ignores the shape), banding (steps of light running in parallel lines), random **noise** from a filter or brush, smooth gradients, photo textures, and lone pixels.
- Dithering only as a checkerboard, used sparingly and consistently. Rough surfaces get more of it, shiny ones less.
- Avoid big flat single-colour faces. Break them with panel lines, bolts, vents and edge highlights.

## Materials
- **Decide the material first** (rough or smooth, shiny or matte), then shade it.
- **Smooth metal** (truss, housings): high contrast and few tones, a bright edge highlight on top and left, almost no dithering.
- **Rough metal and rubber** (cases, feet, cable): low contrast, light checker dithering.
- **Cylinders** (pipes, nozzles, tubes, lenses): darker on both sides, with a highlight stripe near the centre.
- **Glass and lenses:** dithering only on the frame. The lens itself is a clean ramp with one specular pixel.
- **Glowing parts** (LEDs, lenses, screens, neon): saturated colours, a white-hot centre pixel, and `light=15` on the cube. The surroundings stay darker, so the glow reads at night.
- **Animated textures** (LED walls, flames): a vertical strip of frames plus a `.mcmeta`.

## Geometry
- The model gives the **silhouette** and the texture gives the detail. Use few cubes.
- Don't build slopes as stairs: rotate one element instead. Don't build curves from many rotated pieces: a round thing is one cube with a round-looking texture.
- Small details (handles, grilles, cables) are flat planes with transparent pixels, not tiny cubes.
- Transparency is all or nothing: half-transparent pixels render fully opaque on models.
- Rotations only when there is a reason, at 22.5° steps where possible.

## Checklist before committing a texture

Run [the resort texture audit](TEXTURE-AUDIT.md) to check exported UVs, pixels and contact sheets.
1. Is 1 texel = 1 unit on every face?
2. Are there 3–5 hue-shifted tones per colour, with no noise and no gradients?
3. Is the top lit, the bottom dark, and the outline darker but not black?
4. Does it read from 20 blocks away at night (silhouette and glow)?
5. Does it tile in a 3×3 wall, for repeating panels?

## Exception: volumetric FX

Fire, CO2, smoke and mist are not objects but light and gas, so they use soft 64×64 flipbooks with smooth alpha instead of 16 px pixel art (`tools/make_fx_hires.py`, [STAGE-FX.md](STAGE-FX.md#natural-fx-textures-and-the-glow-shader)). Everything solid (stage gear, props, models) keeps the rules above.
