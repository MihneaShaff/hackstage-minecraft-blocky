package ro.nibiru.core.gen.zones;

import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.site.Out;
import ro.nibiru.core.gen.site.Prop;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.tex.Mix;
import ro.nibiru.core.gen.tex.Noise;
import ro.nibiru.core.gen.tex.Palettes;

import static ro.nibiru.core.gen.site.Draw.GROUND;

/**
 * Reusable models (vanilla blocks + display props), sized 1 block = 1 m as in docs/STYLE.md.
 * Facing = the side the model's front/counter looks at: "north", "south", "east", "west".
 */
public final class Kit {

    private Kit() {
    }

    public static final int Y = GROUND + 1; // standing level

    // ------------------------------------------------------------------ orientation helpers

    /** Unit vector (dx, dz) of a facing. */
    public static int[] dir(String facing) {
        return switch (facing) {
            case "north" -> new int[]{0, -1};
            case "south" -> new int[]{0, 1};
            case "east" -> new int[]{1, 0};
            default -> new int[]{-1, 0};
        };
    }

    public static String opposite(String f) {
        return switch (f) { case "north" -> "south"; case "south" -> "north"; case "east" -> "west"; default -> "east"; };
    }

    public static String left(String f) {
        return switch (f) { case "north" -> "west"; case "west" -> "south"; case "south" -> "east"; default -> "north"; };
    }

    /** Nearest cardinal facing for a direction vector. */
    public static String facingOf(double dx, double dz) {
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? "east" : "west";
        return dz > 0 ? "south" : "north";
    }

    /**
     * Local frame for a model: u = across the front (to the model's left→right when viewed from the front),
     * w = depth from the front (0 = counter line, increasing into the model). Returns world {x, z}.
     */
    public static int[] at(int ox, int oz, String facing, int u, int w) {
        int[] f = dir(facing);           // front normal
        int rx = -f[1], rz = f[0];        // right-hand vector seen from the front
        return new int[]{ox + rx * u - f[0] * w, oz + rz * u - f[1] * w};
    }

    // ------------------------------------------------------------------ food

    private static final String[][] AWNINGS = {
            {"magenta", "white"}, {"pink", "white"}, {"purple", "white"}, {"cyan", "white"}, {"yellow", "white"},
            {"lime", "white"}, {"orange", "white"}, {"light_blue", "white"}, {"red", "white"}, {"magenta", "purple"}};
    private static final String[] GOODS = {"minecraft:melon", "minecraft:pumpkin", "minecraft:hay_block", "minecraft:honey_block",
            "minecraft:dried_kelp_block", "minecraft:barrel[facing=up]", "minecraft:cake", "minecraft:bee_nest[facing=south]"};

    /**
     * Food stall per STYLE.md §3: ~5 wide × 4 deep × 4 high, birch posts, barrel/trapdoor counter with quartz slab top,
     * smoker + campfire at the back, sloped two-colour awning, hanging lantern, menu sign prop.
     * (ox, oz) is the centre of the counter line; {@code n} picks colours/goods.
     */
    public static void stall(Site s, int ox, int oz, String facing, int n, String name) {
        Out o = s.out;
        s.object("stall " + ox + "," + oz);
        String[] aw = AWNINGS[Math.floorMod(n, AWNINGS.length)];
        String back = opposite(facing);
        int halfU = 2;
        // Floor (timber deck) and back/side walls.
        for (int u = -halfU; u <= halfU; u++)
            for (int w = 0; w <= 3; w++) {
                int[] p = at(ox, oz, facing, u, w);
                o.set(p[0], GROUND, p[1], Palettes.DECK);
                boolean post = (Math.abs(u) == halfU) && (w == 0 || w == 3);
                boolean wall = w == 3 || Math.abs(u) == halfU;
                for (int y = Y; y <= Y + 2; y++) {
                    if (post) o.set(p[0], y, p[1], "minecraft:stripped_birch_log[axis=y]");
                    else if (wall && w > 0) o.set(p[0], y, p[1], y == Y + 2 && w < 3 ? "minecraft:air" : Palettes.WHITE_FACADE.pick(p[0], y, p[1]));
                }
                // Flat roof.
                o.set(p[0], Y + 3, p[1], w == 0 ? "minecraft:smooth_quartz_slab[type=bottom]" : "minecraft:smooth_quartz");
            }
        // Counter: barrels with trapdoor fronts, quartz slab top.
        for (int u = -halfU + 1; u <= halfU - 1; u++) {
            int[] p = at(ox, oz, facing, u, 0);
            int[] f = dir(facing);
            o.set(p[0], Y, p[1], "minecraft:barrel[facing=" + facing + "]");
            o.set(p[0] + f[0], Y, p[1] + f[1], "minecraft:spruce_trapdoor[facing=" + facing + ",half=bottom,open=true]");
            o.set(p[0], Y + 1, p[1], "minecraft:smooth_quartz_slab[type=bottom]");
        }
        // Back kitchen: smoker, campfire (smoke), goods on shelf.
        int[] k1 = at(ox, oz, facing, -1, 2), k2 = at(ox, oz, facing, 0, 2), k3 = at(ox, oz, facing, 1, 2);
        o.set(k1[0], Y, k1[1], "minecraft:smoker[facing=" + facing + ",lit=true]");
        o.set(k2[0], Y, k2[1], "minecraft:campfire[facing=" + facing + ",lit=true,signal_fire=false]");
        o.set(k3[0], Y, k3[1], GOODS[Math.floorMod(n, GOODS.length)]);
        int[] lamp = at(ox, oz, facing, 0, 1);
        o.set(lamp[0], Y + 2, lamp[1], "minecraft:lantern[hanging=true]");
        // Awning: sloped two-colour run in front — wool at roof level, then one lower row of wool (the slope).
        for (int u = -halfU - 1; u <= halfU + 1; u++) {
            String c = Math.floorMod(u, 2) == 0 ? aw[0] : aw[1];
            int[] a1 = at(ox, oz, facing, u, -1), a2 = at(ox, oz, facing, u, -2);
            o.set(a1[0], Y + 3, a1[1], "minecraft:" + c + "_wool");
            o.set(a2[0], Y + 2, a2[1], "minecraft:" + c + "_wool");
        }
        // Brand stripe on the roof edge and a menu sign prop above the awning.
        int[] top = at(ox, oz, facing, 0, 0);
        int[] f = dir(facing);
        double yaw = switch (facing) { case "north" -> 180; case "east" -> -90; case "west" -> 90; default -> 0; };
        if (name != null)
            s.prop(Prop.text(top[0] + 0.5 + f[0] * 0.55, Y + 4.25, top[1] + 0.5 + f[1] * 0.55,
                    "<bold><gradient:#ff4fd8:#a05cff>" + name + "</gradient></bold>", 1.4f, (float) yaw, "FIXED"));
    }

    /** Picnic table (3-long spruce slab top on fence legs) with stair benches either side, along X or Z. */
    public static void picnicTable(Out o, int x, int z, boolean alongX) {
        int dx = alongX ? 1 : 0, dz = alongX ? 0 : 1;
        String fa = alongX ? "south" : "east", fb = alongX ? "north" : "west";
        for (int i = -1; i <= 1; i++) {
            int tx = x + dx * i, tz = z + dz * i;
            o.set(tx, Y, tz, "minecraft:spruce_slab[type=top]");
            o.set(tx - dz, Y, tz - dx, "minecraft:spruce_trapdoor[half=bottom,facing=" + fa + "]");
            o.set(tx + dz, Y, tz + dx, "minecraft:spruce_trapdoor[half=bottom,facing=" + fb + "]");
        }
    }

    /** Parasol: fence pole + 3×3 wool canopy with carpet fringe; optional block-display cone for a finer look. */
    public static void parasol(Site s, int x, int z, String color) {
        Out o = s.out;
        for (int y = Y + 1; y <= Y + 2; y++) o.set(x, y, z, "minecraft:spruce_fence");
        Draw.box(o, x - 1, Y + 3, z - 1, x + 1, Y + 3, z + 1, Draw.m("minecraft:" + color + "_wool"));
        o.set(x, Y + 4, z, "minecraft:" + color + "_carpet");
        o.set(x, Y + 3, z, "minecraft:white_wool");
    }

    /** Street lamp per STYLE.md §4: dark post, brand-glow head with slab cap. */
    public static void lamp(Out o, int x, int z, boolean warm) {
        o.set(x, Y, z, "minecraft:polished_blackstone_wall");
        o.set(x, Y + 1, z, "minecraft:polished_blackstone_wall");
        o.set(x, Y + 2, z, "minecraft:polished_blackstone_wall");
        o.set(x, Y + 3, z, warm ? "minecraft:ochre_froglight[axis=y]" : "minecraft:pearlescent_froglight[axis=y]");
        o.set(x, Y + 4, z, "minecraft:polished_blackstone_slab[type=bottom]");
    }

    public static void bench(Out o, int x, int z, String facing, int length) {
        String side = left(facing);
        int[] d = dir(side);
        for (int i = 0; i < length; i++) {
            int bx = x + d[0] * i, bz = z + d[1] * i;
            o.set(bx, Y, bz, "minecraft:spruce_stairs[facing=" + opposite(facing) + "]");
        }
        int[] e1 = {x - d[0], z - d[1]}, e2 = {x + d[0] * length, z + d[1] * length};
        o.set(e1[0], Y, e1[1], "minecraft:spruce_trapdoor[facing=" + opposite(side) + ",open=true]");
        o.set(e2[0], Y, e2[1], "minecraft:spruce_trapdoor[facing=" + side + ",open=true]");
    }

    /**
     * String lights as display props: glowing froglight beads on a sagging catenary between two posts.
     * Posts are real blocks (dark fence), beads are 0.18 m BlockDisplays (full-bright, short view range).
     */
    public static void stringLights(Site s, int x1, int z1, int x2, int z2, int height, String[] colors) {
        Out o = s.out;
        for (int[] p : new int[][]{{x1, z1}, {x2, z2}})
            for (int y = Y; y < Y + height; y++) o.set(p[0], y, p[1], "minecraft:dark_oak_fence");
        double len = Math.hypot(x2 - x1, z2 - z1);
        int beads = (int) (len / 0.8);
        double sag = Math.min(1.6, len * 0.06);
        for (int i = 1; i < beads; i++) {
            double t = (double) i / beads;
            double px = x1 + 0.5 + (x2 - x1) * t, pz = z1 + 0.5 + (z2 - z1) * t;
            double py = Y + height - 0.2 - sag * 4 * t * (1 - t);
            String c = colors[i % colors.length];
            s.prop(Prop.block(px, py, pz, c, 0.18f, 0.18f, 0.18f, 0, 0, 0, true, 0.6f));
        }
    }

    public static final String[] FESTIVAL_BULBS = {"minecraft:pearlescent_froglight", "minecraft:ochre_froglight",
            "minecraft:verdant_froglight", "minecraft:pearlescent_froglight", "minecraft:sea_lantern"};
    public static final String[] WARM_BULBS = {"minecraft:ochre_froglight", "minecraft:shroomlight", "minecraft:ochre_froglight"};

    // ------------------------------------------------------------------ architecture

    /**
     * Modern resort block (STYLE.md: 3 depth planes, floor bands every 4, verticals every 5, recessed glazing,
     * flat roof with parapet + overhang). Footprint inclusive [x1..x2]×[z1..z2], {@code floors} × 4 m.
     */
    public static void modern(Out o, int x1, int z1, int x2, int z2, int floors, Mix accent) {
        int ax = Math.min(x1, x2), bx = Math.max(x1, x2), az = Math.min(z1, z2), bz = Math.max(z1, z2);
        int topY = Y + floors * 4;
        Mix plinth = Mix.of("polished_tuff", 60, "gray_concrete", 40).clump(0.4, 2);
        for (int x = ax; x <= bx; x++)
            for (int z = az; z <= bz; z++) {
                boolean edge = x == ax || x == bx || z == az || z == bz;
                o.set(x, GROUND, z, Palettes.PLAZA);
                if (!edge) {
                    for (int f = 1; f <= floors; f++) o.set(x, Y - 1 + f * 4, z, "minecraft:smooth_stone");
                    continue;
                }
                boolean corner = (x == ax || x == bx) && (z == az || z == bz);
                int along = (z == az || z == bz) ? x - ax : z - az;
                boolean pier = corner || along % 5 == 0;
                for (int y = Y; y < topY; y++) {
                    int fy = (y - Y) % 4;
                    String b;
                    if (y == Y) b = plinth.pick(x, y, z);
                    else if (pier) b = "minecraft:quartz_pillar[axis=y]";
                    else if (fy == 3) b = "minecraft:smooth_quartz";        // floor band
                    else if (fy == 0) b = Palettes.WHITE_FACADE.pick(x, y, z); // sill
                    else b = "minecraft:light_gray_stained_glass_pane";       // glazing (pane = recessed look)
                    o.set(x, y, z, b);
                }
            }
        // Overhanging roof slab + accent fascia + parapet.
        for (int x = ax - 1; x <= bx + 1; x++)
            for (int z = az - 1; z <= bz + 1; z++) {
                boolean rim = x == ax - 1 || x == bx + 1 || z == az - 1 || z == bz + 1;
                boolean inner = !rim && (x == ax || x == bx || z == az || z == bz);
                boolean sky = !rim && !inner && (x - ax) % 6 == 3 && z > az + 1 && z < bz - 1;
                String roof = rim ? accent.pick(x, topY, z) : inner ? "minecraft:light_gray_concrete"
                        : sky ? "minecraft:light_blue_stained_glass" : ROOF.pick(x, topY, z);
                o.set(x, topY, z, roof);
                if (rim) o.set(x, topY + 1, z, "minecraft:smooth_quartz_slab[type=bottom]");
            }
        // Rooftop plant: a few HVAC boxes with vents.
        for (int k = 0; k < Math.max(1, (bx - ax) * (bz - az) / 220); k++) {
            int ux = ax + 3 + (int) (Noise.hash(k, ax, az) * Math.max(1, bx - ax - 6)), uz = az + 3 + (int) (Noise.hash(k + 9, ax, az) * Math.max(1, bz - az - 6));
            if ((ux - ax) % 6 == 3) ux++;
            Draw.box(o, ux, topY + 1, uz, ux + 1, topY + 1, uz + 2, "minecraft:light_gray_concrete");
            o.set(ux, topY + 2, uz + 1, "minecraft:iron_trapdoor[half=bottom]");
        }
    }

    private static final Mix ROOF = Mix.of("smooth_stone", 50, "light_gray_concrete_powder", 30, "gravel", 20).clump(0.8, 4);

    /** Open pavilion: timber posts, thatch (reed) gable roof — the masterplan's local materials. */
    public static void pavilion(Out o, int x1, int z1, int x2, int z2, int postH, boolean ridgeAlongX) {
        int ax = Math.min(x1, x2), bx = Math.max(x1, x2), az = Math.min(z1, z2), bz = Math.max(z1, z2);
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) o.set(x, GROUND, z, Palettes.DECK);
        for (int x = ax; x <= bx; x += 4) for (int z : new int[]{az, bz}) Draw.box(o, x, Y, z, x, Y + postH - 1, z, "minecraft:stripped_spruce_log[axis=y]");
        for (int z = az; z <= bz; z += 4) for (int x : new int[]{ax, bx}) Draw.box(o, x, Y, z, x, Y + postH - 1, z, "minecraft:stripped_spruce_log[axis=y]");
        // Beam ring.
        for (int x = ax; x <= bx; x++) { o.set(x, Y + postH, az, "minecraft:stripped_spruce_log[axis=x]"); o.set(x, Y + postH, bz, "minecraft:stripped_spruce_log[axis=x]"); }
        for (int z = az; z <= bz; z++) { o.set(ax, Y + postH, z, "minecraft:stripped_spruce_log[axis=z]"); o.set(bx, Y + postH, z, "minecraft:stripped_spruce_log[axis=z]"); }
        // Thatch roof: mass of thatch blocks shaped as a gable, eaves of bamboo mosaic overhanging by 1.
        int cx1 = ax - 1, cx2 = bx + 1, cz1 = az - 1, cz2 = bz + 1;
        int half = ridgeAlongX ? (cz2 - cz1 + 1) / 2 : (cx2 - cx1 + 1) / 2;
        for (int x = cx1; x <= cx2; x++)
            for (int z = cz1; z <= cz2; z++) {
                int fromEdge = ridgeAlongX ? Math.min(z - cz1, cz2 - z) : Math.min(x - cx1, cx2 - x);
                int y = Y + postH + 1 + fromEdge;
                if (fromEdge == 0) {
                    String f = ridgeAlongX ? (z == cz1 ? "north" : "south") : (x == cx1 ? "west" : "east");
                    o.set(x, y - 1, z, "minecraft:bamboo_mosaic_stairs[facing=" + opposite(f) + "]");
                    continue;
                }
                // Drip gradient: darker dried kelp toward the eaves.
                boolean drip = fromEdge <= 1 && Noise.hash(31, x, z) < 0.6;
                o.set(x, y - 1, z, drip ? "minecraft:dried_kelp_block" : Palettes.THATCH.pick(x, y, z));
                if (fromEdge >= half) o.set(x, y, z, "minecraft:stripped_bamboo_block[axis=" + (ridgeAlongX ? "x" : "z") + "]");
            }
    }

    /** Hemispherical dome shell (radius r) on a 1-block plinth ring; {@code skin} is the shell mix, glass bands optional. */
    public static void dome(Out o, int cx, int cz, int r, Mix skin, boolean ribs) {
        Draw.ring(o, cx, GROUND, cz, r - 0.5, r + 1.5, Palettes.INLAY);
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                for (int dy = 0; dy <= r; dy++) {
                    double d = Math.sqrt(dx * dx + dz * dz + dy * dy);
                    if (d > r + 0.5 || d < r - 0.6) continue;
                    double ang = Math.atan2(dz, dx);
                    boolean rib = ribs && Math.abs(Math.sin(ang * 6)) < 0.12;
                    boolean door = dy <= 2 && Math.abs(dx) <= 1 && dz > 0; // door on the south side
                    o.set(cx + dx, Y + dy, cz + dz, door ? "minecraft:air" : rib ? "minecraft:iron_block" : skin.pick(cx + dx, Y + dy, cz + dz));
                }
    }

    /** Solid sphere with latitude bands (planets). {@code bands} are bottom→top block ids repeated. */
    public static void planet(Out o, double cx, double cy, double cz, double r, long seed, String... bands) {
        int R = (int) Math.ceil(r);
        for (int dx = -R; dx <= R; dx++)
            for (int dy = -R; dy <= R; dy++)
                for (int dz = -R; dz <= R; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d > r || d < r - 1.8) continue;
                    double lat = (dy / r + 1) / 2; // 0..1
                    double wobble = (Noise.value(seed, dx * 0.7 + cx, dz * 0.7 + cz, 6) - 0.5) * 0.18;
                    int band = (int) Math.floor((lat + wobble) * bands.length * 1.5) % bands.length;
                    o.set((int) Math.round(cx) + dx, (int) Math.round(cy) + dy, (int) Math.round(cz) + dz,
                            "minecraft:" + bands[Math.max(0, band)].replace("minecraft:", ""));
                }
    }

    /** Zone welcome sign: a big glowing text prop on a dark totem. */
    public static void totem(Site s, int x, int z, String title, String subtitle, float yaw) {
        Out o = s.out;
        Draw.box(o, x, Y, z, x, Y + 4, z, "minecraft:polished_blackstone");
        o.set(x, Y + 5, z, "minecraft:pearlescent_froglight[axis=y]");
        s.prop(Prop.text(x + 0.5, Y + 6.2, z + 0.5,
                "<bold><gradient:#ff4fd8:#a05cff:#43e0ff>" + title + "</gradient></bold>"
                        + (subtitle == null ? "" : "\n<white>" + subtitle + "</white>"), 2.6f, yaw, "VERTICAL"));
    }
}
