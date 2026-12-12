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

    private static final String[] AWNINGS = {"magenta", "pink", "purple", "pink", "orange", "yellow"};
    private static final String[] GOODS = {"melon", "pumpkin", "barrel", "cake"};

    /** Front is w=0. Staff enter through the open side, clear of the hot line. */
    public static void stall(Site s, int ox, int oz, String facing, int n, String name) {
        s.object("stall " + n);
        Out o = s.out;
        String color = AWNINGS[(n-1) % AWNINGS.length];
        int[] f = dir(facing);
        for (int u = -2; u <= 2; u++) {
            boolean end = Math.abs(u) == 2;
            for (int w = 0; w <= 3; w++) {
                int[] pos = at(ox, oz, facing, u, w);
                int x = pos[0], z = pos[1];
                o.set(x, GROUND, z, "minecraft:birch_planks");
                if (end && (w == 0 || w == 3))
                    Draw.box(o,x,Y,z,x,Y+3,z,"minecraft:stripped_spruce_log");
                else if (w == 3) {
                    o.set(x,Y,z,"minecraft:cherry_planks");
                    o.set(x,Y+1,z,"minecraft:light_blue_stained_glass_pane");
                    o.set(x,Y+2,z,"minecraft:birch_planks");
                } else if (w == 0) {
                    o.set(x,Y,z,"minecraft:barrel[facing=" + facing + "]");
                    o.set(x,Y+1,z,"minecraft:smooth_quartz_slab");
                    o.set(x+f[0],Y,z+f[1],"minecraft:spruce_trapdoor[open=true,facing=" + facing + "]");
                } else if (w == 2 && !end) {
                    o.set(x,Y,z,u == -1 ? "minecraft:smoker[lit=true,facing=" + facing + "]" : "minecraft:cherry_planks");
                    if (u == 1) o.set(x,Y+1,z,"minecraft:" + GOODS[n%4]);
                }
                o.set(x,Y+3,z,w == 0 ? "minecraft:" + color + "_concrete" : "minecraft:smooth_quartz");
                if (w == 1 && u == 0) o.set(x,Y+2,z,"minecraft:lantern[hanging=true]");
                if (n%3 == 1 && w == 2 && u == -1) {
                    o.set(x,Y+4,z,"minecraft:brick_wall");
                    o.set(x,Y+5,z,"minecraft:brick_slab");
                } else if (w == 0 || end || w == 3) o.set(x,Y+4,z,"minecraft:smooth_quartz_slab");
            }
            int[] edge = at(ox,oz,facing,u,-1);
            String stripe = u%2 == 0 ? color : "white";
            o.set(edge[0],Y+3,edge[1],"minecraft:" + stripe + "_wool");
            o.set(edge[0],Y+2,edge[1],"minecraft:" + (end ? "ochre_froglight" : stripe + "_wool"));
            o.set(edge[0]+f[0],Y+2,edge[1]+f[1],"minecraft:" + (u%2 == 0 ? "cherry" : "smooth_quartz") + "_slab[type=top]");
            o.set(edge[0],GROUND,edge[1], "minecraft:cut_sandstone");
        }
        int yaw = switch (facing) { case "north" -> 180; case "east" -> -90; case "west" -> 90; default -> 0; };
        s.prop(Prop.text(ox+.5+f[0]*1.55,Y+3.1,oz+.5+f[1]*1.55,
                "<bold><gold>" + n + " <white>" + name + "</white></gold></bold>",1.25f,yaw,"FIXED"));
    }

    /** Picnic table (3-long spruce slab top on fence legs) with stair benches either side, along X or Z. */
    public static void picnicTable(Out o, int x, int z, boolean alongX) {
        int dx = alongX ? 1 : 0, dz = alongX ? 0 : 1;
        String fa = alongX ? "south" : "east", fb = alongX ? "north" : "west";
        for (int i = -1; i <= 1; i++) {
            int tx = x + dx * i, tz = z + dz * i;
            o.set(tx, Y, tz, i == 0 ? "minecraft:stripped_spruce_wood" : "minecraft:spruce_slab[type=top]");
            o.set(tx - dz, Y, tz - dx, "minecraft:spruce_stairs[half=bottom,facing=" + fa + "]");
            o.set(tx + dz, Y, tz + dx, "minecraft:spruce_stairs[half=bottom,facing=" + fb + "]");
        }
    }

    /** Parasol: fence pole + 3×3 wool canopy with carpet fringe; optional block-display cone for a finer look. */
    public static void parasol(Site s, int x, int z, String color) {
        Out o = s.out;
        for (int y = Y + 1; y <= Y + 2; y++) o.set(x, y, z, "minecraft:spruce_fence");
        Draw.box(o, x - 1, Y + 3, z - 1, x + 1, Y + 3, z + 1, Draw.m("minecraft:" + color + "_wool"));
        o.set(x, Y + 4, z, "minecraft:" + color + "_carpet");
        o.set(x, Y + 3, z, "minecraft:ochre_froglight");
        for (int d : new int[]{-1,1}) {
            o.set(x+d,Y+3,z,"minecraft:white_wool");
            o.set(x,Y+3,z+d,"minecraft:white_wool");
        }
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
        // Through arcade on the centreline. Projected piers and headers frame
        // recessed shop windows, with seating along the two return walls.
        int mid = (ax + bx) >> 1;
        for (int side : new int[]{-1, 1}) {
            int z = side < 0 ? az : bz;
            for (int x = ax; x <= bx; x += 5) {
                if (Math.abs(x-mid) < 3) continue;
                Draw.box(o, x, Y, z+side, x, topY-1, z+side, "minecraft:quartz_pillar");
                for (int y = Y+2; y < topY; y += 4) o.set(x, y, z+side, "minecraft:ochre_froglight");
            }
            Draw.box(o,mid-1,Y,z,mid+1,Y+2,z,"minecraft:air");
            for (int x = mid-3; x <= mid+3; x++) {
                for (int i = 1; i <= 2; i++) o.set(x,Y+3,z+side*i,accent);
                if (Math.abs(x-mid) == 3) Draw.box(o,x,Y,z+side*2,x,Y+2,z+side*2,"minecraft:polished_tuff");
            }
            for (int x = ax+8; x < bx-4; x+=16) {
                if (Math.abs(x-mid)<5) continue;
                Draw.box(o,x-1,Y,z,x+1,Y+2,z+side,"minecraft:air");
            }
            int x = side < 0 ? ax+2 : bx-2;
            for (int z0 = az+3; z0 < bz-3; z0+=7) bench(o,x,z0,side < 0 ? "east" : "west",3);
        }
        for (int x = ax+3; x < bx; x+=7) for (int z = az+3; z < bz; z+=7)
            for (int y = Y+3; y < topY; y+=4) o.set(x,y,z,"minecraft:sea_lantern");
        if (floors > 1) for (int i = 0; i < 4; i++) {
            int z = az+6+i;
            Draw.box(o,ax+5,Y,z,ax+7,Y+i,z, "minecraft:polished_tuff");
            Draw.box(o,ax+5,Y+i+1,z,ax+7,Y+i+3,z,"minecraft:air");
            Draw.box(o,ax+5,Y+i,z,ax+7,Y+i,z,"minecraft:quartz_stairs[facing=south]");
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
        // Tie beams support the roof and the pendant lights below.
        for (int x = ax; x <= bx; x+=4) {
            Draw.box(o,x,Y+postH,az,x,Y+postH,bz,"minecraft:stripped_spruce_log[axis=z]");
            for (int z : new int[]{az+1,bz-1})
                o.set(x,Y+postH-1,z,"minecraft:spruce_stairs[half=top,facing=" + (z == az+1 ? "north" : "south") + "]");
        }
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
                boolean drip = fromEdge == 1;
                String timber = ridgeAlongX ? "minecraft:stripped_spruce_log[axis=z]" : "minecraft:stripped_spruce_log[axis=x]";
                boolean truss = ridgeAlongX ? (x-ax)%8 == 0 : (z-az)%6 == 0;
                o.set(x,y-2,z,truss ? timber : "minecraft:bamboo_mosaic");
                if (truss && fromEdge == half) Draw.box(o,x,Y+postH,z,x,y-2,z,"minecraft:stripped_spruce_log");
                o.set(x, y - 1, z, truss ? timber : drip ? "minecraft:stripped_spruce_wood" : Palettes.THATCH.pick(x, y, z));
                if (fromEdge >= half) o.set(x, y, z, "minecraft:stripped_bamboo_block[axis=" + (ridgeAlongX ? "x" : "z") + "]");
            }
    }

    /** Hemispherical dome shell (radius r) on a 1-block plinth ring; {@code skin} is the shell mix, glass bands optional. */
    public static void dome(Out o, int cx, int cz, int r, Mix skin, boolean ribs) {
        Draw.disc(o,cx,GROUND,cz,r,Palettes.STAGE_DECK);
        Draw.ring(o,cx,GROUND,cz,r-.5,r+1.5,Palettes.INLAY);
        Draw.ring(o,cx,GROUND,cz,r-4,r-3,Draw.m("minecraft:cyan_concrete"));
        for (int dx = -r-1; dx <= r+1; dx++) for (int dz = -r-1; dz <= r+1; dz++) {
            double a = Math.atan2(dz,dx), radius = Math.hypot(dx,dz);
            boolean rib = ribs && Math.abs(Math.sin(a*6))*radius < 3.8;
            int x = cx+dx, z = cz+dz;
            for (int h = 0; h <= r; h++) {
                double d = Math.hypot(radius,h);
                if (d > r+(rib ? 1.15 : .45) || d < r-.75) continue;
                if (dz > 0 && Math.abs(dx)<=2 && h <= 3) continue;
                String material = skin.pick(x,Y+h,z);
                if (h == 0) material = "minecraft:polished_deepslate";
                else if (rib) material = h%5 == 1 ? "minecraft:sea_lantern" : "minecraft:smooth_quartz";
                else if (h == 2 || h == 3 || h == r-3) material = "minecraft:cyan_stained_glass";
                else if (h == 4) material = "minecraft:dark_prismarine";
                o.set(x,Y+h,z,material);
            }
            if (radius < r-2 && radius > r-4 && Math.abs(dx)>2 && Math.abs(dz)>1)
                o.set(x,Y,z,"minecraft:warped_stairs[facing=" + facingOf(dx,dz) + "]");
        }
        // Recessed entrance, double collar and a skylight with a luminous curb.
        for (int sign : new int[]{-1,1}) {
            Draw.box(o,cx+3*sign,Y,cz+r-1,cx+3*sign,Y+4,cz+r+2,"minecraft:smooth_quartz");
            Draw.box(o,cx+3*sign,Y+1,cz+r+2,cx+3*sign,Y+3,cz+r+2,"minecraft:sea_lantern");
        }
        Draw.box(o,cx-3,Y+4,cz+r,cx+3,Y+4,cz+r+2,"minecraft:dark_prismarine");
        Draw.box(o,cx-2,Y+5,cz+r,cx+2,Y+5,cz+r+2,"minecraft:smooth_quartz_slab");
        Draw.disc(o,cx,Y+r,cz,3,Draw.m("minecraft:light_blue_stained_glass"));
        Draw.ring(o,cx,Y+r,cz,2.4,3.8,Draw.m("minecraft:sea_lantern"));
        Draw.ring(o,cx,Y+r+1,cz,2.4,3.8,Draw.m("minecraft:dark_prismarine_slab"));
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
