package ro.nibiru.ui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Characters of the {@code ui:ui} font, from glyphs.properties (generated together with the pack). */
final class Glyphs {

    static final Key FONT = Key.key("ui", "ui");
    private static final int LINE = 9;

    private record Glyph(String text, int advance) {
    }

    /** A pin on the map, in world blocks. */
    record Pin(double x, double z, TextColor color) {
    }

    private final Map<String, Glyph> glyphs = new HashMap<>();
    private final Map<String, Integer> advances = new HashMap<>();
    private final int mapWidth, mapHeight;
    private final double minX, minZ, maxX, maxZ;

    Glyphs() {
        Properties p = new Properties();
        try (InputStream in = Glyphs.class.getResourceAsStream("/glyphs.properties")) {
            if (in == null) throw new IllegalStateException("glyphs.properties is missing from the jar");
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String[] size = ((String) p.remove("map.size")).split(","), world = ((String) p.remove("map.world")).split(",");
        mapWidth = Integer.parseInt(size[0]);
        mapHeight = Integer.parseInt(size[1]);
        minX = Double.parseDouble(world[0]);
        minZ = Double.parseDouble(world[1]);
        maxX = Double.parseDouble(world[2]);
        maxZ = Double.parseDouble(world[3]);
        p.forEach((name, v) -> {
            String[] parts = v.toString().split(",");
            glyphs.put(name.toString(), new Glyph(Character.toString(Integer.parseInt(parts[0], 16)), Integer.parseInt(parts[1])));
        });
        glyphs.values().forEach(g -> advances.put(g.text, g.advance));
    }

    /** Width of one of our characters, 0 for an unknown one. */
    int advance(String character) {
        return advances.getOrDefault(character, 0);
    }

    boolean has(String name) {
        return glyphs.containsKey(name);
    }

    Component icon(String name) {
        return draw("icon." + name, NamedTextColor.WHITE);
    }

    Component draw(String name, TextColor color) {
        Glyph g = glyphs.get(name);
        return g == null ? Component.empty() : styled(g.text, color);
    }

    private static Component styled(String text, TextColor color) {
        // Bold would widen every glyph by 1 px and break the spacing; the shadow would smear the art.
        return Component.text(text, color).font(FONT).shadowColor(ShadowColor.none())
                .decoration(TextDecoration.BOLD, false).decoration(TextDecoration.ITALIC, false);
    }

    Component space(int pixels) {
        StringBuilder s = new StringBuilder();
        int sign = pixels < 0 ? -1 : 1, left = Math.abs(pixels);
        for (int bit = 512; bit > 0; bit >>= 1) {
            while (left >= bit) {
                s.append(glyphs.get("space." + sign * bit).text);
                left -= bit;
            }
        }
        return styled(s.toString(), NamedTextColor.WHITE);
    }

    /** Blank lines that keep the text below clear of a glyph {@code height} px tall. */
    static Component clear(int height) {
        return Component.text("\n".repeat(Math.max(0, (height + LINE - 1) / LINE - 1)));
    }

    /** The site map with a dot per pin and the player's face on top, {@code you} clamped to the edge. */
    Component map(List<Pin> pins, Pin you) {
        Glyph map = glyphs.get("map.site");
        var line = Component.text().append(styled(map.text, NamedTextColor.WHITE));
        int cursor = map.advance;
        for (Pin pin : pins) cursor = mark(line, cursor, "dot", pin, 3);
        if (you != null) cursor = mark(line, cursor, "you", you, 5);
        return line.append(space(mapWidth - cursor)).append(clear(mapHeight)).build();
    }

    private int mark(net.kyori.adventure.text.TextComponent.Builder line, int cursor, String kind, Pin pin, int half) {
        int x = clamp((pin.x - minX) / (maxX - minX) * mapWidth, half + 2, mapWidth - half - 3);
        int y = clamp((pin.z - minZ) / (maxZ - minZ) * mapHeight, half + 2, mapHeight - half - 3) & ~1;
        Glyph g = glyphs.get(kind + "." + y);
        line.append(space(x - half - cursor)).append(styled(g.text, pin.color));
        return x - half + g.advance;
    }

    boolean onMap(double x, double z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    /** Where a world position is on a site map of w x h pixels. */
    int[] onMap(double x, double z, int w, int h) {
        return new int[]{clamp((x - minX) / (maxX - minX) * w, 6, w - 7), clamp((z - minZ) / (maxZ - minZ) * h, 11, h - 4)};
    }

    private static int clamp(double v, int lo, int hi) {
        return (int) Math.max(lo, Math.min(hi, Math.round(v)));
    }
}
