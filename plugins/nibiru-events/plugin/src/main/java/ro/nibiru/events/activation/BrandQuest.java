package ro.nibiru.events.activation;

import java.io.File;
import java.time.ZoneId;
import java.util.Collection;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.points.PointsService;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Text;

final class BrandQuest {
    private final File folder;
    private final ZoneId zone;
    private BrandDay day;

    BrandQuest(File folder, ZoneId zone) {
        this.folder = folder;
        this.zone = zone;
    }

    private BrandDay today() throws Exception {
        var date = EventClock.now().atZone(zone).toLocalDate();
        if (day == null || !day.date.equals(date)) day = new BrandDay(folder, date);
        return day;
    }

    int menu(CommandSender sender, boolean stats, Collection<Activation> games, ZoneService zones, ActivationService service) {
        try {
            BrandDay board = today();
            sender.sendMessage(Text.prefixed("<gold>Brand Quest • " + board.date + " • 5/5 = +50"));
            for (Activation a : games) {
                if (!ActivationService.BOOTHS.contains(a.brand())) continue;
                if (stats) {
                    sender.sendMessage(Text.mm(board.stats(a.brand())));
                    continue;
                }
                Location loc = zones.anchor(a.anchor()).map(l -> Frames.offset(l, a.offset())).orElse(null);
                String distance = "—", check = "";
                if (sender instanceof Player p) {
                    int best = board.best(a.brand(), p.getUniqueId());
                    check = best > 0 ? "<green>✔ " + best + "% " : "<gray>○ ";
                    if (loc != null && p.getWorld() == loc.getWorld())
                        distance = Math.round(p.getLocation().distance(loc)) + " m • X " + loc.getBlockX() + " Z " + loc.getBlockZ();
                }
                sender.sendMessage(Text.mm(check + "<aqua>" + service.name(a.brand()) + " <white>" + a.name()
                        + " <gray>" + distance + "\n    <gold>Top 3 • " + Text.escape(board.leaders(a.brand())))
                        .clickEvent(ClickEvent.suggestCommand("/ne brands"))
                        .hoverEvent(Text.mm(String.join("\n", a.howTo()))));
            }
            return 1;
        } catch (Exception ex) {
            org.bukkit.Bukkit.getLogger().log(Level.SEVERE, "Brand Quest", ex);
            return 0;
        }
    }

    /** Records a full round on today's board; true when it completed the player's Brand Quest (bonus paid). */
    boolean report(Game game, double score, int earned, PointsService points) throws Exception {
        Activation a = game.activation;
        Player player = game.player;
        UUID id = player.getUniqueId();
        BrandDay board = today();
        int percent = (int) Math.round(score * 100);
        board.record(a.brand(), id, player.getName(), percent, earned);
        boolean bonus = board.claim(id);
        board.save();
        if (bonus) points.award(player, 50, "brand-quest", "Brand Quest 5/5");
        var missing = board.remaining(id);
        String next = missing.isEmpty() ? "Complet!" : "Urmeaza " + game.service.name(missing.getFirst());
        player.sendMessage(Text.prefixed("<gold>Brand Quest " + (5-missing.size()) + "/5 • " + next + " • /ne brands"));
        String share = a.name() + " " + percent + "% • " + a.string("slogan", a.brand());
        player.sendMessage(Text.mm("<aqua>[Copiaza] <white>" + Text.escape(share)).clickEvent(ClickEvent.copyToClipboard(share)));
        return bonus;
    }
}
