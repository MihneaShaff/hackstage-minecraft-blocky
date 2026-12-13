package ro.nibiru.food;

import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

/** MiniMessage with {@code {name}} holes. What goes into a hole is always plain text. */
final class Look {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private Look() {}

    static Component mm(String text) {
        return MM.deserialize(text);
    }

    static Component item(String text) {
        return mm(text).decoration(TextDecoration.ITALIC, false);
    }

    static String fill(String text, Object... holes) {
        for (int i = 0; i + 1 < holes.length; i += 2)
            text = text.replace("{" + holes[i] + "}", MM.escapeTags(String.valueOf(holes[i + 1])));
        return text;
    }

    static String fill(Map<String, String> texts, String key, Object... holes) {
        return fill(texts.getOrDefault(key, key), holes);
    }

    /** A name the way a coffee shop writes it on a cup. */
    static String misspell(String name) {
        String s = name.replaceAll("[^A-Za-z]", "").toLowerCase(java.util.Locale.ROOT);
        if (s.length() < 3) return "Hamlet";
        int cut = 1 + Math.floorMod(name.hashCode(), s.length() - 2);
        String vowels = "aeiou";
        char c = s.charAt(cut);
        String swap = vowels.indexOf(c) >= 0 ? "" + vowels.charAt((vowels.indexOf(c) + 2) % 5) : c + "h";
        s = s.substring(0, cut) + swap + s.substring(cut + 1);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
