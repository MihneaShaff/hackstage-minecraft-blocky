package ro.nibiru.ui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

/**
 * One full-screen page on the 480 x 270 canvas, (0,0) top left, 1 unit = 1 art pixel. Pages are built here, {@link Canvas}
 * sends them, the text shader of the pack draws them. Layers: a higher {@code z} (0-400) is further in front.
 */
final class Sheet {

    static final int WIDTH = 480, HEIGHT = 270;
    private static final Key FONT = Key.key("ui", "canvas");

    /** How the shader treats a piece; same numbers as tools/shaders/canvas.glsl. */
    enum Mode { PLAIN, COVER, CURSOR, HOVER, PULSE, FLOAT, PARALLAX, FRAME, BLINK, GRAY, DRIFT }

    /** One text display: position of its origin, already in canvas units with y up. */
    record Item(Component text, float x, float y, float z, float scaleX, float scaleY, Mode mode, int param, boolean shadow, boolean left) {
        static final Item BLANK = new Item(Component.empty(), 0, 0, -400, 1, 1, Mode.PLAIN, 0, false, false);
    }

    /** Something you can point at. {@code action} may be null (only a hint), {@code hint} too. */
    record Zone(int x, int y, int w, int h, Action action, Component hint) {
        boolean has(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private record Tile(String text, int x, int y, int ascent, int advance) {
    }

    record Picture(int width, int height, List<Tile> tiles) {
    }

    private static final Map<String, Picture> PICTURES = new HashMap<>();

    static {
        Properties p = new Properties();
        try (var in = new InputStreamReader(Objects.requireNonNull(Sheet.class.getResourceAsStream("/canvas.properties")), StandardCharsets.UTF_8)) {
            p.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        p.forEach((name, value) -> {
            String[] parts = value.toString().split(";"), size = parts[0].split(",");
            List<Tile> tiles = new ArrayList<>();
            for (int i = 1; i < parts.length; i++) {
                String[] t = parts[i].split(",");
                tiles.add(new Tile(Character.toString(Integer.parseInt(t[0], 16)), Integer.parseInt(t[1]), Integer.parseInt(t[2]),
                        Integer.parseInt(t[3]), Integer.parseInt(t[4])));
            }
            PICTURES.put(name.toString(), new Picture(Integer.parseInt(size[0]), Integer.parseInt(size[1]), tiles));
        });
    }

    final String id;
    final List<Item> items = new ArrayList<>();
    final List<Zone> zones = new ArrayList<>();
    /** Where sneaking or "back" leads; null closes the menu. */
    Action back;
    /** Where the hint of the zone under the mouse is written, and what stands there otherwise. */
    Zone hintArea;
    /** When above 0 the hint is a single line, cut at this width. */
    int hintLine;
    /** When above 0 the hint has at most this many lines. */
    int hintRows;
    private final Text text;

    Sheet(String id, Text text) {
        this.id = id;
        this.text = text;
    }

    static Picture picture(String name) {
        return Objects.requireNonNull(PICTURES.get(name), name);
    }

    static boolean has(String name) {
        return PICTURES.containsKey(name);
    }

    // ------------------------------------------------------------------ pictures

    Sheet draw(String picture, int x, int y, int z) {
        return draw(picture, x, y, z, Mode.PLAIN, 0, NamedTextColor.WHITE);
    }

    Sheet draw(String picture, int x, int y, int z, Mode mode, int param, TextColor tint) {
        Picture p = picture(picture);
        if (mode == Mode.HOVER || mode == Mode.PULSE) {
            // The shader needs to know how big the picture is, and the text colour is the only thing left to say it with.
            if (p.tiles.size() != 1) throw new IllegalArgumentException(picture + " is too big for a hover picture");
            tint = TextColor.color(p.width, p.height, 255);
        }
        for (Tile t : p.tiles) {
            items.add(glyph(Component.text(t.text, tint).font(FONT).shadowColor(ShadowColor.none()), x + t.x, y + t.y, z, 1, 1, t.ascent, t.advance, mode, param));
        }
        return this;
    }

    /** Stretched over the whole window, also outside the canvas. One tile only. */
    Sheet cover(String picture, int z) {
        Picture p = picture(picture);
        Tile t = p.tiles.getFirst();
        items.add(glyph(Component.text(t.text, NamedTextColor.WHITE).font(FONT).shadowColor(ShadowColor.none()), 0, 0, z,
                (float) WIDTH / p.width, (float) HEIGHT / p.height, t.ascent, t.advance, Mode.COVER, 0));
        return this;
    }

    /** A filled rectangle, for bars and lines. */
    Sheet fill(int x, int y, int w, int h, int z, TextColor color) {
        if (w <= 0 || h <= 0) return this;
        Tile t = picture("pixel").tiles.getFirst();
        items.add(glyph(Component.text(t.text, color).font(FONT).shadowColor(ShadowColor.none()), x, y, z, w, h, t.ascent, t.advance, Mode.PLAIN, 0));
        return this;
    }

    /** A character of the {@code ui:ui} font (icons, stamps), by its top-left corner. */
    Sheet glyph(Component character, int width, int ascent, int x, int y, int z) {
        return glyph(character, width, ascent, x, y, z, 1, Mode.PLAIN);
    }

    Sheet glyph(Component character, int width, int ascent, int x, int y, int z, int scale, Mode mode) {
        items.add(glyph(character, x, y, z, scale, scale, ascent, width + 1, mode, 0));
        return this;
    }

    /** A card picture by its top-left corner. */
    Sheet art(Cards.Art art, int x, int y, int z, Mode mode) {
        items.add(glyph(art.glyph(), x, y, z, 1, 1, art.ascent(), art.advance(), mode, 0));
        return this;
    }

    /** The client centres a line of advance A on its origin: the first pixel sits at 1 - A/2, the top 9 px above (baseline rules). */
    private static Item glyph(Component c, int x, int y, int z, float sx, float sy, int ascent, int advance, Mode mode, int param) {
        return new Item(c, x - WIDTH / 2f - sx * (1 - advance / 2f), HEIGHT / 2f - y - sy * (9 - (7 - ascent)), z - 400, sx, sy, mode, param, false, false);
    }

    // ------------------------------------------------------------------ text

    /** Wrapped text with its top-left corner at x, y. Returns the y below it. */
    int write(Component c, int x, int y, int z, int width, int scale) {
        List<Text.Line> lines = text.wrap(c, width / scale);
        return put(lines, x, y, z, scale, true);
    }

    int writeCentered(Component c, int middle, int y, int z, int width, int scale) {
        List<Text.Line> lines = text.wrap(c, width / scale);
        int w = lines.stream().mapToInt(Text.Line::width).max().orElse(0);
        return put(lines, middle - (w - 1) * scale / 2, y, z, scale, false);
    }

    /** One line, shortened to fit. */
    Sheet line(Component c, int x, int y, int z, int width) {
        put(List.of(text.fit(c, width)), x, y, z, 1, true);
        return this;
    }

    /** One line at twice the size, shortened to fit. */
    Sheet headline(Component c, int x, int y, int z, int width) {
        put(List.of(text.fit(c, width / 2)), x, y, z, 2, true);
        return this;
    }

    /** At most {@code rows} lines; the last one ends in "…" when something is missing. */
    Sheet write(Component c, int x, int y, int z, int width, int scale, int rows) {
        List<Text.Line> lines = text.wrap(c, width / scale);
        if (lines.size() > rows) {
            var rest = Component.text();
            for (Text.Line line : lines.subList(rows - 1, lines.size())) rest.append(line.text(), Component.space());
            lines = new ArrayList<>(lines.subList(0, rows - 1));
            lines.add(text.fit(rest.build(), width / scale));
        }
        put(lines, x, y, z, scale, true);
        return this;
    }

    boolean tooLong(Component c, int width) {
        return text.wrap(c, 100_000).getFirst().width() - 1 > width;
    }

    Sheet lineCentered(Component c, int middle, int y, int z, int width) {
        Text.Line line = text.fit(c, width);
        put(List.of(line), middle - (line.width() - 1) / 2, y, z, 1, false);
        return this;
    }

    private int put(List<Text.Line> lines, int x, int y, int z, int scale, boolean left) {
        int width = lines.stream().mapToInt(Text.Line::width).max().orElse(0), height = lines.size() * 10 - 1;
        if (width > 0) {
            var all = Component.text();
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) all.append(Component.newline());
                all.append(lines.get(i).text());
                // A centred line whose width is odd where the block's is even would sit on half pixels.
                if (!left && (width - lines.get(i).width()) % 2 != 0) all.append(text.pixel());
            }
            items.add(new Item(all.build(), x - WIDTH / 2f - scale * (1 - width / 2f), HEIGHT / 2f - y - scale * height, z - 400, scale, scale, Mode.PLAIN, 0, true, left));
        }
        return y + lines.size() * 10 * scale;
    }

    Component withoutIcons(Component c) {
        return text.withoutIcons(c);
    }

    // ------------------------------------------------------------------ things you can press

    /** A button picture with its hover look and a centred label. {@code look}: normal, main or row. */
    Sheet button(String size, String look, int x, int y, int z, Component label, Action action, Component hint) {
        Picture p = picture("button." + size + "." + look);
        draw("button." + size + "." + look, x, y, z);
        draw("button." + size + ".hover", x, y, z + 4, Mode.PULSE, 0, NamedTextColor.WHITE);
        lineCentered(label, x + p.width / 2, y + (p.height - 4) / 2 - 3, z + 10, p.width - 12);
        zones.add(new Zone(x, y, p.width, p.height, action, hint));
        return this;
    }

    Sheet zone(int x, int y, int w, int h, Action action, Component hint) {
        zones.add(new Zone(x, y, w, h, action, hint));
        return this;
    }

    Zone at(double x, double y) {
        for (int i = zones.size() - 1; i >= 0; i--) if (zones.get(i).has(x, y)) return zones.get(i);
        return null;
    }

    /** All items, plus the hint of {@code under} when the page has room for hints. */
    List<Item> items(Zone under) {
        if (hintArea == null) return items;
        Component hint = under != null && under.hint != null ? under.hint : hintArea.hint;
        if (hint == null) return items;
        Sheet extra = new Sheet(id, text);
        if (hintLine > 0) extra.line(hint, hintArea.x, hintArea.y, 300, hintLine);
        else if (hintRows > 0) extra.write(hint, hintArea.x, hintArea.y, 300, hintArea.w, 1, hintRows);
        else extra.write(hint, hintArea.x, hintArea.y, 300, hintArea.w, 1);
        List<Item> all = new ArrayList<>(items);
        all.addAll(extra.items);
        return all;
    }
}
