package ro.nibiru.core.api.brand;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import ro.nibiru.core.api.Ids;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A brand (sponsor, stage, food chain…) shared by all modules.
 *
 * @param id    stable id ({@link Ids}), e.g. {@code beach-please}
 * @param name  display name
 * @param color hex colour, normalised to {@code #RRGGBB}
 * @param logo  optional logo glyph: a resource-pack font character such as {@code ""}, or {@code null}
 */
public record Brand(String id, String name, String color, String logo) {

    private static final Pattern HEX = Pattern.compile("#?([0-9a-fA-F]{6})");

    public Brand {
        Ids.require(id, "brand");
        name = name == null || name.isBlank() ? id : name;
        color = normalizeColor(color);
        if (logo != null && logo.isEmpty()) logo = null;
    }

    /**
     * {@code "ff4fd8"}, {@code "#FF4FD8"} → {@code "#FF4FD8"}.
     *
     * @throws IllegalArgumentException if not a 6-digit hex colour
     */
    public static String normalizeColor(String hex) {
        var m = hex == null ? null : HEX.matcher(hex.trim());
        if (m == null || !m.matches()) throw new IllegalArgumentException("Invalid colour '" + hex + "': use #RRGGBB");
        return "#" + m.group(1).toUpperCase(Locale.ROOT);
    }

    public TextColor textColor() {
        return TextColor.fromHexString(color);
    }

    public int rgb() {
        return Integer.parseInt(color.substring(1), 16);
    }

    /** Logo glyph (if any) followed by the name, in the brand colour. */
    public Component displayName() {
        String text = logo == null ? name : logo + " " + name;
        return Component.text(text, textColor());
    }
}
