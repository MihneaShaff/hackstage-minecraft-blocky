package ro.nibiru.core.service.pack;

import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * What one client answered about the pack sent while it was logging in (configuration phase). Paper reports those
 * answers only to the request's callback, never as {@code PlayerResourcePackStatusEvent}, so they are kept here and
 * replayed as Bukkit events once the player is in the world.
 */
final class LoginRecord {

    /** Answers after which the client won't say anything more about this pack. */
    static final Set<Status> FINAL = EnumSet.of(Status.SUCCESSFULLY_LOADED, Status.DECLINED, Status.FAILED_DOWNLOAD,
            Status.INVALID_URL, Status.FAILED_RELOAD, Status.DISCARDED);

    private final UUID packId;
    private final Instant sentAt;
    private final List<Status> statuses = new ArrayList<>();
    private final CountDownLatch answered = new CountDownLatch(1);

    LoginRecord(UUID packId, Instant sentAt) {
        this.packId = packId;
        this.sentAt = sentAt;
    }

    UUID packId() {
        return packId;
    }

    Instant sentAt() {
        return sentAt;
    }

    /** Called from the network thread for every answer of the client. Answers about other packs are ignored. */
    void add(UUID pack, Status status) {
        if (!packId.equals(pack) || status == null) return;
        synchronized (statuses) {
            statuses.add(status);
        }
        if (FINAL.contains(status)) answered.countDown();
    }

    /** Every answer so far, in the order the client sent them. */
    List<Status> statuses() {
        synchronized (statuses) {
            return List.copyOf(statuses);
        }
    }

    /** The final answer, or null while the client is still downloading (or never answered). */
    Status result() {
        synchronized (statuses) {
            for (int i = statuses.size() - 1; i >= 0; i--) if (FINAL.contains(statuses.get(i))) return statuses.get(i);
        }
        return null;
    }

    /**
     * Blocks until the client gives a final answer, the timeout runs out or {@code connected} turns false.
     *
     * @return true if the client gave a final answer
     */
    boolean await(Duration timeout, BooleanSupplier connected) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!answered.await(250, TimeUnit.MILLISECONDS)) {
            if (!connected.getAsBoolean() || System.nanoTime() - deadline >= 0) return false;
        }
        return true;
    }
}
