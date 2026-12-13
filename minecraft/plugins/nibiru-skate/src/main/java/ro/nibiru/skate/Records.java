package ro.nibiru.skate;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Today's best combo and best timed run of every skater. */
final class Records {

    enum Kind { COMBO, RUN }

    record Entry(UUID player, String name, int score) {
    }

    private static final int KEEP_DAYS = 14;
    private final File file;
    private final Logger log;
    private final YamlConfiguration data;

    Records(File file, Logger log) {
        this.file = file;
        this.log = log;
        data = YamlConfiguration.loadConfiguration(file);
    }

    List<Entry> top(LocalDate day, Kind kind, int count) {
        ConfigurationSection s = data.getConfigurationSection(path(day, kind));
        if (s == null) return List.of();
        return s.getKeys(false).stream().map(id -> new Entry(UUID.fromString(id), s.getString(id + ".name", "?"), s.getInt(id + ".score")))
                .sorted(Comparator.comparingInt(Entry::score).reversed()).limit(count).toList();
    }

    /** Keeps the score if it is the player's best of the day. Returns true if it is now the best of everybody. */
    boolean offer(LocalDate day, Kind kind, UUID player, String name, int score) {
        if (score <= 0) return false;
        var best = top(day, kind, 1);
        boolean first = best.isEmpty() || score > best.getFirst().score();
        String at = path(day, kind) + "." + player;
        if (score > data.getInt(at + ".score")) {
            data.set(at + ".score", score);
            data.set(at + ".name", name);
            save(day);
        }
        return first;
    }

    private void save(LocalDate today) {
        for (String day : data.getKeys(false)) if (LocalDate.parse(day).isBefore(today.minusDays(KEEP_DAYS))) data.set(day, null);
        try {
            data.save(file);
        } catch (IOException e) {
            log.log(Level.WARNING, "records.yml", e);
        }
    }

    private static String path(LocalDate day, Kind kind) {
        return day + "." + kind.name().toLowerCase(java.util.Locale.ROOT);
    }
}
