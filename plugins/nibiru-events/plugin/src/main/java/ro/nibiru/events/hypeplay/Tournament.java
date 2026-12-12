package ro.nibiru.events.hypeplay;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import ro.nibiru.events.hypeplay.Round.Game;

/** One high score per player/game/day. Last payout survives midnight. */
final class Tournament {
    private final YamlConfiguration data = new YamlConfiguration();
    private final ZoneId zone;
    private final File file;
    private final int limit;
    private final long cooldown;

    Tournament(File file, ZoneId zone, int limit, long cooldown) throws Exception {
        this.zone = zone;
        this.file = file;
        this.limit = limit;
        this.cooldown = cooldown;
        if (file.exists()) data.load(file);
    }

    private String day(Instant now) {
        return LocalDate.ofInstant(now, zone).toString();
    }

    private String key(Instant now, Game game, UUID id) {
        return day(now) + "." + game + "." + id;
    }

    boolean eligible(Instant now, Game game, UUID id) {
        long last = data.getLong("paid." + game + "." + id, 0);
        return data.getInt(key(now, game, id) + ".count") < limit && now.getEpochSecond() - last >= cooldown;
    }

    void record(Instant now, Game game, UUID id, String name, int score, boolean paid) throws IOException {
        String path = key(now, game, id);
        data.set(path + ".name", name);
        data.set(path + ".score", Math.max(score, data.getInt(path + ".score")));
        if (paid) {
            data.set(path + ".count", data.getInt(path + ".count") + 1);
            data.set("paid." + game + "." + id, now.getEpochSecond());
        }
        data.save(file);
    }

    String top(Instant now, Game game, int count) {
        var section = data.getConfigurationSection(day(now) + "." + game);
        if (section == null) return "-";
        List<String> sorted = section.getKeys(false).stream()
                .sorted(java.util.Comparator.comparingInt(id -> -section.getInt(id + ".score")))
                .limit(count).map(id -> section.getString(id + ".name") + " " + section.getInt(id + ".score")).toList();
        return String.join("  /  ", sorted);
    }

    String board(Instant now) {
        StringBuilder text = new StringBuilder("<gold>HYPE PLAY   " + day(now) + "</gold>");
        for (Game game : List.of(Game.REACTION, Game.MEMORY, Game.SPRINT, Game.CLAW, Game.HOOP,
                Game.DANCE, Game.FOOTBALL, Game.CONSOLE)) {
            text.append("\n<aqua>").append(game).append("</aqua>  ").append(top(now, game, 3));
        }
        return text.toString();
    }
}
