package ro.nibiru.events.fixture;

import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;
import ro.nibiru.events.fx.FxRuntime;

final class SparkularDriver implements FixtureDriver {
    private final FxRuntime runtime;

    SparkularDriver(FxRuntime runtime) { this.runtime = runtime; }

    @Override public Set<String> actions() { return Set.of("fire", "fountain"); }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        int duration = FxKit.ticks(action, "duration", "3s");
        double height = FxKit.bounded(action, "height", 5, 0.5, 32);
        double power = FxKit.bounded(action, "intensity", 1, 0, 2);
        if (power == 0) return;
        var run = runtime.start(fixture.id());
        var viewers = action.viewers();
        Vector axis = FxKit.direction(at.getYaw() + action.number("yaw", 0), action.number("tilt", 0) - 90);
        run.animate(duration, 12, age -> FxKit.sound(run, viewers, at,
                action.string("sound", "nibiru:fx.firework_crackle"), (float) action.number("volume", 3), 1.6f, true));
        run.animate(duration, 1, age -> {
            var rng = ThreadLocalRandom.current();
            for (int i = 0; i < Math.ceil(3 * power); i++) {
                Vector spray = axis.clone().add(new Vector(rng.nextGaussian() * 0.13, 0, rng.nextGaussian() * 0.13));
                FxKit.jet(viewers, Particle.FIREWORK, at, spray, height * rng.nextDouble(0.07, 0.13));
            }
            Location peak = at.clone().add(axis.clone().multiply(height * rng.nextDouble(0.72, 1.05)));
            FxKit.jet(viewers, Particle.ELECTRIC_SPARK, peak, new Vector(rng.nextGaussian() * 0.4, -1,
                    rng.nextGaussian() * 0.4), 0.22);
            for (var player : viewers) player.spawnParticle(Particle.END_ROD, peak, (int) Math.ceil(4 * power),
                    0.45, 0.35, 0.45, 0.06);
        });
    }
}
