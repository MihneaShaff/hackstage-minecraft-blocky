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
 * Jet de CO2 (cryo): coloana alba, densa, care tasneste sus cu un suierat si se risipeste ca o ceata rece.
 * Facut din sprite-uri {@code nibiru:fx/co2} care se umfla, particule CLOUD/SNOWFLAKE directionale si
 * ceata care ramane jos dupa jet.
 *
 * <p>Actiune: {@code blast}. Parametri: duration (implicit 1.2s), height (9), tilt (grade spre public),
 * yaw (grade, fata de directia ancorei), model, sound, volume.
 */
final class Co2Driver implements FixtureDriver {

    private final Plugin plugin;

    Co2Driver(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Set<String> actions() {
        return Set.of("blast");
    }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        int duration = FxKit.ticks(action, "duration", "1.2s");
        double height = action.number("height", 9);
        double tilt = action.number("tilt", 0);
        Vector direction = FxKit.direction(at.getYaw() + action.number("yaw", 0), -90 + tilt).normalize();
        Location base = at.clone().add(0, 0.2, 0);
        ItemStack cloud = FxKit.item(action.string("model", "nibiru:fx/co2"), null);
        var viewers = action.viewers();

        FxKit.sound(plugin, viewers, base, action.string("sound", "nibiru:fx.co2"),
                (float) action.number("volume", 4), 1f, true);

        FxKit.repeat(plugin, duration, tick -> {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (int i = 0; i < 4; i++) {
                Vector jitter = direction.clone().add(new Vector(
                        random.nextGaussian() * 0.06, 0, random.nextGaussian() * 0.06));
                FxKit.jet(viewers, Particle.CLOUD, base, jitter, height / 9.0);
            }
            FxKit.jet(viewers, Particle.SNOWFLAKE, base, direction, height / 12.0);
            Location end = base.clone().add(direction.clone().multiply(height * (0.8 + random.nextDouble() * 0.3)))
                    .add(random.nextGaussian() * 0.5, 0, random.nextGaussian() * 0.5);
            FxKit.sprite(plugin, base, end, cloud, viewers, 0.7f, 3.4f + random.nextFloat() * 0.8f, 12);
        });

        // Ceata rece care se lasa dupa jet.
        FxKit.later(plugin, duration, () -> {
            for (Player viewer : viewers) {
                viewer.spawnParticle(Particle.POOF, base, 24, 1.6, 0.3, 1.6, 0.01);
                viewer.spawnParticle(Particle.CLOUD, base.clone().add(0, 0.5, 0), 12, 2.0, 0.4, 2.0, 0.005);
            }
        });
    }
}
