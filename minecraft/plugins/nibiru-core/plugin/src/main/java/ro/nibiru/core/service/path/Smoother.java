package ro.nibiru.core.service.path;

import ro.nibiru.core.api.path.RoutePoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the cells of a search into the line a person walks: straight across open ground instead of from block to block,
 * exactly along the steps, and never through the edge of a block.
 */
final class Smoother {

    /** Longest straight piece, in cells. */
    private static final int LONGEST = 48;
    /** Room kept to the sides of a straight piece where the ground allows it, and the player's own half width. */
    private static final double ROOMY = 0.8, BODY = 0.35;

    private final Grid grid;
    private final Search.Cells path;
    private final double[] px, pz, walked;
    private final List<double[]> out = new ArrayList<>();

    private Smoother(Grid grid, Search.Cells path, double sx, double sy, double sz) {
        this.grid = grid;
        this.path = path;
        int n = path.size();
        px = new double[n];
        pz = new double[n];
        walked = new double[n];
        for (int i = 0; i < n; i++) {
            px[i] = path.x()[i] + 0.5;
            pz[i] = path.z()[i] + 0.5;
        }
        // Begin under the feet, not in the middle of the block.
        if (Math.floor(sx) == path.x()[0] && Math.floor(sz) == path.z()[0] && Math.abs(sy * 16 - path.height(0)) < 32
                && clear(sx, sz, path.height(0), BODY)) {
            px[0] = sx;
            pz[0] = sz;
        }
        for (int i = 1; i < n; i++) {
            walked[i] = walked[i - 1] + Math.hypot(px[i] - px[i - 1], pz[i] - pz[i - 1]) * (cost(i - 1) + cost(i)) / 2
                    + Search.lowStep(path.height(i) - path.height(i - 1));
        }
    }

    static List<RoutePoint> smooth(Grid grid, Search.Cells path, double sx, double sy, double sz) {
        return new Smoother(grid, path, sx, sy, sz).run();
    }

    private double cost(int i) {
        return path.part()[i].chunk.cost[path.cell()[i]];
    }

    private List<RoutePoint> run() {
        int n = path.size(), i = 0;
        add(px[0], path.height(0), pz[0]);
        while (i < n - 1) {
            int to = farthest(i, ROOMY);
            if (to == i + 1) to = farthest(i, BODY);
            if (to == i + 1) step(i);
            else straight(i, to);
            i = to;
        }
        return corners();
    }

    private int farthest(int i, double room) {
        int best = i + 1, n = path.size();
        for (int k = i + 1; k < n && k <= i + LONGEST && k <= best + 12; k++) {
            if (!Grid.flat(path.height(k - 1), path.height(k)) || path.part()[k].chunk.door(path.cell()[k])) break;
            if (k > i + 1 && line(i, k, room)) best = k;
        }
        return best;
    }

    /** Is the straight line as good as the cells between, with enough room on both sides? */
    private boolean line(int i, int k, double room) {
        double dx = px[k] - px[i], dz = pz[k] - pz[i], length = Math.hypot(dx, dz);
        int steps = Math.max(1, (int) Math.ceil(length * 4));
        double allowed = walked[k] - walked[i] + 0.3, cost = 0;
        int height = path.height(i);
        for (int s = 0; s <= steps; s++) {
            double x = px[i] + dx * s / steps, z = pz[i] + dz * s / steps;
            int cell = cellAt(x, z, height);
            if (cell < 0) return false;
            WalkChunk c = grid.part((int) Math.floor(x), (int) Math.floor(z)).chunk;
            cost += Search.lowStep(c.height[cell] - height);
            height = c.height[cell];
            if (s > 0) cost += c.cost[cell] * length / steps;
            if (cost > allowed || !clear(x, z, height, room)) return false;
        }
        return Grid.flat(height, path.height(k));
    }

    private int cellAt(double x, double z, int height) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        Grid.Part p = grid.part(bx, bz);
        return p == null ? -1 : grid.open(p, bx, bz, height);
    }

    private boolean clear(double x, double z, int height, double room) {
        for (int bx = (int) Math.floor(x - room); bx <= (int) Math.floor(x + room); bx++) {
            for (int bz = (int) Math.floor(z - room); bz <= (int) Math.floor(z + room); bz++) {
                Grid.Part p = grid.part(bx, bz);
                if (p == null || grid.open(p, bx, bz, height) < 0) return false;
            }
        }
        return true;
    }

    private void straight(int i, int k) {
        double dx = px[k] - px[i], dz = pz[k] - pz[i];
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(dx, dz) * 4)), height = path.height(i);
        for (int s = 1; s <= steps; s++) {
            double x = px[i] + dx * s / steps, z = pz[i] + dz * s / steps;
            int cell = cellAt(x, z, height);
            int next = cell < 0 ? height : grid.part((int) Math.floor(x), (int) Math.floor(z)).chunk.height[cell];
            if (next != height) {
                // A slab goes straight up before its edge and straight down behind it; a carpet is a slope.
                double px0 = px[i] + dx * (s - 1) / steps, pz0 = pz[i] + dz * (s - 1) / steps;
                boolean up = next - height > 2, down = height - next > 2;
                add(down ? x : px0, height, down ? z : pz0);
                add(up ? px0 : x, next, up ? pz0 : z);
                height = next;
            }
        }
        add(px[k], path.height(k), pz[k]);
    }

    /** One cell to the next. A ledge goes straight up or down just outside the block; a stair is a slope. */
    private void step(int i) {
        int a = path.height(i), b = path.height(i + 1);
        int dx = path.x()[i + 1] - path.x()[i], dz = path.z()[i + 1] - path.z()[i];
        if (Math.abs(b - a) > 2 && (dx == 0 || dz == 0)) {
            int dir = dx > 0 ? Shape.EAST : dz > 0 ? Shape.SOUTH : dx < 0 ? Shape.WEST : Shape.NORTH;
            int upper = b > a ? i + 1 : i, lowSide = b > a ? dir + 2 & 3 : dir;
            boolean slope = Math.abs(b - a) <= 16
                    && (path.part()[upper].chunk.flags[path.cell()[upper]] & 1 << lowSide) != 0;
            if (!slope) {
                double edge = b > a ? -0.12 : 0.12;
                double ex = dx == 0 ? px[i] : Math.max(path.x()[i], path.x()[i + 1]) + edge * dx;
                double ez = dz == 0 ? pz[i] : Math.max(path.z()[i], path.z()[i + 1]) + edge * dz;
                add(ex, a, ez);
                add(ex, b, ez);
            }
        }
        add(px[i + 1], b, pz[i + 1]);
    }

    private void add(double x, int height, double z) {
        out.add(new double[]{x, height / 16.0, z});
    }

    /** Drops the points in the middle of a straight line and measures the rest. */
    private List<RoutePoint> corners() {
        List<RoutePoint> result = new ArrayList<>();
        double at = 0;
        double[] last = null;
        for (int i = 0; i < out.size(); i++) {
            double[] p = out.get(i);
            if (last != null && i + 1 < out.size() && between(last, p, out.get(i + 1))) continue;
            if (last != null) {
                double d = Math.sqrt(Math.pow(p[0] - last[0], 2) + Math.pow(p[1] - last[1], 2) + Math.pow(p[2] - last[2], 2));
                if (d < 1e-6) continue;
                at += d;
            }
            result.add(new RoutePoint(p[0], p[1], p[2], at));
            last = p;
        }
        return result;
    }

    private static boolean between(double[] a, double[] b, double[] c) {
        double ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = c[0] - b[0], vy = c[1] - b[1], vz = c[2] - b[2];
        double u = Math.sqrt(ux * ux + uy * uy + uz * uz), v = Math.sqrt(vx * vx + vy * vy + vz * vz);
        return u < 1e-6 || v > 1e-6 && (ux * vx + uy * vy + uz * vz) / (u * v) > 0.999999;
    }
}
