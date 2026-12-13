package ro.nibiru.courier;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.path.Route;
import ro.nibiru.core.api.path.RoutePoint;

import java.util.ArrayList;
import java.util.List;

/**
 * The sparks that run ahead of a courier, along the floor to the next address. Only that player sees them.
 *
 * <p>Each spark flies a straight piece of the route in one beat and the next one takes over where it ends, so it looks
 * like a stream. A piece always ends at the next corner, ledge or stair: that keeps the stream out of the walls.
 */
final class Trail {

    /** Ticks between two beats, and how far a spark gets in one. */
    static final int BEAT = 8;
    private static final double STEP = 1.6, AHEAD = 26, UP = 0.28, DOT = 0.8;

    /** One spark: from, to and ticks. */
    record Piece(RoutePoint from, RoutePoint to, int ticks) {
    }

    private Trail() {
    }

    /** @param at metres already walked */
    static List<Piece> pieces(Route route, double at) {
        List<Piece> out = new ArrayList<>();
        double end = Math.min(route.length(), at + AHEAD);
        // Fixed marks along the route, so the stream doesn't jump when the player moves.
        double start = Math.ceil((at + 0.8) / STEP) * STEP;
        int corner = 0;
        List<RoutePoint> points = route.points();
        for (double a = start; a < end; a += STEP) {
            double to = Math.min(a + STEP, route.length());
            double from = a;
            while (from < to - 0.05) {
                while (corner < points.size() && points.get(corner).at() <= from + 0.05) corner++;
                double stop = corner < points.size() ? Math.min(to, points.get(corner).at()) : to;
                out.add(new Piece(route.at(from), route.at(stop), Math.max(2, (int) Math.round((stop - from) / STEP * BEAT))));
                from = stop;
            }
        }
        return out;
    }

    /** @param beat counts up by one each time: the dots on the floor move on with it */
    static void draw(Player player, Route route, double at, long beat, Color color, Color light) {
        Location me = player.getLocation();
        List<Piece> pieces = pieces(route, at);
        for (int i = 0; i < pieces.size(); i++) {
            Piece p = pieces.get(i);
            Location target = new Location(me.getWorld(), p.to().x(), p.to().y() + UP, p.to().z());
            player.spawnParticle(Particle.TRAIL, p.from().x(), p.from().y() + UP, p.from().z(), 3, 0.08, 0.06, 0.08, 0,
                    new Particle.Trail(target, i % 3 == 2 ? light : color, p.ticks()), true);
        }
        // The line itself: thick dots that step towards the goal, every third one light.
        double end = Math.min(route.length(), at + AHEAD);
        long first = (long) Math.ceil((at + 0.8) / DOT);
        for (long n = first; n * DOT < end; n++) {
            RoutePoint q = route.at(n * DOT);
            boolean bright = Math.floorMod(n - beat, 3) == 0;
            player.spawnParticle(Particle.DUST, q.x(), q.y() + 0.15, q.z(), 1, 0, 0, 0, 0,
                    new Particle.DustOptions(bright ? light : color, bright ? 1.5f : 1.1f), true);
        }
    }
}
