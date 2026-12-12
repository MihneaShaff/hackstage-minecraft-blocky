package ro.nibiru.events.fx;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import ro.nibiru.events.api.fixture.FixtureType;
import ro.nibiru.events.fixture.OneShots;
import ro.nibiru.events.api.fx.EffectContext;
import ro.nibiru.events.api.fx.EffectService;
import ro.nibiru.events.util.Durations;

/**
 * Efectele de baza ale platformei. Fiecare primeste parametri din cue-ul show-ului
 * (vezi docs/EFFECTS.md pentru lista completa si valorile implicite).
 *
 * <p>Toate efectele sunt trimise doar jucatorilor din public (particule per jucator,
 * entitati vizibile doar lor), ca doua show-uri din zone diferite sa nu se amestece.
 */
public final class BuiltinEffects {

    /** Glyph-ul din fontul {@code nibiru:fx} care acopera tot ecranul (vezi resourcepack/). */
    private static final String FLASH_GLYPH = "";
    private static final Key FX_FONT = Key.key("nibiru", "fx");

    private BuiltinEffects() {
    }

    public static void registerAll(OneShots shots, EffectService effects) {
        effects.register("nibiru:flame_jet", ctx -> shots.play(FixtureType.FLAME, ctx));
        effects.register("nibiru:smoke_column", ctx -> smokeColumn(shots.start(), ctx));
        effects.register("nibiru:spark_fountain", ctx -> shots.play(FixtureType.SPARKULAR, ctx));
        effects.register("nibiru:confetti", ctx -> shots.play(FixtureType.CONFETTI, ctx));
        effects.register("nibiru:firework_burst", ctx -> fireworkBurst(shots.start(), ctx));
        effects.register("nibiru:laser", ctx -> shots.play(FixtureType.LASER, ctx));
        effects.register("nibiru:screen_flash", BuiltinEffects::screenFlash);
    }

    /** Coloana de fum care urca si se lateste. Parametri: height, duration, model. */
    private static void smokeColumn(FxRuntime.Run run, EffectContext ctx) {
        double height = ctx.number("height", 8);
        int duration = ticks(ctx, "duration", 80);
        String model = ctx.string("model", "nibiru:fx/smoke");
        Location base = ctx.origin();

        run.animate(duration, 3, tick -> {
            for (Player viewer : ctx.viewers()) {
                viewer.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, base, 0, 0, 1, 0, 0.08);
            }
            Sprites.spawn(run, base, model, ctx.viewers(), 1.0f, 3.5f, (float) height, 40);
        });
    }

    /** Artificie care explodeaza instant in punctul dat. Parametri: color, fade, shape, trail, flicker. */
    private static void fireworkBurst(FxRuntime.Run run, EffectContext ctx) {
        Location at = ctx.origin();
        if (at.getWorld() == null) {
            return;
        }
        FireworkEffect.Type shape;
        try {
            shape = FireworkEffect.Type.valueOf(ctx.string("shape", "BALL_LARGE").toUpperCase());
        } catch (IllegalArgumentException e) {
            shape = FireworkEffect.Type.BALL_LARGE;
        }
        FireworkEffect effect = FireworkEffect.builder()
                .with(shape)
                .withColor(Colors.parse(ctx.string("color", "#ff4fd8"), Color.FUCHSIA))
                .withFade(Colors.parse(ctx.string("fade", "#7a5cff"), Color.PURPLE))
                .trail(Boolean.parseBoolean(ctx.string("trail", "true")))
                .flicker(Boolean.parseBoolean(ctx.string("flicker", "false")))
                .build();

        Firework firework = run.spawn(() -> at.getWorld().spawn(at, Firework.class, entity -> {
            entity.setPersistent(false);
            entity.setVisibleByDefault(false);
            FireworkMeta meta = entity.getFireworkMeta();
            meta.addEffect(effect);
            meta.setPower(0);
            entity.setFireworkMeta(meta);
        }));
        if (firework == null) return;
        for (Player viewer : ctx.viewers()) {
            viewer.showEntity(run.plugin(), firework);
        }
        // Un tick mai tarziu, ca clientii sa fi primit deja entitatea.
        run.later(1, () -> { if (firework.isValid()) firework.detonate(); });
    }

    // ------------------------------------------------------------------ lumini

    /**
     * Flash pe tot ecranul (alb, sau orice culoare), folosind un glyph din resource pack.
     * Parametri: color, fade-in, stay, fade-out. Atentie: inlocuieste titlul afisat in acel moment.
     */
    private static void screenFlash(EffectContext ctx) {
        Color color = Colors.parse(ctx.string("color", "#ffffff"), Color.WHITE);
        Component glyph = Component.text(FLASH_GLYPH)
                .font(FX_FONT)
                .color(TextColor.color(color.asRGB()));
        Title title = Title.title(glyph, Component.empty(), Title.Times.times(
                Durations.ticks(ticks(ctx, "fade-in", 2)),
                Durations.ticks(ticks(ctx, "stay", 4)),
                Durations.ticks(ticks(ctx, "fade-out", 16))));
        for (Player viewer : ctx.viewers()) {
            viewer.showTitle(title);
        }
    }

    // ------------------------------------------------------------------ utilitare

    private static int ticks(EffectContext ctx, String key, int fallbackTicks) {
        Object raw = ctx.params().get(key);
        if (raw == null) {
            return fallbackTicks;
        }
        try {
            return Math.max(1, Durations.toTicks(raw));
        } catch (IllegalArgumentException e) {
            return fallbackTicks;
        }
    }

}
