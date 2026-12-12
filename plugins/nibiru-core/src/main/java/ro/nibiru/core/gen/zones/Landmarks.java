package ro.nibiru.core.gen.zones;

import ro.nibiru.core.gen.site.Draw;
import ro.nibiru.core.gen.site.Out;
import ro.nibiru.core.gen.site.Prop;
import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.site.VoxelBuffer;
import ro.nibiru.core.gen.tex.Mix;
import ro.nibiru.core.gen.tex.Noise;
import ro.nibiru.core.gen.tex.Palettes;

import static ro.nibiru.core.gen.site.Draw.GROUND;
import static ro.nibiru.core.gen.zones.Kit.Y;

/** Planets museum (G), big top, entrances + astronaut, NIBIRU letters, domes (I/V), amphitheatre (D), Central Stage (B), wreck. */
public final class Landmarks {

    private Landmarks() {
    }

    public static void build(Site s) {
        planets(s);
        s.reserveDisc(-258, 132, 32);
        s.reserveDisc(74, -44, 23);
        s.reserveDisc(86, 14, 20);
        s.reserveDisc(192, -184, 36);
        s.reserveDisc(-306, -270, 6);
        s.reserve(-322, -262, -314, -230);
        s.reserve(200, 162, 228, 170);
        bigTop(s, -258, 132, 22);
        entrance(s, -318, -246, true);
        entrance(s, 214, 166, false);
        astronaut(s, -306, -270);
        letters(s, 112, -272);
        spaceTheatre(s, 74, -44);
        amphitheatre(s, 86, 14);
        centralStage(s, 192, -184, 37);
        wreck(s, 322, 140, 42);
        Kit.modern(s.out, -326, -114, -290, -80, 1, Palettes.PURPLE);          // medical point
        s.prop(Prop.text(-308, Y + 6.5, -79.4, "<bold><red>✚</red> <white>PRIM AJUTOR</white></bold>", 2.5f, 0, "FIXED"));
        Kit.modern(s.out, 210, -142, 248, -112, 1, Palettes.CYAN);              // supermarket
        s.prop(Prop.text(229, Y + 6.5, -111.4, "<bold><white>MARKET</white></bold>", 3f, 0, "FIXED"));
        Kit.dome(s.out, 172, 140, 11, Mix.of("glass", 70, "light_blue_stained_glass", 30), true); // geodesic glass dome
    }

    // ------------------------------------------------------------------ planets (G)

    private static void planets(Site s) {
        Out o = s.out;
        Object[][] list = {
                // x, z, r, bands...
                {-248, -6, 15, new String[]{"orange_terracotta", "orange_concrete", "yellow_terracotta", "white_terracotta", "brown_terracotta", "orange_concrete"}},
                {-146, -21, 12, new String[]{"magenta_concrete", "pink_concrete", "pink_terracotta", "magenta_terracotta"}},
                {-161, -48, 9, new String[]{"red_terracotta", "red_sandstone", "orange_terracotta", "red_terracotta"}},
                {-128, -54, 7, new String[]{"yellow_concrete", "yellow_terracotta", "sandstone", "yellow_concrete"}},
                {-185, -24, 7, new String[]{"light_blue_terracotta", "cyan_terracotta", "light_blue_concrete", "white_terracotta"}},
                {-110, -12, 11, new String[]{"brown_terracotta", "yellow_terracotta", "orange_terracotta", "white_terracotta", "brown_concrete"}},
                {-152, 18, 10, new String[]{"blue_concrete", "blue_terracotta", "light_blue_concrete", "purple_terracotta"}},
                {-113, 36, 8, new String[]{"blue_terracotta", "blue_concrete", "cyan_terracotta"}},
                {-200, 63, 14, new String[]{"red_concrete", "red_terracotta", "brown_terracotta", "red_nether_bricks", "red_concrete"}},
                {-269, 54, 11, new String[]{"yellow_terracotta", "white_terracotta", "orange_terracotta", "smooth_sandstone"}},
        };
        long seed = 100;
        for (Object[] p : list) {
            int x = (int) p[0], z = (int) p[1], r = (int) p[2];
            String[] bands = (String[]) p[3];
            double cy = Y + r + 3;
            Draw.disc(o, x, GROUND, z, r * 0.55 + 2, Palettes.PLAZA);
            Draw.ring(o, x, GROUND, z, r * 0.55 + 1, r * 0.55 + 2, Palettes.INLAY);
            Draw.box(o, x, Y, z, x, (int) (cy - r) + 1, z, "minecraft:polished_blackstone");
            s.reserveDisc(x, z, r + 2);
            Kit.planet(o, x, cy, z, r, seed++, bands);
            o.set(x + (int) (r * 0.55) + 1, Y, z, "minecraft:pearlescent_froglight[axis=y]");
        }
        // Saturn's ring (tilted annulus) around the last planet.
        int sx = -269, sz = 54, sr = 11;
        double scy = Y + sr + 3, tilt = Math.toRadians(22);
        for (int dx = -21; dx <= 21; dx++)
            for (int dz = -21; dz <= 21; dz++) {
                double d = Math.hypot(dx, dz);
                if (d < 14 || d > 20) continue;
                int dy = (int) Math.round(dz * Math.tan(tilt));
                String b = d < 16 ? "minecraft:yellow_terracotta" : d < 18 ? "minecraft:white_terracotta" : "minecraft:light_gray_terracotta";
                o.set(sx + dx, (int) Math.round(scy) + dy, sz + dz, b);
            }
        Kit.totem(s, -205, -70, "PLANETS MUSEUM", "zona G", 0);
    }

    /** Pink-and-white big top: cylinder wall, conical striped roof, flag, guy ropes to anchor posts. */
    private static void bigTop(Site s, int cx, int cz, int r) {
        Out o = s.out;
        int wallH = 5, apex = Y + wallH + 12;
        Draw.disc(o, cx, GROUND, cz, r, Palettes.DECK);
        for (int dx = -r - 2; dx <= r + 2; dx++)
            for (int dz = -r - 2; dz <= r + 2; dz++) {
                double d = Math.hypot(dx, dz);
                double ang = Math.atan2(dz, dx);
                boolean stripe = Math.floorMod((int) Math.floor((ang + Math.PI) / (Math.PI * 2) * 24), 2) == 0;
                String c = stripe ? "minecraft:pink_wool" : "minecraft:white_wool";
                int x = cx + dx, z = cz + dz;
                if (d > r - 0.6 && d <= r + 0.4) {
                    boolean door = dz > 0 && Math.abs(dx) <= 2;
                    for (int y = Y; y < Y + wallH; y++) if (!door || y > Y + 2) o.set(x, y, z, c);
                }
                if (d <= r + 2) {
                    int y = apex - (int) Math.round(d * 12.0 / (r + 2));
                    o.set(x, y, z, d > r + 1 ? (stripe ? "minecraft:pink_carpet" : "minecraft:white_carpet") : c);
                }
            }
        Draw.box(o, cx, Y, cz, cx, apex + 3, cz, "minecraft:stripped_birch_log[axis=y]");
        o.set(cx, apex + 4, cz, "minecraft:magenta_wool");
        o.set(cx + 1, apex + 4, cz, "minecraft:magenta_wool");
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + Math.PI / 8;
            int ax = cx + (int) Math.round(Math.cos(a) * (r + 9)), az = cz + (int) Math.round(Math.sin(a) * (r + 9));
            o.set(ax, Y, az, "minecraft:stripped_spruce_log[axis=y]");
            Draw.line(o, ax, Y + 1, az, cx + (int) Math.round(Math.cos(a) * (r + 1)), Y + wallH + 1, cz + (int) Math.round(Math.sin(a) * (r + 1)),
                    Draw.m("minecraft:iron_chain[axis=y]"));
        }
        s.prop(Prop.text(cx + 0.5, apex + 7, cz + 0.5, "<bold><gradient:#ff4fd8:#ffffff>BIG TOP</gradient></bold>", 3f, 0, "VERTICAL"));
    }

    // ------------------------------------------------------------------ entrances + astronaut + letters

    /** "NIBIRU / FESTIVAL CITY" arch: two stepped pylons with glow edges and a lintel, 27 wide × 15 high. */
    private static void entrance(Site s, int x, int z, boolean spansZ) {
        Out o = s.out;
        int half = 13, top = Y + 14;
        for (int side : new int[]{-1, 1}) {
            for (int a = half - 3; a <= half; a++)
                for (int b = -2; b <= 2; b++) {
                    int px = spansZ ? x + b : x + side * a, pz = spansZ ? z + side * a : z + b;
                    for (int y = Y; y <= top; y++) {
                        boolean edge = (a == half - 3 || a == half) && (Math.abs(b) == 2);
                        o.set(px, y, pz, edge ? "minecraft:pearlescent_froglight[axis=y]" : y < Y + 2 ? "minecraft:polished_tuff" : Palettes.WHITE_FACADE.pick(px, y, pz));
                    }
                }
        }
        for (int a = -half; a <= half; a++)
            for (int b = -2; b <= 2; b++)
                for (int y = top - 3; y <= top; y++) {
                    int px = spansZ ? x + b : x + a, pz = spansZ ? z + a : z + b;
                    o.set(px, y, pz, y == top - 3 ? "minecraft:magenta_concrete" : Math.abs(b) == 2 ? "minecraft:black_concrete" : "minecraft:smooth_quartz");
                }
        float yaw = spansZ ? 90 : 180;
        double tx = x + 0.5 + (spansZ ? 2.6 : 0), tz = z + 0.5 + (spansZ ? 0 : 2.6);
        s.prop(Prop.text(tx, top - 2.6, tz, "<bold><gradient:#ff4fd8:#a05cff>NIBIRU</gradient></bold>\n<white>FESTIVAL CITY</white>", 5f, spansZ ? -90 : 0, "FIXED"));
        s.prop(Prop.text(x + 0.5 - (spansZ ? 2.6 : 0), top - 2.6, z + 0.5 - (spansZ ? 0 : 2.6),
                "<bold><gradient:#ff4fd8:#a05cff>NIBIRU</gradient></bold>\n<white>FESTIVAL CITY</white>", 5f, yaw, "FIXED"));
    }

    /** 13 m voxel astronaut holding a pink planet overhead (the render's mascot). */
    private static void astronaut(Site s, int cx, int cz) {
        Out o = s.out;
        Mix suit = Mix.of("white_concrete", 70, "calcite", 20, "light_gray_concrete", 10).clump(0.4, 2);
        Draw.box(o, cx - 4, GROUND, cz - 4, cx + 4, GROUND, cz + 4, Palettes.STAGE_DECK);
        Draw.box(o, cx - 3, Y, cz - 3, cx + 3, Y, cz + 3, "minecraft:polished_blackstone");
        int b = Y + 1;
        // Boots, legs.
        Draw.box(o, cx - 2, b, cz - 1, cx - 1, b, cz + 1, "minecraft:gray_concrete");
        Draw.box(o, cx + 1, b, cz - 1, cx + 2, b, cz + 1, "minecraft:gray_concrete");
        Draw.box(o, cx - 2, b + 1, cz - 1, cx - 1, b + 4, cz, suit);
        Draw.box(o, cx + 1, b + 1, cz - 1, cx + 2, b + 4, cz, suit);
        // Torso with chest panel and backpack.
        Draw.box(o, cx - 2, b + 5, cz - 1, cx + 2, b + 8, cz + 1, suit);
        o.set(cx, b + 7, cz + 2, "minecraft:magenta_concrete");
        o.set(cx - 1, b + 6, cz + 2, "minecraft:cyan_concrete");
        o.set(cx + 1, b + 6, cz + 2, "minecraft:light_blue_concrete");
        Draw.box(o, cx - 2, b + 5, cz - 2, cx + 2, b + 8, cz - 2, "minecraft:light_gray_concrete");
        // Arms: left down, right raised holding the planet.
        Draw.box(o, cx - 3, b + 4, cz, cx - 3, b + 8, cz, suit);
        Draw.box(o, cx + 3, b + 8, cz, cx + 3, b + 12, cz, suit);
        // Helmet with gold-rimmed dark visor (facing south).
        Draw.sphere(o, cx, b + 10.5, cz, 2.6, 2.6, suit);
        Draw.box(o, cx - 1, b + 10, cz + 2, cx + 1, b + 11, cz + 3, "minecraft:black_stained_glass");
        o.set(cx - 2, b + 10, cz + 2, "minecraft:gold_block");
        o.set(cx + 2, b + 10, cz + 2, "minecraft:gold_block");
        Kit.planet(o, cx + 4, b + 15.5, cz, 3.2, 999, "magenta_concrete", "pink_concrete", "pink_glazed_terracotta", "magenta_concrete");
        s.prop(Prop.text(cx + 0.5, b + 21, cz + 0.5, "<bold><gradient:#ff4fd8:#a05cff>DARE TO DREAM</gradient></bold>", 3f, 0, "VERTICAL"));
    }

    private static final String[] GLYPHS = {
            // N, I, B, I, R, U — 5×7 bitmaps, top row first
            "10001,11001,10101,10101,10011,10001,10001",
            "11111,00100,00100,00100,00100,00100,11111",
            "11110,10001,10001,11110,10001,10001,11110",
            "11111,00100,00100,00100,00100,00100,11111",
            "11110,10001,10001,11110,10100,10010,10001",
            "10001,10001,10001,10001,10001,10001,01110",
    };

    /** Giant "NIBIRU" letters on the north meadow, 2 m pixels (10 × 14 per letter), pink→purple gradient, lit base. */
    private static void letters(Site s, int x0, int z) {
        Out o = s.out;
        int px = 2, x = x0;
        String[] grad = {"magenta_concrete", "magenta_concrete", "pink_concrete", "purple_concrete", "purple_concrete"};
        for (String g : GLYPHS) {
            String[] rows = g.split(",");
            for (int r = 0; r < 7; r++)
                for (int c = 0; c < 5; c++) {
                    if (rows[r].charAt(c) != '1') continue;
                    for (int a = 0; a < px; a++)
                        for (int bb = 0; bb < px; bb++) {
                            int y = Y + (6 - r) * px + bb;
                            String blk = grad[Math.min(grad.length - 1, (y - Y) * grad.length / 14)];
                            o.set(x + c * px + a, y, z, "minecraft:" + blk);
                            o.set(x + c * px + a, y, z - 1, "minecraft:white_concrete");
                        }
                }
            x += 5 * px + 3;
        }
        for (int xx = x0 - 2; xx < x; xx++) { o.set(xx, GROUND, z + 1, "minecraft:polished_blackstone"); if (xx % 3 == 0) o.set(xx, GROUND, z + 2, "minecraft:pearlescent_froglight[axis=y]"); }
    }

    // ------------------------------------------------------------------ domes, amphitheatre

    /** Space Theatre (I) + Piațeta (V): silver ribbed dome on a radial plaza. */
    private static void spaceTheatre(Site s, int cx, int cz) {
        Out o = s.out;
        for (int dx = -22; dx <= 22; dx++)
            for (int dz = -22; dz <= 22; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 22) continue;
                double a = Math.atan2(dz, dx);
                boolean ray = Math.abs(Math.sin(a * 8)) < 0.08 + 1.0 / (d + 1);
                o.set(cx + dx, GROUND, cz + dz, ray ? Palettes.INLAY.pick(cx + dx, GROUND, cz + dz) : Palettes.PLAZA.pick(cx + dx, GROUND, cz + dz));
            }
        Kit.dome(o, cx, cz, 13, Mix.of("iron_block", 35, "light_gray_concrete", 30, "white_concrete", 20, "polished_diorite", 15).clump(0.5, 3), true);
        Draw.disc(o, cx, Y + 13, cz, 2, Draw.m("minecraft:light_blue_stained_glass"));
        s.prop(Prop.text(cx + 0.5, Y + 17, cz + 0.5, "<bold><gradient:#43e0ff:#a05cff>SPACE THEATRE</gradient></bold>", 3f, 0, "VERTICAL"));
    }

    /** The Fool (D): half-ring of seating tiers around a round stage, opening south. */
    private static void amphitheatre(Site s, int cx, int cz) {
        Out o = s.out;
        Draw.disc(o, cx, GROUND, cz, 6, Palettes.STAGE_DECK);
        Draw.disc(o, cx, Y, cz, 5, Draw.m("minecraft:polished_blackstone"));
        for (int dx = -19; dx <= 19; dx++)
            for (int dz = -19; dz <= 2; dz++) {
                double d = Math.hypot(dx, dz);
                if (d < 8 || d > 19) continue;
                int tier = (int) ((d - 8) / 2);
                int x = cx + dx, z = cz + dz;
                for (int y = Y; y < Y + tier; y++) o.set(x, y, z, tier % 2 == 0 ? Palettes.PINK.pick(x, y, z) : "minecraft:smooth_quartz");
                o.set(x, Y + tier, z, "minecraft:smooth_quartz_stairs[facing=" + Kit.facingOf(dx, dz) + "]");
            }
        s.prop(Prop.text(cx + 0.5, Y + 4, cz + 0.5, "<bold><yellow>THE FOOL</yellow></bold>\n<white>comedy</white>", 2.5f, 0, "VERTICAL"));
    }

    // ------------------------------------------------------------------ Central Stage (B)

    /** Diagonal festival stage near the sea: dark deck, pink truss arch, LED wall, line arrays, rotated to the map. */
    private static void centralStage(Site s, int cx, int cz, double angle) {
        VoxelBuffer l = new VoxelBuffer();
        int hw = 30, depth = 16;
        // Local axes: x along the stage front, z = backstage (+) / audience (−).
        Draw.box(l, -hw, GROUND, 0, hw, GROUND, depth, Palettes.STAGE_DECK);
        Draw.box(l, -hw + 4, Y, 0, hw - 4, Y + 1, depth - 2, Palettes.STAGE_DECK);
        Draw.box(l, -hw + 4, Y, -1, hw - 4, Y + 1, -1, Palettes.STAGE_FASCIA);
        // Truss arch: two leaning towers joined by a curved roof truss.
        for (double t = 0; t <= 1.0001; t += 0.005) {
            double ax = -hw + t * 2 * hw;
            int y = Y + 2 + (int) Math.round(Math.sin(t * Math.PI) * 24);
            for (int dz = 1; dz <= depth - 3; dz += depth - 4) {
                int x = (int) Math.round(ax);
                l.set(x, y, dz, "minecraft:magenta_concrete");
                l.set(x, y + 1, dz, "minecraft:iron_bars");
            }
            if (Math.round(t * 200) % 8 == 0) Draw.line(l, (int) Math.round(ax), y, 1, (int) Math.round(ax), y, depth - 3, Draw.m("minecraft:iron_bars"));
        }
        // LED wall.
        for (int x = -16; x <= 16; x++)
            for (int y = Y + 3; y <= Y + 14; y++) {
                l.set(x, y, depth - 2, (x + y) % 7 == 0 ? "minecraft:magenta_stained_glass" : "minecraft:black_concrete");
                l.set(x, y, depth - 1, "minecraft:sea_lantern");
            }
        for (int x : new int[]{-21, 21})
            for (int y = Y + 6; y <= Y + 16; y++) l.set(x, y, 2, y % 2 == 0 ? "minecraft:polished_deepslate" : "minecraft:waxed_oxidized_copper_grate");
        Draw.stamp(s.out, l, cx, cz, angle);
        s.prop(Prop.text(cx + 0.5, Y + 30, cz + 0.5, "<bold><gradient:#ff4fd8:#43e0ff>CENTRAL STAGE</gradient></bold>", 4f, 0, "VERTICAL"));
    }

    // ------------------------------------------------------------------ wreck

    /** Rusty shipwreck off the beach (Costinești's landmark), broken amidships and listing, partly submerged. */
    private static void wreck(Site s, int cx, int cz, double angle) {
        VoxelBuffer l = new VoxelBuffer();
        Mix rust = Mix.of("brown_terracotta", 30, "red_terracotta", 15, "exposed_copper", 15, "weathered_copper", 15,
                "oxidized_copper", 10, "packed_mud", 15).clump(0.6, 3);
        int len = 56, beam = 6, bottom = GROUND - 6, deck = GROUND + 3;
        for (int x = -len / 2; x <= len / 2; x++) {
            if (Math.abs(x - 4) <= 1) continue; // broken in two
            double t = Math.abs(x) / (len / 2.0);
            double w = beam * Math.sqrt(Math.max(0, 1 - Math.pow(t, 4))) * (x > 0 ? 1 - 0.35 * t : 1);
            for (int z = -beam; z <= beam; z++) {
                if (Math.abs(z) > w) continue;
                int list = (int) Math.round(z * 0.35); // listing to one side
                int keel = bottom + (int) Math.round(Math.abs(z) / Math.max(1, w) * 3);
                for (int y = keel; y <= deck + list; y++) {
                    boolean shell = Math.abs(z) >= w - 1 || y == keel || y == deck + list;
                    if (shell && Noise.hash(55, x, y, z) > 0.12) l.set(x, y, z, rust.pick(x, y, z));
                    else if (!shell) l.set(x, y, z, y <= GROUND - 1 ? "minecraft:water" : "minecraft:air");
                }
            }
        }
        // Superstructure stump + funnel.
        Draw.box(l, -12, deck + 1, -3, -4, deck + 4, 3, rust);
        Draw.box(l, -9, deck + 5, -1, -7, deck + 9, 1, Draw.m("minecraft:black_terracotta"));
        Draw.stamp(s.out, l, cx, cz, angle);
    }
}
