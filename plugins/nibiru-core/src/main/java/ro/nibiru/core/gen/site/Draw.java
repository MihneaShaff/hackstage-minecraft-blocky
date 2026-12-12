package ro.nibiru.core.gen.site;

import ro.nibiru.core.gen.tex.Mix;

/**
 * Shape helpers on an {@link Out} in absolute world coordinates (x east, y up, z south).
 * Every helper takes a {@link Mix}, so textured palettes work everywhere ({@code Mix.solid(id)} for one block).
 */
public final class Draw {

    public static final int GROUND = 79; // top block of the site's ground; players stand at y = 80

    private Draw() {
    }

    public static Mix m(String id) {
        return Mix.solid(id);
    }

    /** Inclusive box, corners in any order. */
    public static void box(Out o, int x1, int y1, int z1, int x2, int y2, int z2, Mix mix) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    o.set(x, y, z, mix);
    }

    public static void box(Out o, int x1, int y1, int z1, int x2, int y2, int z2, String id) {
        box(o, x1, y1, z1, x2, y2, z2, m(id));
    }

    /** Four walls (no floor/roof) of a box. */
    public static void walls(Out o, int x1, int y1, int z1, int x2, int y2, int z2, Mix mix) {
        int ax = Math.min(x1, x2), bx = Math.max(x1, x2), az = Math.min(z1, z2), bz = Math.max(z1, z2);
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
            for (int x = ax; x <= bx; x++) { o.set(x, y, az, mix); o.set(x, y, bz, mix); }
            for (int z = az; z <= bz; z++) { o.set(ax, y, z, mix); o.set(bx, y, z, mix); }
        }
    }

    /** 3D line (inclusive). */
    public static void line(Out o, int x1, int y1, int z1, int x2, int y2, int z2, Mix mix) {
        int steps = Math.max(Math.abs(x2 - x1), Math.max(Math.abs(y2 - y1), Math.abs(z2 - z1)));
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0 : (double) i / steps;
            o.set((int) Math.round(x1 + (x2 - x1) * t), (int) Math.round(y1 + (y2 - y1) * t), (int) Math.round(z1 + (z2 - z1) * t), mix);
        }
    }

    /** Filled horizontal disc. */
    public static void disc(Out o, double cx, int y, double cz, double r, Mix mix) {
        int R = (int) Math.ceil(r);
        for (int dx = -R; dx <= R; dx++)
            for (int dz = -R; dz <= R; dz++)
                if (dx * dx + dz * dz <= r * r + 0.25) o.set((int) Math.round(cx) + dx, y, (int) Math.round(cz) + dz, mix);
    }

    /** Horizontal ring between rInner and rOuter. */
    public static void ring(Out o, double cx, int y, double cz, double rInner, double rOuter, Mix mix) {
        int R = (int) Math.ceil(rOuter);
        for (int dx = -R; dx <= R; dx++)
            for (int dz = -R; dz <= R; dz++) {
                double d2 = dx * dx + dz * dz;
                if (d2 <= rOuter * rOuter + 0.25 && d2 >= rInner * rInner - 0.25) o.set((int) Math.round(cx) + dx, y, (int) Math.round(cz) + dz, mix);
            }
    }

    /** Vertical cylinder (filled or hollow shell of given thickness; thickness <= 0 means filled). */
    public static void cylinder(Out o, double cx, int y1, double cz, double r, int y2, double thickness, Mix mix) {
        for (int y = y1; y <= y2; y++) {
            if (thickness <= 0) disc(o, cx, y, cz, r, mix);
            else ring(o, cx, y, cz, Math.max(0, r - thickness), r, mix);
        }
    }

    /** Sphere (filled, or shell when thickness > 0). */
    public static void sphere(Out o, double cx, double cy, double cz, double r, double thickness, Mix mix) {
        int R = (int) Math.ceil(r);
        for (int dx = -R; dx <= R; dx++)
            for (int dy = -R; dy <= R; dy++)
                for (int dz = -R; dz <= R; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d <= r + 0.3 && (thickness <= 0 || d >= r - thickness)) {
                        o.set((int) Math.round(cx) + dx, (int) Math.round(cy) + dy, (int) Math.round(cz) + dz, mix);
                    }
                }
    }

    /** Thick horizontal band (paths, kerbs) between two points on one layer. */
    public static void band(Out o, int x1, int z1, int x2, int z2, int y, double width, Mix mix) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
        double r = width / 2.0;
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0 : (double) i / steps;
            disc(o, x1 + (x2 - x1) * t, y, z1 + (z2 - z1) * t, r, mix);
        }
    }

    /**
     * Gable roof over [x1..x2]×[z1..z2] starting at y, ridge along X (alongX) or Z, built from stairs + slabs of
     * {@code material} (e.g. "spruce" → spruce_stairs / spruce_slab; "deepslate_tile" → deepslate_tile_stairs...).
     */
    public static void gable(Out o, int x1, int z1, int x2, int z2, int y, boolean ridgeAlongX, String material) {
        int ax = Math.min(x1, x2), bx = Math.max(x1, x2), az = Math.min(z1, z2), bz = Math.max(z1, z2);
        String stairs = "minecraft:" + material + "_stairs", slab = "minecraft:" + material + "_slab";
        if (ridgeAlongX) {
            int half = (bz - az) / 2;
            for (int i = 0; i <= half; i++) {
                int zn = az + i, zs = bz - i, yy = y + i;
                for (int x = ax; x <= bx; x++) {
                    if (zn == zs) { o.set(x, yy, zn, slab + "[type=bottom]"); continue; }
                    o.set(x, yy, zn, stairs + "[facing=south]");
                    o.set(x, yy, zs, stairs + "[facing=north]");
                }
            }
        } else {
            int half = (bx - ax) / 2;
            for (int i = 0; i <= half; i++) {
                int xw = ax + i, xe = bx - i, yy = y + i;
                for (int z = az; z <= bz; z++) {
                    if (xw == xe) { o.set(xw, yy, z, slab + "[type=bottom]"); continue; }
                    o.set(xw, yy, z, stairs + "[facing=east]");
                    o.set(xe, yy, z, stairs + "[facing=west]");
                }
            }
        }
    }

    /** Striped awning sloping away from a wall: one row of stairs over a run along X or Z, two alternating wools/concretes. */
    public static void awning(Out o, int x1, int z1, int x2, int z2, int y, String facing, String colorA, String colorB) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0 : (double) i / steps;
            int x = (int) Math.round(x1 + (x2 - x1) * t), z = (int) Math.round(z1 + (z2 - z1) * t);
            String c = (i / 2) % 2 == 0 ? colorA : colorB;
            o.set(x, y, z, "minecraft:" + c + "_carpet");
        }
    }

    /** Column-by-column vertical gradient: index 0 at y1 → last at y2, dithered at band edges. */
    public static void gradientColumn(Out o, int x, int y1, int y2, int z, String... bottomToTop) {
        int n = bottomToTop.length, span = Math.max(1, y2 - y1);
        for (int y = y1; y <= y2; y++) {
            double t = (y - y1) / (double) span * (n - 1);
            int i = (int) Math.floor(t);
            double f = t - i;
            if (i < n - 1 && ro.nibiru.core.gen.tex.Noise.hash(77, x, y, z) < f) i++;
            o.set(x, y, z, "minecraft:" + bottomToTop[Math.min(n - 1, i)].replace("minecraft:", ""));
        }
    }

    /**
     * Copies a locally-built model into the world rotated by {@code angleDeg} (clockwise seen from above,
     * 0 = local +x is world east) around world (cx, cz). Uses inverse sampling, so arbitrary angles leave no holes.
     * Directional states (stairs/logs) are only correct near multiples of 90°; build rotated models from full blocks.
     */
    public static void stamp(Out o, VoxelBuffer local, double cx, double cz, double angleDeg) {
        if (local.count() == 0) return;
        double a = Math.toRadians(angleDeg), cos = Math.cos(a), sin = Math.sin(a);
        double r = 0;
        for (int[] c : new int[][]{{local.minX(), local.minZ()}, {local.maxX(), local.minZ()}, {local.minX(), local.maxZ()}, {local.maxX(), local.maxZ()}})
            r = Math.max(r, Math.hypot(c[0], c[1]));
        int R = (int) Math.ceil(r) + 1;
        for (int wx = (int) Math.floor(cx) - R; wx <= (int) Math.ceil(cx) + R; wx++)
            for (int wz = (int) Math.floor(cz) - R; wz <= (int) Math.ceil(cz) + R; wz++) {
                double dx = wx + 0.5 - cx, dz = wz + 0.5 - cz;
                int lx = (int) Math.floor(dx * cos + dz * sin), lz = (int) Math.floor(-dx * sin + dz * cos);
                if (lx < local.minX() || lx > local.maxX() || lz < local.minZ() || lz > local.maxZ()) continue;
                for (int y = local.minY(); y <= local.maxY(); y++) {
                    String b = local.get(lx, y, lz);
                    if (b != null) o.set(wx, y, wz, b);
                }
            }
    }
}
