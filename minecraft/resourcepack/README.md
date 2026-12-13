# NIBIRU resource pack (source)

The server has **one** resource pack. This folder is its base; modules add their own asset folders on top.

- `pack.mcmeta` — pack metadata. `min_format`/`max_format` is the 1.21.9+ format. **Check the format numbers against
  26.3/26.4 clients** the first time a real asset is added.
- `assets/nibiru/` — core assets (fonts, logo glyphs, sounds) under the `nibiru` namespace.
- Modules use their **module id** as the namespace (`assets/events/…`) so files never clash.

How it reaches players (details in [`docs/CORE-API.md`](../docs/CORE-API.md#resource-pack)):

1. Copy this folder to `plugins/NibiruCore/resourcepack/base/` on the server (NibiruCore creates a minimal one if missing).
2. `/nibiru pack build` merges the base + every module's folder into `plugins/NibiruCore/resourcepack/build/nibiru-pack.zip`
   and prints its SHA-1.
3. Upload the zip to any public https host, then set `resource-pack.url` and `resource-pack.sha1` in
   `plugins/NibiruCore/config.yml` and `/nibiru reload`.
4. With `resource-pack.mode: core`, NibiruCore sends it on join. If ItemsAdder (or another pack plugin) takes over,
   set `mode: external` and copy these folders into that plugin's pack sources instead.
