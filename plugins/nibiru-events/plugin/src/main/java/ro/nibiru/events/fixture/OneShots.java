package ro.nibiru.events.fixture;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;
import ro.nibiru.events.api.fixture.FixtureType;
import ro.nibiru.events.api.fx.EffectContext;
import ro.nibiru.events.fx.FxRuntime;

/** Adapt legacy single shots, keeping their defaults and absolute laser angles. */
public final class OneShots {
    private final FxRuntime runtime;
    private final FakeLights lights;
    private final boolean flip;

    OneShots(FxRuntime runtime, FakeLights lights, boolean flip) {
        this.runtime = runtime;
        this.lights = lights;
        this.flip = flip;
    }

    public FxRuntime.Run start() { return runtime.start("shot-" + UUID.randomUUID()); }

    public void play(FixtureType type, EffectContext ctx) {
        String id = "shot-" + UUID.randomUUID();
        var fixture = new Fixture(id, type, "", null, List.of(), Map.of(), null, Map.of());
        var params = new LinkedHashMap<>(ctx.params());
        var at = ctx.origin().clone();
        FixtureDriver driver = switch (type) {
            case FLAME -> {
                params.putIfAbsent("height", 6);
                params.putIfAbsent("duration", "1.5s");
                yield new FlameDriver(runtime, lights);
            }
            case SPARKULAR -> {
                params.putIfAbsent("height", 4);
                yield new SparkularDriver(runtime);
            }
            case CONFETTI -> {
                params.putIfAbsent("height", 6);
                params.putIfAbsent("spread", ctx.number("radius", 4));
                params.putIfAbsent("duration", "2s");
                params.putIfAbsent("tilt", 0);
                yield new PaperDriver(runtime, false);
            }
            case LASER -> {
                params.putIfAbsent("yaw", at.getYaw());
                at.setYaw(0);
                params.putIfAbsent("pitch", -20);
                params.putIfAbsent("length", 40);
                params.putIfAbsent("color", "cyan");
                params.putIfAbsent("width", 0.08);
                yield new LaserDriver(runtime, flip);
            }
            default -> throw new IllegalArgumentException(type.id());
        };
        if (type != FixtureType.LASER) {
            driver.apply(fixture, at, new FixtureAction("fire", params, ctx.viewers(), 0, 0));
            return;
        }
        var on = new FixtureAction("on", params, ctx.viewers(), 0, 0);
        int duration = FxKit.ticks(on, "duration", "2s");
        driver.apply(fixture, at, on);
        runtime.start(id).later(duration, () -> driver.reset(fixture));
        if (params.containsKey("sweep-yaw") || params.containsKey("sweep-pitch")) {
            params.put("yaw", params.getOrDefault("sweep-yaw", params.get("yaw")));
            params.put("pitch", params.getOrDefault("sweep-pitch", params.get("pitch")));
            params.put("time", duration + "t");
            driver.apply(fixture, at, new FixtureAction("move", params, ctx.viewers(), 0, 0));
        }
    }
}
