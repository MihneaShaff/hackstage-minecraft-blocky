package ro.nibiru.events.util;

import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * The time shows and events run on. By default it is the system clock. When NibiruCore is on the server, the module
 * switches it to the core's {@code WallClock}, so the core's {@code clock.offset} (rehearsals: a 21:00 show plays at
 * 18:00) applies to every show and event too.
 *
 * <p>Analytics timestamps do NOT use this clock: they are always real UTC time.
 */
public final class EventClock {

    private static final Supplier<Instant> SYSTEM = Instant::now;
    private static volatile Supplier<Instant> source = SYSTEM;

    private EventClock() {
    }

    /** Now, on the show clock. */
    public static Instant now() {
        return source.get();
    }

    /** Use another time source (NibiruCore's wall clock). */
    public static void use(Supplier<Instant> clock) {
        source = Objects.requireNonNull(clock, "clock");
    }

    /** Back to the system clock (NibiruCore went away). */
    public static void useSystem() {
        source = SYSTEM;
    }

    public static boolean isSystem() {
        return source == SYSTEM;
    }
}
