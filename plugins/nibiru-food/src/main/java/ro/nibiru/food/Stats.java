package ro.nibiru.food;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import org.bukkit.configuration.file.YamlConfiguration;

/** Counts of the day per restaurant, kept over restarts. At midnight they go out as one telemetry line each. */
final class Stats {
    private final File file;
    private final Map<String, Map<String, Long>> today = new TreeMap<>();
    private LocalDate day;
    private boolean dirty;

    Stats(File file, LocalDate now) {
        this.file = file;
        var yml = YamlConfiguration.loadConfiguration(file);
        day = yml.isString("day") ? LocalDate.parse(yml.getString("day")) : now;
        var root = yml.getConfigurationSection("restaurants");
        if (root != null) for (String id : root.getKeys(false)) {
            var counts = new LinkedHashMap<String, Long>();
            var c = root.getConfigurationSection(id);
            for (String key : c.getKeys(false)) counts.put(key, c.getLong(key));
            today.put(id, counts);
        }
    }

    void add(String restaurant, String what, long n) {
        today.computeIfAbsent(restaurant, k -> new LinkedHashMap<>()).merge(what, n, Long::sum);
        dirty = true;
    }

    Map<String, Map<String, Long>> today() {
        return today;
    }

    /** The finished day and its counts, once, when a new day started; else null. */
    Map.Entry<LocalDate, Map<String, Map<String, Long>>> roll(LocalDate now) {
        if (now.equals(day)) return null;
        var old = Map.entry(day, Map.copyOf(today));
        day = now;
        today.clear();
        dirty = true;
        return old;
    }

    void save() throws IOException {
        if (!dirty) return;
        var yml = new YamlConfiguration();
        yml.set("day", day.toString());
        today.forEach((id, counts) -> counts.forEach((k, v) -> yml.set("restaurants." + id + "." + k, v)));
        yml.save(file);
        dirty = false;
    }
}
