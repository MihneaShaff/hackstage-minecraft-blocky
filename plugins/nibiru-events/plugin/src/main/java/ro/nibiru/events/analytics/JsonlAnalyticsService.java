package ro.nibiru.events.analytics;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import ro.nibiru.events.api.analytics.AnalyticsService;

/**
 * Scrie fiecare masuratoare ca o linie JSON in {@code analytics/AAAA-LL-ZZ.jsonl}.
 * Formatul se incarca usor in Excel/BigQuery/pandas pentru rapoartele de brand.
 * Scrierea se face pe un thread separat, ca sa nu blocheze serverul.
 */
public final class JsonlAnalyticsService implements AnalyticsService {

    private static final Gson GSON = new Gson();

    private final Path directory;
    private final ZoneId zone;
    private final boolean enabled;
    private final Logger logger;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "nibiru-analytics");
        thread.setDaemon(true);
        return thread;
    });

    /** Extra destination for every line (NibiruCore's telemetry, when connected); null = none. */
    public interface Forward {
        void track(String name, UUID playerId, Map<String, Object> properties);
    }

    private volatile Forward forward;

    /** The folder with the {@code AAAA-LL-ZZ.jsonl} files (read by the brand reports). */
    public Path directory() {
        return directory;
    }

    public void setForward(Forward forward) {
        this.forward = forward;
    }

    public JsonlAnalyticsService(Path directory, ZoneId zone, boolean enabled, Logger logger) {
        this.directory = directory;
        this.zone = zone;
        this.enabled = enabled;
        this.logger = logger;
    }

    @Override
    public void track(String name, UUID playerId, Map<String, Object> properties) {
        write(name, playerId, properties);
    }

    @Override
    public void track(String name, Map<String, Object> properties) {
        write(name, null, properties);
    }

    private void write(String name, UUID playerId, Map<String, Object> properties) {
        Forward target = forward;
        if (target != null) {
            try {
                target.track(name, playerId, properties);
            } catch (RuntimeException e) {
                logger.log(Level.FINE, "Telemetry forward failed for " + name, e);
            }
        }
        if (!enabled) {
            return;
        }
        Instant now = Instant.now();
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("ts", now.toString());
        line.put("event", name);
        if (playerId != null) {
            line.put("player", playerId.toString());
        }
        line.put("props", properties);
        String json = GSON.toJson(line) + System.lineSeparator();
        Path file = directory.resolve(LocalDate.ofInstant(now, zone) + ".jsonl");
        writer.execute(() -> {
            try {
                Files.createDirectories(directory);
                Files.writeString(file, json, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                logger.log(Level.WARNING, "Nu am putut scrie analytics in " + file, e);
            }
        });
    }

    public void shutdown() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(5, TimeUnit.SECONDS)) {
                logger.warning("Analytics: unele linii nu au apucat sa fie scrise la oprire.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
