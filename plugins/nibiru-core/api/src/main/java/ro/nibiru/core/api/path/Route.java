package ro.nibiru.core.api.path;

import java.time.Duration;
import java.util.List;

/**
 * The answer of a {@link PathFinder}. Immutable, safe on any thread.
 *
 * <p>The points are the corners of the line at floor height. Between two points walk in a straight line: the line never
 * cuts through a block, also on stairs and at ledges. Check {@link #found()} first: without a route there are no points.
 *
 * @param points  corners from the start to the goal; empty unless {@link Status#FOUND}
 * @param length  metres to walk
 * @param took    from the request to the answer, waiting for chunks included
 */
public record Route(Status status, List<RoutePoint> points, double length, Duration took) {

    public enum Status {
        /** There is a route. */
        FOUND,
        /** Everything that can be reached was searched: you can't walk there. */
        NO_ROUTE,
        /** Nobody can stand near the start (in the air, in water, in a closed area). */
        START_BLOCKED,
        /** Nobody can stand within reach of the goal. */
        GOAL_BLOCKED,
        /** Not finished within the limit. Ask again: what was loaded so far is kept. */
        TIMED_OUT
    }

    /**
     * A place measured along a route.
     *
     * @param at     metres from the start
     * @param offset distance from the line, in blocks
     */
    public record Spot(double at, double offset) {
    }

    public Route {
        points = List.copyOf(points);
    }

    public boolean found() {
        return status == Status.FOUND;
    }

    /** The place {@code metres} from the start, clamped to the ends. Only for a route that was found. */
    public RoutePoint at(double metres) {
        if (metres <= 0 || points.size() == 1) return points.getFirst();
        if (metres >= length) return points.getLast();
        int low = 0, high = points.size() - 1;
        while (high - low > 1) {
            int mid = (low + high) >>> 1;
            if (points.get(mid).at() <= metres) low = mid;
            else high = mid;
        }
        RoutePoint a = points.get(low), b = points.get(high);
        double span = b.at() - a.at(), f = span <= 0 ? 0 : (metres - a.at()) / span;
        return new RoutePoint(a.x() + (b.x() - a.x()) * f, a.y() + (b.y() - a.y()) * f, a.z() + (b.z() - a.z()) * f, metres);
    }

    /** The closest place on the route: how far along it is, and how far off it the given position is. */
    public Spot nearest(double x, double y, double z) {
        return nearest(x, y, z, 0, Double.MAX_VALUE);
    }

    /** Like {@link #nearest(double, double, double)}, looking only at the part between two distances from the start. */
    public Spot nearest(double x, double y, double z, double from, double to) {
        double bestAt = 0, best = Double.MAX_VALUE;
        for (int i = 0; i + 1 < points.size(); i++) {
            RoutePoint a = points.get(i), b = points.get(i + 1);
            if (b.at() < from || a.at() > to) continue;
            double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
            double square = dx * dx + dy * dy + dz * dz;
            double f = square < 1e-9 ? 0 : ((x - a.x()) * dx + (y - a.y()) * dy + (z - a.z()) * dz) / square;
            f = Math.max(0, Math.min(1, f));
            double ox = a.x() + dx * f - x, oy = a.y() + dy * f - y, oz = a.z() + dz * f - z;
            double distance = ox * ox + oy * oy + oz * oz;
            if (distance < best) {
                best = distance;
                bestAt = a.at() + (b.at() - a.at()) * f;
            }
        }
        if (best == Double.MAX_VALUE && !points.isEmpty()) {
            RoutePoint only = at(from);
            best = Math.pow(only.x() - x, 2) + Math.pow(only.y() - y, 2) + Math.pow(only.z() - z, 2);
            bestAt = only.at();
        }
        return new Spot(bestAt, Math.sqrt(best));
    }
}
