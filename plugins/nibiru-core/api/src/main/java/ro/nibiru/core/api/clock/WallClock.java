package ro.nibiru.core.api.clock;

import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Wall-clock time for shows and schedules. Never count ticks: a lagging server runs fewer than 20 ticks per second,
 * so tick-based timelines drift. Schedule against {@link Instant}s instead; the core checks due tasks every tick and
 * runs them on the main thread as soon as {@code now() >= time} (a late task still runs, once).
 *
 * <p>{@code clock.offset} in the core config shifts {@link #now()} for rehearsals (e.g. {@code PT-3H} makes 21:00
 * shows start at 18:00). The in-game day/night cycle stays locked by the world gamerules and is unrelated.
 */
public interface WallClock {

    /** Current time, including the configured rehearsal offset. */
    Instant now();

    /** Festival time zone ({@code clock.zone}, default {@code Europe/Bucharest}). */
    ZoneId zone();

    /** {@link #now()} in {@link #zone()}. */
    default ZonedDateTime localNow() {
        return now().atZone(zone());
    }

    /** Runs {@code task} once on the main thread at {@code when}. Cancelled automatically if {@code owner} disables. */
    WallTask at(Plugin owner, Instant when, Runnable task);

    /**
     * Runs {@code task} at {@code first}, then every {@code period} after it ({@code first + n·period}). If the server
     * stalls past several occurrences they are skipped, not run in a burst.
     *
     * @throws IllegalArgumentException if {@code period} is shorter than 50 ms
     */
    WallTask every(Plugin owner, Instant first, Duration period, Runnable task);
}
