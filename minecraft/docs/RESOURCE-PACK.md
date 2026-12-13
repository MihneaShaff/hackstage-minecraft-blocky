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
2. Run `/nebuniru pack build`, host the zip, then set `resource-pack.url` and `sha1` in NibiruCore's `config.yml`.
3. While the core's `resource-pack.mode` is `core` or `external`, NibiruEvents never sends its own pack, whatever its own `resource-pack.mode` says.

4. NibiruCore 0.5.3+ sends the pack **during login**: players see the download screen before the world appears and
   spawn with the models, menus and sounds already loaded. Settings in NibiruCore's `config.yml`:

   ```yaml
   resource-pack:
     at-login: true              # false = old behaviour, sent after joining
     login-timeout-seconds: 120  # a slow download lets the player in after this and goes on in the world
   ```

   After a new build: set the new `sha1`, run `/nebuniru reload`. The next logins get the new pack; run
   `/nebuniru pack send @a` to push it to players already online. Details: [CORE-API.md](CORE-API.md#resource-pack).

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
    items/fx/*.json                dye-tinted item definitions
    models/item/fx/*.json          sprites, crossed planes and the laser core
    textures/item/fx/*.png         16 px sprites and vertical animation strips
    textures/item/fx/*.png.mcmeta  frame timing
    items/cosmetic/demo_cap.json
    models/item/cosmetic/demo_cap.json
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
- `assets/minecraft/textures/gui/sprites/boss_bar/white_background.png` and `white_progress.png`: transparent. This is our only change to a vanilla texture. It hides the bars under the top-left HUD lines ([HUD.md](HUD.md)), so **use WHITE only for HUD lines**. NibiruEvents bars become HUD lines through `PointsHud.show`; other bars are PINK.

## Stage assets

Run `python tools/make_fx_textures.py` from the repository root with Pillow installed. It rebuilds the FX textures, item definitions, models and contact sheets. The older placeholder PowerShell generators overwrite production assets. Keep them out of the stage build.

[Flipbook contact sheet](img/fx/flipbooks.png) · [Dye examples](img/fx/tints.png) · [Optical masks](img/fx/optics.png)

| Keys under `nibiru:fx/` | Purpose |
|---|---|
| `flame` | Eight 16×16 frames. A cool-to-ivory ramp takes separate outer and core colours. |
| `co2`, `smoke`, `mist` | Eight frames each, with different opacity steps for a dense jet, low bank and haze. |
| `confetti`, `streamer` | A folded chip of paper and an eight-frame curling ribbon. Both take palette tints. |
| `water` | Eight frames of moving highlights on crossed vertical planes. |
| `beam`, `beam_glow` | A half cube and crossed halo planes running from the pivot along local +Z. |
| `light_cone`, `gobo`, `glow` | Solid and broken cone masks plus a lens disc used at sources and laser impacts. |

The plugin supplies `dyed_color` for the `minecraft:dye` tint. Test partial alpha, tint and orientation from the crowd on each client version. If all beams face backward, check `fixtures.flip-beam-models`. Run both packaging tasks after regeneration. Publish the new hash with the pack.

## Other assets

| Asset | Used by | Spec |
|---|---|---|
| `font/flash.png` | `nibiru:screen_flash` | Must stay **pure white**. The color comes from the text color. |
| `font/logos/<brand>.png` | brand names in chat and boss bars | About 32×32, rendered at text height. Add a char to `font/logos.json` and set `logo-glyph` in `brands.yml`. |
| `item/prop/{bubble,coin,parcel}` | things that fall in [sponsored moments](PROGRAMME.md#sponsored-moments) | Models and textures from `tools/make_moment_items.py`. |
| `item/cosmetic/*.png` | `COSMETIC` rewards | Add matching `items/` + `models/` JSON. |

## Sounds

`sounds.json` defines our sound events: the show sounds `nibiru:show.reveal_intro`, `show.reveal_drop`, `show.concert_track`; the demo track `music.demo_128`; and the stage FX `fx.flame_burst`, `fx.co2`, `fx.paper` (wind burst), `fx.water` (splash), `fx.firework_launch`, `fx.firework_crackle`, `fx.firework_salute`. For now they **point at vanilla sounds** (`"type": "event"`), so shows make noise without any audio files. To use real audio:

1. Add the `.ogg` (Vorbis) file under `assets/nibiru/sounds/show/<name>.ogg` (or `sounds/fx/`, `sounds/music/`).
2. Replace the entry: `{ "name": "nibiru:show/<name>", "stream": true }`. Use `stream: true` for long tracks.
3. Use **mono** files for positional sounds (with an `anchor`). Stereo files play "in the headphones" and ignore position.

The nine songs `music/act_*.ogg` of the [programme](PROGRAMME.md#songs) are ours, composed by a script: about 4.6 MB, by far the biggest part of the pack.

Licensing: only use tracks the artist or label has cleared for the event.

## Pack format note

Minecraft 26.x replaced `pack_format` with a `min_format`–`max_format` range. Our range covers 26.3 (format 97) through 26.4 (98–101+), with headroom up to 110. Check the final 26.4 number with F3 + V in-game and tighten `max_format` once it's known.

## Natural FX flipbooks and the experimental shader

- `tools/make_fx_hires.py` writes the 64 px flame (body + `flame_core`), CO2, smoke and mist flipbooks and their flat models. Run it after `make_fx_textures.py`.
- `resourcepack/nibiru_fx_glow_104/` and `nibiru_fx_glow_97/` are **overlays**: a core `item` shader that makes only our FX glow, for 26.4 and 26.3. They are declared in `resourcepack/pack.mcmeta`. Check every change with `tools/validate_shaders.py` before it ships ([STAGE-FX.md](STAGE-FX.md#glow-shader-in-the-server-pack)).
