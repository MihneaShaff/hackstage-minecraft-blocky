package ro.nibiru.shop;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ro.nibiru.shop.Book.Order;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * The big wheel: one spin at a time, the others wait in line. The prizes are already decided and written down, so this
 * may stop at any moment. The angle comes from the clock, never from counted ticks.
 */
final class WheelShow {

    interface Stage {
        void starts(Order order, int index);

        /** A segment border passed the pointer; {@code speed} goes from 1 to 0. */
        void tick(int under, double speed);

        /** Null player: they left. The prize is theirs anyway. */
        void ends(Order order, int index, Player player);
    }

    private record Turn(Order order, int index) {
    }

    private static final Duration SPIN = Duration.ofMillis(8000), PAUSE = Duration.ofMillis(2500);

    private final Stage stage;
    private final Supplier<Instant> now;
    private final java.util.function.Function<UUID, Player> online;
    private final Deque<Turn> line = new ArrayDeque<>();
    private Turn active;
    private Instant since;
    private double from, way;
    private int lastBorder;
    /** Read by BetterModel's own thread. */
    private volatile Pose pose = new Pose(0, 0, 0);

    private record Pose(double from, double way, long start) {
        double at(long millis) {
            double part = Math.clamp((millis - start) / (double) SPIN.toMillis(), 0, 1);
            return from + way * (1 - Math.pow(1 - part, 3));
        }
    }

    WheelShow(Stage stage, Supplier<Instant> now) {
        this(stage, now, Bukkit::getPlayer);
    }

    /** {@code online}: the player if they are still here. */
    WheelShow(Stage stage, Supplier<Instant> now, java.util.function.Function<UUID, Player> online) {
        this.stage = stage;
        this.now = now;
        this.online = online;
    }

    /** Clockwise degrees right now; safe from any thread. */
    double angle() {
        return pose.at(now.get().toEpochMilli());
    }

    int waiting() {
        return line.size() + (active == null ? 0 : 1);
    }

    boolean has(UUID player) {
        return active != null && active.order.player.equals(player) || line.stream().anyMatch(t -> t.order.player.equals(player));
    }

    boolean running(Order order) {
        return active != null && active.order == order || line.stream().anyMatch(t -> t.order == order);
    }

    /** Place in line, 0 = turning now. */
    int add(Order order, int index) {
        line.add(new Turn(order, index));
        update();
        return waiting() - 1;
    }

    void update() {
        Instant time = now.get();
        if (active == null) {
            if (line.isEmpty() || since != null && time.isBefore(since.plus(PAUSE))) return;
            active = line.poll();
            since = time;
            from = angle() % 360;
            // Rests up to 12 degrees off the middle of the segment, so it never looks placed by hand.
            way = Wheel.turn(from, active.index, 5, ThreadLocalRandom.current().nextDouble(-12, 12));
            pose = new Pose(from, way, time.toEpochMilli());
            lastBorder = border(from);
            stage.starts(active.order, active.index);
            return;
        }
        double angle = angle();
        if (border(angle) != lastBorder) {
            lastBorder = border(angle);
            stage.tick(Wheel.under(angle), 1 - (angle - from) / way);
        }
        if (!time.isBefore(since.plus(SPIN))) {
            Turn done = active;
            active = null;
            since = time;
            stage.ends(done.order, done.index, online.apply(done.order.player));
        }
    }

    private static int border(double angle) {
        return (int) Math.floor((angle + 18) / 36);
    }

    /** Shows the rest at once: the player left, or the plugin stops. */
    void finish(UUID player) {
        if (active != null && active.order.player.equals(player)) {
            Turn done = active;
            active = null;
            since = now.get();
            stage.ends(done.order, done.index, null);
        }
        for (Turn t : line.stream().filter(t -> t.order.player.equals(player)).toList()) {
            line.remove(t);
            stage.ends(t.order, t.index, null);
        }
    }

    void clear() {
        line.clear();
        active = null;
    }
}
