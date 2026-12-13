package ro.nibiru.ui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.KeybindComponent;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;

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

/** Measures and wraps text exactly like the client would, so it can be placed to the pixel (widths.properties). */
final class Text {

    private static final Key DEFAULT = Key.key("minecraft", "default");
    private static final Map<Integer, Integer> WIDTHS = new HashMap<>();

    static {
        Properties p = new Properties();
        try (var in = new InputStreamReader(Objects.requireNonNull(Text.class.getResourceAsStream("/widths.properties")), StandardCharsets.UTF_8)) {
            p.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        p.forEach((width, points) -> {
            for (String c : points.toString().split(",")) WIDTHS.put(Integer.parseInt(c, 16), Integer.parseInt(width.toString()));
        });
    }

    /** One character (or one thing the client resolves itself, such as a key name) in its final style. */
    private record Piece(Component part, String text, Style style, int width) {
        boolean space() {
            return text.equals(" ");
        }
    }

    record Line(Component text, int width) {
    }

    private final Glyphs glyphs;

    Text(Glyphs glyphs) {
        this.glyphs = glyphs;
    }

    /** Lines no wider than {@code width} where words allow it. Explicit line breaks are kept. */
    List<Line> wrap(Component text, int width) {
        List<Line> lines = new ArrayList<>();
        List<Piece> line = new ArrayList<>();
        int used = 0, lastSpace = -1;
        for (Piece p : flatten(text)) {
            if (p.text.equals("\n")) {
                lines.add(line(line));
                line = new ArrayList<>();
                used = 0;
                lastSpace = -1;
                continue;
            }
            if (p.space()) lastSpace = line.size();
            line.add(p);
            used += p.width;
            if (used - 1 > width && lastSpace > 0 && !p.space()) {
                List<Piece> rest = new ArrayList<>(line.subList(lastSpace + 1, line.size()));
                lines.add(line(line.subList(0, lastSpace)));
                line = rest;
                used = rest.stream().mapToInt(Piece::width).sum();
                lastSpace = -1;
            }
        }
        lines.add(line(line));
        return lines;
    }

    /** One line, cut with "…" when it doesn't fit. */
    Line fit(Component text, int width) {
        List<Piece> pieces = new ArrayList<>(flatten(text));
        pieces.removeIf(p -> p.text.equals("\n"));
        int used = pieces.stream().mapToInt(Piece::width).sum();
        if (used - 1 <= width) return line(pieces);
        while (!pieces.isEmpty() && used + 8 > width) used -= pieces.removeLast().width;
        while (!pieces.isEmpty() && pieces.getLast().space()) pieces.removeLast();
        Style style = pieces.isEmpty() ? Style.empty() : pieces.getLast().style;
        pieces.add(new Piece(null, "…", style, width("…", style)));
        return line(pieces);
    }

    /** The same text without our picture characters: titles are drawn larger, which would blow the icons up. */
    Component withoutIcons(Component text) {
        List<Piece> pieces = new ArrayList<>(flatten(text));
        pieces.removeIf(p -> Glyphs.FONT.equals(p.style.font()));
        return line(pieces).text;
    }

    /** The same text in white, pictures untouched: the colours of places are made for a plain background, not for buttons. */
    Component white(Component text) {
        return line(flatten(text).stream().map(p -> Glyphs.FONT.equals(p.style.font()) ? p
                : new Piece(p.part, p.text, p.style.color(NamedTextColor.WHITE), p.width)).toList()).text;
    }

    /** Without any styling, to be coloured by the caller. */
    Component plain(Component text) {
        return line(flatten(text).stream().map(p -> new Piece(p.part, p.text, Style.empty(), width(p.text, Style.empty()))).toList()).text;
    }

    /**
     * The same text in HUD colours (every channel 3 modulo 8) and without shadows, for a line of the top-left HUD:
     * the pack's text shader moves only glyphs in those colours (docs/HUD.md). Line breaks are dropped.
     */
    Line marked(Component text) {
        return line(flatten(text).stream().filter(p -> !p.text.equals("\n"))
                .map(p -> new Piece(p.part, p.text, p.style.color(HudLine.marker(p.style.color())).shadowColor(ShadowColor.none()), p.width))
                .toList());
    }

    Component pixel() {
        return glyphs.space(1);
    }

    private static Line line(List<Piece> pieces) {
        var out = Component.text();
        StringBuilder run = new StringBuilder();
        Style style = null;
        int width = 0;
        for (Piece p : pieces) {
            width += p.width;
            if (p.part != null || !p.style.equals(style)) {
                if (!run.isEmpty()) out.append(Component.text(run.toString(), style));
                run.setLength(0);
                style = p.style;
            }
            if (p.part != null) out.append(p.part.style(p.style));
            else run.append(p.text);
        }
        if (!run.isEmpty()) out.append(Component.text(run.toString(), style));
        return new Line(out.build(), width);
    }

    private List<Piece> flatten(Component text) {
        List<Piece> out = new ArrayList<>();
        flatten(text, Style.empty(), out);
        return out;
    }

    private void flatten(Component c, Style parent, List<Piece> out) {
        Style style = c.style().merge(parent, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        if (c instanceof TextComponent t) {
            t.content().codePoints().forEach(point -> {
                String s = Character.toString(point);
                out.add(new Piece(null, s, style, s.equals("\n") ? 0 : width(s, style)));
            });
        } else if (c instanceof KeybindComponent || c instanceof TranslatableComponent) {
            out.add(new Piece(c.children(List.of()), "key", style, 12));     // only the client knows the name; most keys are one letter
        }
        for (Component child : c.children()) flatten(child, style, out);
    }

    private int width(String s, Style style) {
        if (Glyphs.FONT.equals(style.font())) return glyphs.advance(s);
        boolean bold = style.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE;
        return WIDTHS.getOrDefault(s.codePointAt(0), 6) + (bold && (style.font() == null || DEFAULT.equals(style.font())) ? 1 : 0);
    }
}
