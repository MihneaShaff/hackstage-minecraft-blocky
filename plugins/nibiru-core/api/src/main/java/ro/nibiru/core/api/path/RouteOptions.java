package ro.nibiru.core.api.path;

import ro.nibiru.core.api.zone.Cuboid;

import java.time.Duration;
import java.util.List;

/**
 * How to look for a route.
 *
 * @param reach how far from the goal the route may end, in blocks (0.5 to 6). A person behind a counter can't be walked
 *              up to; with 3 the route ends in front of the counter.
 * @param limit the longest you want to wait, loading chunks included
 * @param avoid boxes the route never enters, besides the ones the server closes for everybody
 *              ({@code path-finder.avoid} in the core config and core zones tagged {@code no-route})
 */
public record RouteOptions(double reach, Duration limit, List<Cuboid> avoid) {

    /** Ends at most 2.5 blocks from the goal, waits at most 5 seconds. */
    public static final RouteOptions DEFAULT = new RouteOptions(2.5, Duration.ofSeconds(5), List.of());

    public RouteOptions {
        if (!(reach >= 0.5 && reach <= 6)) throw new IllegalArgumentException("reach must be 0.5 to 6: " + reach);
        avoid = List.copyOf(avoid);
    }

    public RouteOptions withReach(double reach) {
        return new RouteOptions(reach, limit, avoid);
    }

    public RouteOptions withLimit(Duration limit) {
        return new RouteOptions(reach, limit, avoid);
    }

    public RouteOptions withAvoid(List<Cuboid> avoid) {
        return new RouteOptions(reach, limit, avoid);
    }
}
