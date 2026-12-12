package ro.nibiru.events.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.util.EventClock;

/** Main-thread FX clock. One scheduler wakeup, independent lifetimes for overlapping bursts. */
public final class FxRuntime {
    static final int GLOBAL = 600;
    static final int BURST = 150;
    private final Plugin plugin;
    private final List<Run> runs = new ArrayList<>();
    private int live;
    private BukkitTask task;

    public FxRuntime(Plugin plugin) {
        this.plugin = plugin;
    }

    static int available(int live, int local) {
        return Math.max(0, Math.min(GLOBAL - live, BURST - local));
    }

    public Run start(String owner) {
        if (task == null) task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::pulse, 1, 1);
        Run run = new Run(owner);
        runs.add(run);
        return run;
    }

    public void stop(String owner) {
        for (Run run : List.copyOf(runs)) if (run.owner.equals(owner)) run.close();
    }

    public void clear() {
        for (Run run : List.copyOf(runs)) run.close();
    }

    private void pulse() {
        long now = EventClock.now().toEpochMilli();
        for (Run run : List.copyOf(runs)) {
            try {
                run.update(now);
            } catch (RuntimeException e) {
                run.close();
                plugin.getLogger().log(Level.WARNING, "FX stopped for " + run.owner, e);
            }
        }
    }

    public final class Run {
        private final String owner;
        private final List<Entity> entities = new ArrayList<>();
        private final List<Job> jobs = new ArrayList<>();
        private boolean closed;

        private Run(String owner) {
            this.owner = owner;
        }

        public Plugin plugin() { return plugin; }

        public int remaining() {
            return closed ? 0 : available(live, entities.size());
        }

        public <T extends Entity> T spawn(Supplier<T> factory) {
            if (remaining() == 0) return null;
            T entity = factory.get();
            entities.add(entity);
            live++;
            return entity;
        }

        public void later(long delay, Runnable task) {
            if (delay <= 0) {
                if (!closed) task.run();
            } else {
                schedule(delay, 1, 1, ignored -> task.run());
            }
        }

        public Job animate(int duration, int interval, IntConsumer frame) {
            return schedule(0, duration, interval, frame);
        }

        private Job schedule(long delay, int duration, int interval, IntConsumer frame) {
            Job job = new Job(EventClock.now().toEpochMilli() + delay * 50, duration, interval, frame);
            if (!closed) jobs.add(job);
            return job;
        }

        private void update(long now) {
            if (closed) return;
            int before = entities.size();
            entities.removeIf(e -> !e.isValid());
            live -= before - entities.size();
            // Callbacks may add jobs, including the final puff and delayed firework splits.
            int end = jobs.size();
            for (int i = 0; i < end && !closed; i++) jobs.get(i).update(now);
            jobs.removeIf(job -> job.done);
            if (entities.isEmpty() && jobs.isEmpty()) close();
        }

        public void close() {
            if (closed) return;
            closed = true;
            runs.remove(this);
            if (runs.isEmpty() && task != null) {
                task.cancel();
                task = null;
            }
            live -= entities.size();
            entities.forEach(Entity::remove);
            entities.clear();
            jobs.clear();
        }
    }

    /** Frame indices are elapsed wall time in 50 ms units. A slow server drops intermediate frames. */
    public static final class Job {
        private final long start;
        private final int duration, interval;
        private final IntConsumer frame;
        private long next;
        private boolean done;

        Job(long start, int duration, int interval, IntConsumer frame) {
            this.start = start;
            this.duration = duration;
            this.interval = interval;
            this.frame = frame;
        }

        void update(long now) {
            long age = Math.floorDiv(now - start, 50);
            if (done || age < next) return;
            frame.accept((int) Math.min(age, duration - 1));
            next = age + interval;
            if (next >= duration) done = true;
        }

        public void cancel() { done = true; }
    }
}
