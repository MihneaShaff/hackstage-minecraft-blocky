package ro.nibiru.core.gen.tex;

/** Deterministic, seedable hash noise (no java.util.Random state, so results never depend on build order). */
public final class Noise {

    private Noise() {
    }

    /** Uniform hash in [0,1) for an integer lattice point. */
    public static double hash(long seed, int x, int y, int z) {
        long h = seed * 0x9E3779B97F4A7C15L;
        h ^= x * 0xC2B2AE3D27D4EB4FL;
        h = Long.rotateLeft(h, 31) * 0x165667B19E3779F9L;
        h ^= y * 0x27D4EB2F165667C5L;
        h = Long.rotateLeft(h, 27) * 0x94D049BB133111EBL;
        h ^= z * 0xD6E8FEB86659FD93L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    public static double hash(long seed, int x, int z) {
        return hash(seed, x, 0, z);
    }

    /** Smooth 2D value noise in [0,1); {@code scale} = feature size in blocks. */
    public static double value(long seed, double x, double z, double scale) {
        double fx = x / scale, fz = z / scale;
        int x0 = (int) Math.floor(fx), z0 = (int) Math.floor(fz);
        double tx = smooth(fx - x0), tz = smooth(fz - z0);
        double a = hash(seed, x0, z0), b = hash(seed, x0 + 1, z0);
        double c = hash(seed, x0, z0 + 1), d = hash(seed, x0 + 1, z0 + 1);
        return lerp(lerp(a, b, tx), lerp(c, d, tx), tz);
    }

    /** Two octaves of value noise, roughly [0,1). */
    public static double fbm(long seed, double x, double z, double scale) {
        return (value(seed, x, z, scale) * 0.65 + value(seed + 1, x, z, scale / 2.7) * 0.35);
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
