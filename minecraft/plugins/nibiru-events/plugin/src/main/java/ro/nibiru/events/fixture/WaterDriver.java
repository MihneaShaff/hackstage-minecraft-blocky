package ro.nibiru.events.fixture;

import java.util.Set;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;
import ro.nibiru.events.fx.FxRuntime;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.fx.Colors;

final class WaterDriver implements FixtureDriver {
    private final FxRuntime runtime;

    WaterDriver(FxRuntime runtime) { this.runtime = runtime; }

    @Override public Set<String> actions() { return Set.of("jet", "arc"); }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        int duration = FxKit.ticks(action, "duration", "3s");
        double height = FxKit.bounded(action, "height", 7, 0.5, 32);
        double tilt = FxKit.bounded(action, "tilt", action.action().equals("arc") ? 24 : 0, -55, 55);
        double range = 4 * height * Math.tan(Math.toRadians(tilt));
        double width = FxKit.bounded(action, "width", 0.65, 0.1, 4);
        Vector forward = FxKit.direction(at.getYaw() + action.number("yaw", 0), 0);
        int n = Math.clamp((int) Math.ceil(height * 2 + Math.abs(range) / 2), 8, 32);
        var run = runtime.start(fixture.id());
        var water = FxKit.item("nibiru:fx/water", Colors.parse(action.string("color", null), Color.WHITE));
        FxKit.sound(run, action.viewers(), at, action.string("sound", "nibiru:fx.water"),
                (float) action.number("volume", 3), 1.1f, true);
        Location previous = at;
        boolean column = Math.abs(range) < 0.1;
        for (int i = 1; i <= n; i++) {
            double u = (double) i / n * (column ? 0.5 : 1);
            Location point = at.clone().add(forward.clone().multiply(u * range)).add(0, 4 * height * u * (1 - u), 0);
            Vector step = point.toVector().subtract(previous.toVector());
            Location center = previous.clone().add(step.clone().multiply(0.5));
            previous = point;
            float w = (float) (width * (0.75 + 0.7 * u));
            var rotation = new Quaternionf().rotationTo(0, 1, 0, (float) step.getX(), (float) step.getY(), (float) step.getZ());
            var transform = new Transformation(new Vector3f(), rotation,
                    new Vector3f(w, (float) step.length() * 1.15f, w), new Quaternionf());
            int delay = (int) (u * 16);
            run.later(delay, () -> {
                ItemDisplay segment = FxKit.display(run, center, water, action.viewers(), Display.Billboard.FIXED, transform);
                if (segment != null) run.later(duration, segment::remove);
            });
        }
        Location splash = column ? at : previous;
        run.later(column ? 8 : 16, () -> run.animate(duration, 2, frame -> {
            for (var player : action.viewers()) {
                player.spawnParticle(Particle.SPLASH, splash, 16, 0.5, 0.15, 0.5, 0.22);
                player.spawnParticle(Particle.FALLING_WATER, at.clone().add(forward.clone().multiply(range / 2))
                        .add(0, height, 0), 6, 0.4, 0.25, 0.4, 0.01);
            }
        }));
    }
}
