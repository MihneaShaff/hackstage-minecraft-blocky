package ro.nibiru.skate;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The controls, on the right side of the screen while a player is on a board: the game's own sidebar, so it sits in the
 * same place and size at every GUI scale and window size, away from the top-left HUD, the points bar at the top and the
 * trick line above the hotbar. Key pictures are glyphs of the pack font {@code nibiru:skate_keys}.
 *
 * <p>The player gets a scoreboard of their own for the ride and their old one back afterwards. The teams of the main
 * scoreboard are copied into it, so name tags and collisions of everybody else look the same as before. A player whose
 * scoreboard already shows a sidebar of another plugin keeps it, and gets no panel.
 */
final class Panel {

    static final Key FONT = Key.key("nibiru", "skate_keys");
    static final String W = "", A = "", D = "", S = "", SPACE = "", SHIFT = "", MOUSE = "";

    private final Map<UUID, Scoreboard> before = new HashMap<>();

    /** The lines, top to bottom, as MiniMessage; {@code <key:X>} is the picture of key X. */
    static final List<String> LINES = List.of(
            "<key:W> <#f5b014>sau</#f5b014> <key:MOUSE> <white>impingi <gray>(orice click)",
            "<key:A><key:D> <white>virezi",
            "<key:SPACE> <white>tine, apoi lasa: <#f5b014>ollie",
            "<white>Ollie pe o bara: <#f5b014>grind",
            "<key:SHIFT> <white>cobori de pe placa",
            "<#43e0ff>/skate cursa <white>cursa de 60 s",
            "<gray>/skate ui ascunde panoul");

    static Component line(String text) {
        for (var key : Map.of("W", W, "A", A, "D", D, "S", S, "SPACE", SPACE, "SHIFT", SHIFT, "MOUSE", MOUSE).entrySet())
            text = text.replace("<key:" + key.getKey() + ">", "<font:" + FONT.asString() + ">" + key.getValue() + "</font>");
        return Texts.mm(text);
    }

    void show(Player p) {
        if (before.containsKey(p.getUniqueId())) return;
        Scoreboard old = p.getScoreboard();
        if (old.getObjective(DisplaySlot.SIDEBAR) != null) return;
        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        copyTeams(old == main ? main : old, board);
        Objective o = board.registerNewObjective("skate", Criteria.DUMMY, Texts.mm("<#f5b014><b>PE PLACA</b>"));
        o.numberFormat(NumberFormat.blank());
        o.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (int i = 0; i < LINES.size(); i++) {
            var score = o.getScore("skate." + i);
            score.setScore(LINES.size() - i);
            score.customName(line(LINES.get(i)).colorIfAbsent(NamedTextColor.WHITE));
        }
        before.put(p.getUniqueId(), old);
        p.setScoreboard(board);
    }

    void hide(Player p) {
        Scoreboard old = before.remove(p.getUniqueId());
        if (old == null || !p.isOnline()) return;
        var now = p.getScoreboard().getObjective("skate");
        if (now != null && now.getDisplaySlot() == DisplaySlot.SIDEBAR) p.setScoreboard(old);
    }

    void forget(Player p) {
        before.remove(p.getUniqueId());
    }

    @SuppressWarnings("deprecation") // Team colours have no other setter that keeps the legacy colour of name tags
    private static void copyTeams(Scoreboard from, Scoreboard to) {
        for (Team t : from.getTeams()) {
            Team n = to.registerNewTeam(t.getName());
            n.displayName(t.displayName());
            n.prefix(t.prefix());
            n.suffix(t.suffix());
            if (t.hasColor()) n.color(NamedTextColor.nearestTo(t.color()));
            n.setAllowFriendlyFire(t.allowFriendlyFire());
            n.setCanSeeFriendlyInvisibles(t.canSeeFriendlyInvisibles());
            for (Team.Option option : Team.Option.values()) n.setOption(option, t.getOption(option));
            n.addEntries(t.getEntries());
        }
    }
}
