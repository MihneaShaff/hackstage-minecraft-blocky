package ro.nibiru.ui;

import org.junit.jupiter.api.Test;
import ro.nibiru.ui.Schedule.Show;
import ro.nibiru.ui.Schedule.Slot;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScheduleTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final Words W = new Words("x", "x");

    private static Show daily(String id, String at, int minutes) {
        return new Show(id, W, W, "arena", "stage", LocalTime.parse(at), null, Duration.ofMinutes(minutes), null);
    }

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(ZONE).toInstant();
    }

    private static List<String> ids(List<Slot> slots) {
        return slots.stream().map(s -> s.show().id()).toList();
    }

    private final Schedule schedule = new Schedule(List.of(daily("late", "23:45", 75), daily("main", "21:30", 120),
            new Show("once", W, W, "arena", "stage", null, LocalDateTime.parse("2026-12-13T12:00"), Duration.ofMinutes(30), null)), ZONE);

    @Test
    void showPastMidnightIsStillLive() {
        assertEquals(List.of("late"), ids(schedule.live(at("2026-12-13T00:30:00"))));
        assertTrue(schedule.live(at("2026-12-13T01:00:00")).isEmpty());
    }

    @Test
    void overlapAndEdges() {
        assertEquals(List.of("main"), ids(schedule.live(at("2026-12-12T21:30:00"))));
        assertEquals(List.of("late"), ids(schedule.live(at("2026-12-12T23:45:00"))));
        assertTrue(schedule.live(at("2026-12-12T23:30:00")).isEmpty());
    }

    @Test
    void oneOffRunsOnce() {
        assertEquals("once", schedule.next(at("2026-12-13T02:00:00")).orElseThrow().show().id());
        assertEquals("main", schedule.next(at("2026-12-13T12:00:00")).orElseThrow().show().id());
        assertTrue(schedule.current("once", at("2026-12-14T00:00:00")).isEmpty());
    }

    @Test
    void remindersFireExactlyOnce() {
        Instant from = at("2026-12-12T21:00:00");
        int soon = 0, start = 0;
        for (int i = 0; i < 3600; i++) {
            soon += schedule.starting(from.plusSeconds(i), from.plusSeconds(i + 1), Duration.ofMinutes(10)).size();
            start += schedule.starting(from.plusSeconds(i), from.plusSeconds(i + 1), Duration.ZERO).size();
        }
        assertEquals(1, soon);
        assertEquals(1, start);
    }

    @Test
    void startNowMovesTonightsRun() {
        Instant now = at("2026-12-12T20:00:00");
        assertTrue(schedule.startNow("main", now));
        Slot s = schedule.current("main", now).orElseThrow();
        assertTrue(s.live(now) && s.changed());
        assertEquals(at("2026-12-12T22:00:00"), s.end());
        assertFalse(schedule.startNow("main", now), "already live");
        assertTrue(schedule.stopNow("main", now.plusSeconds(60)));
        assertEquals(at("2026-12-13T21:30:00"), schedule.current("main", now.plusSeconds(60)).orElseThrow().start());
        assertTrue(schedule.reset("main"));
        assertEquals(at("2026-12-12T21:30:00"), schedule.current("main", now).orElseThrow().start());
    }

    @Test
    void startNowFarAheadAddsAnExtraRun() {
        Instant now = at("2026-12-13T01:30:00");
        assertTrue(schedule.startNow("main", now));
        assertEquals(List.of("main"), ids(schedule.live(now)));
        assertEquals(at("2026-12-13T21:30:00"), schedule.current("main", at("2026-12-13T04:00:00")).orElseThrow().start());
    }

    @Test
    void shiftMovesUpcomingAndExtendsLive() {
        Instant before = at("2026-12-12T21:00:00"), during = at("2026-12-12T21:40:00");
        assertTrue(schedule.shift("main", Duration.ofMinutes(5), before));
        assertEquals(at("2026-12-12T21:35:00"), schedule.current("main", before).orElseThrow().start());
        assertTrue(schedule.shift("main", Duration.ofMinutes(5), during));
        Slot live = schedule.current("main", during).orElseThrow();
        assertEquals(at("2026-12-12T21:35:00"), live.start());
        assertEquals(at("2026-12-12T23:40:00"), live.end());
        schedule.forgetOld(at("2026-12-20T00:00:00"));
        assertTrue(schedule.changes().isEmpty());
    }
}
