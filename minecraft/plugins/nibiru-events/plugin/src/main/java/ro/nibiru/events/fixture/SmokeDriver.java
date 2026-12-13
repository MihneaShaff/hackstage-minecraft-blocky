package ro.nibiru.events.fixture;

import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;
import ro.nibiru.events.fx.FxRuntime;

final class SmokeDriver implements FixtureDriver {
    private final FxRuntime runtime;

    SmokeDriver(FxRuntime runtime) { this.runtime = runtime; }

    @Override public Set<String> actions() { return Set.of("fog", "haze", "puff"); }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        boolean low = action.flag("low", !action.action().equals("haze"));
        double radius = FxKit.bounded(action, "radius", 9, 0.5, 40);
        double density = FxKit.bounded(action, "density", 1, 0, 2);
        int duration = FxKit.ticks(action, "duration", "10s");
        var run = runtime.start(fixture.id());
        var cloud = FxKit.item(low ? "nibiru:fx/smoke" : "nibiru:fx/mist", null);
        var thin = FxKit.item("nibiru:fx/mist", null);
        var random = ThreadLocalRandom.current();
        int count = (int) Math.ceil((low ? 14 : 9) * density);
        for (int i = 0; i < count && run.remaining() > 0; i++) {
            double phase = random.nextDouble(Math.TAU);
            double distance = radius * Math.sqrt(random.nextDouble());
            Vector drift = FxKit.direction(phase * 180 / Math.PI, 0).multiply(distance);
            double level = low ? random.nextDouble(0.35, 0.95) : random.nextDouble(1, 6);
            ItemDisplay puff = FxKit.sprite(run, at, cloud, action);
            run.animate(duration, 10, age -> {
                double u = Math.min(1, (age + 10.0) / duration);
                double wave = Math.sin(phase + age * 0.025);
                double reach = 1 - Math.exp(-5 * u);
                Location point = at.clone().add(drift.clone().multiply(reach))
                        .add(wave, level * reach + (low ? 0 : u * 3), 0.6 * Math.cos(phase + 7 * u));
                double size = (low ? 7 : 10) * (0.25 + reach + wave * 0.12) * Math.min(1, (duration - age) / 30.0);
                if (low && duration - age < 32) puff.setItemStack(thin);
                FxKit.pose(puff, point, size, size * (low ? 0.26 : 0.7), wave * 0.09, 0, 10);
            });
        }
        run.later(duration, run::close);
    }
}
