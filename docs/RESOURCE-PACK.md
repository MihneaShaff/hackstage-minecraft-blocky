# Resource pack

Source: [`resourcepack/`](../resourcepack/) at the repo root. It powers the stage FX (flames, smoke, CO2, laser beams, light cones, flash), brand logos in text, show and FX sounds, and cosmetic rewards. Java Edition only.

## Build and serve

```powershell
cd plugins/nibiru-events
.\gradlew.bat packZip      # -> build/resourcepack/nibiru-pack.zip + nibiru-pack.zip.sha1
```

1. Upload `nibiru-pack.zip` to a public direct-download URL, such as GitHub Releases or a CDN.
2. Put the URL and the SHA-1 in `plugins/NibiruEvents/config.yml` → `resource-pack.url` / `sha1`, then run `/ne reload`.
3. Every player gets the pack on join. With `required: true`, players who decline are disconnected by the client. Accept/decline rates go to analytics (`pack.status`).

The SHA-1 changes with every content change. Update it in the config, or clients will keep a stale cached pack.

## With NibiruCore (the default on blocky)

NibiruCore owns the one server pack ([CORE-API.md → Resource pack](CORE-API.md#resource-pack)). The repo's `resourcepack/` folder is its **base**, so our assets (`assets/nibiru/...`) are already in it:

1. Copy the repo's `resourcepack/` to `plugins/NibiruCore/resourcepack/base/` on the server.
2. Run `/nibiru pack build`, host the zip, then set `resource-pack.url` and `sha1` in NibiruCore's `config.yml`.
3. While the core's `resource-pack.mode` is `core` or `external`, NibiruEvents never sends its own pack, whatever its own `resource-pack.mode` says.

On blocky this was done on 2026-12-12 at 16:00 (see [SERVER.md](SERVER.md#deploy-log)). Repeat steps 1–2 and update the sha1 after every asset change. `pack.mcmeta` is the core's (from the repo). Other modules use their own namespace (NibiruUI uses `ui`), so nothing clashes with `nibiru`.

## With ItemsAdder (one pack for the whole server)

A server can only push one resource pack that players are guaranteed to accept. When ItemsAdder runs, **ItemsAdder builds and hosts the pack**, and our assets go inside it:

```powershell
cd plugins/nibiru-events
.\gradlew.bat itemsAdderContents   # -> build/itemsadder/contents/nibiru/resourcepack/assets/nibiru/...
```

1. Copy `build/itemsadder/contents/nibiru` to `plugins/ItemsAdder/contents/nibiru` on the server.
2. Run `/iazip` (ItemsAdder rebuilds and re-sends its pack).
3. In `plugins/NibiruEvents/config.yml`, set `resource-pack.mode: itemsadder`, so NibiruEvents doesn't send a second pack. `mode: off` sends nothing; `mode: self` (the default) sends our own zip.

Check after the first `/iazip`: if ItemsAdder's resource pack **obfuscation** is on, it may rename our paths. The `nibiru:fx/*` item models must keep their names, because the plugin asks for them by name. Exclude the `nibiru` namespace from obfuscation, or turn obfuscation off. The folder layout above (`contents/<namespace>/resourcepack/assets/<namespace>/`) follows the ItemsAdder docs. Check it against the ItemsAdder version on the server.

BetterModel also generates a pack for its models. Merge it the same way, or let ItemsAdder merge it (see the BetterModel and ItemsAdder docs for the version in use).

## Layout

```
resourcepack/
  pack.mcmeta                      min_format 97 (26.3) .. max_format 110 (26.4 = 98-101+)
  pack.png                         icon
  assets/nibiru/
    items/fx/flame.json            item model definitions (26.x "items/" format) -> models
    items/fx/smoke.json
    items/fx/co2.json              CO2 cloud sprite
    items/fx/beam.json             laser beam   } tinted: "tints": [{"type": "minecraft:dye"}],
    items/fx/light_cone.json       light cone   } the plugin sets the color with the
    items/fx/glow.json             light lens   } dyed_color component
    items/cosmetic/demo_cap.json
    models/item/...                item/generated models -> textures
    models/item/fx/beam.json       half cube from the centre to +Z (the beam starts at its source)
    models/item/fx/light_cone.json 5 crossed planes around the Z axis (volumetric cone)
    textures/item/fx/flame.png     4 frames, 32x32 each, animated (flame.png.mcmeta)
    textures/item/fx/smoke.png     4 frames, animated
    textures/item/fx/beam.png      white                       } white on purpose:
    textures/item/fx/light_cone.png  narrow at the left, wide  } the color comes from the
    textures/item/fx/glow.png      radial disc                 } dye tint
    textures/item/fx/co2.png       white cloud
    textures/item/cosmetic/demo_cap.png
    textures/font/flash.png        white 64x16, the full-screen flash glyph
    textures/font/logos/*.png      brand logo glyphs
    font/fx.json                    -> flash.png (height 256, ascent 128)
    font/logos.json                 -> demo_energy.png
    sounds.json                    show sounds (currently pointing at vanilla sounds)
    lang/ro_ro.json, en_us.json    sound subtitles
```

## Points HUD assets

Made by `tools/make_hud_textures.py` (run it from the repo root after changing the coin):
- `assets/nibiru/font/hud.json`: space glyphs U+E000–U+E009 (+1 … +512 px) that push the counter to the right, and the coin glyph U+E020 (`textures/font/hud/coin.png`, 9×9).
- `assets/minecraft/textures/gui/sprites/boss_bar/white_background.png` and `white_progress.png`: transparent. This is our only change to a vanilla texture. It hides the bar under the points counter ([POINTS.md](POINTS.md)), so **don't use WHITE boss bars for anything else**. The project's other bars are PINK.
## Placeholders: replace before launch

Every texture is a **placeholder** made by [`tools/generate-placeholder-textures.ps1`](../tools/generate-placeholder-textures.ps1). Artists replace the PNGs **with the same file names**, and everything keeps working. Re-running the script **overwrites** the PNGs, so don't run it after the real art is in.

| Asset | Used by | Spec |
|---|---|---|
| `item/fx/flame.png` | `nibiru:flame_jet` | Vertical strip of square frames, transparent background, bright core. `frametime` in `.mcmeta`. |
| `item/fx/smoke.png` | `nibiru:smoke_column`, flame smoke | Soft, semi-transparent puffs. Same strip format. |
| `item/fx/co2.png` | CO2 fixtures | White, dense cloud with a soft edge. Can become an animated strip (add a `.mcmeta`). |
| `item/fx/beam.png` | lasers | **White.** Alpha sets how solid the beam looks. |
| `item/fx/light_cone.png` | moving heads, blinders | **White.** Left edge = at the light, right edge = far end. Fade the alpha toward the right and toward the top/bottom edges. |
| `item/fx/glow.png` | light lens | **White** radial glow. |

The fixture textures come from [`tools/generate-fixture-textures.ps1`](../tools/generate-fixture-textures.ps1), which only overwrites those four files.
| `font/flash.png` | `nibiru:screen_flash` | Must stay **pure white**. The color comes from the text color. |
| `font/logos/<brand>.png` | brand names in chat and boss bars | About 32×32, rendered at text height. Add a char to `font/logos.json` and set `logo-glyph` in `brands.yml`. |
| `item/cosmetic/*.png` | `COSMETIC` rewards | Add matching `items/` + `models/` JSON. |

## Sounds

`sounds.json` defines our sound events: the show sounds `nibiru:show.reveal_intro`, `show.reveal_drop`, `show.concert_track`; the demo track `music.demo_128`; and the stage FX `fx.flame_burst`, `fx.co2`, `fx.firework_launch`, `fx.firework_crackle`, `fx.firework_salute`. For now they **point at vanilla sounds** (`"type": "event"`), so shows make noise without any audio files. To use real audio:

1. Add the `.ogg` (Vorbis) file under `assets/nibiru/sounds/show/<name>.ogg` (or `sounds/fx/`, `sounds/music/`).
2. Replace the entry: `{ "name": "nibiru:show/<name>", "stream": true }`. Use `stream: true` for long tracks.
3. Use **mono** files for positional sounds (with an `anchor`). Stereo files play "in the headphones" and ignore position.

Licensing: only use tracks the artist or label has cleared for the event.

## Pack format note

Minecraft 26.x replaced `pack_format` with a `min_format`–`max_format` range. Our range covers 26.3 (format 97) through 26.4 (98–101+), with headroom up to 110. Check the final 26.4 number with F3 + V in-game and tighten `max_format` once it's known.
