package ro.nibiru.events.screen;

import java.awt.image.BufferedImage;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A 5x7 pixel font for the LED screens. It is drawn pixel by pixel, so it needs no system fonts (server containers
 * often have none) and it looks like the rest of the game. Uppercase only; Romanian diacritics fall back to the
 * base letter.
 */
public final class PixelFont {

    public static final int W = 5;
    public static final int H = 7;

    private static final Map<Character, boolean[]> GLYPHS = new HashMap<>();

    static {
        def('A', ".###.#...##...#######...##...##...#");
        def('B', "####.#...##...#####.#...##...#####.");
        def('C', ".###.#...##....#....#....#...#.###.");
        def('D', "####.#...##...##...##...##...#####.");
        def('E', "######....#....####.#....#....#####");
        def('F', "######....#....####.#....#....#....");
        def('G', ".###.#...##....#.####...##...#.####");
        def('H', "#...##...##...#######...##...##...#");
        def('I', ".###...#....#....#....#....#...###.");
        def('J', "..###...#....#....#....#.#..#..##..");
        def('K', "#...##..#.#.#..##...#.#..#..#.#...#");
        def('L', "#....#....#....#....#....#....#####");
        def('M', "#...###.###.#.##.#.##...##...##...#");
        def('N', "#...##...###..##.#.##..###...##...#");
        def('O', ".###.#...##...##...##...##...#.###.");
        def('P', "####.#...##...#####.#....#....#....");
        def('Q', ".###.#...##...##...##.#.##..#..##.#");
        def('R', "####.#...##...#####.#.#..#..#.#...#");
        def('S', ".#####....#.....###.....#....#####.");
        def('T', "#####..#....#....#....#....#....#..");
        def('U', "#...##...##...##...##...##...#.###.");
        def('V', "#...##...##...##...##...#.#.#...#..");
        def('W', "#...##...##...##.#.##.#.##.#.#.#.#.");
        def('X', "#...##...#.#.#...#...#.#.#...##...#");
        def('Y', "#...##...#.#.#...#....#....#....#..");
        def('Z', "#####....#...#...#...#...#....#####");
        def('0', ".###.#...##..###.#.###..##...#.###.");
        def('1', "..#...##....#....#....#....#...###.");
        def('2', ".###.#...#....#...#...#...#...#####");
        def('3', "####.....#....#.###.....#....#####.");
        def('4', "...#...##..#.#.#..#.#####...#....#.");
        def('5', "######....####.....#....##...#.###.");
        def('6', ".###.#....#....####.#...##...#.###.");
        def('7', "#####....#...#...#...#....#....#...");
        def('8', ".###.#...##...#.###.#...##...#.###.");
        def('9', ".###.#...##...#.####....#....#.###.");
        def(' ', "...................................");
        def('.', ".........................##...##...");
        def(',', "....................##...#...#.....");
        def('!', "..#....#....#....#....#.........#..");
        def('?', ".###.#...#....#...#...#.........#..");
        def(':', "......##...##.........##...##......");
        def('-', "...............###.................");
        def('+', "......#....#..#####..#....#........");
        def('/', "....#...#....#...#...#....#...#....");
        def('\'', "..#....#...........................");
        def('"', ".#.#..#.#..........................");
        def('(', "...#...#...#....#....#.....#.....#.");
        def(')', ".#.....#.....#....#....#...#...#...");
        def('%', "##..###.#....#...#...#....#.###..##");
        def('#', ".#.#.#####.#.#..#.#..#.#.#####.#.#.");
        def('&', ".##..#..#.#.#...#...#.#.##..#..##.#");
        def('@', ".###.#...##.####.#.##.####.....###.");
        def('*', ".....#.#.#.###.#####.###.#.#.#.....");
        def('=', "..........#####.....#####..........");
        def('<', "...#...#...#...#.....#.....#.....#.");
        def('>', ".#.....#.....#.....#...#...#...#...");
        def('_', "..............................#####");
        def('$', "..#...#####.#...###...#.#####...#..");
    }

    private PixelFont() {
    }

    private static void def(char c, String rows) {
        if (rows.length() != W * H) {
            throw new IllegalStateException("glyph " + c + " has " + rows.length() + " pixels");
        }
        boolean[] bits = new boolean[W * H];
        for (int i = 0; i < bits.length; i++) {
            bits[i] = rows.charAt(i) == '#';
        }
        GLYPHS.put(c, bits);
    }

    /** Uppercase, diacritics removed, unknown characters as '?'. */
    public static String normalize(String text) {
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        StringBuilder sb = new StringBuilder();
        for (char c : plain.toUpperCase(Locale.ROOT).toCharArray()) {
            sb.append(c == '\n' || GLYPHS.containsKey(c) ? c : '?');
        }
        return sb.toString();
    }

    /** Width in font pixels of one line (1 pixel between letters). */
    public static int width(String line) {
        return line.isEmpty() ? 0 : line.length() * (W + 1) - 1;
    }

    /** Splits text into lines that fit {@code maxChars}, breaking at spaces; explicit newlines are kept. */
    public static List<String> wrap(String text, int maxChars) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : normalize(text).split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                while (word.length() > maxChars) {
                    if (!line.isEmpty()) {
                        lines.add(line.toString());
                        line.setLength(0);
                    }
                    lines.add(word.substring(0, maxChars));
                    word = word.substring(maxChars);
                }
                if (line.isEmpty()) {
                    line.append(word);
                } else if (line.length() + 1 + word.length() <= maxChars) {
                    line.append(' ').append(word);
                } else {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    /** Draws one line with its top-left corner at (x, y), each font pixel as a {@code scale}×{@code scale} square. */
    public static void draw(BufferedImage image, String line, int x, int y, int scale, int argb) {
        int cx = x;
        for (char c : line.toCharArray()) {
            boolean[] bits = GLYPHS.getOrDefault(c, GLYPHS.get('?'));
            for (int gy = 0; gy < H; gy++) {
                for (int gx = 0; gx < W; gx++) {
                    if (bits[gy * W + gx]) {
                        fill(image, cx + gx * scale, y + gy * scale, scale, argb);
                    }
                }
            }
            cx += (W + 1) * scale;
        }
    }

    /**
     * Draws text centred in the image at the largest scale that fits, wrapping when needed, with a one-pixel
     * shadow in {@code shadow} (0 = none). Returns the scale used.
     */
    public static int drawCentered(BufferedImage image, String text, int argb, int shadow, int maxScale) {
        int width = image.getWidth();
        int height = image.getHeight();
        for (int scale = Math.max(1, maxScale); scale >= 1; scale--) {
            int maxChars = Math.max(1, (width - 2 * scale + scale) / ((W + 1) * scale));
            List<String> lines = wrap(text, maxChars);
            int lineHeight = (H + 2) * scale;
            int total = lines.size() * lineHeight - 2 * scale;
            boolean fits = total <= height - 2 * scale;
            for (String l : lines) {
                fits &= width(l) * scale <= width - 2 * scale;
            }
            if (fits || scale == 1) {
                int y = (height - total) / 2;
                for (String line : lines) {
                    int x = (width - width(line) * scale) / 2;
                    if (shadow != 0) {
                        draw(image, line, x + scale, y + scale, scale, shadow);
                    }
                    draw(image, line, x, y, scale, argb);
                    y += lineHeight;
                }
                return scale;
            }
        }
        return 1;
    }

    private static void fill(BufferedImage image, int x, int y, int size, int argb) {
        for (int dy = 0; dy < size; dy++) {
            for (int dx = 0; dx < size; dx++) {
                int px = x + dx;
                int py = y + dy;
                if (px >= 0 && py >= 0 && px < image.getWidth() && py < image.getHeight()) {
                    image.setRGB(px, py, argb);
                }
            }
        }
    }
}
