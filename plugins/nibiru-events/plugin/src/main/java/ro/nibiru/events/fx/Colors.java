package ro.nibiru.events.fx;

import java.util.Locale;
import java.util.Map;
import org.bukkit.Color;

/** Culori din YAML: hex ({@code #ff4fd8}) sau nume de culori de scena ({@code red}, {@code uv}, {@code warm}...). */
public final class Colors {

    /** Culori "de lumini": saturate, ca gelurile si LED-urile de scena. */
    private static final Map<String, Integer> NAMED = Map.ofEntries(
            Map.entry("classic", 0xff7629),
            Map.entry("white-hot", 0xfffaeb),
            Map.entry("white", 0xffffff),
            Map.entry("warm", 0xffd8a0),
            Map.entry("cold", 0xd8ecff),
            Map.entry("red", 0xff1a1a),
            Map.entry("orange", 0xff7a00),
            Map.entry("amber", 0xffb000),
            Map.entry("yellow", 0xfff200),
            Map.entry("lime", 0x9dff00),
            Map.entry("green", 0x00ff4c),
            Map.entry("cyan", 0x00e5ff),
            Map.entry("blue", 0x1a4dff),
            Map.entry("uv", 0x6a00ff),
            Map.entry("purple", 0xa100ff),
            Map.entry("magenta", 0xff00d4),
            Map.entry("pink", 0xff4fd8),
            Map.entry("nibiru", 0xff4fd8),
            Map.entry("gold", 0xffc640));

    private Colors() {
    }

    /** {@code #ff4fd8}, {@code ff4fd8} sau un nume (vezi {@link #NAMED}) -> Color; fallback daca nu se poate citi. */
    public static Color parse(String value, Color fallback) {
        if (value == null) {
            return fallback;
        }
        String text = value.trim().toLowerCase(Locale.ROOT);
        Integer named = NAMED.get(text);
        if (named != null) {
            return Color.fromRGB(named);
        }
        String clean = text.startsWith("#") ? text.substring(1) : text;
        try {
            return Color.fromRGB(Integer.parseInt(clean, 16));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
