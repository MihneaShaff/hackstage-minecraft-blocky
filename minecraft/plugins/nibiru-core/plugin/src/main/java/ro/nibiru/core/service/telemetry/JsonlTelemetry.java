package ro.nibiru.core.service.telemetry;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.telemetry.Telemetry;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAccessor;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Appends one JSON object per line to {@code <dir>/<yyyy-MM-dd>.jsonl} on the I/O executor. */
public final class JsonlTelemetry implements Telemetry {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();

    private final Path dir;
    private final Clock clock;
    private final Supplier<ZoneId> zone;
    private final ExecutorService io;
    private final Logger log;
    private volatile boolean enabled = true;
    private volatile boolean warned;

    /**
     * @param clock real time (not the rehearsal offset): telemetry records when things actually happened
     * @param zone  zone that decides the day of the file name
     */
    public JsonlTelemetry(Path dir, Clock clock, Supplier<ZoneId> zone, ExecutorService io, Logger log) {
        this.dir = dir;
        this.clock = clock;
        this.zone = zone;
        this.io = io;
        this.log = log;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public void track(String event, UUID player, Map<String, ?> props) {
        Ids.requireKey(event, "telemetry event name");
        if (!enabled) return;
        Instant ts = clock.instant();
        String line = encode(ts, event, player, props);
        Path file = fileFor(ts);
        try {
            io.execute(() -> append(file, line));
        } catch (RejectedExecutionException e) {
            // shutting down: drop
        }
    }

    public Path fileFor(Instant ts) {
        return dir.resolve(LocalDate.ofInstant(ts, zone.get()) + ".jsonl");
    }

    private void append(Path file, String line) {
        try {
            Files.createDirectories(dir);
            Files.writeString(file, line + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE);
        } catch (IOException e) {
            if (!warned) {
                warned = true;
                log.log(Level.WARNING, "Telemetry write failed (further failures are silent): " + file, e);
            }
        }
    }

    /** One JSONL line (no newline). */
    public static String encode(Instant ts, String event, UUID player, Map<String, ?> props) {
        JsonObject o = new JsonObject();
        o.addProperty("ts", ts.toString());
        o.addProperty("event", event);
        if (player != null) o.addProperty("player", player.toString());
        JsonObject p = new JsonObject();
        if (props != null) props.forEach((k, v) -> p.add(String.valueOf(k), toJson(v, 0)));
        o.add("props", p);
        return GSON.toJson(o);
    }

    static JsonElement toJson(Object v, int depth) {
        if (v == null) return JsonNull.INSTANCE;
        if (depth > 8) return new JsonPrimitive(String.valueOf(v));
        if (v instanceof Boolean b) return new JsonPrimitive(b);
        if (v instanceof Number n) {
            if (n instanceof Double d && !Double.isFinite(d)) return new JsonPrimitive(String.valueOf(d));
            if (n instanceof Float f && !Float.isFinite(f)) return new JsonPrimitive(String.valueOf(f));
            return new JsonPrimitive(n);
        }
        if (v instanceof CharSequence || v instanceof UUID || v instanceof TemporalAccessor || v instanceof Enum<?>) {
            return new JsonPrimitive(v instanceof Enum<?> e ? e.name().toLowerCase(java.util.Locale.ROOT) : String.valueOf(v));
        }
        if (v instanceof Map<?, ?> m) {
            JsonObject o = new JsonObject();
            m.forEach((k, val) -> o.add(String.valueOf(k), toJson(val, depth + 1)));
            return o;
        }
        if (v instanceof Iterable<?> it) {
            JsonArray a = new JsonArray();
            it.forEach(x -> a.add(toJson(x, depth + 1)));
            return a;
        }
        if (v instanceof Object[] arr) {
            JsonArray a = new JsonArray();
            for (Object x : arr) a.add(toJson(x, depth + 1));
            return a;
        }
        return new JsonPrimitive(String.valueOf(v));
    }
}
