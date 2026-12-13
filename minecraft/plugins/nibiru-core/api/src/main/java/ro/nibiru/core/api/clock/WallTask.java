package ro.nibiru.core.api.clock;

import java.time.Instant;

/** A task scheduled on the wall clock. */
public interface WallTask {

    /** Next time it will run (for a repeating task), or its only run time. */
    Instant nextRun();

    void cancel();

    boolean isCancelled();
}
