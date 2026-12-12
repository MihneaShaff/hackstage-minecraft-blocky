# NIBIRU FX glow shader (experimental)

A test pack that changes the vanilla `item` core shader. It applies only to FX items that carry the NIBIRU marker tint (`fx/ShaderMarker`, `fixtures.shader-marker: true`). On those items it adds:
- heat shimmer;
- a gentle flicker;
- a hotter white core;
- softer glowing edges;
- emissive colour (no lightmap).

Every other item renders exactly as vanilla does.

- `nibiru_fx_glow_104/`: Minecraft 26.4 (pack format 104), patched from 26.4's `item.vsh` and `item.fsh`.
- `nibiru_fx_glow_97/`: Minecraft 26.3 (pack format 97), patched from 26.3's shaders.
- Any other version uses neither overlay, so the pack does nothing there.

How to test it: [docs/STAGE-FX.md](../../docs/STAGE-FX.md#natural-fx-textures-and-the-glow-shader).