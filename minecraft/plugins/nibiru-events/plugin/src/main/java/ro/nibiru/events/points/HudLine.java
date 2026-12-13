package ro.nibiru.events.points;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * One line of the top-left HUD (docs/HUD.md): a dark plate, the text, an optional meter, built with zero width so the
 * game starts it in the middle of the screen, and drawn only in HUD colours (every channel 3 modulo 8) so the pack's
 * text shader moves it to the top left. The panel is line 1; boss bars of NibiruEvents become the next lines.
 */
public final class HudLine {

    static final Key FONT = Key.key("nibiru", "hud");
    static final Key DEFAULT_FONT = Key.key("minecraft", "default");

    // Glyphs of nibiru:hud (resourcepack/assets/nibiru/font/hud.json, tools/make_hud_textures.py).
    static final char BAR = '';
    static final char PLATE_LEFT = '';
    static final char PLATE_RIGHT = '';
    static final char PLATE_MID = '';   // +k: 2^k px, k = 0..7
    static final char METER_ON = '';    // +k: 2^k px, k = 0..5
    static final char METER_OFF = '';   // +k: 2^k px, k = 0..5
    /** Advances (bitmap width + 1). HudLayoutTest checks them against the PNGs. */
    static final int BAR_W = 2, CAP_W = 3;
    static final int METER = 32;
    static final int PAD = 4, GAP = 5;
    /** Advance of a brand logo glyph (font nibiru:logos, 9 px high, square). */
    static final int LOGO_GLYPH = 10;

    static final TextColor INK = TextColor.color(0xFBFBFB);

    private static final Map<Integer, Integer> WIDTHS = new HashMap<>();

    static {
        Properties p = new Properties();
        try (InputStream in = HudLine.class.getResourceAsStream("/hud-widths.properties")) {
            if (in != null) {
                p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        p.forEach((width, points) -> {
            for (String c : points.toString().split(",")) {
                WIDTHS.put(Integer.parseInt(c.trim(), 16), Integer.parseInt(width.toString()));
            }
        });
    }

    private HudLine() {
    }

    /** Text already in HUD colours, and its width as the game measures it. */
    public record Marked(Component text, int width) {
    }

    /** A boss bar name as a HUD line: same plate, font and spacing as the panel; {@code progress < 0} = no meter. */
    public static Component of(Component name, float progress) {
        return line(mark(name), progress);
    }

    static Component line(Marked content, float progress) {
        int meter = progress < 0 ? 0 : GAP + BAR_W + GAP + METER;
        int inner = content.width() + meter;
        int plate = PAD + inner + PAD;
        TextComponent.Builder b = Component.text();
        plate(b, plate);
        b.append(space(-plate + PAD));
        b.append(content.text());
        if (progress >= 0) {
            b.append(space(GAP)).append(glyph(BAR)).append(space(GAP));
            meter(b, Math.round(Math.clamp(progress, 0f, 1f) * METER));
        }
        b.append(space(-PAD - inner));
        return b.build();
    }

    /** The meter: {@code filled} px in pink, the rest dim, 32 px in all. */
    private static void meter(TextComponent.Builder b, int filled) {
        pieces(b, METER_ON, filled, 5);
        pieces(b, METER_OFF, METER - filled, 5);
    }

    /** The plate: rounded left end, middle pieces of 2^k px, rounded right end. Glyphs advance 1 px more than they draw. */
    static void plate(TextComponent.Builder b, int width) {
        b.append(glyph(PLATE_LEFT)).append(space(-1));
        pieces(b, PLATE_MID, Math.max(0, width - 2 * (CAP_W - 1)), 7);
        b.append(glyph(PLATE_RIGHT)).append(space(-1));
    }

    private static void pieces(TextComponent.Builder b, char first, int px, int maxBit) {
        for (int k = maxBit; k >= 0; k--) {
            while (px >= 1 << k) {
                b.append(glyph((char) (first + k))).append(space(-1));
                px -= 1 << k;
            }
        }
    }

    /** A glyph of nibiru:hud in a HUD colour (white keeps the art's own colours), without shadow. */
    static Component glyph(char c) {
        return Component.text(String.valueOf(c), INK).font(FONT).shadowColor(ShadowColor.none());
    }

    /** Horizontal space of nibiru:hud: U+E000..E009 = +1..+512 px, U+E010..E019 = -1..-512 px. */
    static Component space(int px) {
        return Component.text(spaces(px)).font(FONT);
    }

    static String spaces(int px) {
        StringBuilder sb = new StringBuilder();
        int v = Math.abs(px);
        int base = px < 0 ? 0xE010 : 0xE000;
        for (int bit = 9; bit >= 0; bit--) {
            while (v >= 1 << bit) {
                sb.append((char) (base + bit));
                v -= 1 << bit;
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ text in HUD colours

    /** Any text as default-font runs in HUD colours, without shadows, measured like the client does. */
    public static Marked mark(Component text) {
        TextComponent.Builder out = Component.text();
        int[] width = {0};
        mark(text, Style.empty(), out, width);
        return new Marked(out.build(), width[0]);
    }

    private static void mark(Component c, Style parent, TextComponent.Builder out, int[] width) {
        Style style = c.style().merge(parent, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        if (c instanceof TextComponent t && !t.content().isEmpty()) {
            boolean bold = style.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE;
            Key font = style.font() == null ? DEFAULT_FONT : style.font();
            boolean plain = DEFAULT_FONT.equals(font);
            StringBuilder clean = new StringBuilder();
            t.content().codePoints().filter(p -> p != '\n').forEach(p -> {
                clean.appendCodePoint(p);
                // Other fonts in bar names are brand logos (nibiru:logos, 9 px high): 10 px each.
                width[0] += plain ? width(p, bold) : LOGO_GLYPH;
            });
            out.append(Component.text(clean.toString(), Style.style()
                    .color(marker(style.color()))
                    .decoration(TextDecoration.BOLD, bold)
                    .decoration(TextDecoration.ITALIC, style.decoration(TextDecoration.ITALIC) == TextDecoration.State.TRUE)
                    .font(font)
                    .shadowColor(ShadowColor.none())
                    .build()));
        }
        for (Component child : c.children()) {
            mark(child, style, out, width);
        }
    }

    /** Advance of one character of the default font; bold adds 1 px. */
    static int width(int codePoint, boolean bold) {
        return WIDTHS.getOrDefault(codePoint, 6) + (bold ? 1 : 0);
    }

    static int width(String s) {
        return s.codePoints().map(p -> width(p, false)).sum();
    }

    /** The nearest HUD colour: every channel moved to the closest value that is 3 modulo 8 (at most 4 steps away). */
    static TextColor marker(TextColor color) {
        if (color == null) {
            return INK;
        }
        return TextColor.color(channel(color.red()), channel(color.green()), channel(color.blue()));
    }

    private static int channel(int v) {
        int low = v - Math.floorMod(v - 3, 8);
        int high = low + 8;
        if (low < 0) {
            return high;
        }
        if (high > 255) {
            return low;
        }
        return v - low <= high - v ? low : high;
    }

    static boolean isMarker(TextColor c) {
        return c != null && (c.red() & 7) == 3 && (c.green() & 7) == 3 && (c.blue() & 7) == 3;
    }

    /** Width of a line, counted like the game does; every HUD line must come out at 0. */
    static int advance(Component line, Map<Character, Integer> glyphs) {
        int[] w = {0};
        walk(line, Style.empty(), glyphs, w);
        return w[0];
    }

    private static void walk(Component c, Style parent, Map<Character, Integer> glyphs, int[] w) {
        Style style = c.style().merge(parent, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        if (c instanceof TextComponent t) {
            boolean hud = FONT.equals(style.font());
            boolean bold = style.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE;
            String s = t.content();
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (!hud) {
                    w[0] += width(ch, bold);
                } else if (ch >= 0xE000 && ch <= 0xE009) {
                    w[0] += 1 << (ch - 0xE000);
                } else if (ch >= 0xE010 && ch <= 0xE019) {
                    w[0] -= 1 << (ch - 0xE010);
                } else if (ch >= PLATE_MID && ch < PLATE_MID + 8) {
                    w[0] += (1 << (ch - PLATE_MID)) + 1;
                } else if (ch >= METER_ON && ch < METER_ON + 6) {
                    w[0] += (1 << (ch - METER_ON)) + 1;
                } else if (ch >= METER_OFF && ch < METER_OFF + 6) {
                    w[0] += (1 << (ch - METER_OFF)) + 1;
                } else {
                    w[0] += glyphs.getOrDefault(ch, 0);
                }
            }
        }
        for (Component child : c.children()) {
            walk(child, style, glyphs, w);
        }
    }
}
