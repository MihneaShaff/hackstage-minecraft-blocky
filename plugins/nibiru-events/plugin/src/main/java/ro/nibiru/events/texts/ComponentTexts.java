package ro.nibiru.events.texts;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.Style;

/**
 * {@link TextRules} on a styled text. A gradient stores every letter as its own component, so words are looked for in the
 * whole text and the new letters take the styles of the ones they replace.
 */
final class ComponentTexts {

    /** Stands for a part that is not text (a key bind, a translation); it is put back as it was. */
    private static final char OTHER = '\ufffc';

    private record Cell(char c, Style style, Component other) {
    }

    private ComponentTexts() {
    }

    static String read(Component text) {
        return string(cells(text));
    }

    /** The text with plain letters and the right words; the same object when nothing is wrong with it. */
    static Component fix(Component text) {
        List<Cell> before = cells(text);
        List<Cell> plain = apply(before, TextRules.letters(string(before)));
        List<Cell> after = apply(plain, TextRules.words(string(plain)));
        return string(after).equals(string(before)) ? text : join(after);
    }

    private static List<Cell> cells(Component text) {
        List<Cell> out = new ArrayList<>();
        collect(text, Style.empty(), out);
        return out;
    }

    private static void collect(Component c, Style above, List<Cell> out) {
        Style style = c.style().merge(above, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        if (c instanceof TextComponent t) {
            for (char ch : t.content().toCharArray()) out.add(new Cell(ch, style, null));
        } else {
            out.add(new Cell(OTHER, style, c.children(List.of()).style(style)));
        }
        for (Component child : c.children()) collect(child, style, out);
    }

    private static String string(List<Cell> cells) {
        StringBuilder sb = new StringBuilder();
        for (Cell c : cells) sb.append(c.c());
        return sb.toString();
    }

    private static List<Cell> apply(List<Cell> cells, List<TextRules.Edit> edits) {
        List<Cell> out = new ArrayList<>();
        int at = 0;
        for (TextRules.Edit e : edits) {
            out.addAll(cells.subList(at, e.start()));
            int old = e.end() - e.start(), size = e.with().length();
            for (int k = 0; k < size; k++) {
                out.add(new Cell(e.with().charAt(k), cells.get(e.start() + k * old / size).style(), null));
            }
            at = e.end();
        }
        out.addAll(cells.subList(at, cells.size()));
        return out;
    }

    private static Component join(List<Cell> cells) {
        var root = Component.text();
        for (int i = 0; i < cells.size(); ) {
            Cell first = cells.get(i++);
            if (first.other() != null) {
                root.append(first.other());
                continue;
            }
            StringBuilder run = new StringBuilder().append(first.c());
            while (i < cells.size() && cells.get(i).other() == null && cells.get(i).style().equals(first.style())) {
                run.append(cells.get(i++).c());
            }
            root.append(Component.text(run.toString(), first.style()));
        }
        return root.build();
    }
}
