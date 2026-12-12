package ro.nibiru.core.gen.site;

import ro.nibiru.core.gen.tex.Mix;
import ro.nibiru.core.gen.tex.Noise;

/** Custom trees (not vanilla saplings): irregular multi-blob canopies, branches, and curved palms. */
public final class Trees {

    private Trees() {
    }

    public enum Kind { OAK, BIRCH, AZALEA, PINE, BUSH }

    /** Round broadleaf tree standing on the ground at (x, GROUND, z). Height ≈ 6–12. */
    public static void broadleaf(Out o, int x, int z, int height, Kind kind, long seed) {
        String log, leaves;
        switch (kind) {
            case BIRCH -> { log = "birch_log"; leaves = "birch_leaves"; }
            case AZALEA -> { log = "oak_log"; leaves = "azalea_leaves"; }
            case PINE -> { pine(o, x, z, height, seed); return; }
            case BUSH -> { bush(o, x, z, 2 + (int) (Noise.hash(seed, x, z) * 2), seed); return; }
            default -> { log = "oak_log"; leaves = "oak_leaves"; }
        }
        int base = Draw.GROUND + 1;
        Mix leafMix = Mix.of(leaves + "[persistent=true]", 80,
                (kind == Kind.AZALEA ? "flowering_azalea_leaves" : "oak_leaves") + "[persistent=true]", 20).clump(0.5, 2).seed(seed);
        int top = base + height;
        for (int y = base; y < top - 1; y++) o.set(x, y, z, "minecraft:" + log + "[axis=y]");
        // 2–3 short diagonal branches below the canopy.
        int branches = 2 + (int) (Noise.hash(seed, 1, 2) * 2);
        for (int b = 0; b < branches; b++) {
            double a = Noise.hash(seed, b, 7) * Math.PI * 2;
            int by = base + height / 2 + b;
            int bx = x + (int) Math.round(Math.cos(a) * 2), bz = z + (int) Math.round(Math.sin(a) * 2);
            Draw.line(o, x, by, z, bx, by + 1, bz, Mix.solid("minecraft:" + log + "[axis=y]"));
            blob(o, bx, by + 2, bz, 1.8 + Noise.hash(seed, b, 9), 1.5, leafMix, seed + b);
        }
        double r = Math.max(2.5, height * 0.38);
        blob(o, x, top - 1, z, r, r * 0.75, leafMix, seed);
        blob(o, x + (int) Math.round(r * 0.5), top - 2, z - 1, r * 0.7, r * 0.6, leafMix, seed + 11);
        blob(o, x - 1, top - 2, z + (int) Math.round(r * 0.5), r * 0.7, r * 0.6, leafMix, seed + 13);
    }

    /** Ellipsoid leaf blob with noisy edge (holes and bumps). */
    public static void blob(Out o, int cx, int cy, int cz, double rh, double rv, Mix leaves, long seed) {
        int R = (int) Math.ceil(rh + 1), V = (int) Math.ceil(rv + 1);
        for (int dx = -R; dx <= R; dx++)
            for (int dy = -V; dy <= V; dy++)
                for (int dz = -R; dz <= R; dz++) {
                    double d = (dx * dx + dz * dz) / (rh * rh) + (dy * dy) / (rv * rv);
                    double edge = 0.75 + 0.45 * Noise.hash(seed, cx + dx, cy + dy, cz + dz);
                    if (d <= edge && cy + dy > Draw.GROUND && o.get(cx+dx,cy+dy,cz+dz) == null) o.set(cx + dx, cy + dy, cz + dz, leaves);
                }
    }

    public static void bush(Out o, int x, int z, int r, long seed) {
        Mix m = Mix.of("oak_leaves[persistent=true]", 50, "azalea_leaves[persistent=true]", 35,
                "flowering_azalea_leaves[persistent=true]", 15).clump(0.4, 2).seed(seed);
        blob(o, x, Draw.GROUND + 1, z, r, Math.max(1.2, r * 0.7), m, seed);
    }

    public static void pine(Out o, int x, int z, int height, long seed) {
        int base = Draw.GROUND + 1;
        for (int y = base; y < base + height; y++) o.set(x, y, z, "minecraft:spruce_log[axis=y]");
        Mix m = Mix.solid("minecraft:spruce_leaves[persistent=true]");
        for (int i = 2; i < height; i++) {
            double r = (height - i) * 0.35 + (i % 2 == 0 ? 0.6 : 0);
            Draw.disc(o, x, base + i, z, r, m);
            o.set(x,base+i,z,"minecraft:spruce_log");
        }
        o.set(x, base + height, z, "minecraft:spruce_leaves[persistent=true]");
    }

    /**
     * Curved coconut palm: leaning trunk (stripped jungle wood with fence top), 7 drooping fronds, coconuts.
     * dirDeg = lean direction in degrees (0 = east, 90 = south).
     */
    public static void palm(Out o, int x, int z, int height, double dirDeg, long seed) {
        double a = Math.toRadians(dirDeg);
        double lean = 2.0 + Noise.hash(seed, 3, 3) * 2.0;
        int base = Draw.GROUND + 1;
        double tx = x, tz = z;
        for (int i = 0; i < height; i++) {
            double t = (double) i / height;
            int lastX = (int)Math.round(tx), lastZ = (int)Math.round(tz);
            tx = x + Math.cos(a) * lean * t * t;
            tz = z + Math.sin(a) * lean * t * t;
            String trunk = i < height - 2 ? "minecraft:stripped_jungle_wood" : "minecraft:jungle_wood";
            int nextX = (int)Math.round(tx), nextZ = (int)Math.round(tz);
            o.set(lastX,base+i,lastZ,trunk);
            o.set(nextX,base+i,lastZ,trunk);
            o.set(nextX,base+i,nextZ,trunk);
        }
        int cx = (int) Math.round(tx), cy = base + height, cz = (int) Math.round(tz);
        o.set(cx, cy, cz, "minecraft:jungle_leaves[persistent=true]");
        Mix frond = Mix.of("jungle_leaves[persistent=true]", 70, "oak_leaves[persistent=true]", 30).clump(0.2, 2).seed(seed);
        int fronds = 7;
        for (int f = 0; f < fronds; f++) {
            double fa = f * Math.PI * 2 / fronds + Noise.hash(seed, f, 1) * 0.5;
            int len = 5 + (int) (Noise.hash(seed, f, 2) * 3);
            for (int s = 1; s <= len; s++) {
                double drop = 0.12 * s * s - 0.4 * s; // rises a little, then droops
                int fx = cx + (int) Math.round(Math.cos(fa) * s), fz = cz + (int) Math.round(Math.sin(fa) * s);
                int fy = cy - (int) Math.round(drop);
                o.set(fx, fy, fz, frond);
                if (s > 1 && s < len - 1) { // leaflets either side
                    int px = (int) Math.round(-Math.sin(fa)), pz = (int) Math.round(Math.cos(fa));
                    o.set(fx + px, fy - 1, fz + pz, frond);
                    o.set(fx - px, fy - 1, fz - pz, frond);
                }
            }
        }
        // Coconuts under the crown.
        for (String face : new String[]{"north", "south", "east", "west"}) {
            if (Noise.hash(seed, face.length(), 5) < 0.5) continue;
            int ox = face.equals("east") ? 1 : face.equals("west") ? -1 : 0, oz = face.equals("south") ? 1 : face.equals("north") ? -1 : 0;
            o.set(cx + ox, cy - 1, cz + oz, "minecraft:cocoa[age=2,facing=" + opposite(face) + "]");
        }
    }

    private static String opposite(String f) {
        return switch (f) { case "north" -> "south"; case "south" -> "north"; case "east" -> "west"; default -> "east"; };
    }
}
