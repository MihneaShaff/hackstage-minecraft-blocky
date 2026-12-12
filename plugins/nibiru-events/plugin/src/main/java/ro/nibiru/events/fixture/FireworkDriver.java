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
import org.bukkit.plugin.Plugin;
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
 * (forma vanilla, suprascrie shell-ul), height (implicit 40), flight, color / colors, fade, spread, sound.
 */
final class FireworkDriver implements FixtureDriver {

    private static final int DEFAULT_FLIGHT_TICKS = 28;
    private static final List<String> SHELLS = List.of(
            "peony", "chrysanthemum", "willow", "palm", "ring", "crossette", "strobe", "crackle", "salute");

    private final Plugin plugin;

    FireworkDriver(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Set<String> actions() {
        return Set.of("launch", "comet", "mine");
    }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        switch (action.action()) {
            case "launch" -> launch(at, action, true);
            case "comet" -> launch(at, action, false);
            case "mine" -> mine(at, action);
            default -> throw new IllegalArgumentException("Actiune necunoscuta pentru artificii: " + action.action());
        }
    }

    // ------------------------------------------------------------------ lansare

    private void launch(Location at, FixtureAction action, boolean burst) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double height = action.number("height", 40);
        double spread = action.number("spread", 0);
        int flight = flightTicks(action);
        Location base = at.clone().add(0, 0.5, 0);
        Location top = base.clone().add(
                spread > 0 ? random.nextDouble(-spread, spread) : 0,
                height,
                spread > 0 ? random.nextDouble(-spread, spread) : 0);
        var viewers = action.viewers();
        List<Color> colors = colors(action);

        FxKit.sound(plugin, viewers, base, action.string("launch-sound", "nibiru:fx.firework_launch"),
                (float) action.number("volume", 6), 0.9f + random.nextFloat() * 0.2f, true);

        Vector path = top.toVector().subtract(base.toVector());
        FxKit.repeat(plugin, flight, tick -> {
            double t = (tick + 1) / (double) flight;
            double eased = 1 - (1 - t) * (1 - t); // racheta incetineste spre varf
            Location position = base.clone().add(path.clone().multiply(eased));
            for (Player viewer : viewers) {
                viewer.spawnParticle(Particle.FIREWORK, position, 2, 0.03, 0.03, 0.03, 0.01);
                viewer.spawnParticle(Particle.SMALL_FLAME, position, 1, 0.02, 0.02, 0.02, 0.0);
            }
        });

        if (burst) {
            String shell = action.string("shell", "peony").toLowerCase(Locale.ROOT);
            FxKit.later(plugin, flight, () -> burst(shell, top, colors, action));
        } else {
            FxKit.later(plugin, flight, () -> {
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

    private void burst(String shell, Location top, List<Color> colors, FixtureAction action) {
        var viewers = action.viewers();
        Color fade = action.params().containsKey("fade") ? Colors.parse(action.string("fade", null), null) : null;
        String shape = action.string("shape", "");
        FxKit.flash(viewers, top, colors.getFirst());

        if (!shape.isBlank()) {
            vanilla(top, viewers, parseShape(shape), colors, fade, action.flag("trail", true), action.flag("flicker", false));
            return;
        }
        switch (shell) {
            case "peony" -> vanilla(top, viewers, FireworkEffect.Type.BALL_LARGE, colors, fade, false, false);
            case "chrysanthemum" -> vanilla(top, viewers, FireworkEffect.Type.BALL_LARGE, colors, fade, true, false);
            case "willow" -> {
                List<Color> gold = action.params().containsKey("color") || action.params().containsKey("colors")
                        ? colors : List.of(Color.fromRGB(0xffc640), Color.fromRGB(0xff9a1f));
                vanilla(top, viewers, FireworkEffect.Type.BALL_LARGE, gold, Color.fromRGB(0x7a3d00), true, false);
                willowTrails(top, viewers, gold.getFirst());
            }
            case "palm" -> vanilla(top, viewers, FireworkEffect.Type.BURST, colors, fade, true, false);
            case "ring" -> {
                vanilla(top, viewers, FireworkEffect.Type.BALL, colors, fade, false, false);
                ring(top, viewers);
            }
            case "crossette" -> {
                vanilla(top, viewers, FireworkEffect.Type.BALL, colors, fade, true, false);
                FxKit.later(plugin, 7, () -> {
                    double angle = ThreadLocalRandom.current().nextDouble(Math.PI);
                    for (int i = 0; i < 4; i++) {
                        double a = angle + i * Math.PI / 2;
                        Location split = top.clone().add(Math.cos(a) * 7, -1.5, Math.sin(a) * 7);
                        vanilla(split, viewers, FireworkEffect.Type.BALL, colors, fade, true, true);
                    }
                });
            }
            case "strobe" -> vanilla(top, viewers, FireworkEffect.Type.BALL_LARGE, colors, fade, false, true);
            case "crackle" -> {
                vanilla(top, viewers, FireworkEffect.Type.BURST, colors, fade, true, true);
                FxKit.later(plugin, 12, () -> FxKit.sound(plugin, viewers, top, "nibiru:fx.firework_crackle",
                        (float) action.number("volume", 6), 1f, true));
            }
            case "salute" -> {
                for (Player viewer : viewers) {
                    viewer.spawnParticle(Particle.EXPLOSION, top, 3, 0.5, 0.5, 0.5, 0);
                }
                FxKit.sound(plugin, viewers, top, "nibiru:fx.firework_salute", (float) action.number("volume", 10), 1f, true);
            }
            default -> throw new IllegalArgumentException("Shell necunoscut: '" + shell + "'. Shell-uri: " + SHELLS);
        }
    }

    /** Explozie vanilla: o entitate Firework ascunsa de restul lumii, detonata imediat. Clientul simuleaza stelele. */
    private void vanilla(Location at, Collection<? extends Player> viewers, FireworkEffect.Type type,
                         List<Color> colors, Color fade, boolean trail, boolean flicker) {
        if (at.getWorld() == null) {
            return;
        }
        FireworkEffect.Builder effect = FireworkEffect.builder().with(type).withColor(colors).trail(trail).flicker(flicker);
        if (fade != null) {
            effect.withFade(fade);
        }
        FireworkEffect built = effect.build();
        Firework firework = at.getWorld().spawn(at, Firework.class, entity -> {
            entity.setPersistent(false);
            entity.setVisibleByDefault(false);
            FireworkMeta meta = entity.getFireworkMeta();
            meta.addEffect(built);
            meta.setPower(0);
            entity.setFireworkMeta(meta);
        });
        for (Player viewer : viewers) {
            viewer.showEntity(plugin, firework);
        }
        FxKit.later(plugin, 1, () -> {
            if (firework.isValid()) {
                firework.detonate();
            }
        });
    }

    /** Salcie: dupa explozie, scantei aurii care cad incet, ca ramurile unei salcii. */
    private void willowTrails(Location top, Collection<? extends Player> viewers, Color color) {
        Particle.DustTransition dust = new Particle.DustTransition(color, Color.fromRGB(0x5a2a00), 1.3f);
        FxKit.repeat(plugin, 50, tick -> {
            if (tick % 2 != 0) {
                return;
            }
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
    private void mine(Location at, FixtureAction action) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Location base = at.clone().add(0, 0.5, 0);
        double height = action.number("height", 18);
        var viewers = action.viewers();
        FxKit.sound(plugin, viewers, base, action.string("sound", "nibiru:fx.firework_launch"),
                (float) action.number("volume", 6), 0.7f, true);
        for (int i = 0; i < 36; i++) {
            Vector dir = new Vector(random.nextGaussian() * 0.25, 1, random.nextGaussian() * 0.25).normalize();
            FxKit.jet(viewers, Particle.FIREWORK, base, dir, height / 22.0 * (0.7 + random.nextDouble() * 0.5));
        }
        List<Color> colors = colors(action);
        FxKit.later(plugin, 10, () -> vanilla(base.clone().add(0, height * 0.6, 0), viewers,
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
