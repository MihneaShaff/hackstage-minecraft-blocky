package ro.nibiru.events.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class EventClockTest {

    @AfterEach
    void reset() {
        EventClock.useSystem();
    }

    @Test
    void followsTheCoreClockAndGoesBack() {
        Instant rehearsal = Instant.parse("2026-12-12T19:00:00Z");
        EventClock.use(() -> rehearsal);
        assertFalse(EventClock.isSystem());
        assertEquals(rehearsal, EventClock.now());

        EventClock.useSystem();
        assertTrue(EventClock.isSystem());
        assertTrue(Duration.between(EventClock.now(), Instant.now()).abs().toSeconds() < 5);
    }
}