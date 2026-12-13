package ro.nibiru.plaza;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The best scores of the day per game, one per player. */
final class Best {

    record Entry(String player, String name, int score) {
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
        var games = y.getConfigurationSection("games");
        if (games == null || !today.toString().equals(y.getString("day"))) return;
        for (String game : games.getKeys(false)) {
            List<Entry> list = new ArrayList<>();
            for (Map<?, ?> m : games.getMapList(game))
                if (m.get("score") instanceof Number s) list.add(new Entry(String.valueOf(m.get("player")), String.valueOf(m.get("name")), s.intValue()));
            lists.put(game, list);
        }
    }

    List<Entry> of(String game, LocalDate today) {
        roll(today);
        return List.copyOf(lists.getOrDefault(game, List.of()));
    }

    /** @return the place in today's list, from 1, or 0 when it isn't this player's best or not good enough for the list */
    int add(String game, Entry e, LocalDate today) throws IOException {
        roll(today);
        if (e.score() <= 0) return 0;
        List<Entry> list = lists.computeIfAbsent(game, k -> new ArrayList<>());
        if (list.stream().anyMatch(o -> o.player().equals(e.player()) && o.score() >= e.score())) return 0;
        list.removeIf(o -> o.player().equals(e.player()));
        list.add(e);
        list.sort(Comparator.comparingInt(Entry::score).reversed()); // stable: who was first stays first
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
        lists.forEach((game, list) -> y.set("games." + game, list.stream().map(e -> Map.of("player", e.player(), "name", e.name(), "score", e.score())).toList()));
        y.save(file.toFile());
    }
}
