package ro.nibiru.events.fixture;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;
import ro.nibiru.events.fx.Colors;
import ro.nibiru.events.fx.FxRuntime;

/** A persistent head owns its animation jobs. Pan and shutter can run independently. */
abstract class BeamDriver implements FixtureDriver {
    private final FxRuntime runtime;
    private final boolean flip;
    private final FakeLights lights;
    private final Map<String, Head> heads = new HashMap<>();

    BeamDriver(FxRuntime runtime, boolean flip, FakeLights lights) {
        this.runtime = runtime;
        this.flip = flip;
        this.lights = lights;
    }

    protected abstract float defaultPitch();
    protected abstract float defaultLength();
    protected abstract float defaultWidth();
    protected abstract float defaultSpread(int beams);
    protected abstract Color defaultColor();

    @Override public Set<String> actions() {
        return lights == null
                ? Set.of("on", "off", "color", "move", "sweep", "strobe", "fan", "tunnel", "cone", "sheet", "scan")
                : Set.of("on", "off", "color", "move", "sweep", "strobe", "flash", "dimmer");
    }

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        String name = action.action();
        String id = fixture.id();
        if (name.equals("off")) {
            reset(fixture);
            return;
        }
        Head head = heads.get(id);
        boolean fresh = head == null || !head.rig.valid() || !head.at.equals(at)
                || !head.initial.viewers().equals(action.viewers());
        boolean look = Set.of("on", "fan", "tunnel", "cone", "sheet", "scan").contains(name);
        if (!fresh && name.equals("on") && action.params().containsKey("time") && head.compatible(action)) {
            if (head.shutter != null) head.shutter.cancel();
            head.rig.visible(true);
            head.rig.color(Colors.parse(action.string("color", null), defaultColor()), FxKit.bounded(action, "dimmer", 1, 0, 1));
            head.move(new FixtureAction("move", action.params(), action.viewers(), action.beatMillis(), action.step()));
            return;
        }
        if (fresh || look) {
            reset(fixture);
            head = new Head(id, at, action);
            if (head.rig.size() == 0) {
                head.rig.remove();
                return;
            }
            heads.put(id, head);
            head.aim(name.equals("on") && action.params().containsKey("time") ? FxKit.ticks(action, "time", "1b") : 0);
        }
        switch (name) {
            case "move", "sweep", "scan", "cone", "tunnel" -> head.move(action);
            case "strobe" -> head.strobe(action);
            case "color", "dimmer" -> {
                Color color = name.equals("color") ? Colors.parse(action.string("color", null), head.rig.color()) : head.rig.color();
                head.rig.color(color, FxKit.bounded(action, "dimmer", head.rig.dimmer(), 0, 1));
                head.spot();
            }
            case "flash" -> head.flash(fixture, action, fresh);
            default -> { }
        }
    }

    @Override
    public void reset(Fixture fixture) {
        Head head = heads.remove(fixture.id());
        if (head != null) head.rig.remove();
        if (lights != null) lights.clear(fixture.id() + "#spot");
    }

    private final class Head {
        final String key;
        final Location at;
        final FixtureAction initial;
        final FxRuntime.Run run;
        final BeamRig rig;
        final float length, width;
        float yaw, pitch, spread;
        final boolean circle;
        double phase;
        FxRuntime.Job motion, shutter;
        Location landing;

        Head(String id, Location at, FixtureAction action) {
            this.key = id + "#spot";
            this.at = at.clone();
            initial = action;
            run = runtime.start(id);
            circle = action.action().equals("cone") || action.action().equals("tunnel");
            boolean sheet = action.action().equals("sheet");
            int count = (int) FxKit.bounded(action, "beams", sheet ? 24 : circle || action.action().equals("fan") ? 10 : 1, 1, 32);
            length = (float) FxKit.bounded(action, "length", defaultLength(), 0.1, 128);
            width = (float) FxKit.bounded(action, "width", defaultWidth(), 0.01, 32);
            yaw = (float) action.number("yaw", 0);
            pitch = (float) action.number("pitch", sheet ? 1 : defaultPitch());
            spread = (float) action.number("spread", sheet ? 90 : circle ? 24 : defaultSpread(count));
            rig = new BeamRig(run, at, action, count, Colors.parse(action.string("color", null), defaultColor()), lights != null, flip);
        }

        boolean compatible(FixtureAction action) {
            return !circle && action.number("beams", 1) == rig.size()
                    && (float) action.number("length", defaultLength()) == length
                    && (float) action.number("width", defaultWidth()) == width
                    && initial.flag("gobo", false) == action.flag("gobo", false)
                    && initial.flag("glow", false) == action.flag("glow", false)
                    && initial.number("light", 12) == action.number("light", 12)
                    && initial.number("lens", 1.2) == action.number("lens", 1.2);
        }

        void aim(int frames) {
            int n = rig.size();
            for (int i = 0; i < n; i++) {
                float center = at.getYaw() + yaw;
                var angles = circle ? BeamGeometry.cone(center, pitch, spread, i, n, phase)
                        : BeamGeometry.fan(center, pitch, spread, i, n);
                var dir = FxKit.direction(angles.yaw(), angles.pitch());
                var hit = at.getWorld().rayTraceBlocks(at, dir, length, FluidCollisionMode.NEVER, true);
                float distance = hit == null ? length : (float) hit.getHitPosition().distance(at.toVector());
                Location end = hit == null ? null : at.clone().add(dir.multiply(Math.max(0, distance - 0.08)));
                rig.aim(i, angles, distance, width, end, frames);
                if (i == n / 2) landing = end;
            }
            spot();
        }

        void spot() {
            if (lights == null) return;
            int level = (int) Math.round(initial.number("light", 12) * rig.dimmer());
            if (level > 0 && landing != null) lights.set(key, landing, level, initial.viewers());
            else lights.clear(key);
        }

        void move(FixtureAction action) {
            if (motion != null) motion.cancel();
            boolean single = action.action().equals("move");
            boolean spin = action.action().equals("tunnel") || action.action().equals("cone");
            int duration = single ? FxKit.ticks(action, "time", "1b") : FxKit.ticks(action, "duration", "8b");
            double period = Math.max(1, FxKit.millis(action.params().getOrDefault("period", spin ? "4b" : "2b"),
                    action.beatMillis()) / 50.0);
            double fromYaw = single ? yaw : action.number("from-yaw", yaw - 30);
            double toYaw = single ? action.number("yaw", yaw) : action.number("to-yaw", yaw + 30);
            double fromPitch = single ? pitch : action.number("from-pitch", pitch);
            double toPitch = action.number(single ? "pitch" : "to-pitch", pitch);
            float startSpread = spread;
            double endSpread = action.number("spread", spread);
            motion = run.animate(duration, 3, age -> {
                int step = Math.min(3, duration - age);
                double time = age + step;
                if (spin) phase = Math.TAU * time / period;
                else {
                    double u = single ? time / duration : 0.5 - 0.5 * Math.cos(Math.PI * time / period);
                    yaw = (float) (fromYaw + (toYaw - fromYaw) * u);
                    pitch = (float) (fromPitch + (toPitch - fromPitch) * u);
                    spread = (float) (startSpread + (endSpread - startSpread) * u);
                }
                aim(step);
            });
        }

        void strobe(FixtureAction action) {
            if (shutter != null) shutter.cancel();
            int duration = FxKit.ticks(action, "duration", "2b");
            double period = Math.max(2, FxKit.millis(action.params().getOrDefault("rate", "0.25b"), action.beatMillis()) / 50);
            shutter = run.animate(duration + 2, 1, age -> rig.visible(age >= duration || age % period < period / 2));
        }

        void flash(Fixture fixture, FixtureAction action, boolean fresh) {
            if (shutter != null) shutter.cancel();
            double restore = rig.dimmer();
            rig.visible(true);
            rig.color(rig.color(), 1);
            spot();
            run.later(FxKit.ticks(action, "time", "0.25b"), () -> {
                if (fresh) reset(fixture);
                else {
                    rig.color(rig.color(), restore);
                    spot();
                }
            });
        }
    }
}
