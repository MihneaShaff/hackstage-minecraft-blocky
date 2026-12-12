package ro.nibiru.events.fixture;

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
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Color;
import ro.nibiru.events.fx.Colors;

final class FlameDriver implements FixtureDriver {
    private final FxRuntime runtime;
    private final FakeLights lights;

    FlameDriver(FxRuntime runtime, FakeLights lights) {
        this.runtime = runtime;
        this.lights = lights;
    }

    @Override public Set<String> actions() { return Set.of("fire", "hold"); }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        int duration = FxKit.ticks(action, "duration", action.action().equals("hold") ? "3s" : "0.6s");
        double height = FxKit.bounded(action, "height", 7, 0.5, 48);
        double width = FxKit.bounded(action, "width", 2.5, 0.2, 12);
        double power = FxKit.bounded(action, "intensity", 1, 0, 2);
        if (power == 0) return;
        String style = action.string("style", "classic");
        Color tint = Colors.parse(action.string("color", style), Color.fromRGB(0xff7629));
        Color core = tint.mixColors(Color.WHITE, Color.WHITE);
        double yaw = at.getYaw() + action.number("yaw", 0);
        Vector axis = FxKit.direction(yaw, action.number("tilt", 0) - 90);
        Vector towardCrowd = FxKit.direction(at.getYaw(), 0).multiply(0.06);
        Vector side = FxKit.direction(yaw + 90, 0);
        Location base = at.clone().add(0, 0.3, 0);
        var run = runtime.start(fixture.id());
        var viewers = action.viewers();
        FxKit.sound(run, viewers, base, action.string("sound", "nibiru:fx.flame_burst"),
                (float) action.number("volume", 4), ThreadLocalRandom.current().nextFloat(0.9f, 1.1f), true);
        String key = fixture.id() + "#flame" + System.identityHashCode(run);
        int level = (int) action.number("light", 15);
        if (level > 0) {
            lights.set(key, base.clone().add(0, 1.5, 0), level, viewers);
            run.later(Math.min(duration, 7), () -> lights.clear(key));
        }

        int layers = Math.clamp((int) Math.ceil(height / 1.6), 4, 12);
        String model = action.string("model", "nibiru:fx/flame");
        var outer = FxKit.item(model, tint);
        var inner = FxKit.item(model, core);
        List<ItemDisplay> column = new ArrayList<>();
        for (int i = 0; i < layers * 2 && run.remaining() > 0; i++) {
            column.add(FxKit.sprite(run, base, i % 2 == 0 ? outer : inner, action));
        }
        run.animate(duration, 2, frame -> {
            double rise = Math.min(1, (frame + 1.0) / Math.min(4, duration));
            double envelope = rise * Math.min(1, (duration - frame + 1) / 3.0);
            for (int i = 0; i < column.size(); i++) {
                boolean hot = i % 2 == 1;
                double u = (i / 2 + 0.5) / layers;
                double sway = Math.sin(i * 1.63 - frame * 0.68);
                double scale = width * Math.sqrt(power) * (1.2 - 0.86 * u) * (1 + sway * 0.13);
                Location point = base.clone().add(axis.clone().multiply(height * envelope * u * (hot ? 0.78 : 1)))
                        .add(side.clone().multiply(sway * scale * u * 0.32));
                if (hot) point.add(towardCrowd);
                FxKit.pose(column.get(i), point, scale * (hot ? 0.52 : 1) * envelope,
                        height / layers * envelope * (hot ? 1.6 : 2.15), sway * 0.18, 0, 2);
            }
            Location tip = base.clone().add(axis.clone().multiply(height * envelope * 0.85));
            var ember = new Particle.DustTransition(core, tint, 1f);
            for (var player : viewers) {
                player.spawnParticle(Particle.DUST_COLOR_TRANSITION, tip, (int) Math.ceil(5 * power),
                        width * 0.18, 0.65, width * 0.18, 0, ember);
                player.spawnParticle(Particle.ELECTRIC_SPARK, tip, (int) Math.ceil(3 * power), 0.2, 0.4, 0.2, 0.08);
            }
            FxKit.jet(viewers, Particle.FIREWORK, base, axis, height / 12);
        });
        run.later(duration, () -> {
            column.forEach(ItemDisplay::remove);
            Location top = base.clone().add(axis.clone().multiply(height * 0.86));
            FxKit.sprite(run, top, top.clone().add(0, 3, 0),
                    FxKit.item(action.string("smoke-model", "nibiru:fx/smoke"), null), viewers, 1.6f, 4f, 24);
            for (var player : viewers) player.spawnParticle(Particle.LARGE_SMOKE, top, 5, 0.5, 0.5, 0.5, 0.02);
        });
    }

    @Override public void reset(Fixture fixture) { lights.clearPrefix(fixture.id() + "#"); }
}
