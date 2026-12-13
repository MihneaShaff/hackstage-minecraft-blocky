package ro.nibiru.core.service.path;

import ro.nibiru.core.api.path.Route;
import ro.nibiru.core.api.path.RoutePoint;
import ro.nibiru.core.api.zone.Cuboid;

import java.util.List;

/** One search on a map that is already in memory. No Bukkit here, so the tests run it on small drawn worlds. */
final class Finder {

    /**
     * @param outside the search met the edge of its rectangle: without a route, or with a long way round, look further
     * @param detour  cost of the route against the straight line; 1 is straight over paving
     */
    record Answer(Route.Status status, List<RoutePoint> points, double detour, boolean outside, int expanded) {
    }

    private Finder() {
    }

    static Answer find(Grid.Chunks chunks, double[] from, double[] to, double reach, boolean gentle, List<Cuboid> avoid,
                       int margin, long deadline) {
        int[] box = box(from, to, margin);
        Grid grid = new Grid(chunks, box[0], box[1], box[2], box[3], avoid);
        Search search = new Search(grid, to[0], to[1], to[2], reach, gentle, deadline);
        Route.Status status = search.run(from[0], from[1], from[2]);
        if (status != Route.Status.FOUND) return new Answer(status, List.of(), 0, search.outside, search.expanded);
        List<RoutePoint> points = Smoother.smooth(grid, search.cells, from[0], from[1], from[2]);
        double straight = Math.hypot(from[0] - to[0], from[2] - to[2]);
        return new Answer(status, points, search.total / Math.max(8, straight), search.outside, search.expanded);
    }

    /** The chunks of a search: first x, first z, last x, last z. */
    static int[] box(double[] from, double[] to, int margin) {
        return new int[]{
                ((int) Math.floor(Math.min(from[0], to[0])) >> 4) - margin, ((int) Math.floor(Math.min(from[2], to[2])) >> 4) - margin,
                ((int) Math.floor(Math.max(from[0], to[0])) >> 4) + margin, ((int) Math.floor(Math.max(from[2], to[2])) >> 4) + margin};
    }
}
