package ro.nibiru.core.gen.site;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;

/**
 * Pixel murals: a PNG from {@code /murals/} (made by {@code tools/make_murals.py}) placed as a vertical wall, 1 px = 1 block.
 * Opaque pixels use the exact colours of the generator's palette; anything else snaps to the nearest entry.
 */
public final class Mural {

    private Mural() {}

    /** Same table as PALETTE in tools/make_murals.py. */
    private static final Map<Integer, String> BLOCKS = Map.ofEntries(
            Map.entry(rgb(207, 213, 214), "minecraft:white_concrete"),
            Map.entry(rgb(8, 10, 15), "minecraft:black_concrete"),
            Map.entry(rgb(74, 59, 91), "minecraft:blue_terracotta"),
            Map.entry(rgb(169, 48, 159), "minecraft:magenta_concrete"),
            Map.entry(rgb(214, 101, 143), "minecraft:pink_concrete"),
            Map.entry(rgb(100, 32, 156), "minecraft:purple_concrete"),
            Map.entry(rgb(94, 168, 24), "minecraft:lime_concrete"),
            Map.entry(rgb(73, 91, 36), "minecraft:green_concrete"),
            Map.entry(rgb(103, 117, 53), "minecraft:lime_terracotta"),
            Map.entry(rgb(142, 33, 33), "minecraft:red_concrete"),
            Map.entry(rgb(161, 78, 78), "minecraft:pink_terracotta"),
            Map.entry(rgb(241, 175, 21), "minecraft:yellow_concrete"),
            Map.entry(rgb(224, 97, 1), "minecraft:orange_concrete"),
            Map.entry(rgb(36, 137, 199), "minecraft:light_blue_concrete"),
            Map.entry(rgb(54, 57, 61), "minecraft:gray_concrete"));

    private static int rgb(int r, int g, int b) {
        return (r << 16) | (g << 8) | b;
    }

    public static BufferedImage load(String name) {
        try (InputStream in = Mural.class.getResourceAsStream("/murals/" + name + ".png")) {
            if (in == null) throw new IllegalStateException("missing mural /murals/" + name + ".png");
            ImageIO.setUseCache(false); // no temp files: works in sandboxes and read-only containers
            return ImageIO.read(new ByteArrayInputStream(in.readAllBytes()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Places the mural with its front facing {@code facing} (north/south/east/west).
     * (x, z) is the bottom-left corner as seen by someone standing in front of it; y is the bottom row.
     * {@code backing} (nullable) fills the silhouette one block behind the face.
     *
     * @return the world {x, z} of the bottom-right corner (handy for supports)
     */
    public static int[] place(Out o, BufferedImage img, int x, int y, int z, String facing, String backing) {
        int[] f = switch (facing) {
            case "north" -> new int[]{0, -1};
            case "south" -> new int[]{0, 1};
            case "east" -> new int[]{1, 0};
            default -> new int[]{-1, 0};
        };
        // The viewer looks along -f; their right-hand side is (-lz, lx) with l = -f.
        int rx = f[1], rz = -f[0];
        int w = img.getWidth(), h = img.getHeight();
        for (int r = 0; r < h; r++)
            for (int c = 0; c < w; c++) {
                int argb = img.getRGB(c, r);
                if ((argb >>> 24) < 128) continue;
                int bx = x + rx * c, bz = z + rz * c, by = y + (h - 1 - r);
                o.set(bx, by, bz, block(argb & 0xFFFFFF));
                if (backing != null) o.set(bx - f[0], by, bz - f[1], backing);
            }
        return new int[]{x + rx * (w - 1), z + rz * (w - 1)};
    }

    /** True where the mural has an opaque pixel at column c of its bottom-most opaque row search (for legs). */
    public static int lowestOpaqueRow(BufferedImage img, int c) {
        for (int r = img.getHeight() - 1; r >= 0; r--) if ((img.getRGB(c, r) >>> 24) >= 128) return img.getHeight() - 1 - r;
        return -1;
    }

    static String block(int rgb) {
        String exact = BLOCKS.get(rgb);
        if (exact != null) return exact;
        int best = Integer.MAX_VALUE;
        String pick = "minecraft:white_concrete";
        for (var e : BLOCKS.entrySet()) {
            int k = e.getKey();
            int dr = ((k >> 16) & 255) - ((rgb >> 16) & 255), dg = ((k >> 8) & 255) - ((rgb >> 8) & 255), db = (k & 255) - (rgb & 255);
            int d = dr * dr * 3 + dg * dg * 4 + db * db * 2;
            if (d < best) { best = d; pick = e.getValue(); }
        }
        return pick;
    }
}
