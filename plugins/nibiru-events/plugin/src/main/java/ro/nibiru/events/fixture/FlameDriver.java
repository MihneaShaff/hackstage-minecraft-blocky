package ro.nibiru.events.fixture;

import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;

/**
 * Aruncator de flacari (ca unitatile "flame jet" de la festivaluri). Un jet este facut din:
 * <ul>
 *   <li>sprite-uri animate din pack ({@code nibiru:fx/flame}) care urca si se umfla - corpul flacarii;</li>
 *   <li>particule FLAME directionale - miezul;</li>
 *   <li>o lumina reala (bloc {@code light} trimis doar publicului) - flacara lumineaza scena;</li>
 *   <li>sunetul {@code nibiru:fx.flame_burst}, intarziat cu distanta (viteza sunetului);</li>
 *   <li>un nor de fum la final.</li>
 * </ul>
 *
 * <p>Actiuni: {@code fire} (rafala scurta, 0.6s) si {@code hold} (flacara tinuta, 3s).
 * Parametri: height, duration, tilt (grade spre public), model, smoke-model, sound, volume, light.
 */
final class FlameDriver implements FixtureDriver {

    private final Plugin plugin;
    private final FakeLights lights;

    FlameDriver(Plugin plugin, FakeLights lights) {
        this.plugin = plugin;
        this.lights = lights;
    }

    @Override
    public Set<String> actions() {
        return Set.of("fire", "hold");
    }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        boolean hold = action.action().equals("hold");
        int duration = FxKit.ticks(action, "duration", hold ? "3s" : "0.6s");
        double height = action.number("height", 7);
        double tilt = action.number("tilt", 0);
        Vector direction = FxKit.direction(at.getYaw(), -90 + tilt).normalize();
        Location base = at.clone().add(0, 0.3, 0);
        Location top = base.clone().add(direction.clone().multiply(height));
        ItemStack flame = FxKit.item(action.string("model", "nibiru:fx/flame"), null);
        ItemStack smoke = FxKit.item(action.string("smoke-model", "nibiru:fx/smoke"), null);
        var viewers = action.viewers();

        FxKit.sound(plugin, viewers, base, action.string("sound", "nibiru:fx.flame_burst"),
                (float) action.number("volume", 4), 0.9f + ThreadLocalRandom.current().nextFloat() * 0.2f, true);
        String lightKey = fixture.id() + "#flame";
        lights.set(lightKey, base.clone().add(0, 1.5, 0), (int) action.number("light", 15), viewers);

        FxKit.repeat(plugin, duration, tick -> {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (int i = 0; i < 5; i++) {
                Vector jitter = direction.clone().add(new Vector(
                        random.nextGaussian() * 0.04, 0, random.nextGaussian() * 0.04));
                FxKit.jet(viewers, Particle.FLAME, base, jitter, height / 11.0);
            }
            // Corpul flacarii: un sprite nou la fiecare tick, care urca si se umfla in ~0.45s.
            Location end = base.clone().add(direction.clone().multiply(height * (0.75 + random.nextDouble() * 0.25)))
                    .add(random.nextGaussian() * 0.3, 0, random.nextGaussian() * 0.3);
            FxKit.sprite(plugin, base, end, flame, viewers, 0.9f, 2.6f + random.nextFloat(), 9);
        });

        FxKit.later(plugin, duration, () -> {
            FxKit.sprite(plugin, top, top.clone().add(0, 3, 0), smoke, viewers, 2f, 5f, 30);
            for (Player viewer : viewers) {
                viewer.spawnParticle(Particle.LARGE_SMOKE, top, 6, 0.6, 0.6, 0.6, 0.02);
            }
        });
        FxKit.later(plugin, duration + 4L, () -> lights.clear(lightKey));
    }

    @Override
    public void reset(Fixture fixture) {
        lights.clearPrefix(fixture.id() + "#");
    }
}
