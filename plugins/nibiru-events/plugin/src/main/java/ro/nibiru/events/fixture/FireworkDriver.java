package ro.nibiru.events.fixture;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import ro.nibiru.events.fx.FxRuntime;
import ro.nibiru.events.fx.FxRuntime.Run;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;
import ro.nibiru.events.fx.Colors;

/**
 * Rampa de artificii. O lansare are doua parti: urcarea (dara de scantei cu incetinire, ca o racheta reala)
 * si explozia ("shell"-ul), compusa din exploziile vanilla (simulate de client, foarte ieftine) plus
 * particule proprii pentru formele pe care vanilla nu le are (salcie, inel, crossette).
 *
 * <p><b>Pe beat:</b> o artificie trebuie lansata inainte de beat. Pune {@code lead: 1.4s} pe cue: show-ul
 * porneste lansarea cu 1.4s mai devreme, iar driverul foloseste exact acel timp de zbor, deci explozia
 * cade pe beat-ul scris in {@code beat:}.
 *
 * <p>Actiuni: {@code launch}, {@code comet} (doar dara), {@code mine} (jerba de la sol).
 * Parametri: shell (peony, chrysanthemum, willow, palm, ring, crossette, strobe, crackle, salute), shape
 * (forma vanilla, suprascrie shell-ul), height (implicit 44), forward (blocuri spre directia ancorei, implicit 0), diameter (20-40), flight, color / colors, fade, spread, sound.
 */
final class FireworkDriver implements FixtureDriver {

    private static final int DEFAULT_FLIGHT_TICKS = 28;
    private static final List<String> SHELLS = List.of(
            "peony", "chrysanthemum", "willow", "palm", "ring", "heart", "nibiru", "crossette", "strobe", "crackle", "salute");

    private final FxRuntime runtime;

    FireworkDriver(FxRuntime runtime) {
        this.runtime = runtime;
    }

    @Override
    public Set<String> actions() {
        return Set.of("launch", "comet", "mine");
    }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        Run run = runtime.start(fixture.id());
        switch (action.action()) {
            case "launch" -> launch(run, at, action, true);
            case "comet" -> launch(run, at, action, false);
            case "mine" -> mine(run, at, action);
            default -> throw new IllegalArgumentException("Actiune necunoscuta pentru artificii: " + action.action());
        }
    }

    // ------------------------------------------------------------------ lansare

    private void launch(Run run, Location at, FixtureAction action, boolean burst) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double height = action.number("height", burst ? 44 : 40);
        double spread = action.number("spread", 0);
        double forward = action.number("forward", 0); // burst moved toward where the anchor faces (the audience)
        int flight = flightTicks(action);
        Location base = at.clone().add(0, 0.5, 0);
        double yaw = Math.toRadians(at.getYaw());
        Location top = base.clone().add(
                (spread > 0 ? random.nextDouble(-spread, spread) : 0) - Math.sin(yaw) * forward,
                height,
                (spread > 0 ? random.nextDouble(-spread, spread) : 0) + Math.cos(yaw) * forward);
        var viewers = action.viewers();
        List<Color> colors = colors(action);

        FxKit.sound(run, viewers, base, action.string("launch-sound", "nibiru:fx.firework_launch"),
                (float) action.number("volume", 6), 0.9f + random.nextFloat() * 0.2f, true);

        Vector path = top.toVector().subtract(base.toVector());
        var comet = FxKit.sprite(run, base, FxKit.item("nibiru:fx/burst_comet", Color.fromRGB(0xffdd94)), action);
        if (comet != null) {
            comet.setViewRange(8);
            run.later(flight, comet::remove);
        }
        run.animate(flight, 1, tick -> {
            double t = (tick + 1) / (double) flight;
            double eased = 1 - (1 - t) * (1 - t); // racheta incetineste spre varf
            Location position = base.clone().add(path.clone().multiply(eased));
            if (comet != null) {
                double length = 4 + 12 * (1 - t);
                FxKit.pose(comet, position.clone().subtract(0, length * .36, 0), 9, length, 0, 0, 1);
            }
            for (Player viewer : viewers) {
                viewer.spawnParticle(Particle.FIREWORK, position, 2, 0.03, 0.03, 0.03, 0.01);
                viewer.spawnParticle(Particle.SMALL_FLAME, position, 1, 0.02, 0.02, 0.02, 0.0);
            }
        });

        if (burst) {
            String shell = action.string("shell", "peony").toLowerCase(Locale.ROOT);
            run.later(flight, () -> burst(run, shell, top, colors, action));
        } else {
            run.later(flight, () -> {
                for (Player viewer : viewers) {
                    viewer.spawnParticle(Particle.ELECTRIC_SPARK, top, 30, 0.8, 0.8, 0.8, 0.05);
                }
            });
        }
    }

    /** Timpul de zbor: {@code flight} explicit, altfel {@code lead}-ul cue-ului (ca explozia sa cada pe beat). */
    private static int flightTicks(FixtureAction action) {
        if (action.params().containsKey("flight")) {
            return FxKit.ticks(action, "flight", "1.4s");
        }
        double lead = action.number("_lead_ms", 0);
        return lead > 0 ? Math.max(1, (int) Math.round(lead / 50.0)) : DEFAULT_FLIGHT_TICKS;
    }

    // ------------------------------------------------------------------ explozii

    private void burst(Run run, String shell, Location top, List<Color> colors, FixtureAction action) {
        var viewers = action.viewers();
        Color fade = action.params().containsKey("fade") ? Colors.parse(action.string("fade", null), null) : null;
        String shape = action.string("shape", "");
        FxKit.flash(viewers, top, colors.getFirst());

        if (!shape.isBlank()) {
            vanilla(run, top, viewers, parseShape(shape), colors, fade, action.flag("trail", true), action.flag("flicker", false));
            return;
        }
        if (!SHELLS.contains(shell)) throw new IllegalArgumentException("Shell necunoscut: " + shell);
        Color tint = shell.equals("willow") && !action.params().containsKey("color")
                && !action.params().containsKey("colors") ? Color.fromRGB(0xffc640) : colors.getFirst();
        sky(run, top, Burst.of(shell, action.number("diameter", 34)), tint, action);
        FxKit.sound(run, viewers, top, action.string("sound", "minecraft:entity.firework_rocket.large_blast_far"),
                (float) action.number("volume", 12), 1f, true);
        switch (shell) {
            case "peony" -> vanilla(run, top, viewers, FireworkEffect.Type.BALL_LARGE, colors, fade, false, false);
            case "chrysanthemum" -> vanilla(run, top, viewers, FireworkEffect.Type.BALL_LARGE, colors, fade, true, false);
            case "willow" -> {
                List<Color> gold = action.params().containsKey("color") || action.params().containsKey("colors")
                        ? colors : List.of(Color.fromRGB(0xffc640), Color.fromRGB(0xff9a1f));
                vanilla(run, top, viewers, FireworkEffect.Type.BALL_LARGE, gold, Color.fromRGB(0x7a3d00), true, false);
                willowTrails(run, top, viewers, gold.getFirst());
            }
            case "palm" -> vanilla(run, top, viewers, FireworkEffect.Type.BURST, colors, fade, true, false);
            case "heart", "nibiru" -> {
                List<Color> pink = action.strings("colors").isEmpty() && action.strings("color").isEmpty()
                        ? List.of(Color.fromRGB(0xff5fb0), Color.fromRGB(0xe03ac8), Color.WHITE) : colors;
                if (shell.equals("heart")) {
                    heart(top, viewers, pink);
                    vanilla(run, top, viewers, FireworkEffect.Type.BALL, pink, fade, true, false);
                } else {
                    vanilla(run, top, viewers, FireworkEffect.Type.STAR, pink, Color.fromRGB(0x8a3ffc), true, true);
                    ring(top, viewers);
                }
            }
            case "ring" -> {
                vanilla(run, top, viewers, FireworkEffect.Type.BALL, colors, fade, false, false);
                ring(top, viewers);
            }
            case "crossette" -> {
                vanilla(run, top, viewers, FireworkEffect.Type.BALL, colors, fade, true, false);
                run.later(7, () -> {
                    double angle = ThreadLocalRandom.current().nextDouble(Math.PI);
                    for (int i = 0; i < 4; i++) {
                        double a = angle + i * Math.PI / 2;
                        Location split = top.clone().add(Math.cos(a) * 7, -1.5, Math.sin(a) * 7);
                        vanilla(run, split, viewers, FireworkEffect.Type.BALL, colors, fade, true, true);
                    }
                });
            }
            case "strobe" -> vanilla(run, top, viewers, FireworkEffect.Type.BALL_LARGE, colors, fade, false, true);
            case "crackle" -> {
                vanilla(run, top, viewers, FireworkEffect.Type.BURST, colors, fade, true, true);
                run.later(12, () -> FxKit.sound(run, viewers, top, "nibiru:fx.firework_crackle",
                        (float) action.number("volume", 6), 1f, true));
            }
            case "salute" -> {
                for (Player viewer : viewers) {
                    viewer.spawnParticle(Particle.EXPLOSION, top, 3, 0.5, 0.5, 0.5, 0);
                }
                vanilla(run, top, viewers, FireworkEffect.Type.BALL_LARGE, colors, fade, false, false);
            }
            default -> throw new IllegalArgumentException("Shell necunoscut: '" + shell + "'. Shell-uri: " + SHELLS);
        }
    }

    private void sky(Run run, Location top, Burst burst, Color tint, FixtureAction action) {
        String model = "nibiru:fx/burst_" + burst.sprite();
        var stars = FxKit.sprite(run, top, FxKit.item(model, tint), action);
        if (stars == null) return;
        stars.setViewRange(8);
        var flash = FxKit.sprite(run, top, FxKit.item("nibiru:fx/burst_flash", Color.WHITE), action);
        if (flash != null) {
            flash.setViewRange(8);
            flash.setTransformation(FxKit.scaled(12));
            run.later(2, () -> FxKit.pose(flash, top, .1, .1, 0, 0, 6));
            run.later(9, flash::remove);
        }
        run.animate(burst.ticks(), 2, tick -> {
            if (!stars.isValid()) return;
            var frame = burst.at(tick + 2);
            FxKit.pose(stars, top.clone().subtract(0, frame.drop(), 0), frame.width(), frame.height(), 0, 0, 2);
            if (tick >= burst.ticks() / 2) {
                double k = frame.brightness();
                stars.setItemStack(FxKit.item(model, Color.fromRGB((int) (k * tint.getRed()),
                        (int) (k * tint.getGreen()), (int) (k * tint.getBlue()))));
            }
        });
        run.later(burst.ticks(), stars::remove);
    }

    /** Explozie vanilla: o entitate Firework ascunsa de restul lumii, detonata imediat. Clientul simuleaza stelele. */
    private void vanilla(Run run, Location at, Collection<? extends Player> viewers, FireworkEffect.Type type,
                         List<Color> colors, Color fade, boolean trail, boolean flicker) {
        if (at.getWorld() == null) {
            return;
        }
        FireworkEffect.Builder effect = FireworkEffect.builder().with(type).withColor(colors).trail(trail).flicker(flicker);
        if (fade != null) {
            effect.withFade(fade);
        }
        FireworkEffect built = effect.build();
        Firework firework = run.spawn(() -> at.getWorld().spawn(at, Firework.class, entity -> {
            entity.setPersistent(false);
            entity.setVisibleByDefault(false);
            FireworkMeta meta = entity.getFireworkMeta();
            meta.addEffect(built);
            meta.setPower(0);
            entity.setFireworkMeta(meta);
        }));
        if (firework == null) return;
        for (Player viewer : viewers) {
            viewer.showEntity(run.plugin(), firework);
        }
        run.later(1, () -> {
            if (firework.isValid()) {
                firework.detonate();
            }
        });
    }

    /** Salcie: dupa explozie, scantei aurii care cad incet, ca ramurile unei salcii. */
    private void willowTrails(Run run, Location top, Collection<? extends Player> viewers, Color color) {
        Particle.DustTransition dust = new Particle.DustTransition(color, Color.fromRGB(0x5a2a00), 1.3f);
        run.animate(50, 2, tick -> {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            double radius = 4 + tick * 0.18;
            for (int i = 0; i < 8; i++) {
                Vector dir = new Vector(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize();
                Location point = top.clone().add(dir.multiply(radius)).add(0, -tick * 0.22, 0);
                for (Player viewer : viewers) {
                    viewer.spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, dust);
                }
            }
        });
    }

    private void heart(Location top, Collection<? extends Player> viewers, List<Color> palette) {
        Vector across = FxKit.direction(top.getYaw() + 90, 0);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24;
            double x = 16 * Math.pow(Math.sin(a), 3);
            double y = 13 * Math.cos(a) - 5 * Math.cos(2*a) - 2 * Math.cos(3*a) - Math.cos(4*a);
            Location point = top.clone().add(across.clone().multiply(x * 0.55)).add(0, y * 0.55, 0);
            var dust = new Particle.DustOptions(palette.get(i % palette.size()), 2.4f);
            for (Player viewer : viewers) viewer.spawnParticle(Particle.DUST, point, 3, 0.16, 0.16, 0.16, 0, dust);
        }
    }

    /** Inel: scantei care pleaca in cerc, intr-un plan putin inclinat. */
    private void ring(Location top, Collection<? extends Player> viewers) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double tilt = random.nextDouble(-0.6, 0.6);
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI * 2 / 40;
            Vector dir = new Vector(Math.cos(a), Math.sin(a) * tilt, Math.sin(a)).normalize();
            FxKit.jet(viewers, Particle.FIREWORK, top, dir, 0.55);
        }
    }

    // ------------------------------------------------------------------ jerba de la sol

    /** "Mine": o jerba de stele aruncata direct de la sol, in con. */
    private void mine(Run run, Location at, FixtureAction action) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location base = at.clone().add(0, 0.5, 0);
        double height = action.number("height", 18);
        var viewers = action.viewers();
        FxKit.sound(run, viewers, base, action.string("sound", "nibiru:fx.firework_launch"),
                (float) action.number("volume", 6), 0.7f, true);
        for (int i = 0; i < 36; i++) {
            Vector dir = new Vector(random.nextGaussian() * 0.25, 1, random.nextGaussian() * 0.25).normalize();
            FxKit.jet(viewers, Particle.FIREWORK, base, dir, height / 22.0 * (0.7 + random.nextDouble() * 0.5));
        }
        List<Color> colors = colors(action);
        run.later(10, () -> vanilla(run, base.clone().add(0, height * 0.6, 0), viewers,
                FireworkEffect.Type.BURST, colors, null, true, true));
    }

    // ------------------------------------------------------------------ utilitare

    private static List<Color> colors(FixtureAction action) {
        List<String> raw = action.strings("colors");
        if (raw.isEmpty()) {
            raw = action.strings("color");
        }
        List<Color> parsed = new ArrayList<>();
        for (String value : raw) {
            Color color = Colors.parse(value, null);
            if (color != null) {
                parsed.add(color);
            }
        }
        if (parsed.isEmpty()) {
            parsed.add(Color.fromRGB(0xff4fd8));
            parsed.add(Color.fromRGB(0x7a5cff));
        }
        return parsed;
    }

    private static FireworkEffect.Type parseShape(String shape) {
        try {
            return FireworkEffect.Type.valueOf(shape.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return FireworkEffect.Type.BALL_LARGE;
        }
    }
}
