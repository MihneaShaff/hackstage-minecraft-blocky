package ro.nibiru.core.service.pack;

import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginRecordTest {

    private final UUID pack = UUID.randomUUID();

    @Test
    void keepsAnswersInOrderAndStopsAtTheFinalOne() throws InterruptedException {
        LoginRecord r = new LoginRecord(pack, Instant.now());
        r.add(pack, Status.ACCEPTED);
        r.add(pack, Status.DOWNLOADED);
        assertNull(r.result());
        r.add(pack, Status.SUCCESSFULLY_LOADED);
        assertEquals(List.of(Status.ACCEPTED, Status.DOWNLOADED, Status.SUCCESSFULLY_LOADED), r.statuses());
        assertEquals(Status.SUCCESSFULLY_LOADED, r.result());
        assertTrue(r.await(Duration.ofSeconds(5), () -> true));
    }

    @Test
    void ignoresOtherPacksAndUnknownStatuses() {
        LoginRecord r = new LoginRecord(pack, Instant.now());
        r.add(UUID.randomUUID(), Status.SUCCESSFULLY_LOADED);
        r.add(pack, null);
        assertTrue(r.statuses().isEmpty());
        assertNull(r.result());
    }

    @Test
    void declineIsFinal() {
        LoginRecord r = new LoginRecord(pack, Instant.now());
        r.add(pack, Status.DECLINED);
        assertEquals(Status.DECLINED, r.result());
    }

    @Test
    void stopsWaitingWhenTheClientLeaves() throws InterruptedException {
        LoginRecord r = new LoginRecord(pack, Instant.now());
        AtomicBoolean connected = new AtomicBoolean(false);
        long start = System.nanoTime();
        assertFalse(r.await(Duration.ofSeconds(30), connected::get));
        assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 5);
    }

    @Test
    void timesOut() throws InterruptedException {
        LoginRecord r = new LoginRecord(pack, Instant.now());
        r.add(pack, Status.ACCEPTED);
        assertFalse(r.await(Duration.ofMillis(300), () -> true));
    }
}
