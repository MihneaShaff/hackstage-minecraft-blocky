package ro.nibiru.events.fx;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntConsumer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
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

    public static void registerAll(Plugin plugin, EffectService effects) {
        effects.register("nibiru:flame_jet", ctx -> flameJet(plugin, ctx));
        effects.register("nibiru:smoke_column", ctx -> smokeColumn(plugin, ctx));
        effects.register("nibiru:spark_fountain", ctx -> sparkFountain(plugin, ctx));
        effects.register("nibiru:confetti", ctx -> confetti(plugin, ctx));
        effects.register("nibiru:firework_burst", ctx -> fireworkBurst(plugin, ctx));
        effects.register("nibiru:laser", ctx -> laser(plugin, ctx));
        effects.register("nibiru:screen_flash", BuiltinEffects::screenFlash);
    }

    // ------------------------------------------------------------------ pirotehnie

    /** Jet de flacari pe verticala (pyro de scena). Parametri: height, duration, model. */
    private static void flameJet(Plugin plugin, EffectContext ctx) {
        double height = ctx.number("height", 6);
        int duration = ticks(ctx, "duration", 30);
        String model = ctx.string("model", "nibiru:fx/flame");
        Location base = ctx.origin();

        for (Player viewer : ctx.viewers()) {
            viewer.playSound(base, Sound.ENTITY_BLAZE_SHOOT, 2f, 0.5f);
        }
        repeat(plugin, duration, tick -> {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (Player viewer : ctx.viewers()) {
                for (int i = 0; i < 6; i++) {
                    viewer.spawnParticle(Particle.FLAME, base, 0,
                            random.nextGaussian() * 0.05, 1, random.nextGaussian() * 0.05,
                            height / 12.0);
                }
            }
            if (tick % 2 == 0) {
                Sprites.spawn(plugin, base.clone().add(0, 0.5, 0), model, ctx.viewers(),
                        0.8f, 2.2f, (float) height * 0.8f, 10);
            }
        });
    }

    /** Coloana de fum care urca si se lateste. Parametri: height, duration, model. */
    private static void smokeColumn(Plugin plugin, EffectContext ctx) {
        double height = ctx.number("height", 8);
        int duration = ticks(ctx, "duration", 80);
        String model = ctx.string("model", "nibiru:fx/smoke");
        Location base = ctx.origin();

        repeat(plugin, duration, tick -> {
            if (tick % 3 != 0) {
                return;
            }
            for (Player viewer : ctx.viewers()) {
                viewer.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, base, 0, 0, 1, 0, 0.08);
            }
            Sprites.spawn(plugin, base, model, ctx.viewers(), 1.0f, 3.5f, (float) height, 40);
        });
    }

    /** Fantana de scantei reci. Parametri: height, duration. */
    private static void sparkFountain(Plugin plugin, EffectContext ctx) {
        double height = ctx.number("height", 4);
        int duration = ticks(ctx, "duration", 60);
        Location base = ctx.origin();

        repeat(plugin, duration, tick -> {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (Player viewer : ctx.viewers()) {
                for (int i = 0; i < 8; i++) {
                    viewer.spawnParticle(Particle.FIREWORK, base, 0,
                            random.nextGaussian() * 0.12, 1, random.nextGaussian() * 0.12,
                            height / 10.0);
                }
            }
        });
    }

    /** Ploaie de confetti colorate. Parametri: radius, height, duration, colors (lista hex). */
    private static void confetti(Plugin plugin, EffectContext ctx) {
        double radius = ctx.number("radius", 4);
        double height = ctx.number("height", 6);
        int duration = ticks(ctx, "duration", 40);
        List<Color> palette = palette(ctx);
        Location base = ctx.origin();

        repeat(plugin, duration, tick -> {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (int i = 0; i < 12; i++) {
                Location at = base.clone().add(
                        random.nextDouble(-radius, radius),
                        height * (1 - (double) tick / duration) + random.nextDouble(0, 1.5),
                        random.nextDouble(-radius, radius));
                Particle.DustOptions dust = new Particle.DustOptions(
                        palette.get(random.nextInt(palette.size())), 1.4f);
                for (Player viewer : ctx.viewers()) {
                    viewer.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, dust);
                }
            }
        });
    }

    /** Artificie care explodeaza instant in punctul dat. Parametri: color, fade, shape, trail, flicker. */
    private static void fireworkBurst(Plugin plugin, EffectContext ctx) {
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

        Firework firework = at.getWorld().spawn(at, Firework.class, entity -> {
            entity.setPersistent(false);
            entity.setVisibleByDefault(false);
            FireworkMeta meta = entity.getFireworkMeta();
            meta.addEffect(effect);
            meta.setPower(0);
            entity.setFireworkMeta(meta);
        });
        for (Player viewer : ctx.viewers()) {
            viewer.showEntity(plugin, firework);
        }
        // Un tick mai tarziu, ca clientii sa fi primit deja entitatea.
        plugin.getServer().getScheduler().runTaskLater(plugin, firework::detonate, 1L);
    }

    // ------------------------------------------------------------------ lumini

    /**
     * Laser care porneste din ancora si poate face "sweep" intre doua unghiuri.
     * Parametri: yaw, pitch, sweep-yaw, sweep-pitch, length, width, color, duration.
     */
    private static void laser(Plugin plugin, EffectContext ctx) {
        Location at = ctx.origin();
        if (at.getWorld() == null) {
            return;
        }
        float length = (float) ctx.number("length", 40);
        float width = (float) ctx.number("width", 0.08);
        float yaw = (float) ctx.number("yaw", at.getYaw());
        float pitch = (float) ctx.number("pitch", -20);
        float sweepYaw = (float) ctx.number("sweep-yaw", yaw);
        float sweepPitch = (float) ctx.number("sweep-pitch", pitch);
        int duration = ticks(ctx, "duration", 40);
        Color color = Colors.parse(ctx.string("color", "#00e5ff"), Color.AQUA);

        Location spawnAt = at.clone();
        spawnAt.setYaw(0);
        spawnAt.setPitch(0);
        BlockDisplay beam = at.getWorld().spawn(spawnAt, BlockDisplay.class, entity -> {
            entity.setPersistent(false);
            entity.setVisibleByDefault(false);
            entity.setBlock(Material.WHITE_CONCRETE.createBlockData());
            entity.setBrightness(new Display.Brightness(15, 15));
            entity.setGlowing(true);
            entity.setGlowColorOverride(color);
            entity.setViewRange(4f);
            entity.setTransformation(beamTransform(yaw, pitch, length, width));
        });
        for (Player viewer : ctx.viewers()) {
            viewer.showEntity(plugin, beam);
        }
        if (sweepYaw != yaw || sweepPitch != pitch) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (beam.isValid()) {
                    beam.setInterpolationDelay(0);
                    beam.setInterpolationDuration(duration);
                    beam.setTransformation(beamTransform(sweepYaw, sweepPitch, length, width));
                }
            }, 1L);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, beam::remove, duration + 1L);
    }

    /** Un bloc scalat intr-o "bara" lunga, rotita dupa yaw/pitch (grade, conventia Minecraft). */
    private static Transformation beamTransform(float yawDegrees, float pitchDegrees, float length, float width) {
        Quaternionf rotation = new Quaternionf()
                .rotateY((float) Math.toRadians(-yawDegrees))
                .rotateX((float) Math.toRadians(pitchDegrees));
        // Translatia centreaza bara pe ancora, rotita odata cu ea.
        Vector3f offset = new Vector3f(-width / 2f, -width / 2f, 0f).rotate(rotation);
        return new Transformation(offset, rotation, new Vector3f(width, width, length), new Quaternionf());
    }

    // ------------------------------------------------------------------ ecran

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

    private static List<Color> palette(EffectContext ctx) {
        Object raw = ctx.params().get("colors");
        if (raw instanceof List<?> list && !list.isEmpty()) {
            return list.stream().map(value -> Colors.parse(String.valueOf(value), Color.WHITE)).toList();
        }
        return List.of(Color.fromRGB(0xff4fd8), Color.fromRGB(0x7a5cff), Color.fromRGB(0xffd166), Color.WHITE);
    }

    /** Ruleaza actiunea in fiecare tick, de {@code ticks} ori. */
    private static void repeat(Plugin plugin, int ticks, IntConsumer action) {
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (tick >= ticks) {
                    cancel();
                    return;
                }
                action.accept(tick++);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
