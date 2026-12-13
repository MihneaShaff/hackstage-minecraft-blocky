package ro.nibiru.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

/** The programme bar as a line of the top-left HUD (docs/HUD.md). */
class HudLineTest {

    private final Glyphs glyphs = new Glyphs();
    private final Text text = new Text(glyphs);

    @Test
    void programmeLineIsDrawnOnlyInHudColoursWithoutShadows() {
        Component headline = Component.text().append(glyphs.icon("stage"), glyphs.space(4),
                MiniMessage.miniMessage().deserialize("<yellow>Urmeaza</yellow> <white>Wiz Cafealifa</white> <gray>·</gray> <yellow>The Beach</yellow> <gray>· in 2 h 10 min</gray>")).build();
        Text.Line marked = text.marked(headline);
        assertTrue(marked.width() > 100, "width " + marked.width());
        List<TextComponent> drawn = new ArrayList<>();
        collect(HudLine.of(marked, 0.4f), drawn);
        assertFalse(drawn.isEmpty());
        for (TextComponent t : drawn) {
            TextColor c = t.color();
            assertTrue(c != null && (c.red() & 7) == 3 && (c.green() & 7) == 3 && (c.blue() & 7) == 3, "'" + t.content() + "': " + c);
            assertEquals(ShadowColor.none(), t.shadowColor(), t.content());
        }
    }

    private static void collect(Component c, List<TextComponent> out) {
        if (c instanceof TextComponent t && !t.content().isEmpty()
                && !t.content().chars().allMatch(ch -> (ch >= 0xE000 && ch <= 0xE019) || isUiSpace(ch))) {
            out.add(t);
        }
        c.children().forEach(child -> collect(child, out));
    }

    /** NibiruUI's own space glyphs (ui font, U+F000..F01F) draw nothing. */
    private static boolean isUiSpace(int ch) {
        return ch >= 0xF000 && ch <= 0xF01F;
    }
}
