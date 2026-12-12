package ro.nibiru.events.cinematic;

/**
 * Catmull-Rom curves through timed keyframes, in Hermite form so keys can be spaced unevenly in time: the tangent at
 * a key is the slope between its neighbours ({@code (p[i+1] - p[i-1]) / (t[i+1] - t[i-1])}); at the two ends it is
 * the slope of the parabola through the last three keys.
 * With evenly spaced keys this is the classic uniform Catmull-Rom. The curve passes through every key.
 * Also the angle helpers the camera needs (yaw unwrapping). Plain numbers, no Bukkit.
 */
public final class Spline {

    private Spline() {
    }

    /** Value at {@code time} of the curve through {@code values} at the sorted {@code times}. Clamped at both ends. */
    public static double at(double[] times, double[] values, double time) {
        int n = times.length;
        if (n == 0) {
            throw new IllegalArgumentException("spline fara chei");
        }
        if (n == 1 || time <= times[0]) {
            return values[0];
        }
        if (time >= times[n - 1]) {
            return values[n - 1];
        }
        int i = segment(times, time);
        double h = times[i + 1] - times[i];
        if (h <= 0) {
            return values[i + 1];
        }
        double s = (time - times[i]) / h;
        double m0 = tangent(times, values, i);
        double m1 = tangent(times, values, i + 1);
        double s2 = s * s;
        double s3 = s2 * s;
        double h00 = 2 * s3 - 3 * s2 + 1;
        double h10 = s3 - 2 * s2 + s;
        double h01 = -2 * s3 + 3 * s2;
        double h11 = s3 - s2;
        return h00 * values[i] + h10 * h * m0 + h01 * values[i + 1] + h11 * h * m1;
    }

    /** Index {@code i} of the segment {@code [times[i], times[i+1]]} holding {@code time}. */
    static int segment(double[] times, double time) {
        int i = 0;
        while (i < times.length - 2 && times[i + 1] <= time) {
            i++;
        }
        return i;
    }

    private static double tangent(double[] t, double[] v, int i) {
        int n = t.length;
        if (n >= 3 && (i == 0 || i == n - 1)) {
            // Ends: slope of the parabola through the last three keys, so the curve keeps its bend to the end
            // (an orbit stays round) and evenly spaced straight moves stay at constant speed.
            boolean start = i == 0;
            double p0 = start ? v[0] : v[n - 1];
            double p1 = start ? v[1] : v[n - 2];
            double p2 = start ? v[2] : v[n - 3];
            double h1 = Math.abs(start ? t[1] - t[0] : t[n - 1] - t[n - 2]);
            double h2 = Math.abs(start ? t[2] - t[1] : t[n - 2] - t[n - 3]);
            if (h1 > 0 && h2 > 0) {
                double slope = -(2 * h1 + h2) / (h1 * (h1 + h2)) * p0 + (h1 + h2) / (h1 * h2) * p1
                        - h1 / (h2 * (h1 + h2)) * p2;
                return start ? slope : -slope;
            }
        }
        int a = Math.max(0, i - 1);
        int b = Math.min(n - 1, i + 1);
        double dt = t[b] - t[a];
        return dt <= 0 ? 0 : (v[b] - v[a]) / dt;
    }

    /** Classic uniform Catmull-Rom between {@code p1} and {@code p2} ({@code t} in [0, 1]). */
    public static double uniform(double p0, double p1, double p2, double p3, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        return 0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }

    // ------------------------------------------------------------------ angles

    /** {@code degrees} folded into [-180, 180). */
    public static double wrap(double degrees) {
        double d = (degrees + 180) % 360;
        if (d < 0) {
            d += 360;
        }
        return d - 180;
    }

    /** The shortest turn from {@code from} to {@code to}, in (-180, 180]. */
    public static double delta(double from, double to) {
        double d = wrap(to - from);
        return d == -180 ? 180 : d;
    }

    /**
     * Yaw keys made continuous: each key moves by the shortest turn from the one before, so a curve through
     * {@code [170, -170]} turns 20 degrees, not 340.
     */
    public static double[] unwrap(double[] yaws) {
        double[] out = new double[yaws.length];
        for (int i = 0; i < yaws.length; i++) {
            out[i] = i == 0 ? yaws[0] : out[i - 1] + delta(out[i - 1], yaws[i]);
        }
        return out;
    }

    /** Minecraft yaw for a horizontal direction (yaw 0 = +Z, 90 = -X). */
    public static double yaw(double dx, double dz) {
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** Minecraft pitch for a direction (positive = looking down). */
    public static double pitch(double dx, double dy, double dz) {
        return Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
    }
}
