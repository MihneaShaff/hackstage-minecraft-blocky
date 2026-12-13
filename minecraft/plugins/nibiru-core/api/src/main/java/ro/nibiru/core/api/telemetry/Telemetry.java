package ro.nibiru.core.api.telemetry;

import java.util.Map;
import java.util.UUID;

/**
 * Fire-and-forget analytics. Each call appends one JSON line to
 * {@code plugins/NibiruCore/telemetry/<yyyy-MM-dd>.jsonl} (day in the server's {@code clock.zone}) on a background
 * thread:
 *
 * <pre>{"ts":"2026-12-12T18:00:00.123Z","event":"events.show_start","player":"…uuid…","props":{"show":"opening"}}</pre>
 *
 * <p>Event names follow {@link ro.nibiru.core.api.Ids#isValidKey}: prefix them with your module id, e.g.
 * {@code events.show_start}. Prop values may be strings, numbers, booleans, UUIDs, Instants, enums, lists and maps;
 * anything else is written with {@code toString()}. Safe from any thread; never blocks on disk. Calls are dropped
 * when telemetry is disabled in config.
 */
public interface Telemetry {

    default void track(String event) {
        track(event, null, Map.of());
    }

    default void track(String event, Map<String, ?> props) {
        track(event, null, props);
    }

    /**
     * @param player the player the event is about, or {@code null}
     * @throws IllegalArgumentException if the event name is invalid
     */
    void track(String event, UUID player, Map<String, ?> props);

    /** False when {@code telemetry.enabled} is off. */
    boolean enabled();
}
