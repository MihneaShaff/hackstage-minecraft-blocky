package ro.nibiru.ui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * A line of the top-left HUD (docs/HUD.md), the same as NibiruEvents' {@code ro.nibiru.events.points.HudLine}: a dark
 * plate from the {@code nibiru:hud} font, the text and a small meter, with zero width so the game starts it in the
 * middle of the screen, in HUD colours so the pack's text shader moves it under the NibiruEvents panel. The two
 * plugins don't depend on each other, so this small builder exists in both; keep them alike.
 */
final class HudLine {

    static final Key FONT = Key.key("nibiru", "hud");
    private static final char BAR = '', PLATE_LEFT = '', PLATE_RIGHT = '', PLATE_MID = '';
    private static final char METER_ON = '', METER_OFF = '';
    static final int BAR_W = 2, CAP_W = 3, METER = 32, PAD = 4, GAP = 5;
    static final TextColor INK = TextColor.color(0xFBFBFB);

    private HudLine() {
    }

    /** {@code progress < 0}: no meter. */
    static Component of(Text.Line content, float progress) {
        int meter = progress < 0 ? 0 : GAP + BAR_W + GAP + METER;
        int inner = content.width() + meter;
        int plate = PAD + inner + PAD;
        TextComponent.Builder b = Component.text();
        b.append(glyph(PLATE_LEFT)).append(space(-1));
        pieces(b, PLATE_MID, Math.max(0, plate - 2 * (CAP_W - 1)), 7);
        b.append(glyph(PLATE_RIGHT)).append(space(-1));
        b.append(space(-plate + PAD));
        b.append(content.text());
        if (progress >= 0) {
            int filled = Math.round(Math.clamp(progress, 0f, 1f) * METER);
            b.append(space(GAP)).append(glyph(BAR)).append(space(GAP));
            pieces(b, METER_ON, filled, 5);
            pieces(b, METER_OFF, METER - filled, 5);
        }
        b.append(space(-PAD - inner));
        return b.build();
    }

    private static void pieces(TextComponent.Builder b, char first, int px, int maxBit) {
        for (int k = maxBit; k >= 0; k--) {
            while (px >= 1 << k) {
                b.append(glyph((char) (first + k))).append(space(-1));
                px -= 1 << k;
            }
        }
    }

    private static Component glyph(char c) {
        return Component.text(String.valueOf(c), INK).font(FONT).shadowColor(ShadowColor.none());
    }

    /** U+E000..E009 = +1..+512 px, U+E010..E019 = -1..-512 px. */
    static Component space(int px) {
        StringBuilder sb = new StringBuilder();
        int v = Math.abs(px), base = px < 0 ? 0xE010 : 0xE000;
        for (int bit = 9; bit >= 0; bit--) {
            while (v >= 1 << bit) {
                sb.append((char) (base + bit));
                v -= 1 << bit;
            }
        }
        return Component.text(sb.toString()).font(FONT);
    }

    /** The nearest HUD colour: every channel moved to the closest value that is 3 modulo 8. Null (white) becomes INK. */
    static TextColor marker(TextColor color) {
        if (color == null) return INK;
        return TextColor.color(channel(color.red()), channel(color.green()), channel(color.blue()));
    }

    private static int channel(int v) {
        int low = v - Math.floorMod(v - 3, 8), high = low + 8;
        if (low < 0) return high;
        if (high > 255) return low;
        return v - low <= high - v ? low : high;
    }
}
