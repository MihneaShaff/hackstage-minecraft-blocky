package ro.nibiru.events.fixture;

import java.util.ArrayDeque;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;
import ro.nibiru.events.fx.FxRuntime;

final class Co2Driver implements FixtureDriver {
    private final FxRuntime runtime;

    Co2Driver(FxRuntime runtime) { this.runtime = runtime; }

    @Override public Set<String> actions() { return Set.of("blast"); }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        int duration = FxKit.ticks(action, "duration", "1.2s");
        double height = FxKit.bounded(action, "height", 9, 0.5, 48);
        double power = FxKit.bounded(action, "intensity", 1, 0, 2);
        if (power == 0) return;
        Vector axis = FxKit.direction(at.getYaw() + action.number("yaw", 0), action.number("tilt", 0) - 90);
        Location base = at.clone().add(0, 0.2, 0);
        var run = runtime.start(fixture.id());
        var viewers = action.viewers();
        var cloud = FxKit.item(action.string("model", "nibiru:fx/co2"), null);
        var mist = FxKit.item("nibiru:fx/mist", null);
        FxKit.sound(run, viewers, base, action.string("sound", "nibiru:fx.co2"),
                (float) action.number("volume", 5), 0.85f, true);
        // Retire puffs into a local pool. Even a long hold needs only one flight's worth of displays.
        var pool = new ArrayDeque<ItemDisplay>();
        run.animate(duration, 1, frame -> {
            // The textured puffs are the look; vanilla particles only add a little sparkle at the nozzle.
            if (frame % 3 == 0) FxKit.jet(viewers, Particle.SNOWFLAKE, base, axis, height / 12);
            var rng = ThreadLocalRandom.current();
            for (int i = 0; i < Math.ceil(power * 2); i++) {
                boolean reuse = !pool.isEmpty();
                ItemDisplay puff = reuse ? pool.removeFirst() : FxKit.sprite(run, base, cloud, action);
                if (puff == null) break;
                if (!puff.isValid()) continue;
                if (reuse) puff.setItemStack(cloud);
                double dx = rng.nextDouble(-1, 1), dz = rng.nextDouble(-1, 1);
                double reach = height * rng.nextDouble(0.8, 1.1);
                run.animate(22, 3, age -> {
                    double u = Math.min(1, (age + 3) / 11.0);
                    double bloom = (age + 3) / 22.0;
                    Location point = base.clone().add(axis.clone().multiply(reach * u))
                            .add(dx * bloom * 2, bloom, dz * bloom * 2);
                    if (age >= 13 && age < 17) puff.setItemStack(mist);
                    double w = (1.2 + bloom * 5.5) * Math.sqrt(power);
                    FxKit.pose(puff, point, w, w + 0.6, dx * bloom, 0, 3);
                });
                run.later(22, () -> {
                    if (puff.isValid()) {
                        FxKit.pose(puff, base, 0.01, 0.01, 0, 0, 0);
                        pool.addLast(puff);
                    }
                });
            }
        });
        run.later(duration + 38L, run::close);
        run.later(duration, () -> {
            for (int i = 0; i < 6; i++) {
                Location end = base.clone().add(FxKit.direction(i * 60, -4).multiply(4));
                FxKit.sprite(run, base, end, mist, viewers, 1.2f, 4, 36);
            }
            for (var viewer : viewers) {
                viewer.spawnParticle(Particle.CLOUD, base, 20, 1.8, 0.25, 1.8, 0.015);
                viewer.spawnParticle(Particle.SNOWFLAKE, base, 18, 1.5, 0.3, 1.5, 0.02);
            }
        });
    }
}
