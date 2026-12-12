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
import java.util.List;
import org.bukkit.Color;
import ro.nibiru.events.fx.Colors;

final class PaperDriver implements FixtureDriver {
    private final FxRuntime runtime;
    private final boolean ribbon;

    PaperDriver(FxRuntime runtime, boolean ribbon) {
        this.runtime = runtime;
        this.ribbon = ribbon;
    }

    @Override public Set<String> actions() { return Set.of("fire", "burst"); }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        int life = FxKit.ticks(action, "duration", ribbon ? "7s" : "6s");
        double height = FxKit.bounded(action, "height", 10, 0.5, 48);
        double spread = FxKit.bounded(action, "spread", 7, 0, 32);
        double lean = Math.tan(Math.toRadians(FxKit.bounded(action, "tilt", 14, -65, 65)));
        double yaw = at.getYaw() + action.number("yaw", 0);
        Vector forward = FxKit.direction(yaw, 0);
        Vector side = FxKit.direction(yaw + 90, 0);
        var run = runtime.start(fixture.id());
        int count = PaperFlight.count((int) action.number("count", action.number("pieces", ribbon ? 18 : 72)), run.remaining());
        if (count == 0) return;
        var colors = action.strings("colors");
        if (colors.isEmpty()) colors = List.of("#ff5fb0", "#43e0ff", "#8a3ffc", "#f5b014", "white");
        String model = ribbon ? "nibiru:fx/streamer" : "nibiru:fx/confetti";
        var palette = colors.stream().limit(32).map(c -> FxKit.item(model, Colors.parse(c, Color.WHITE))).toList();
        var rng = ThreadLocalRandom.current();
        FxKit.sound(run, action.viewers(), at, action.string("sound", "nibiru:fx.paper"),
                (float) action.number("volume", 4), ribbon ? 0.8f : 1.1f, true);
        for (int i = 0; i < count; i++) {
            double angle = rng.nextDouble(Math.TAU);
            double distance = spread * Math.sqrt(rng.nextDouble());
            double peak = height * rng.nextDouble(0.72, 1.12);
            var path = new PaperFlight(distance * Math.cos(angle), peak * lean + distance * Math.sin(angle), peak, angle);
            ItemDisplay paper = FxKit.sprite(run, at, palette.get(i % palette.size()), action);
            if (paper == null) break;
            double size = rng.nextDouble(0.75, 1.18);
            int end = Math.max(1, (int) (life * rng.nextDouble(0.86, 1.08)));
            run.animate(end, 4, age -> {
                var pose = path.at((age + 4.0) / end);
                Location point = at.clone().add(side.clone().multiply(pose.x()))
                        .add(forward.clone().multiply(pose.z())).add(0, pose.y(), 0);
                double scale = size * Math.min(1, (end - age) / 10.0);
                FxKit.pose(paper, point, scale * (ribbon ? 1.35 : 0.52),
                        scale * (ribbon ? 4 * pose.unfurl() : 0.52),
                        pose.roll() + (ribbon ? 0 : angle), ribbon ? pose.spin() * 0.3 : pose.spin(), 4);
            });
            run.later(end, paper::remove);
        }
    }
}
