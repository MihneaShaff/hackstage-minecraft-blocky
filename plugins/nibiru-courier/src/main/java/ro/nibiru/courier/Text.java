package ro.nibiru.courier;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.Locale;

/** MiniMessage and the few formats the game repeats. */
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

    static String clock(double seconds) {
        int s = (int) Math.max(0, Math.ceil(seconds));
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    /** "un colet", "3 colete". */
    static String parcels(int n) {
        return n == 1 ? "un colet" : n + " colete";
    }
}
