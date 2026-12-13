package ro.nibiru.events.rides;

/**
 * The roller coaster track sampled from ey's generator ({@code Fun.coaster}): an ellipse with radii rx, rz around
 * the anchor, a lift hill over the first 1.2 rad and decaying hills after it. Heights are the rounded block heights
 * the generator placed, smoothed over a few blocks so the train glides over the steps. Positions are relative to
 * the anchor (block centre of the generator's centre, at standing height); y is the top of the track blocks.
 *
 * <p>The speed comes from the height: a chain lift at constant speed, then v = sqrt(v_lift^2 + 2 g drop) minus a
 * little friction, braking into the station at the end of each lap. The time table (seconds to distance) is
 * integrated once at load, so the train position is a pure function of the elapsed time.
 */
final class CoasterTrack {
    static final double LIFT_END = 1.2;
    private static final double STEP = 0.004;
    private static final double TABLE_DT = 0.02;

    private final double[] x, y, z, s;
    private final double length, liftEnd, peak;
    private final double liftSpeed, maxSpeed, minSpeed, friction, brake;
    private final int laps;
    private final double[] times;
    private final double duration;

    record Point(double x, double y, double z, double yaw, double pitch) {}

    CoasterTrack(double rx, double rz, int laps, double liftSpeed, double maxSpeed, double minSpeed,
                 double friction, double brake) {
        this.laps = Math.max(1, laps);
        this.liftSpeed = liftSpeed;
        this.maxSpeed = maxSpeed;
        this.minSpeed = minSpeed;
        this.friction = friction;
        this.brake = brake;
        int n = (int) Math.ceil(2 * Math.PI / STEP);
        double[] px = new double[n + 1], py = new double[n + 1], pz = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double t = Math.min(2 * Math.PI, i * STEP);
            px[i] = Math.cos(t) * rx;
            pz[i] = Math.sin(t) * rz;
            py[i] = 2 + Math.round(Math.max(0, hill(t)));
        }
        // Arc length on the plan, then smooth the block steps over +-2.5 blocks of track (wrapping around).
        double[] flat = new double[n + 1];
        for (int i = 1; i <= n; i++) flat[i] = flat[i - 1] + Math.hypot(px[i] - px[i - 1], pz[i] - pz[i - 1]);
        double loop = flat[n];
        double[] sy = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double sum = 0, weight = 0;
            for (int j = 0; j < n; j++) {
                double d = Math.abs(flat[j] - flat[i]);
                d = Math.min(d, loop - d);
                if (d > 2.5) continue;
                double w = 1 - d / 2.6;
                sum += py[j] * w;
                weight += w;
            }
            sy[i] = sum / weight;
        }
        x = px;
        y = sy;
        z = pz;
        s = new double[n + 1];
        for (int i = 1; i <= n; i++)
            s[i] = s[i - 1] + Math.sqrt(sq(x[i] - x[i - 1]) + sq(y[i] - y[i - 1]) + sq(z[i] - z[i - 1]));
        length = s[n];
        int top = (int) Math.round(LIFT_END / STEP);
        double best = 0;
        int at = 0;
        for (int i = 0; i <= Math.min(n, top + 40); i++) if (y[i] > best) { best = y[i]; at = i; }
        liftEnd = s[at];
        peak = best;
        // Time table: seconds -> distance travelled since the start (all laps).
        var table = new java.util.ArrayList<Double>();
        double d = 0;
        table.add(0.0);
        int guard = 0;
        while (d < length * this.laps && guard++ < 200_000) {
            d = Math.min(length * this.laps, d + speed(d) * TABLE_DT);
            table.add(d);
        }
        times = new double[table.size()];
        for (int i = 0; i < times.length; i++) times[i] = table.get(i);
        duration = (times.length - 1) * TABLE_DT;
    }

    /** ey's hill profile, in blocks above the lowest track (t in radians around the ellipse). */
    static double hill(double t) {
        return t < LIFT_END ? t / LIFT_END * 16
                : 16 * Math.max(0, Math.cos((t - LIFT_END) * 2.2)) * Math.exp(-(t - LIFT_END) * .35) + 2;
    }

    private static double sq(double v) {
        return v * v;
    }

    double length() {
        return length;
    }

    double liftEnd() {
        return liftEnd;
    }

    int laps() {
        return laps;
    }

    /** Seconds from the station back to the station after all laps. */
    double duration() {
        return duration;
    }

    /** True while the given distance (any lap) is on the chain lift. */
    boolean onLift(double distance) {
        double local = (distance % length + length) % length;
        return local < liftEnd;
    }

    /** Speed (blocks/s) at a distance travelled since the start of the ride (all laps). */
    double speed(double distance) {
        double total = length * laps;
        int lap = (int) Math.min(laps - 1, Math.floor(distance / length));
        double local = distance - lap * length;
        double v;
        if (local < liftEnd) {
            // Chain lift; the first lap eases out of the station.
            v = lap == 0 ? Math.min(liftSpeed, .8 + Math.sqrt(3 * Math.max(0, local))) : liftSpeed;
        } else {
            double drop = peak - height(local);
            v = Math.sqrt(liftSpeed * liftSpeed + 2 * RideMath.G * Math.max(0, drop)) - friction * (local - liftEnd);
            v = Math.clamp(v, minSpeed, maxSpeed);
            // Brake into the station: to the lift speed between laps, to a crawl at the end.
            double end = (lap + 1) * length;
            double target = lap == laps - 1 ? .6 : liftSpeed;
            v = Math.min(v, Math.sqrt(target * target + 2 * brake * Math.max(0, end - distance)));
        }
        return distance >= total ? 0 : Math.max(.6, v);
    }

    /** Distance travelled after {@code t} seconds (clamped to the whole ride). */
    double distanceAt(double t) {
        if (t <= 0) return 0;
        double index = t / TABLE_DT;
        int i = (int) Math.floor(index);
        if (i >= times.length - 1) return times[times.length - 1];
        return times[i] + (times[i + 1] - times[i]) * (index - i);
    }

    private double height(double local) {
        return point(local).y();
    }

    /** Track point at a distance along the loop (wraps; negative distances count back from the end). */
    Point point(double distance) {
        double d = distance % length;
        if (d < 0) d += length;
        int lo = 0, hi = s.length - 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (s[mid] <= d) lo = mid; else hi = mid;
        }
        double span = s[hi] - s[lo];
        double f = span <= 0 ? 0 : (d - s[lo]) / span;
        double dx = x[hi] - x[lo], dy = y[hi] - y[lo], dz = z[hi] - z[lo];
        double flat = Math.hypot(dx, dz);
        return new Point(x[lo] + dx * f, y[lo] + dy * f, z[lo] + dz * f, RideMath.yaw(dx, dz),
                -Math.toDegrees(Math.atan2(dy, flat)));
    }
}
