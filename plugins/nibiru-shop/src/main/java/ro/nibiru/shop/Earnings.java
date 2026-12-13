package ro.nibiru.shop;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.configuration.ConfigurationSection;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Games that pay points (games.yml), and what each player earned today. The numbers come from NibiruEvents' public
 * ledger {@code data/points/ledger.jsonl}, which every {@code PointsBank.award} of every module ends up in.
 */
final class Earnings {

    /**
     * {@code source}: start of the ledger source. {@code rounds}: paid rounds a day, 0 = no limit. {@code needs}: plugin, or null.
     * {@code at}: x y z yaw, or null.
     */
    record Game(String id, String name, String text, String art, String pays, String source, int rounds, Duration pause, String needs, double[] at, double radius) {
    }

    record Today(int points, int rounds, Instant last) {
        static final Today NOTHING = new Today(0, 0, Instant.EPOCH);
    }

    private final Tail ledger;
    private final ZoneId zone;
    private final Map<UUID, Map<String, Today>> today = new HashMap<>();
    private LocalDate day;

    Earnings(Path ledger, ZoneId zone, Logger log) {
        this.ledger = new Tail(ledger, log);
        this.zone = zone;
    }

    static List<Game> read(ConfigurationSection yaml) {
        List<Game> games = new ArrayList<>();
        ConfigurationSection all = yaml.getConfigurationSection("games");
        if (all == null) return games;
        for (String id : all.getKeys(false)) {
            ConfigurationSection c = all.getConfigurationSection(id);
            List<Double> at = c.getDoubleList("at");
            games.add(new Game(id, c.getString("name", id), c.getString("text", ""), c.getString("art", "star"), c.getString("pays", ""),
                    c.getString("source", id), c.getInt("rounds"), Duration.ofMinutes(c.getInt("pause-minutes")), c.getString("needs"),
                    at.size() == 4 ? at.stream().mapToDouble(d -> d).toArray() : null, c.getDouble("radius", 20)));
        }
        return games;
    }

    void update(LocalDate now) {
        if (!now.equals(day)) today.clear();
        day = now;
        ledger.poll(today::clear, line -> {
            JsonObject o = JsonParser.parseString(line).getAsJsonObject();
            int delta = o.get("delta").getAsInt();
            Instant at = Instant.parse(o.get("ts").getAsString());
            // "ajustare" = given back or corrected, not earned.
            if (delta <= 0 || o.get("reason").getAsString().equals("ajustare") || !at.atZone(zone).toLocalDate().equals(day)) return;
            today.computeIfAbsent(UUID.fromString(o.get("player").getAsString()), k -> new HashMap<>())
                    .merge(o.get("source").getAsString(), new Today(delta, 1, at), Earnings::sum);
        });
    }

    private static Today sum(Today a, Today b) {
        return new Today(a.points + b.points, a.rounds + b.rounds, a.last.isAfter(b.last) ? a.last : b.last);
    }

    int total(UUID player) {
        return today.getOrDefault(player, Map.of()).values().stream().mapToInt(Today::points).sum();
    }

    Today of(UUID player, Game game) {
        return today.getOrDefault(player, Map.of()).entrySet().stream().filter(e -> e.getKey().startsWith(game.source))
                .map(Map.Entry::getValue).reduce(Today.NOTHING, Earnings::sum);
    }
}
