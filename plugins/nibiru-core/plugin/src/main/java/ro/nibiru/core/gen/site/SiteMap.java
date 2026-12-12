package ro.nibiru.core.gen.site;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * The official NIBIRU 2026 map (3840×2016 px, "harta-oficiala-2026") as the site plan.
 *
 * Scale: {@link #SCALE} blocks per map pixel. Anchor: map pixel (2642, 1250) = world (0, 0); this puts the Arena A
 * stage lip (map ≈ 2642, 1650) at world z = 120. North is up on the map = -Z; the Black Sea is east = +X.
 * Use {@link #wx(double)} / {@link #wz(double)} to convert map pixel coordinates read off the image to world blocks.
 */
public final class SiteMap {

    public static final double SCALE = 0.30;
    public static final double PX0 = 2642, PY0 = 1250;

    /** Generated site bounds in world blocks (map px 1500..3840 × 300..2016, plus extra sea to the east). */
    public static final int MIN_X = -343, MAX_X = 420, MIN_Z = -285, MAX_Z = 230;
    /** West of the railway (map px < 1500) is outside the site. */
    public static final int RAIL_X = wxi(1500);
    /** Map beige east of this pixel column is beach sand rather than paving. */
    public static final double BEACH_PX = 3450;

    /** UNKNOWN = map text/icons (pure white or near-black): filled from neighbours. LINE = thin white path lines. */
    public enum T { OUTSIDE, LAWN, PAVING, BEACH, SEA, TREE, ACCENT, UNKNOWN, LINE }

    private final BufferedImage img;

    SiteMap(BufferedImage image) { this.img = image; }

    public SiteMap(File png) throws IOException {
        this.img = ImageIO.read(png);
        if (img == null || img.getWidth() != 3840) throw new IOException("Expected the full 3840px official map: " + png);
    }

    public static double wx(double px) { return (px - PX0) * SCALE; }
    public static double wz(double py) { return (py - PY0) * SCALE; }
    public static int wxi(double px) { return (int) Math.round(wx(px)); }
    public static int wzi(double py) { return (int) Math.round(wz(py)); }
    public static double px(double wx) { return wx / SCALE + PX0; }
    public static double py(double wz) { return wz / SCALE + PY0; }

    /**
     * Majority class over the ~3.3×3.3 px footprint of world column (x, z), ignoring text/icon pixels.
     * A paved column touched by a white hairline becomes LINE (the map's decorative path pattern).
     */
    public T classify(int x, int z) {
        if (x > wx(3839)) return T.SEA;
        int[] votes = new int[T.values().length];
        int white = 0;
        double p0 = px(x - 0.5), q0 = py(z - 0.5);
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++) {
                int px = (int) Math.min(img.getWidth() - 1, Math.max(0, p0 + (i + 0.5) / SCALE / 3));
                int py = (int) Math.min(img.getHeight() - 1, Math.max(0, q0 + (j + 0.5) / SCALE / 3));
                int argb = img.getRGB(px, py);
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                if (r > 246 && g > 246 && b > 240) { white++; continue; }
                if (r < 90 && g < 90 && b < 90) continue;
                votes[pixel(argb, px).ordinal()]++;
            }
        int best = T.UNKNOWN.ordinal();
        for (int k = 0; k < votes.length; k++) if (votes[k] > 0 && (best == T.UNKNOWN.ordinal() || votes[k] > votes[best])) best = k;
        T t = T.values()[best];
        if (t == T.PAVING && white > 0 && white < 5) return T.LINE;
        return t;
    }

    /** Raw colour of a world column's centre pixel (0xRRGGBB). */
    public int rgb(int x, int z) {
        int px = (int) Math.min(img.getWidth() - 1, Math.max(0, px(x)));
        int py = (int) Math.min(img.getHeight() - 1, Math.max(0, py(z)));
        return img.getRGB(px, py) & 0xFFFFFF;
    }

    static T pixel(int argb, int px) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        if (b > 205 && b > r + 30 && g > 185 && r > 120) return T.SEA;               // (168,213,232)
        if (g > 238 && r < 190 && b < 170) return T.OUTSIDE;                         // (163,254,142)
        if (g > r + 35 && b >= r - 8 && g >= 190) return T.LAWN;                     // (155,224,148)
        if (b < r - 20 && g > b + 30 && g >= r - 10 && g < 235) return T.TREE;      // olive canopies
        if (r > g + 40) return T.ACCENT;                                             // pink / purple
        if (r > 200 && g > 190 && b > 160) return px > BEACH_PX ? T.BEACH : T.PAVING;
        return T.PAVING;
    }
}
