package ro.nibiru.events.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class DurationsTest {

    @Test
    void plainNumbersAreSeconds() {
        assertEquals(0, Durations.toTicks(0));
        assertEquals(20, Durations.toTicks(1));
        assertEquals(250, Durations.toTicks(12.5));
        assertEquals(250, Durations.toTicks("12.5"));
    }

    @Test
    void clockFormatMatchesTrackTimestamps() {
        assertEquals(700, Durations.toTicks("0:35"));
        assertEquals(710, Durations.toTicks("0:35.5"));
        assertEquals(1800, Durations.toTicks("1:30"));
    }

    @Test
    void unitFormats() {
        assertEquals(1800, Durations.toTicks("1m30s"));
        assertEquals(10, Durations.toTicks("500ms"));
        assertEquals(40, Durations.toTicks("40t"));
        assertEquals(72_000, Durations.toTicks("1h"));
        assertEquals(50, Durations.toTicks("2.5s"));
    }

    @Test
    void invalidDurationsFail() {
        assertThrows(IllegalArgumentException.class, () -> Durations.toTicks("abc"));
        assertThrows(IllegalArgumentException.class, () -> Durations.toTicks("5x"));
        assertThrows(IllegalArgumentException.class, () -> Durations.toTicks("s5"));
        assertThrows(IllegalArgumentException.class, () -> Durations.toTicks(null));
    }

    @Test
    void localTimesUseConfiguredZone() {
        // Iulie = ora de vara in Romania (UTC+3)
        Instant instant = Durations.toInstant("2027-07-17T21:00", ZoneId.of("Europe/Bucharest"));
        assertEquals(Instant.parse("2027-07-17T18:00:00Z"), instant);
    }

    @Test
    void explicitOffsetWins() {
        Instant instant = Durations.toInstant("2027-07-17T21:00:00Z", ZoneId.of("Europe/Bucharest"));
        assertEquals(Instant.parse("2027-07-17T21:00:00Z"), instant);
    }

    @Test
    void clockFormatting() {
        assertEquals("0:09", Durations.clock(9));
        assertEquals("4:05", Durations.clock(245));
        assertEquals("1:00:00", Durations.clock(3600));
    }
}
