package ro.nibiru.events.activation;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;

/** Daily board is private. Only aggregate values go in the organizer export. */
final class BrandDay {
    private final File scores, report;
    private final YamlConfiguration board = new YamlConfiguration();
    private final YamlConfiguration totals = new YamlConfiguration();
    final LocalDate date;

    BrandDay(File folder, LocalDate date) throws Exception {
        this.date = date;
        scores = new File(folder, "players-" + date + ".yml");
        report = new File(folder, "report-" + date + ".yml");
        if (scores.exists()) board.load(scores);
        for (String id : ActivationService.BOOTHS) summarize(id);
    }

    private void summarize(String brand) {
        String key = brand + ".";
        int plays = board.getInt(key + "plays");
        var players = board.getConfigurationSection(key + "players");
        totals.set(key + "plays", plays);
        totals.set(key + "unique", players == null ? 0 : players.getKeys(false).size());
        totals.set(key + "average-percent", Math.round(board.getDouble(key + "sum") * 100 / Math.max(1, plays)) / 100.0);
        totals.set(key + "points", board.getInt(key + "points"));
    }

    int best(String brand, UUID id) {
        return board.getInt(brand + ".players." + id + ".best");
    }

    void record(String brand, UUID id, String name, int percent, int points) {
        String key = brand + ".";
        String player = key + "players." + id;
        board.set(player + ".name", name);
        board.set(player + ".best", Math.max(percent, best(brand, id)));
        board.set(key + "plays", board.getInt(key + "plays") + 1);
        board.set(key + "sum", board.getLong(key + "sum") + percent);
        board.set(key + "points", board.getLong(key + "points") + points);
        summarize(brand);
    }

    List<String> remaining(UUID player) {
        return ActivationService.BOOTHS.stream().filter(b -> best(b, player) == 0).sorted().toList();
    }

    boolean claim(UUID player) {
        String key = "quest." + player;
        if (board.getBoolean(key) || !remaining(player).isEmpty()) return false;
        board.set(key, true);
        return true;
    }

    void save() throws IOException {
        board.save(scores);
        totals.save(report);
    }

    String leaders(String brand) {
        var section = board.getConfigurationSection(brand + ".players");
        if (section == null) return "—";
        return String.join(" • ", section.getKeys(false).stream()
                .sorted(Comparator.comparingInt(id -> -section.getInt(id + ".best")))
                .limit(3).map(id -> section.getString(id + ".name") + " " + section.getInt(id + ".best") + "%").toList());
    }

    String stats(String brand) {
        return brand + " • " + totals.getInt(brand + ".plays") + " jocuri • " + totals.getInt(brand + ".unique")
                + " unici • " + totals.getDouble(brand + ".average-percent") + "% medie • "
                + totals.getLong(brand + ".points") + " puncte";
    }
}
