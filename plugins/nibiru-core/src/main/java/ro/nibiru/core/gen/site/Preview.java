package ro.nibiru.core.gen.site;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Offline renderer for the site buffer, textured from the vanilla client's block textures.
 * <pre>
 * java -cp classes ro.nibiru.core.gen.site.Preview &lt;map.png&gt; &lt;textures/block dir&gt; &lt;out dir&gt;
 * </pre>
 * Writes a top-down map (2 px/block) and 3/4 oblique close-ups (8 px/block) of each zone.
 */
public final class Preview {

    private final VoxelBuffer v;
    private final File texDir;
    private final Map<String, int[]> tiles = new HashMap<>();
    private final int tile;

    private Preview(VoxelBuffer v, File texDir, int tile) {
        this.v = v;
        this.texDir = texDir;
        this.tile = tile;
    }

    public static void main(String[] args) throws Exception {
        Site s = SiteBuilder.build(new File(args[0]));
        File tex = new File(args[1]), out = new File(args[2]);
        out.mkdirs();
        new Preview(s.out, tex, 2).top(new File(out, "site-top.png"));
        Preview p8 = new Preview(s.out, tex, 8);
        String[][] views = {
                {"arena", "-100", "30", "70", "175"},
                {"foodcourt-north", "-150", "-215", "80", "-160"},
                {"foodcourt-crescent", "-60", "-125", "140", "-20"},
                {"beergarden-lunapark", "-295", "-262", "-120", "-105"},
                {"hypeplay", "50", "25", "160", "160"},
                {"planets", "-300", "-80", "-90", "170"},
                {"sports-zipline", "-150", "-150", "-40", "-15"},
                {"central-stage-beach", "140", "-230", "300", "-60"},
                {"entrance-astronaut", "-343", "-285", "-280", "-220"},
                {"domes-amphi-wreck", "40", "-70", "360", "180"},
                {"billboard-north", "40", "-285", "262", "-240"},
                {"watermelon-beach", "230", "-100", "330", "20"},
        };
        for (String[] w : views) {
            p8.oblique(new File(out, "zone-" + w[0] + ".png"), Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3]), Integer.parseInt(w[4]));
            System.out.println("rendered " + w[0]);
        }
        java.util.Set<String> missing = new java.util.TreeSet<>();
        for (String st : s.out.palette()) if (!st.startsWith("<") && !st.equals(VoxelBuffer.AIR) && p8.tile(st, true) == null) missing.add(base(st));
        System.out.println("no texture for: " + missing);
        Preview p3 = new Preview(s.out, tex, 3);
        p3.oblique(new File(out, "site-oblique.png"), SiteMap.MIN_X, SiteMap.MIN_Z, SiteMap.MAX_X, SiteMap.MAX_Z);
    }

    // ------------------------------------------------------------------ texture lookup

    private static String base(String state) {
        String n = state.startsWith("minecraft:") ? state.substring(10) : state;
        int b = n.indexOf('[');
        return b < 0 ? n : n.substring(0, b);
    }

    private int[] tile(String state, boolean top) {
        String key = base(state) + (top ? "#t" : "#s") + (state.contains("half=upper") ? "u" : "");
        return tiles.computeIfAbsent(key, k -> load(base(state), top, state));
    }

    private int[] load(String n, boolean top, String state) {
        String[] cands = candidates(n, top, state);
        for (String c : cands) {
            File f = new File(texDir, c + ".png");
            if (!f.exists()) continue;
            try {
                BufferedImage img = ImageIO.read(f);
                return downsample(img, tint(n, c));
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static String[] candidates(String n, boolean top, String state) {
        String m = n;
        if (m.equals("water")) return new String[]{"water_still"};
        if (m.equals("snow_block")) return new String[]{"snow"};
        if (m.equals("dried_kelp_block")) return new String[]{top ? "dried_kelp_top" : "dried_kelp_side"};
        if (m.equals("hay_block")) return new String[]{top ? "hay_block_top" : "hay_block_side"};
        if (m.equals("barrel")) return new String[]{top ? "barrel_top" : "barrel_side"};
        if (m.equals("campfire")) return new String[]{"campfire_log_lit", "campfire_log"};
        if (m.equals("smoker")) return new String[]{top ? "smoker_top" : "smoker_front"};
        if (m.equals("cocoa")) return new String[]{"cocoa_stage2"};
        if (m.equals("wildflowers") || m.equals("leaf_litter")) return new String[]{m};
        if (m.equals("bee_nest")) return new String[]{top ? "bee_nest_top" : "bee_nest_front"};
        if (m.equals("melon") || m.equals("pumpkin")) return new String[]{m + (top ? "_top" : "_side")};
        if (m.equals("cake")) return new String[]{top ? "cake_top" : "cake_side"};
        if (m.equals("beacon")) return new String[]{"beacon"};
        if (m.startsWith("waxed_")) m = m.substring(6);
        if (m.endsWith("_carpet")) m = m.replace("_carpet", "_wool");
        if (m.equals("moss_carpet")) m = "moss_block";
        if (m.endsWith("_stained_glass_pane")) m = m.replace("_pane", "");
        if (m.equals("glass_pane")) m = "glass";
        for (String suf : new String[]{"_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_trapdoor", "_pressure_plate", "_button"})
            if (m.endsWith(suf)) { m = m.substring(0, m.length() - suf.length()); break; }
        if (m.startsWith("smooth_quartz")) return new String[]{"quartz_block_bottom"};
        if (m.equals("quartz")) return new String[]{"quartz_block_top"};
        if (m.startsWith("smooth_sandstone")) return new String[]{"sandstone_top"};
        if (m.startsWith("smooth_red_sandstone")) return new String[]{"red_sandstone_top"};
        if (m.equals("smooth_stone")) return new String[]{"smooth_stone"};
        if (m.endsWith("_wood") && !m.contains("planks")) m = m.replace("_wood", "_log");
        if (m.endsWith("_hyphae")) m = m.replace("_hyphae", "_stem");
        if (m.equals("tall_grass")) return new String[]{state.contains("upper") ? "tall_grass_top" : "tall_grass_bottom"};
        if (m.equals("tall_dry_grass")) return new String[]{"tall_dry_grass"};
        if (m.equals("kelp_plant")) return new String[]{"kelp_plant"};
        if (m.equals("lantern")) return new String[]{"lantern"};
        if (m.equals("iron_chain")) return new String[]{"iron_chain", "chain"};
        if (m.endsWith("_planks") || m.endsWith("_bricks") || m.endsWith("_tiles")) {
            String singular = m.replace("_bricks", "_bricks");
            return new String[]{m, singular, m.replace("bricks", "brick"), m.replace("tiles", "tile")};
        }
        if (m.equals("stone_brick")) m = "stone_bricks";
        if (m.equals("deepslate_tile")) m = "deepslate_tiles";
        if (m.equals("polished_blackstone_brick")) m = "polished_blackstone_bricks";
        if (m.equals("bamboo_mosaic")) return new String[]{"bamboo_mosaic"};
        return top ? new String[]{n, m + "_top", m, m + "_planks", m + "_side", m + "_front"}
                : new String[]{n, m + "_side", m, m + "_planks", m + "_front", m + "_top"};
    }

    /** Biome-ish tints for grayscale textures (plains). */
    private static int tint(String n, String texture) {
        if (texture.equals("grass_block_top") || n.equals("short_grass") || n.startsWith("tall_grass") || n.equals("fern") || n.equals("bush")) return 0x7CBD6B;
        if (n.equals("birch_leaves")) return 0x80A755;
        if (n.equals("spruce_leaves")) return 0x619961;
        if (n.endsWith("leaves") && !n.contains("azalea") && !n.contains("cherry") && !n.contains("pale")) return 0x59AE30;
        if (texture.equals("water_still")) return 0x3F76E4;
        if (n.equals("lily_pad")) return 0x208030;
        return -1;
    }

    /** Average the first 16×16 frame into tile×tile ARGB cells, applying a multiply tint. */
    private int[] downsample(BufferedImage img, int tint) {
        int s = img.getWidth(), cell = Math.max(1, s / tile);
        int[] out = new int[tile * tile];
        for (int ty = 0; ty < tile; ty++)
            for (int tx = 0; tx < tile; tx++) {
                long r = 0, g = 0, b = 0, a = 0, n = 0;
                for (int y = ty * cell; y < (ty + 1) * cell && y < s; y++)
                    for (int x = tx * cell; x < (tx + 1) * cell && x < s; x++) {
                        int p = img.getRGB(x, y), al = p >>> 24;
                        a += al;
                        if (al < 20) { n++; continue; }
                        r += ((p >> 16) & 255) * al; g += ((p >> 8) & 255) * al; b += (p & 255) * al;
                        n++;
                    }
                long wa = Math.max(1, a);
                int R = (int) (r / wa), G = (int) (g / wa), B = (int) (b / wa), A = (int) (a / Math.max(1, n));
                if (tint >= 0) { R = R * ((tint >> 16) & 255) / 255; G = G * ((tint >> 8) & 255) / 255; B = B * (tint & 255) / 255; }
                out[ty * tile + tx] = (A << 24) | (R << 16) | (G << 8) | B;
            }
        return out;
    }

    private static boolean transparent(String state) {
        String n = base(state);
        return n.contains("glass") || n.contains("leaves") || n.contains("grass") && !n.equals("grass_block") || n.contains("flower")
                || n.contains("fern") || n.contains("bush") || n.contains("bars") || n.contains("chain") || n.contains("carpet")
                || n.contains("slab") || n.contains("fence") || n.contains("wall") || n.contains("rod") || n.contains("lantern")
                || n.contains("torch") || n.contains("litter") || n.contains("water") || n.contains("seagrass") || n.contains("kelp")
                || n.contains("poppy") || n.contains("dandelion") || n.contains("tulip") || n.contains("daisy") || n.contains("bluet")
                || n.contains("allium") || n.contains("lily") || n.contains("cornflower") || n.contains("trapdoor") || n.contains("ladder")
                || n.contains("campfire") || n.contains("scaffolding") || n.contains("cocoa") || n.contains("dead_bush");
    }

    // ------------------------------------------------------------------ renders

    private static int blend(int under, int over) {
        int a = over >>> 24;
        if (a >= 250) return over | 0xFF000000;
        if (a <= 5) return under;
        int r = (((over >> 16) & 255) * a + ((under >> 16) & 255) * (255 - a)) / 255;
        int g = (((over >> 8) & 255) * a + ((under >> 8) & 255) * (255 - a)) / 255;
        int b = ((over & 255) * a + (under & 255) * (255 - a)) / 255;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int shade(int c, double f) {
        int r = (int) Math.max(0, Math.min(255, ((c >> 16) & 255) * f));
        int g = (int) Math.max(0, Math.min(255, ((c >> 8) & 255) * f));
        int b = (int) Math.max(0, Math.min(255, (c & 255) * f));
        return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /** Top-down: composited column colours with hill-shading from the north-west. */
    void top(File file) throws Exception {
        int x0 = SiteMap.MIN_X, z0 = SiteMap.MIN_Z, w = SiteMap.MAX_X - x0 + 1, h = SiteMap.MAX_Z - z0 + 1;
        int[] height = new int[w * h];
        BufferedImage img = new BufferedImage(w * tile, h * tile, BufferedImage.TYPE_INT_RGB);
        for (int z = 0; z < h; z++) for (int x = 0; x < w; x++) height[z * w + x] = v.top(x0 + x, z0 + z);
        for (int z = 0; z < h; z++)
            for (int x = 0; x < w; x++) {
                int wx = x0 + x, wz = z0 + z, ty = height[z * w + x];
                int[] px = new int[tile * tile];
                java.util.Arrays.fill(px, 0xFF101018);
                if (ty != Integer.MIN_VALUE) {
                    // Composite from a few blocks down so glass/leaves/plants show what's beneath.
                    int y = ty, depth = 0;
                    java.util.List<int[]> layers = new java.util.ArrayList<>();
                    while (y >= v.minY() && depth < 6) {
                        String b = v.get(wx, y, wz);
                        if (b != null && !b.equals(VoxelBuffer.AIR)) {
                            int[] t = tile(b, true);
                            if (t != null) layers.add(t);
                            if (!transparent(b)) break;
                        }
                        y--; depth++;
                    }
                    for (int i = layers.size() - 1; i >= 0; i--)
                        for (int k = 0; k < px.length; k++) px[k] = blend(px[k], layers.get(i)[k]);
                    int hn = z > 0 ? height[(z - 1) * w + x] : ty, hw = x > 0 ? height[z * w + x - 1] : ty;
                    if (hn == Integer.MIN_VALUE) hn = ty;
                    if (hw == Integer.MIN_VALUE) hw = ty;
                    double f = 1 + Math.max(-0.35, Math.min(0.35, ((ty - hn) + (ty - hw)) * 0.06)) + (ty - Draw.GROUND) * 0.006;
                    for (int k = 0; k < px.length; k++) px[k] = shade(px[k], f);
                }
                for (int k = 0; k < px.length; k++) img.setRGB(x * tile + k % tile, z * tile + k / tile, px[k] & 0xFFFFFF);
            }
        ImageIO.write(img, "png", file);
    }

    /**
     * 3/4 oblique (cabinet) view from the south: a block at (x,y,z) draws its top face at row z−y and its south
     * face at row z−y+1, painted north→south and bottom→top so nearer/higher blocks overwrite.
     */
    void oblique(File file, int x1, int z1, int x2, int z2) throws Exception {
        int yMin = Math.max(v.minY(), Draw.GROUND - 10), yMax = v.maxY();
        int w = (x2 - x1 + 1), rows = (z2 - z1 + 1) + (yMax - yMin) + 2;
        BufferedImage img = new BufferedImage(w * tile, rows * tile, BufferedImage.TYPE_INT_ARGB);
        int sky = 0xFFBFD9F2;
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) img.setRGB(x, y, sky);
        for (int z = z1; z <= z2; z++)
            for (int y = yMin; y <= yMax; y++)
                for (int x = x1; x <= x2; x++) {
                    String b = v.get(x, y, z);
                    if (b == null || b.equals(VoxelBuffer.AIR)) continue;
                    int row = (z - z1) - (y - yMin) + (yMax - yMin);
                    int[] t = tile(b, true);
                    if (t != null) paint(img, (x - x1) * tile, row * tile, t, 1.0);
                    String south = v.get(x, y, z + 1);
                    if (south == null || south.equals(VoxelBuffer.AIR) || transparent(south)) {
                        int[] sdt = tile(b, false);
                        if (sdt != null) paint(img, (x - x1) * tile, (row + 1) * tile, sdt, 0.72);
                    }
                }
        ImageIO.write(img, "png", file);
    }

    private void paint(BufferedImage img, int px, int py, int[] t, double f) {
        for (int k = 0; k < t.length; k++) {
            int x = px + k % tile, y = py + k / tile;
            if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) continue;
            int c = t[k];
            if ((c >>> 24) < 5) continue;
            img.setRGB(x, y, blend(img.getRGB(x, y), shade(c, f)));
        }
    }
}
