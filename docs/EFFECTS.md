# Effects (stage FX)

> For real shows, use the stage **fixtures** (ten types with groups, presets and beat patterns): [STAGE-FX.md](STAGE-FX.md). The effects on this page are single shots, handy for quick moments and tests.

Reusable special effects with ids. Shows call them through the `fx` cue. Staff test them with `/ne fx <id>`, which plays the effect 4 blocks in front of you for everyone within 64 blocks.

Code: `BuiltinEffects`, `OneShots`, `FxRuntime`, `Sprites` · API: `EffectService`, `Effect`, `EffectContext`.

## How they look good in vanilla Minecraft

| Technique | Used by | How |
|---|---|---|
| **Sprites**: textured, animated, camera-facing display entities | `flame_jet`, `smoke_column` | An `ItemDisplay` shows an item whose `item_model` points at a texture in our pack (`nibiru:fx/flame`). It uses `billboard: center` and full brightness. Client-side interpolation grows and lifts it smoothly at 60+ FPS. The textures are animated with `.png.mcmeta`. |
| **Glyph overlays**: a font character that covers the screen | `screen_flash` | The `nibiru:fx` font maps `` to a white rectangle that is huge on screen. Sent as a title with a text color, it becomes a colored flash or fade-to-black. |
| **Layered beam** | `laser` | Item displays form a tinted halo around a bright core. A dot marks the first block hit. Rotation interpolation keeps the source fixed. |
| **Vanilla particles** (per player) | all | Particle layers for density: flame, signal smoke, firework sparks, colored dust. |
| **Fireworks** | `firework_burst` | Real firework entities, visible only to the audience, detonated instantly. |

All effects are **audience-only**: entities spawn hidden and are shown with `showEntity`, and particles go per player. Nothing persists in the world, because `setPersistent(false)` is set and entities are removed after their lifetime.

## Built-in effects

Durations accept the [show time formats](SHOW-ENGINE.md#time-formats). Colors are hex (`"#ff4fd8"`).

| Id | Parameters (default) | Description |
|---|---|---|
| `nibiru:flame_jet` | `height` (6), `duration` (1.5s), `model` (`nibiru:fx/flame`) | Stacked animated flame, sparks, a short light flash and a smoke puff. Accepts `style`, `color`, `width`, `tilt`, `yaw` and `intensity`. |
| `nibiru:smoke_column` | `height` (8), `duration` (4s), `model` (`nibiru:fx/smoke`) | Rising, widening smoke column. |
| `nibiru:spark_fountain` | `height` (4), `duration` (3s) | Cold-spark fountain with a crackle. Accepts `intensity`, `tilt` and `yaw`. |
| `nibiru:confetti` | `radius` (4), `height` (6), `duration` (2s), `colors` (list; Nibiru pink, violet, gold, white) | Tumbling paper launched into the air. `spread` overrides `radius`. Set `count` up to 150. |
| `nibiru:firework_burst` | `color` (#ff4fd8), `fade` (#7a5cff), `shape` (`BALL_LARGE`; also `BALL`, `STAR`, `BURST`, `CREEPER`), `trail` (true), `flicker` (false) | One firework exploding at the anchor. |
| `nibiru:laser` | `yaw` (anchor yaw), `pitch` (−20), `sweep-yaw`, `sweep-pitch`, `length` (40), `width` (0.08), `color` (#00e5ff), `duration` (2s) | Laser beam from the anchor. It sweeps when `sweep-*` differs from the start angle. In Minecraft, yaw 180 faces north, toward the main stage audience, and a positive pitch points down. |
| `nibiru:screen_flash` | `color` (#ffffff), `fade-in` (2t), `stay` (4t), `fade-out` (16t) | Full-screen flash or fade. Use black for scene cuts. **Replaces the current title.** |

## Adding an effect

**From Java**, in this plugin or any plugin that depends on NibiruEvents:

```java
NibiruEvents.api().effects().register("nibiru:co2_jet", ctx -> {
    double height = ctx.number("height", 5);
    for (Player p : ctx.viewers()) {
        p.spawnParticle(Particle.CLOUD, ctx.origin(), 0, 0, 1, 0, height / 10);
    }
});
```

**For a new textured sprite effect:**

1. Add the texture under `resourcepack/assets/nibiru/textures/item/fx/<name>.png`, plus `.png.mcmeta` if it's animated.
2. Add `models/item/fx/<name>.json` and `items/fx/<name>.json` (copy the flame ones).
3. Call `Sprites.spawn(run, location, "nibiru:fx/<name>", viewers, startScale, endScale, rise, lifeTicks)` with the current `FxRuntime.Run`.
4. Document it in the table above and in [RESOURCE-PACK.md](RESOURCE-PACK.md).

## More stage gear

Use a [fixture cue](STAGE-FX.md#cue) for CO2, streamer ribbons, water arcs, low fog, haze, moving heads and shaped fireworks. For example, `/ne fixture fountains arc` tests the water row. `/ne preset parade` fires paper and ribbons together.

## Performance notes

Single shots and fixtures share a limit of 600 live FX entities and 150 per burst. `/ne blackout` cancels pending animations and removes live FX entities, including single shots. Already emitted particles finish on the client. Reduce `count` or stagger the cues when several cannons overlap.
