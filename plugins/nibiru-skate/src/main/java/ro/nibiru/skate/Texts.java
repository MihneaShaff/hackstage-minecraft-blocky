package ro.nibiru.skate;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

/** MiniMessage, plain letters only (docs/RESORT-PLAN.md). */
final class Texts {

    static final String PREFIX = "<#43e0ff><b>SKATEPARK</b></#43e0ff> <dark_gray>»</dark_gray> ";

    static Component mm(String text) {
        return MiniMessage.miniMessage().deserialize(text);
    }

    static Component chat(String text) {
        return mm(PREFIX + "<white>" + text);
    }

    /** 12340 -> 12.340 */
    static String number(int n) {
        return String.format(java.util.Locale.ROOT, "%,d", n).replace(',', '.');
    }

    /** Where the balance is: a needle between two ends, red near them. */
    static String balance(double b) {
        int width = 15, at = (int) Math.round((Math.clamp(b, -1, 1) + 1) / 2 * (width - 1));
        String colour = Math.abs(b) < .45 ? "#91e84e" : Math.abs(b) < .75 ? "#f5b014" : "#ff5f5f";
        return "<dark_gray>" + "|".repeat(at) + "<" + colour + "><b>|</b><dark_gray>" + "|".repeat(width - 1 - at);
    }

    private Texts() {
    }
}
