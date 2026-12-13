package ro.nibiru.circus;

import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;

/** The best cannon shot of the day, on the podium. Kept in record.yml, so a restart doesn't take it away. */
final class DayRecord {

    private final Stage stage;
    private final Cast cast;
    private final Path file;
    private final Location top;
    private TextDisplay board;
    private LocalDate day;
    private UUID id;
    private String name = "";
    private int score;

    DayRecord(Stage stage, Cast cast, Path file, Location top) {
        this.stage = stage;
        this.cast = cast;
        this.file = file;
        this.top = top;
        var y = YamlConfiguration.loadConfiguration(file.toFile());
        if (today().toString().equals(y.getString("day"))) {
            try {
                id = UUID.fromString(y.getString("id", ""));
                name = y.getString("name", "");
                score = y.getInt("score");
            } catch (IllegalArgumentException e) {
                stage.plugin.getLogger().warning(file + ": " + e.getMessage());
            }
        }
        day = today();
    }

    private LocalDate today() {
        return stage.api.clock().localNow().toLocalDate();
    }

    /** True if this is the new best of today. The first one with a score keeps the podium. */
    boolean offer(Player p, int points) {
        midnight();
        if (points <= score) return false;
        id = p.getUniqueId();
        name = p.getName();
        score = points;
        var y = new YamlConfiguration();
        y.set("day", day.toString());
        y.set("id", id.toString());
        y.set("name", name);
        y.set("score", score);
        try {
            y.save(file.toFile());
        } catch (IOException e) {
            stage.plugin.getLogger().warning("Could not save " + file + ": " + e);
        }
        show();
        return true;
    }

    /** A new day starts with an empty podium. */
    void midnight() {
        LocalDate today = today();
        if (today.equals(day)) return;
        day = today;
        id = null;
        name = "";
        score = 0;
        if (board != null) show();
    }

    void show() {
        stage.remove(board);
        board = stage.sign(top.clone().add(0, id == null ? 1.4 : 2.75, 0), "<b><#ffd166>RECORDUL ZILEI</#ffd166></b>\n"
                + (id == null ? "<white>Podiumul e liber. Intra in tun!</white>" : "<white>" + Text.esc(name) + "</white> <#7dff7a>" + score + " din 9</#7dff7a>"), 1);
        cast.winner(top, id, name);
    }

    void hide() {
        board = null;
    }
}
