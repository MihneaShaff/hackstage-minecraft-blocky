package ro.nibiru.events.points;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

/** The top-left panel (docs/HUD.md): zero width, colours the shader recognises, advances that match the pack. */
class HudLayoutTest {

    private static final Key HUD = Key.key("nibiru", "hud");

    @Test
    void spacesAddUpBothWays() {
        for (int px : new int[] {0, 1, 7, 321, 1023, -1, -40, -321, -1023}) {
            int total = 0;
            for (char c : PointsHud.spaces(px).toCharArray()) {
                total += c >= 0xE010 ? -(1 << (c - 0xE010)) : 1 << (c - 0xE000);
            }
            assertEquals(px, total, "spaces(" + px + ")");
        }
        assertEquals(3, PointsHud.spaces(321).length()); // 256 + 64 + 1
    }

    @Test
    void panelHasZeroWidthSoTheGameStartsItAtTheMiddle() {
        for (int balance : new int[] {0, 7, 125, 1250, 99999, 1234567}) {
            for (int online : new int[] {1, 12, 250}) {
                for (String label : new String[] {"online", "jucatori"}) {
                    Component line = PointsHud.panel(balance, "puncte", online, label);
                    assertEquals(0, PointsHud.advance(line), balance + " / " + online + " " + label);
                }
            }
        }
    }

    @Test
    void everyDrawnPieceIsInAHudColourWithoutShadow() {
        Component line = PointsHud.panel(1250, "puncte", 12, "online");
        List<TextComponent> drawn = new ArrayList<>();
        collect(line, drawn);
        assertFalse(drawn.isEmpty());
        for (TextComponent t : drawn) {
            assertNotNull(t.color(), "colour of '" + t.content() + "'");
            assertTrue(shaderMarks(t.color()), "shader marker colour for '" + t.content() + "': " + t.color().asHexString());
            // A shadow would be drawn in another colour and stay behind in the middle of the screen.
            assertEquals(ShadowColor.none(), t.shadowColor(), "shadow of '" + t.content() + "'");
            // Digits and letters must not inherit nibiru:hud, which has none of them.
            boolean glyphs = t.content().chars().allMatch(c -> c >= 0xE000 && c <= 0xF8FF);
            assertEquals(glyphs ? HUD : Key.key("minecraft", "default"), t.font(), "font of '" + t.content() + "'");
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(line);
        assertTrue(plain.contains("1.250") && plain.contains("puncte") && plain.contains("12") && plain.contains("online"), plain);
    }

    @Test
    void namedColoursAreNeverMarked() {
        for (var c : net.kyori.adventure.text.format.NamedTextColor.NAMES.values()) {
            assertFalse(shaderMarks(c), c.toString());
        }
        assertTrue(shaderMarks(PointsHud.INK) && shaderMarks(PointsHud.GOLD) && shaderMarks(PointsHud.LABEL));
    }

    @Test
    void fallbackWithoutPackIsReadableAndUsesResortWords() {
        String plain = PlainTextComponentSerializer.plainText().serialize(PointsHud.plain(1250, "puncte", 12, "online"));
        assertEquals("NEBUNIRU  |  ★ 1.250 puncte  |  ● 12 online", plain);
        String upper = plain.toUpperCase();
        assertFalse(upper.contains("NIBIRU") || upper.contains("FESTIVAL"), plain);
    }

    @Test
    void advancesMatchThePackPictures() throws Exception {
        File dir = pack();
        assertEquals(PointsHud.LOGO_W, advance(new File(dir, "logo.png")));
        assertEquals(PointsHud.BAR_W, advance(new File(dir, "bar.png")));
        assertEquals(PointsHud.DOT_W, advance(new File(dir, "dot.png")));
        assertEquals(PointsHud.COIN_W, advance(new File(dir, "coin.png")));
        assertEquals(PointsHud.CAP_W, advance(new File(dir, "plate_left.png")));
        assertEquals(PointsHud.CAP_W, advance(new File(dir, "plate_right.png")));
        for (int k = 0; k < 8; k++) {
            assertEquals((1 << k) + 1, advance(new File(dir, "plate_" + (1 << k) + ".png")));
        }
        for (int k = 0; k < 6; k++) {
            assertEquals((1 << k) + 1, advance(new File(dir, "meter_on_" + (1 << k) + ".png")));
            assertEquals((1 << k) + 1, advance(new File(dir, "meter_off_" + (1 << k) + ".png")));
        }
    }

    @Test
    void everyBitmapAscentFitsItsHeight() throws Exception {
        // The game drops the whole font when one bitmap has an ascent above its height (every glyph becomes a box).
        String json = java.nio.file.Files.readString(new File(pack(), "../../../font/hud.json").toPath());
        var m = java.util.regex.Pattern.compile("\"ascent\": (-?\\d+),\\s*\"height\": (\\d+)").matcher(json);
        int bitmaps = 0;
        while (m.find()) {
            bitmaps++;
            assertTrue(Integer.parseInt(m.group(1)) <= Integer.parseInt(m.group(2)), m.group());
        }
        assertEquals(26, bitmaps);
    }

    @Test
    void bossBarNamesBecomeZeroWidthLinesInHudColours() {
        var mm = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage();
        String[] names = {
            "<yellow><b>BUSCULADA</b></yellow> <white>pornim in 9 s, 3 jucatori",
            "<yellow><b>Locul 1</b></yellow> <gray>|</gray> <white>scor <b>120</b> <gray>|</gray> 0:42",
            "<#ff5fb0><b>Demo Energy</b> <white>Ridica mainile",
            "Concert demo <gray>prezentat de</gray> <color:#43e0ff>Demo</color> <gray>»</gray> <white>04:59",
            "<#ffd05a><b>Vlad</b></#ffd05a> <white>Piesa</white> <gray>Publicul: · ★ ok",
            "",
        };
        for (String name : names) {
            for (float progress : new float[] {-1f, 0f, 0.37f, 1f}) {
                Component line = HudLine.of(mm.deserialize(name), progress);
                assertEquals(0, PointsHud.advance(line), name + " @ " + progress);
                List<TextComponent> drawn = new ArrayList<>();
                collect(line, drawn);
                for (TextComponent t : drawn) {
                    assertTrue(shaderMarks(t.color()), "'" + t.content() + "' in " + name);
                    assertEquals(ShadowColor.none(), t.shadowColor());
                }
            }
        }
    }

    @Test
    void markerColoursAreTheNearestHudColours() {
        assertEquals(TextColor.color(0xFBFBFB), HudLine.marker(TextColor.color(0xFFFFFF)));
        assertEquals(TextColor.color(0x030303), HudLine.marker(TextColor.color(0x000000)));
        assertEquals(TextColor.color(0xFB5BB3), HudLine.marker(TextColor.color(0xFF5FB0)));
        assertEquals(HudLine.INK, HudLine.marker(null));
        for (int v = 0; v < 256; v++) {
            int m = HudLine.marker(TextColor.color(v, v, v)).red();
            assertEquals(3, m & 7);
            assertTrue(Math.abs(m - v) <= 4, v + " -> " + m);
        }
    }

    @Test
    void meterChangesOnlyWhenItsPixelChanges() {
        Component name = Component.text("Busculada");
        assertEquals(HudLine.of(name, 0.500f), HudLine.of(name, 0.505f));
        assertFalse(HudLine.of(name, 0.5f).equals(HudLine.of(name, 0.6f)));
    }

    /** Same rule as NB_HUD in the pack's text shader: every channel is 3 modulo 8. */
    private static boolean shaderMarks(TextColor c) {
        return (c.red() & 7) == 3 && (c.green() & 7) == 3 && (c.blue() & 7) == 3;
    }

    private static void collect(Component c, List<TextComponent> out) {
        if (c instanceof TextComponent t && !t.content().isEmpty()) {
            boolean spaceOnly = t.content().chars().allMatch(ch -> ch >= 0xE000 && ch <= 0xE019);
            if (!spaceOnly) {
                out.add(t);
            }
        }
        c.children().forEach(child -> collect(child, out));
    }

    /** The game's bitmap fonts: advance = rightmost column with any pixel + 1, plus 1 px of spacing. */
    private static int advance(File png) throws Exception {
        BufferedImage im = ImageIO.read(png);
        int right = -1;
        for (int x = 0; x < im.getWidth(); x++) {
            for (int y = 0; y < im.getHeight(); y++) {
                if ((im.getRGB(x, y) >>> 24) != 0) {
                    right = x;
                }
            }
        }
        return right + 2;
    }

    private static File pack() {
        File dir = new File(".").getAbsoluteFile();
        while (dir != null && !new File(dir, "resourcepack").isDirectory()) {
            dir = dir.getParentFile();
        }
        assertNotNull(dir, "resourcepack/ not found above the working directory");
        return new File(dir, "resourcepack/assets/nibiru/textures/font/hud");
    }
}
