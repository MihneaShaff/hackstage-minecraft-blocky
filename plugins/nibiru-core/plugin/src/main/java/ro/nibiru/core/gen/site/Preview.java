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
        if (args.length == 3) new Preview(s.out, tex, 2).top(new File(out, "site-top.png"));
        Preview p8 = new Preview(s.out, tex, 8);
        String[][] views = {
                {"food", "-57", "-204", "-5", "-170"},
                {"crescent", "-34", "-124", "46", "-76"},
                {"hall", "-291", "-201", "-225", "-147"},
                {"coaster", "-236", "-273", "-174", "-239"},
                {"rides", "-218", "-227", "-172", "-192"},
                {"rink", "-292", "-94", "-245", "-49"},
                {"court", "-117", "-147", "-51", "-107"},
                {"zipline", "-152", "-93", "-71", "-16"},
                {"disco", "60", "28", "149", "99"},
                {"maze", "57", "98", "149", "157"},
                {"theatre", "48", "-69", "103", "-10"},
                {"saturn", "-293", "26", "-240", "79"},
                {"mascot", "-268", "-25", "-227", "10"},
                {"amphi", "61", "-9", "110", "29"},
                {"lido", "246", "-7", "319", "60"},
                {"tent", "-291", "100", "-224", "166"},
                {"wreck", "284", "106", "360", "177"},
                {"south-gate", "185", "141", "245", "189"},
                {"stage-b", "146", "-222", "236", "-136"},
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
            if (args.length > 3 && !w[0].matches(args[3])) continue;
            boolean reverse = java.util.Set.of("maze", "disco").contains(w[0]);
            p8.reverse = reverse;
            p8.oblique(new File(out, "zone-" + w[0] + ".png"), Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3]), Integer.parseInt(w[4]));
            System.out.println("rendered " + w[0]);
        }
        java.util.Set<String> missing = new java.util.TreeSet<>();
        for (String st : s.out.palette()) if (!st.startsWith("<") && !st.equals(VoxelBuffer.AIR) && p8.tile(st, true) == null) missing.add(base(st));
        System.out.println("no texture for: " + missing);
        if (args.length > 3) return;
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
        if (m.equals("skeleton_skull")) return new String[]{"bone_block_side"};
        if (m.equals("wither_skeleton_skull")) return new String[]{"blackstone"};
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
        if (m.equals("brick")) m = "bricks";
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

    private boolean reverse;
    private record Box(double left, double bottom, double back, double right, double top, double front) {}
    private final Map<String, java.util.List<Box>> shapes = new HashMap<>();

    private java.util.List<Box> model(String raw) {
        Connect.State b = new Connect.State(raw);
        String n = b.name;
        var boxes = new java.util.ArrayList<Box>();
        if (b.pane || b.fence || b.wall) {
            double r = b.pane ? .07 : b.fence ? .13 : .25;
            if (!b.wall || b.get("up").equals("true"))
                boxes.add(new Box(.5-r, 0, .5-r, .5+r, 1, .5+r));
            for (int d = 0; d < 4; d++) {
                String arm = b.get(Connect.DIR[d]);
                if (arm.equals("none") || arm.equals("false")) continue;
                int dx = Connect.DX[d], dz = Connect.DZ[d];
                double t = b.wall ? .19 : .065;
                double x = .5 + dx*.25, z = .5 + dz*.25;
                double w = dx == 0 ? t : .25, l = dz == 0 ? t : .25;
                if (b.fence) for (double y : new double[]{.4, .78})
                    boxes.add(new Box(x-w, y, z-l, x+w, y+.16, z+l));
                else boxes.add(new Box(x-w, 0, z-l, x+w, arm.equals("low") ? .875 : 1, z+l));
            }
        } else if (b.stairs) {
            boolean top = b.get("half").equals("top");
            boxes.add(new Box(0, top ? .5 : 0, 0, 1, top ? 1 : .5, 1));
            String shape = b.get("shape");
            int f = b.facing(), side = (f + (shape.endsWith("left") ? 3 : 1)) % 4;
            for (int i = 0; i < 4; i++) {
                int x = i % 2, z = i / 2;
                boolean high = Connect.DX[f]*(2*x-1) + Connect.DZ[f]*(2*z-1) > 0;
                boolean turn = Connect.DX[side]*(2*x-1) + Connect.DZ[side]*(2*z-1) > 0;
                if (shape.startsWith("inner")) high |= turn;
                if (shape.startsWith("outer")) high &= turn;
                if (high) boxes.add(new Box(x*.5, top ? 0 : .5, z*.5, x*.5+.5, top ? .5 : 1, z*.5+.5));
            }
        } else if (n.endsWith("_slab") && !b.get("type").equals("double")) {
            double y = b.get("type").equals("top") ? .5 : 0;
            boxes.add(new Box(0, y, 0, 1, y+.5, 1));
        } else if (n.endsWith("_carpet")) boxes.add(new Box(0,0,0,1,.065,1));
        else if (b.chain || b.rod) {
            boolean x = b.chain ? b.get("axis").equals("x") : b.facing() < 4 && b.facing()%2 == 1;
            boolean z = b.chain ? b.get("axis").equals("z") : b.facing() < 4 && b.facing()%2 == 0;
            boxes.add(new Box(x ? 0 : .4, x || z ? .4 : 0, z ? 0 : .4, x ? 1 : .6, x || z ? .6 : 1, z ? 1 : .6));
        } else boxes.add(new Box(0,0,0,1,1,1));
        return boxes;
    }

    /** Cabinet projection. Draw from the north or south, cropping sky to the local skyline. */
    void oblique(File file, int x1, int z1, int x2, int z2) throws Exception {
        int yMin = Math.max(v.minY(), Draw.GROUND - 10), yMax = Draw.GROUND;
        for (int z = z1; z <= z2; z++) for (int x = x1; x <= x2; x++) yMax = Math.max(yMax, v.top(x,z));
        int w = x2 - x1 + 1, rows = z2 - z1 + yMax - yMin + 5;
        int scale = reverse ? -1 : 1;
        BufferedImage img = new BufferedImage(w * tile, rows * tile, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) img.setRGB(x, y, 0xFFBFD9F2);
        for (int i = 0; i <= z2-z1; i++) {
            int z = reverse ? z2-i : z1+i;
            for (int y = yMin; y <= yMax; y++)
                for (int x = x1; x <= x2; x++) {
                    String b = v.get(x, y, z);
                    if (b == null || b.equals(VoxelBuffer.AIR)) continue;
                    int py = (i + yMax - y + 2) * tile, px = (reverse ? x2-x : x-x1) * tile;
                    String front = v.get(x, y, z + scale);
                    boolean visible = front == null || front.equals(VoxelBuffer.AIR) || transparent(front) || front.contains("_stairs");
                    var parts = shapes.computeIfAbsent(b, this::model);
                    for (Box q : parts) {
                        double left = reverse ? 1-q.right : q.left, right = reverse ? 1-q.left : q.right;
                        double back = reverse ? 1-q.front : q.back, near = reverse ? 1-q.back : q.front;
                        paint(img, px, py, tile(b,true), left, right, 1-q.top+back, 1-q.top+near, 1);
                        if (visible || near < 1)
                            paint(img, px, py, tile(b,false), left, right, 1-q.top+near, 1-q.bottom+near, .70);
                    }
                }
        }
        ImageIO.write(img, "png", file);
    }

    private void paint(BufferedImage img, int px, int py, int[] t, double left, double right, double top, double bottom, double f) {
        if (t == null) return;
        int x0 = (int)Math.round(left*tile), y0 = (int)Math.round(top*tile);
        int x1 = Math.min(tile, Math.max(x0+1, (int)Math.round(right*tile)));
        int y1 = Math.max(y0+1, (int)Math.round(bottom*tile));
        for (int dy = y0; dy < y1; dy++) for (int dx = x0; dx < x1; dx++) {
            int x = px + dx, y = py + dy;
            int c = t[(dy-y0)*tile/(y1-y0)*tile + (dx-x0)*tile/(x1-x0)];
            if ((c >>> 24) > 5) img.setRGB(x, y, blend(img.getRGB(x,y), shade(c,f)));
        }
    }
}
