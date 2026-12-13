package ro.nibiru.events.openstage;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * {@code data/yourshow.yml}: the best shows of the day, and who paid for a show that has not happened yet, so a crash never
 * eats anybody's points.
 */
final class ShowBook {

    record Best(UUID player, String name, int score, int stars, String song, String art) {
    }

    record Owed(String name, int price) {
    }

    private final File file;
    private final Logger logger;
    private final Map<UUID, Owed> owed = new LinkedHashMap<>();
    private final List<Best> best = new ArrayList<>();
    private LocalDate day;
    private Boolean enabled;

    ShowBook(File file, Logger logger) {
        this.file = file;
        this.logger = logger;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        if (yaml.isBoolean("enabled")) enabled = yaml.getBoolean("enabled");
        day = yaml.isString("day") ? LocalDate.parse(yaml.getString("day")) : null;
        for (Map<?, ?> b : yaml.getMapList("best")) {
            best.add(new Best(UUID.fromString(String.valueOf(b.get("player"))), String.valueOf(b.get("name")), ((Number) b.get("score")).intValue(),
                    ((Number) b.get("stars")).intValue(), String.valueOf(b.get("song")), b.get("art") instanceof String art ? art : "show"));
        }
        ConfigurationSection root = yaml.getConfigurationSection("owed");
        if (root != null) for (String id : root.getKeys(false)) {
            owed.put(UUID.fromString(id), new Owed(root.getString(id + ".name", ""), root.getInt(id + ".price")));
        }
    }

    /** What an organiser chose with a command; null = what the config says. */
    Boolean enabled() {
        return enabled;
    }

    void enabled(boolean on) {
        enabled = on;
        save();
    }

    void owe(UUID player, String name, int price) {
        owed.put(player, new Owed(name, price));
        save();
    }

    Owed settle(UUID player) {
        Owed o = owed.remove(player);
        if (o != null) save();
        return o;
    }

    Map<UUID, Owed> owed() {
        return Map.copyOf(owed);
    }

    /** Keeps a player's best show of the day. Returns their place today, from 1. */
    int add(LocalDate today, Best show) {
        if (!today.equals(day)) best.clear();
        day = today;
        Best before = best.stream().filter(b -> b.player().equals(show.player())).findFirst().orElse(null);
        if (before == null || before.score() < show.score()) {
            best.remove(before);
            best.add(show);
            best.sort(Comparator.comparingInt(Best::score).reversed());
            save();
        }
        for (int i = 0; i < best.size(); i++) if (best.get(i).player().equals(show.player())) return i + 1;
        return best.size();
    }

    List<Best> best(LocalDate today, int most) {
        return today.equals(day) ? List.copyOf(best.subList(0, Math.min(most, best.size()))) : List.of();
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        if (enabled != null) yaml.set("enabled", enabled);
        if (day != null) yaml.set("day", day.toString());
        yaml.set("best", best.stream().map(b -> Map.of("player", b.player().toString(), "name", b.name(), "score", b.score(), "stars", b.stars(), "song", b.song(), "art", b.art())).toList());
        owed.forEach((id, o) -> {
            yaml.set("owed." + id + ".name", o.name());
            yaml.set("owed." + id + ".price", o.price());
        });
        try {
            yaml.save(file);
        } catch (IOException e) {
            logger.log(Level.WARNING, "Nu am putut salva " + file.getName(), e);
        }
    }
}
