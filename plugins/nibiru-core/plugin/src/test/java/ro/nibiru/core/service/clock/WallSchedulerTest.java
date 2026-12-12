package ro.nibiru.core.service.clock;

import org.junit.jupiter.api.Test;
import ro.nibiru.core.api.clock.WallTask;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class WallSchedulerTest {

    final Instant t0 = Instant.parse("2026-12-12T19:00:00Z");
    final AtomicReference<Instant> now = new AtomicReference<>(t0);
    final List<Throwable> errors = new ArrayList<>();
    final WallScheduler s = new WallScheduler(now::get, (owner, e) -> errors.add(e));

    @Test
    void oneShotRunsOnceWhenDueEvenIfLate() {
        List<String> ran = new ArrayList<>();
        s.at("events", t0.plusSeconds(10), () -> ran.add("drop"));
        assertEquals(0, s.tick());
        now.set(t0.plusSeconds(25)); // server stalled: still runs, once
        assertEquals(1, s.tick());
        assertEquals(0, s.tick());
        assertEquals(List.of("drop"), ran);
        assertEquals(0, s.size());
    }

    @Test
    void repeatingStaysAlignedAndSkipsMissedOccurrences() {
        List<Instant> ran = new ArrayList<>();
        WallTask task = s.every("events", t0, Duration.ofSeconds(10), () -> ran.add(now.get()));
        s.tick();
        assertEquals(t0.plusSeconds(10), task.nextRun());
        now.set(t0.plusSeconds(37)); // missed 10, 20, 30: runs once, next is 40
        s.tick();
        assertEquals(t0.plusSeconds(40), task.nextRun());
        assertEquals(2, ran.size());
        task.cancel();
        now.set(t0.plusSeconds(100));
        assertEquals(0, s.tick());
        assertTrue(task.isCancelled());
    }

    @Test
    void nextAfterIsStrictlyLater() {
        Duration p = Duration.ofMinutes(5);
        assertEquals(t0, WallScheduler.nextAfter(t0, p, t0.minusSeconds(1)));
        assertEquals(t0.plus(p), WallScheduler.nextAfter(t0, p, t0));
        assertEquals(t0.plus(p.multipliedBy(3)), WallScheduler.nextAfter(t0, p, t0.plus(p.multipliedBy(2))));
    }

    @Test
    void cancelOwnerAndErrorsAreIsolated() {
        List<String> ran = new ArrayList<>();
        s.at("events", t0, () -> { throw new IllegalStateException("boom"); });
        s.at("food", t0, () -> ran.add("food"));
        s.at("events", t0.plusSeconds(1), () -> ran.add("events-late"));
        assertEquals(1, s.tick());
        assertEquals(1, errors.size());
        assertEquals(List.of("food"), ran);
        assertEquals(1, s.cancelOwner("events"));
        now.set(t0.plusSeconds(5));
        assertEquals(0, s.tick());
        assertThrows(IllegalArgumentException.class, () -> s.every("x", t0, Duration.ofMillis(10), () -> { }));
    }
}
