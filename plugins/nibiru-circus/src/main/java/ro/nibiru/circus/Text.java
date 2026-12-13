package ro.nibiru.circus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

import java.time.Duration;

final class Text {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private Text() {
    }

    static Component mm(String s) {
        return MM.deserialize(s);
    }

    static String esc(String s) {
        return MM.escapeTags(s);
    }

    static void bar(Player p, String s) {
        p.sendActionBar(mm(s));
    }

    static void title(Player p, String big, String small, int stayMs) {
        p.showTitle(Title.title(mm(big), mm(small), Title.Times.times(Duration.ZERO, Duration.ofMillis(stayMs), Duration.ofMillis(250))));
    }

    static String points(int n) {
        return n == 1 ? "un punct" : n + " puncte";
    }
}
