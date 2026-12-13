package ro.nibiru.circus;

import org.bukkit.entity.Player;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.core.api.points.PointsBank;

import java.time.LocalDate;
import java.util.Map;

/** Points through the shared bank, with a daily limit per game on top of the bank's own cap. */
final class Purse {

    private final Stage stage;
    private final PlayerStore data;

    Purse(Stage stage) {
        this.stage = stage;
        this.data = stage.api.playerData().namespace("circus");
    }

    void pay(Player p, String game, int amount, int limit, String reason) {
        stage.api.telemetry().track("circus." + game, p.getUniqueId(), Map.of("points", amount));
        PointsBank bank = PointsBank.find().orElse(null);
        if (amount <= 0 || bank == null) return;
        LocalDate today = stage.api.clock().localNow().toLocalDate();
        String key = "daily." + game, saved = data.getString(p.getUniqueId(), key, null);
        int allowed = Daily.allowed(saved, today, amount, limit);
        if (allowed == 0) {
            stage.later(30, () -> Text.bar(p, "<gray>Ai luat toate punctele de azi de aici. Acum joci pentru aplauze!</gray>"));
            return;
        }
        int paid = bank.award(p, allowed, "circus." + game, reason);
        data.set(p.getUniqueId(), key, Daily.after(saved, today, paid));
    }
}
