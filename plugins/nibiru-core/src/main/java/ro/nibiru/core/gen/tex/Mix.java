package ro.nibiru.core.gen.tex;

import java.util.ArrayList;
import java.util.List;

/**
 * Weighted block palette for texturing. Picks a block per position from a blend of clumpy value noise and per-block
 * hash, so materials form natural patches instead of TV static. Immutable; build with {@link #of(Object...)}.
 *
 * <pre>Mix.of("minecraft:smooth_stone", 40, "minecraft:polished_andesite", 25, ...)</pre>
 */
public final class Mix {

    private final String[] ids;
    private final double[] cumulative;
    private final double clump;   // 0 = pure per-block random, 1 = pure noise patches
    private final double scale;   // patch size in blocks
    private final long seed;

    private Mix(String[] ids, double[] cumulative, double clump, double scale, long seed) {
        this.ids = ids;
        this.cumulative = cumulative;
        this.clump = clump;
        this.scale = scale;
        this.seed = seed;
    }

    /** Alternating block id / weight pairs. Default: 40% clumping, 4-block patches. */
    public static Mix of(Object... idWeightPairs) {
        if (idWeightPairs.length == 0 || idWeightPairs.length % 2 != 0) throw new IllegalArgumentException("id/weight pairs");
        List<String> ids = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        double total = 0;
        for (int i = 0; i < idWeightPairs.length; i += 2) {
            String id = (String) idWeightPairs[i];
            double w = ((Number) idWeightPairs[i + 1]).doubleValue();
            ids.add(id.contains(":") ? id : "minecraft:" + id);
            weights.add(w);
            total += w;
        }
        double[] cum = new double[ids.size()];
        double acc = 0;
        for (int i = 0; i < cum.length; i++) {
            acc += weights.get(i) / total;
            cum[i] = acc;
        }
        cum[cum.length - 1] = 1.0;
        return new Mix(ids.toArray(String[]::new), cum, 0.4, 4, ids.hashCode());
    }

    public static Mix solid(String id) {
        return of(id, 1);
    }

    /** Patch behaviour: clump 0..1, feature size in blocks. */
    public Mix clump(double clump, double scale) {
        return new Mix(ids, cumulative, clump, scale, seed);
    }

    public Mix seed(long seed) {
        return new Mix(ids, cumulative, clump, scale, seed);
    }

    public String pick(int x, int y, int z) {
        // Per block, either take the (equalised, hence uniform) patch noise or a pure random draw. Choosing instead
        // of averaging keeps the result uniform, so the configured weights stay exact.
        double t = Noise.hash(seed ^ 0x2545F4914F6CDD1DL, x, y, z) < clump
                ? Equalizer.cdf(Noise.value(seed, x + y * 0.37, z - y * 0.61, scale))
                : Noise.hash(seed ^ 0x5DEECE66DL, x, y, z);
        for (int i = 0; i < cumulative.length; i++) if (t < cumulative[i]) return ids[i];
        return ids[ids.length - 1];
    }

    /** Empirical CDF of {@link Noise#value}, so its output can be mapped to a uniform distribution. */
    private static final class Equalizer {
        private static final double[] SORTED = new double[8192];

        static {
            for (int i = 0; i < SORTED.length; i++) SORTED[i] = Noise.value(12345, i * 7.31, i * 3.17 + (i % 97) * 11.3, 3.7);
            java.util.Arrays.sort(SORTED);
        }

        static double cdf(double v) {
            int idx = java.util.Arrays.binarySearch(SORTED, v);
            if (idx < 0) idx = -idx - 1;
            return Math.min(0.999999, idx / (double) SORTED.length);
        }
    }

    public String first() {
        return ids[0];
    }
}
