package ro.nibiru.shop;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ro.nibiru.core.api.reward.Reward;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

/** Codes won on the prize wheel website, read from the file NibiruEvents appends them to (docs/PRIZE-WHEEL.md). */
final class WebWins {

    record Win(UUID player, String name, Reward reward) {
    }

    private final Tail file;
    private final Map<String, Win> byCode = new LinkedHashMap<>();
    private final Map<UUID, List<Reward>> byPlayer = new HashMap<>();

    WebWins(Path file, Logger log) {
        this.file = new Tail(file, log);
    }

    private void update() {
        file.poll(() -> {
            byCode.clear();
            byPlayer.clear();
        }, line -> {
            JsonObject o = JsonParser.parseString(line).getAsJsonObject();
            if (!o.has("code") || o.get("code").isJsonNull()) return;
            String code = o.get("code").getAsString();
            UUID player = UUID.fromString(o.get("player").getAsString());
            // Wins from before the resort got its name.
            String title = o.get("title").getAsString().replace("NIBIRU", "NEBUNIRU");
            Win win = new Win(player, o.get("name").getAsString(), new Reward("web-" + code, Reward.Kind.VOUCHER, title, "Castigat pe site, la Roata norocului.", code,
                    "shop_ticket", "Roata de pe site", Instant.parse(o.get("at").getAsString())));
            if (byCode.putIfAbsent(code, win) == null) byPlayer.computeIfAbsent(player, k -> new ArrayList<>()).add(win.reward);
        });
    }

    List<Reward> of(UUID player) {
        update();
        return byPlayer.getOrDefault(player, List.of());
    }

    Optional<Win> code(String code) {
        update();
        return Optional.ofNullable(byCode.get(code));
    }

    List<Win> all() {
        update();
        return List.copyOf(byCode.values());
    }
}
