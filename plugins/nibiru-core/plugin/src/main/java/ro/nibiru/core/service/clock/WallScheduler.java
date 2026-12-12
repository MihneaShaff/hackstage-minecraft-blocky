package ro.nibiru.core.service.clock;

import ro.nibiru.core.api.clock.WallTask;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Pure wall-clock task queue. {@link #tick()} runs every task whose time has come, using {@code now} from the
 * supplied clock; the plugin calls it every server tick. Ticks are only the polling transport: timing comes from
 * {@link Instant}s, so lag delays a task by at most one tick and never shifts later tasks.
 */
public final class WallScheduler {

    private final Supplier<Instant> now;
    private final BiConsumer<Object, Throwable> onError;
    private final PriorityQueue<Task> queue = new PriorityQueue<>((a, b) -> a.next.compareTo(b.next));

    public WallScheduler(Supplier<Instant> now, BiConsumer<Object, Throwable> onError) {
        this.now = now;
        this.onError = onError;
    }

    public final class Task implements WallTask {
        final Object owner;
        final Instant first;
        final Duration period;
        final Runnable action;
        volatile Instant next;
        volatile boolean cancelled;

        Task(Object owner, Instant first, Duration period, Runnable action) {
            this.owner = owner;
            this.first = first;
            this.period = period;
            this.action = action;
            this.next = first;
        }

        @Override
        public Instant nextRun() {
            return next;
        }

        @Override
        public void cancel() {
            cancelled = true;
            synchronized (WallScheduler.this) {
                queue.remove(this);
            }
        }

        @Override
        public boolean isCancelled() {
            return cancelled;
        }
    }

    public synchronized WallTask at(Object owner, Instant when, Runnable action) {
        Task t = new Task(owner, Objects.requireNonNull(when), null, Objects.requireNonNull(action));
        queue.add(t);
        return t;
    }

    public synchronized WallTask every(Object owner, Instant first, Duration period, Runnable action) {
        if (period == null || period.compareTo(Duration.ofMillis(50)) < 0) {
            throw new IllegalArgumentException("period must be at least 50 ms");
        }
        Task t = new Task(owner, Objects.requireNonNull(first), period, Objects.requireNonNull(action));
        queue.add(t);
        return t;
    }

    /** Runs due tasks; returns how many ran. */
    public int tick() {
        Instant n = now.get();
        List<Task> due = new ArrayList<>();
        synchronized (this) {
            while (!queue.isEmpty() && !queue.peek().next.isAfter(n)) due.add(queue.poll());
        }
        int ran = 0;
        for (Task t : due) {
            if (t.cancelled) continue;
            try {
                t.action.run();
                ran++;
            } catch (Throwable e) {
                onError.accept(t.owner, e);
            }
            if (t.period != null && !t.cancelled) {
                t.next = nextAfter(t.first, t.period, n);
                synchronized (this) {
                    queue.add(t);
                }
            } else {
                t.cancelled = true;
            }
        }
        return ran;
    }

    /** First {@code first + k·period} strictly after {@code now} (k ≥ 1 once {@code first} has passed). */
    static Instant nextAfter(Instant first, Duration period, Instant now) {
        if (now.isBefore(first)) return first;
        long k = Duration.between(first, now).toNanos() / period.toNanos() + 1;
        return first.plus(period.multipliedBy(k));
    }

    /** Cancels every task of an owner (plugin disabled). */
    public synchronized int cancelOwner(Object owner) {
        int n = 0;
        for (Task t : List.copyOf(queue)) {
            if (t.owner == owner) {
                t.cancelled = true;
                queue.remove(t);
                n++;
            }
        }
        return n;
    }

    public synchronized int size() {
        return queue.size();
    }
}
