package ro.nibiru.events.cinematic;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Where crowd dancers stand and when the beat falls. Positions are {@code [right, forward]} offsets in the anchor's
 * frame. A seed makes them repeatable: every take of a recording shows the same crowd. Plain numbers, no Bukkit.
 */
public final class CrowdLayout {

    private CrowdLayout() {
    }

    /**
     * A grid {@code rows} deep, centred on the anchor, rows going away along {@code -forward} (behind the first row),
     * with a little jitter so it doesn't look like a parade.
     */
    public static List<double[]> grid(int count, int rows, double spacing, double jitter, long seed) {
        List<double[]> out = new ArrayList<>();
        int r = Math.max(1, Math.min(rows, count));
        int perRow = (int) Math.ceil(count / (double) r);
        SplittableRandom random = new SplittableRandom(seed);
        for (int i = 0; i < count; i++) {
            int row = i / perRow;
            int col = i % perRow;
            int inRow = Math.min(perRow, count - row * perRow);
            double stagger = row % 2 == 1 ? spacing / 2 : 0;
            double right = (col - (inRow - 1) / 2.0) * spacing + stagger;
            double forward = -row * spacing;
            right += (random.nextDouble() * 2 - 1) * jitter;
            forward += (random.nextDouble() * 2 - 1) * jitter;
            out.add(new double[]{right, forward});
        }
        return out;
    }

    /** Random spots in a disc of {@code radius}, at least {@code minGap} apart when there is room. */
    public static List<double[]> scatter(int count, double radius, double minGap, long seed) {
        List<double[]> out = new ArrayList<>();
        SplittableRandom random = new SplittableRandom(seed);
        double gap2 = minGap * minGap;
        for (int i = 0; i < count; i++) {
            double[] best = null;
            for (int attempt = 0; attempt < 30; attempt++) {
                double a = random.nextDouble() * Math.PI * 2;
                double d = Math.sqrt(random.nextDouble()) * radius;
                double[] p = {Math.cos(a) * d, Math.sin(a) * d};
                best = p;
                boolean free = true;
                for (double[] q : out) {
                    double dx = p[0] - q[0];
                    double dz = p[1] - q[1];
                    if (dx * dx + dz * dz < gap2) {
                        free = false;
                        break;
                    }
                }
                if (free) {
                    break;
                }
            }
            out.add(best);
        }
        return out;
    }

    /** Beats elapsed since {@code originMillis} at {@code nowMillis} (may be negative before the origin). */
    public static double beat(long originMillis, long nowMillis, double bpm) {
        return (nowMillis - originMillis) / (60_000.0 / bpm);
    }

    /** Whole beats crossed between two beat positions: {@code (from, to]}. */
    public static int crossed(double from, double to) {
        return Math.max(0, (int) (Math.floor(to) - Math.floor(from)));
    }
}
