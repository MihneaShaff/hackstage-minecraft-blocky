package ro.nibiru.food;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Routes inside one building: floors, slabs, stairs between storeys, doors, round tables and people. Blocks only, so
 * it can be tested without a server. Heights are feet heights.
 */
final class Grid {

    static final double TALL = 1.75, STEP = .6;
    private static final int LIMIT = 24000;
    private static final double[][] EMPTY = {};

    /** The blocks. Doors and gates count as empty: whoever walks opens them. */
    interface Space {
        /** Collision boxes of the block as {x1, y1, z1, x2, y2, z2}, 0 to 1 (a fence reaches 1.5). */
        double[][] boxes(int x, int y, int z);

        /** Stairs: a whole block of height may be climbed here. */
        boolean stairs(int x, int y, int z);

        /** Fire, water and other places nobody serves. */
        boolean bad(int x, int y, int z);
    }

    /** Extra cost of standing in a cell, infinite for never. */
    interface Cost {
        double of(int x, double h, int z);
    }

    private record Cell(int x, int z, int h) {
        double height() {
            return h / 16.0;
        }
    }

    private static final class Open {
        final Cell cell, from;
        final double cost, guess;

        Open(Cell cell, Cell from, double cost, double guess) {
            this.cell = cell;
            this.from = from;
            this.cost = cost;
            this.guess = guess;
        }
    }

    private final Space space;
    private final Map<Cell, Double> floors = new HashMap<>();

    Grid(Space space) {
        this.space = space;
    }

    /** Blocks changed, or some time passed. */
    void forget() {
        floors.clear();
    }

    private static boolean middle(double[] b) {
        return b[0] < .8 && b[3] > .2 && b[2] < .8 && b[5] > .2;
    }

    /** Feet height in the column nearest to {@code near}, at most a block away; NaN if nobody can stand there. */
    double floor(int x, int z, double near) {
        return floors.computeIfAbsent(new Cell(x, z, (int) Math.round(near * 16)), c -> look(x, z, near));
    }

    double look(int x, int z, double near) {
        double best = Double.NaN;
        for (int y = (int) Math.floor(near + 1.01); y >= Math.floor(near - 1.01) - 1; y--) {
            double top = Double.NEGATIVE_INFINITY;
            for (double[] b : space.boxes(x, y, z)) if (middle(b)) top = Math.max(top, y + b[4]);
            if (Math.abs(top - near) > 1.01 || !Double.isNaN(best) && Math.abs(best - near) <= Math.abs(top - near)) continue;
            if (free(x, z, top) && !space.bad(x, y, z) && !space.bad(x, (int) Math.floor(top + .01), z)) best = top;
        }
        return best;
    }

    private boolean free(int x, int z, double h) {
        for (int y = (int) Math.floor(h); y <= Math.floor(h + TALL); y++)
            for (double[] b : space.boxes(x, y, z))
                if (middle(b) && y + b[1] < h + TALL && y + b[4] > h + .01) return false;
        return true;
    }

    /** A thin railing or an open trapdoor on the border between two cells. */
    private boolean railing(int x, int z, int dx, int dz, double h) {
        for (int side = 0; side < 2; side++) {
            int cx = x + dx * side, cz = z + dz * side, tx = side == 0 ? dx : -dx, tz = side == 0 ? dz : -dz;
            double x1 = tx == 0 ? .25 : tx > 0 ? .5 : 0, x2 = tx == 0 ? .75 : tx > 0 ? 1 : .5;
            double z1 = tz == 0 ? .25 : tz > 0 ? .5 : 0, z2 = tz == 0 ? .75 : tz > 0 ? 1 : .5;
            for (int y = (int) Math.floor(h + .65); y <= Math.floor(h + 1.7); y++)
                for (double[] b : space.boxes(cx, y, cz))
                    if (b[0] < x2 && b[3] > x1 && b[2] < z2 && b[5] > z1 && y + b[1] < h + 1.7 && y + b[4] > h + .65) return true;
        }
        return false;
    }

    private boolean climbs(int x, int z, double h) {
        return space.stairs(x, (int) Math.ceil(h - .01) - 1, z);
    }

    /** Height after one step to a neighbour, NaN if it can't be done. */
    private double step(int x, int z, double h, int dx, int dz) {
        double to = floor(x + dx, z + dz, h);
        if (Double.isNaN(to)) return to;
        if (Math.abs(to - h) > STEP && !climbs(x, z, h) && !climbs(x + dx, z + dz, to)) return Double.NaN;
        return railing(x, z, dx, dz, Math.max(h, to)) ? Double.NaN : to;
    }

    /**
     * Way points from one place to another, or null. With {@code reach} 0 the way ends exactly there; otherwise anywhere
     * within {@code reach} blocks of it on the same floor.
     */
    List<double[]> path(double[] from, double[] to, double reach, Cost cost) {
        Cell start = cell(from);
        if (start == null) return null;
        int gx = (int) Math.floor(to[0]), gz = (int) Math.floor(to[2]);
        var open = new PriorityQueue<Open>((a, b) -> Double.compare(a.guess, b.guess));
        var came = new HashMap<Cell, Cell>();
        var best = new HashMap<Cell, Double>();
        open.add(new Open(start, null, 0, 0));
        best.put(start, 0.0);
        int seen = 0;
        while (!open.isEmpty() && seen++ < LIMIT) {
            Open at = open.poll();
            Cell c = at.cell;
            if (came.containsKey(c)) continue;
            came.put(c, at.from == null ? c : at.from);
            double away = Math.hypot(c.x + .5 - to[0], c.z + .5 - to[2]);
            if (Math.abs(c.height() - to[1]) < .8 && (reach > 0 ? away <= reach : c.x == gx && c.z == gz)
                    && (reach == 0 || cost.of(c.x, c.height(), c.z) < 4))
                return way(came, c, from, reach == 0 ? to : null, cost);
            boolean[] straight = new boolean[4];
            for (int i = 0; i < 8; i++) {
                int dx = new int[]{1, 0, -1, 0, 1, -1, -1, 1}[i], dz = new int[]{0, 1, 0, -1, 1, 1, -1, -1}[i];
                double h;
                if (i < 4) {
                    h = step(c.x, c.z, c.height(), dx, dz);
                    straight[i] = !Double.isNaN(h) && Math.abs(h - c.height()) < .1;
                } else {   // a corner is cut only when both sides are open and level
                    if (!straight[i - 4] || !straight[(i - 3) % 4]) continue;
                    h = floor(c.x + dx, c.z + dz, c.height());
                    if (Math.abs(h - c.height()) > .1 || Double.isNaN(step(c.x + dx, c.z, c.height(), 0, dz))
                            || Double.isNaN(step(c.x, c.z + dz, c.height(), dx, 0))) continue;
                }
                if (Double.isNaN(h)) continue;
                Cell next = new Cell(c.x + dx, c.z + dz, (int) Math.round(h * 16));
                double extra = reach == 0 && next.x == gx && next.z == gz ? 0 : cost.of(next.x, h, next.z);
                if (extra == Double.POSITIVE_INFINITY) continue;
                double total = at.cost + Math.hypot(dx, dz) + Math.abs(h - c.height()) * .5 + extra;
                if (total >= best.getOrDefault(next, Double.MAX_VALUE)) continue;
                best.put(next, total);
                open.add(new Open(next, c, total, total + Math.max(0, Math.hypot(next.x + .5 - to[0], next.z + .5 - to[2]) - reach)));
            }
        }
        return null;
    }

    private Cell cell(double[] at) {
        int x = (int) Math.floor(at[0]), z = (int) Math.floor(at[2]);
        double h = floor(x, z, at[1]);
        if (!Double.isNaN(h)) return new Cell(x, z, (int) Math.round(h * 16));
        Cell near = null;
        double best = 9;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            double f = floor(x + dx, z + dz, at[1]), d = Math.hypot(x + dx + .5 - at[0], z + dz + .5 - at[2]);
            if (Double.isNaN(f) || d >= best) continue;
            best = d;
            near = new Cell(x + dx, z + dz, (int) Math.round(f * 16));
        }
        return near;
    }

    /** Where somebody can stand next to a place, for example after getting up from a chair. */
    double[] beside(double[] at, Cost cost) {
        double[] best = null;
        double score = 99;
        int x = (int) Math.floor(at[0]), z = (int) Math.floor(at[2]);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            double h = floor(x + dx, z + dz, at[1]);
            if (Double.isNaN(h)) continue;
            double d = Math.hypot(x + dx + .5 - at[0], z + dz + .5 - at[2]) + Math.abs(h - at[1]) + cost.of(x + dx, h, z + dz);
            if (d >= score) continue;
            score = d;
            best = new double[]{x + dx + .5, h, z + dz + .5};
        }
        return best;
    }

    private List<double[]> way(Map<Cell, Cell> came, Cell end, double[] from, double[] exact, Cost cost) {
        var cells = new ArrayList<Cell>();
        for (Cell c = end; ; c = came.get(c)) {
            cells.add(c);
            if (came.get(c).equals(c)) break;
        }
        java.util.Collections.reverse(cells);
        var out = new ArrayList<double[]>();
        out.add(new double[]{from[0], cells.getFirst().height(), from[2]});
        int i = 0;
        while (i < cells.size() - 1) {   // straight lines over open floor instead of a zigzag
            int j = i + 1;
            while (j + 1 < cells.size() && j - i < 12 && line(cells.get(i), cells.get(j + 1), cost)) j++;
            Cell c = cells.get(j);
            out.add(new double[]{c.x + .5, c.height(), c.z + .5});
            i = j;
        }
        if (exact != null) out.add(new double[]{exact[0], end.height(), exact[2]});
        return out;
    }

    private boolean line(Cell a, Cell b, Cost cost) {
        if (a.h != b.h) return false;
        double dx = b.x - a.x, dz = b.z - a.z, length = Math.hypot(dx, dz), h = a.height();
        int n = (int) Math.ceil(length * 5), lx = a.x, lz = a.z;
        for (int i = 1; i <= n; i++) {
            double px = a.x + .5 + dx * i / n, pz = a.z + .5 + dz * i / n;
            for (double ox : new double[]{-.3, .3}) for (double oz : new double[]{-.3, .3}) {
                int x = (int) Math.floor(px + ox), z = (int) Math.floor(pz + oz);
                double f = floor(x, z, h);
                if (Double.isNaN(f) || Math.abs(f - h) > .1 || cost.of(x, h, z) > 0) return false;
            }
            int x = (int) Math.floor(px), z = (int) Math.floor(pz);
            if (x != lx && railing(lx, lz, x - lx, 0, h)) return false;
            if (z != lz && railing(x, lz, 0, z - lz, h)) return false;
            lx = x;
            lz = z;
        }
        return true;
    }

    /** A space from a drawing, for tests: one string per row, rows per floor. */
    static Space of(Map<List<Integer>, double[][]> blocks, java.util.Set<List<Integer>> stairs) {
        return new Space() {
            public double[][] boxes(int x, int y, int z) {
                return blocks.getOrDefault(Arrays.asList(x, y, z), EMPTY);
            }

            public boolean stairs(int x, int y, int z) {
                return stairs.contains(Arrays.asList(x, y, z));
            }

            public boolean bad(int x, int y, int z) {
                return false;
            }
        };
    }
}
