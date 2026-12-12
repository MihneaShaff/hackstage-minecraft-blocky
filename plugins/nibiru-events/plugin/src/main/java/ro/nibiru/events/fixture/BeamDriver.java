package ro.nibiru.events.fixture;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.fixture.FixtureDriver;
import ro.nibiru.events.fx.Colors;

/**
 * Baza comuna pentru lasere si lumini: echipamente cu stare (aprinse/stinse), care se misca.
 *
 * <p>Actiuni:
 * <ul>
 *   <li>{@code on} - aprinde (color, beams, spread, yaw, pitch, length, width, glow, time);</li>
 *   <li>{@code off} - stinge;</li>
 *   <li>{@code move} - misca lin spre yaw/pitch/spread in {@code time} (implicit 1 beat);</li>
 *   <li>{@code sweep} - balans intre from-yaw/to-yaw (si from-pitch/to-pitch), o trecere = {@code period}
 *       (implicit 2 beat-uri), timp de {@code duration} (implicit 8 beat-uri);</li>
 *   <li>{@code color} - schimba culoarea;</li>
 *   <li>{@code strobe} - clipeste cu {@code rate} (implicit 1/4 beat) timp de {@code duration} (implicit 2 beat-uri).</li>
 * </ul>
 * Unghiurile {@code yaw} sunt relative la directia ancorei (0 = spre public); {@code pitch} pozitiv = in jos.
 */
abstract class BeamDriver implements FixtureDriver {

    /** Starea unui echipament aprins. */
    static final class Head {
        final BeamRig rig;
        Collection<? extends Player> viewers = List.of();
        Location at;
        int count = 1;
        float yaw;
        float pitch;
        float spread;
        float length;
        float width;
        BukkitTask motion;
        BukkitTask strobe;
        /** Aprins automat de o actiune (nu de "on"), ex. un flash pe o lumina stinsa. */
        boolean autoOn;

        Head(BeamRig rig) {
            this.rig = rig;
        }

        void cancelMotion() {
            if (motion != null) {
                motion.cancel();
                motion = null;
            }
        }

        void cancelStrobe() {
            if (strobe != null) {
                strobe.cancel();
                strobe = null;
            }
            rig.visible(true);
        }
    }

    protected final Plugin plugin;
    private final String model;
    private final boolean flipModel;
    protected final Map<String, Head> heads = new HashMap<>();

    BeamDriver(Plugin plugin, String model, boolean flipModel) {
        this.plugin = plugin;
        this.model = model;
        this.flipModel = flipModel;
    }

    // ------------------------------------------------------------------ ce difera intre lasere si lumini

    protected abstract float defaultPitch();

    protected abstract float defaultLength();

    protected abstract float defaultWidth();

    protected abstract float defaultSpread(int beams);

    protected abstract Color defaultColor();

    /** Dupa ce fasciculele au ajuns la pozitie (ex. lumina reala pe podea). */
    protected void afterAim(Fixture fixture, Head head, FixtureAction action, int ticks) {
    }

    protected void onSpawn(Fixture fixture, Head head, FixtureAction action) {
    }

    protected void onReset(Fixture fixture, Head head) {
    }

    protected void onColor(Fixture fixture, Head head) {
    }

    @Override
    public Set<String> actions() {
        return Set.of("on", "off", "move", "sweep", "color", "strobe");
    }

    // ------------------------------------------------------------------ actiuni

    @Override
    public void apply(Fixture fixture, Location at, FixtureAction action) {
        String name = action.action();
        if (name.equals("off")) {
            reset(fixture);
            return;
        }
        Head head = heads.computeIfAbsent(fixture.id(), id -> new Head(new BeamRig(plugin, model, flipModel)));
        head.at = at.clone();
        if (name.equals("on") || !head.rig.isSpawned()) {
            head.autoOn = !name.equals("on");
            turnOn(fixture, head, action);
            if (name.equals("on")) {
                return;
            }
        }
        switch (name) {
            case "move" -> {
                head.cancelMotion();
                readAim(head, action);
                int ticks = FxKit.ticks(action, "time", "1b");
                aimAll(fixture, head, action, ticks);
            }
            case "sweep" -> sweep(fixture, head, action);
            case "color" -> {
                head.rig.color(Colors.parse(action.string("color", null), head.rig.color()));
                onColor(fixture, head);
            }
            case "strobe" -> strobe(head, action);
            default -> custom(fixture, head, action);
        }
    }

    /** Actiuni in plus ale unui driver (ex. {@code flash} la lumini). */
    protected void custom(Fixture fixture, Head head, FixtureAction action) {
        throw new IllegalArgumentException("Actiune necunoscuta: " + action.action() + ". Actiuni: " + actions());
    }

    protected void turnOn(Fixture fixture, Head head, FixtureAction action) {
        head.cancelMotion();
        head.cancelStrobe();
        int beams = Math.max(1, Math.min(32, (int) action.number("beams", 1)));
        Color color = Colors.parse(action.string("color", null), defaultColor());
        head.viewers = action.viewers();
        if (!head.rig.isSpawned() || head.rig.size() != beams) {
            head.rig.spawn(head.at, head.viewers, beams, color, action.flag("glow", false));
            onSpawn(fixture, head, action);
        } else {
            head.rig.color(color);
        }
        head.count = beams;
        head.yaw = 0;
        head.pitch = defaultPitch();
        head.spread = defaultSpread(beams);
        head.length = (float) action.number("length", defaultLength());
        head.width = (float) action.number("width", defaultWidth());
        readAim(head, action);
        // Prima pozitie e instantanee: tick-ul urmator, dupa ce clientii au primit entitatile.
        int ticks = action.params().containsKey("time") ? FxKit.ticks(action, "time", "0.5s") : 0;
        FxKit.later(plugin, 1, () -> aimAll(fixture, head, action, ticks));
    }

    private static void readAim(Head head, FixtureAction action) {
        head.yaw = (float) action.number("yaw", head.yaw);
        head.pitch = (float) action.number("pitch", head.pitch);
        head.spread = (float) action.number("spread", head.spread);
    }

    /** Indreapta toate fasciculele (evantai de {@code spread} grade in jurul yaw-ului). */
    protected void aimAll(Fixture fixture, Head head, FixtureAction action, int ticks) {
        for (int i = 0; i < head.count; i++) {
            float offset = head.count > 1 ? -head.spread / 2f + i * head.spread / (head.count - 1) : 0f;
            float yaw = head.at.getYaw() + head.yaw + offset;
            float length = clip(head.at, yaw, head.pitch, head.length);
            head.rig.aim(i, yaw, head.pitch, length, head.width, ticks);
        }
        afterAim(fixture, head, action, ticks);
    }

    /** Fasciculul se opreste in primul bloc solid (ca o lumina reala care cade pe podea). */
    protected static float clip(Location from, float yaw, float pitch, float maxLength) {
        if (from.getWorld() == null) {
            return maxLength;
        }
        Vector direction = FxKit.direction(yaw, pitch);
        RayTraceResult hit = from.getWorld().rayTraceBlocks(from, direction, maxLength, FluidCollisionMode.NEVER, true);
        if (hit == null) {
            return maxLength;
        }
        return (float) Math.max(0.5, hit.getHitPosition().distance(from.toVector()));
    }

    private void sweep(Fixture fixture, Head head, FixtureAction action) {
        head.cancelMotion();
        float fromYaw = (float) action.number("from-yaw", head.yaw - 30);
        float toYaw = (float) action.number("to-yaw", head.yaw + 30);
        float fromPitch = (float) action.number("from-pitch", head.pitch);
        float toPitch = (float) action.number("to-pitch", head.pitch);
        int leg = FxKit.ticks(action, "period", "2b");
        int total = FxKit.ticks(action, "duration", "8b");
        int legs = Math.max(1, Math.round(total / (float) leg));
        head.motion = new org.bukkit.scheduler.BukkitRunnable() {
            private int done;

            @Override
            public void run() {
                if (done >= legs) {
                    cancel();
                    return;
                }
                boolean towardsEnd = done % 2 == 0;
                head.yaw = towardsEnd ? toYaw : fromYaw;
                head.pitch = towardsEnd ? toPitch : fromPitch;
                aimAll(fixture, head, action, leg);
                done++;
            }
        }.runTaskTimer(plugin, 0L, leg);
    }

    private void strobe(Head head, FixtureAction action) {
        head.cancelStrobe();
        int half = Math.max(1, FxKit.ticks(action, "rate", "0.25b") / 2);
        int total = FxKit.ticks(action, "duration", "2b");
        head.strobe = new org.bukkit.scheduler.BukkitRunnable() {
            private int elapsed;
            private boolean shown = true;

            @Override
            public void run() {
                if (elapsed >= total) {
                    head.rig.visible(true);
                    cancel();
                    return;
                }
                shown = !shown;
                head.rig.visible(shown);
                elapsed += half;
            }
        }.runTaskTimer(plugin, 0L, half);
    }

    @Override
    public void reset(Fixture fixture) {
        Head head = heads.remove(fixture.id());
        if (head == null) {
            return;
        }
        head.cancelMotion();
        if (head.strobe != null) {
            head.strobe.cancel();
        }
        head.rig.remove();
        onReset(fixture, head);
    }
}
