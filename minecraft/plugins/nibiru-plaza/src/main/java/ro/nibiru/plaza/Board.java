package ro.nibiru.plaza;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Draws the LED wall of a pavilion during a game, 384 x 256: the score, the time, what worked so far, and the brand's
 * logo that fills with colour as the team gets closer to the big ending. Plain Java2D, no server.
 */
final class Board {

    static final int W = 384, H = 256;

    /** Writes centred text into an area, as large as fits. The font belongs to the screens (ScreenBoard). */
    interface Pen {
        void write(BufferedImage area, String text, int argb, int maxScale);
    }

    /** {@code big}: the number or word in the middle. {@code time}: 0 to 1, how much is left. */
    record View(String title, String label, String big, String small, double progress, double time, List<Boolean> marks) {
    }

    private final int ink, signature, foil;
    private final BufferedImage logo;
    private final Pen pen;

    Board(String ink, String signature, String foil, BufferedImage logo, Pen pen) {
        this.ink = Color.decode(ink).getRGB();
        this.signature = Color.decode(signature).getRGB();
        this.foil = Color.decode(foil).getRGB();
        this.logo = logo;
        this.pen = pen;
    }

    BufferedImage paint(View v) {
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        BufferedImage g = image; // pixels only: Graphics2D wants a display on some servers
        box(g, 0, 0, W, H, ink);
        box(g, 0, 0, W, 44, signature);
        box(g, 0, 44, W, 4, foil);
        pen.write(image.getSubimage(4, 2, W - 8, 40), v.title(), ink, 4);

        // The logo, dark at first, in colour up to the progress line.
        int size = 32, k = 4, left = 16, top = 60, line = (int) Math.round(size * (1 - Math.clamp(v.progress(), 0, 1)));
        for (int y = 0; y < size && logo != null; y++) for (int x = 0; x < size; x++) {
            int c = logo.getRGB(x * logo.getWidth() / size, y * logo.getHeight() / size);
            if (c >>> 24 < 128) continue;
            box(g, left + x * k, top + y * k, k, k, y >= line ? c : dim(c));
        }
        box(g, 4, top, 6, size * k, dim(foil));
        int full = (int) Math.round(size * k * Math.clamp(v.progress(), 0, 1));
        box(g, 4, top + size * k - full, 6, full, foil);

        pen.write(image.getSubimage(156, 54, 220, 24), v.label(), foil, 2);
        pen.write(image.getSubimage(156, 80, 220, v.small().isEmpty() ? 112 : 82), v.big(), 0xffffffff, 14);
        if (!v.small().isEmpty()) pen.write(image.getSubimage(156, 164, 220, 28), v.small(), signature, 3);

        int n = v.marks().size();
        for (int i = 0; i < n; i++) {
            int x = (W - n * 24) / 2 + i * 24;
            box(g, x + 2, 198, 20, 14, v.marks().get(i) ? foil : dim(signature));
        }

        int segments = 24, lit = (int) Math.ceil(segments * Math.clamp(v.time(), 0, 1));
        for (int i = 0; i < segments; i++) box(g, 12 + i * 15, 224, 12, 20, i < lit ? lit <= 5 ? 0xffff4a4a : signature : dim(signature));
        return image;
    }

    private static void box(BufferedImage g, int x, int y, int w, int h, int rgb) {
        for (int j = Math.max(0, y); j < Math.min(H, y + h); j++)
            for (int i = Math.max(0, x); i < Math.min(W, x + w); i++) g.setRGB(i, j, rgb);
    }

    private static int dim(int rgb) {
        Color c = new Color(rgb);
        return new Color(c.getRed() / 4 + 12, c.getGreen() / 4 + 10, c.getBlue() / 4 + 18).getRGB();
    }
}
