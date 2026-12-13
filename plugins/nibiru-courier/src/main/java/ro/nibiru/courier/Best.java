package ro.nibiru.courier;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The fastest couriers of the day per tour. People and distances differ per tour, so the list is sorted by speed. */
final class Best {

    record Entry(String player, String name, double seconds, double metres) {
        double kmh() {
            return seconds <= 0 ? 0 : metres / seconds * 3.6;
        }
    }

    private final Path file;
    private final int size;
    private final Map<String, List<Entry>> lists = new HashMap<>();
    private LocalDate day;

    Best(Path file, int size, LocalDate today) {
        this.file = file;
        this.size = size;
        this.day = today;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file.toFile());
        if (!today.toString().equals(y.getString("day"))) return;
        var tours = y.getConfigurationSection("tours");
        if (tours == null) return;
        for (String tour : tours.getKeys(false)) {
            List<Entry> list = new ArrayList<>();
            for (Map<?, ?> m : tours.getMapList(tour)) {
                if (m.get("seconds") instanceof Number s && m.get("metres") instanceof Number d)
                    list.add(new Entry(String.valueOf(m.get("player")), String.valueOf(m.get("name")), s.doubleValue(), d.doubleValue()));
            }
            lists.put(tour, list);
        }
    }

    List<Entry> of(String tour, LocalDate today) {
        roll(today);
        return List.copyOf(lists.getOrDefault(tour, List.of()));
    }

    /** @return the place in today's list, from 1, or 0 when it isn't this player's best or not fast enough for the list */
    int add(String tour, Entry e, LocalDate today) throws IOException {
        roll(today);
        List<Entry> list = lists.computeIfAbsent(tour, k -> new ArrayList<>());
        if (list.stream().anyMatch(o -> o.player().equals(e.player()) && o.kmh() >= e.kmh())) return 0;
        list.removeIf(o -> o.player().equals(e.player()));
        list.add(e);
        list.sort(Comparator.comparingDouble(Entry::kmh).reversed());
        while (list.size() > size) list.removeLast();
        save();
        return list.indexOf(e) + 1;
    }

    private void roll(LocalDate today) {
        if (today.equals(day)) return;
        day = today;
        lists.clear();
    }

    private void save() throws IOException {
        YamlConfiguration y = new YamlConfiguration();
        y.set("day", day.toString());
        lists.forEach((tour, list) -> y.set("tours." + tour, list.stream().map(e -> Map.of("player", e.player(), "name", e.name(),
                "seconds", Math.round(e.seconds() * 10) / 10.0, "metres", Math.round(e.metres()))).toList()));
        y.save(file.toFile());
    }
}
