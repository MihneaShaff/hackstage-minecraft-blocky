package ro.nibiru.core.service.telemetry;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class JsonlTelemetryTest {

    enum Kind { OPENING }

    @Test
    void encodesOneObjectPerLine() {
        UUID player = UUID.fromString("00000000-0000-0000-0000-000000000001");
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("show", "opening");
        props.put("count", 3);
        props.put("ratio", 0.5);
        props.put("ok", true);
        props.put("kind", Kind.OPENING);
        props.put("at", Instant.parse("2026-12-12T18:00:00Z"));
        props.put("zones", List.of("arena", "beach"));
        props.put("nested", Map.of("a", 1));
        props.put("missing", null);
        props.put("nan", Double.NaN);
        String line = JsonlTelemetry.encode(Instant.parse("2026-12-12T18:00:00.123Z"), "events.show_start", player, props);
        assertFalse(line.contains("\n"));
        JsonObject o = JsonParser.parseString(line).getAsJsonObject();
        assertEquals("2026-12-12T18:00:00.123Z", o.get("ts").getAsString());
        assertEquals("events.show_start", o.get("event").getAsString());
        assertEquals(player.toString(), o.get("player").getAsString());
        JsonObject p = o.getAsJsonObject("props");
        assertEquals("opening", p.get("show").getAsString());
        assertEquals(3, p.get("count").getAsInt());
        assertTrue(p.get("ok").getAsBoolean());
        assertEquals("opening", p.get("kind").getAsString());
        assertEquals("2026-12-12T18:00:00Z", p.get("at").getAsString());
        assertEquals(2, p.getAsJsonArray("zones").size());
        assertEquals(1, p.getAsJsonObject("nested").get("a").getAsInt());
        assertTrue(p.get("missing").isJsonNull());
        assertEquals("NaN", p.get("nan").getAsString());
        assertFalse(JsonlTelemetry.encode(Instant.EPOCH, "x", null, null).contains("player"));
    }

    @Test
    void writesDailyFilesInFestivalTimeZone(@TempDir Path dir) throws Exception {
        // 23:30 UTC on 12 Dec is already 13 Dec in Bucharest (UTC+2).
        Clock clock = Clock.fixed(Instant.parse("2026-12-12T23:30:00Z"), ZoneOffset.UTC);
        ExecutorService io = Executors.newSingleThreadExecutor();
        JsonlTelemetry t = new JsonlTelemetry(dir, clock, () -> ZoneId.of("Europe/Bucharest"), io, Logger.getAnonymousLogger());
        t.track("core.join");
        t.track("events.show_start", Map.of("show", "opening"));
        t.setEnabled(false);
        t.track("core.quit");
        assertThrows(IllegalArgumentException.class, () -> t.track("Bad Name"));
        io.shutdown();
        assertTrue(io.awaitTermination(5, TimeUnit.SECONDS));
        List<String> lines = Files.readAllLines(dir.resolve("2026-12-13.jsonl"));
        assertEquals(2, lines.size());
        assertTrue(lines.get(1).contains("\"show\":\"opening\""));
    }
}
