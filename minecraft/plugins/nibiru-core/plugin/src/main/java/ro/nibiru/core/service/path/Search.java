package ro.nibiru.core.service.path;

import ro.nibiru.core.api.path.Route;

import java.util.Arrays;

/**
 * A* over a {@link Grid}. A second search walks backwards from the goal at the same pace for a while: when the goal is in
 * a closed room, that one runs out of places at once, so "no route" does not need the whole map.
 */
final class Search {

    /** In sixteenths: higher than a carpet or a path block. */
    private static final int LOW_STEP = 5;
    private static final int REVERSE_LIMIT = 40_000;
    private static final float DIAGONAL = 1.41421f;

    /** The cells of a route, start first. */
    record Cells(int[] x, int[] z, Grid.Part[] part, int[] cell) {
        int size() {
            return x.length;
        }

        int height(int i) {
            return part[i].chunk.height[cell[i]];
        }
    }

    private final Grid grid;
    private final float[][] best;
    private final int[][] parent;
    private final byte[][] state;
    private final double gx, gy, gz, reach;
    private final long deadline;
    private final boolean gentle;

    private int[] heap = new int[4096];
    private float[] keys = new float[4096];
    private int size;
    private int[] back = new int[4096];
    private int backHead, backTail;
    private boolean backOn = true, backOutside;

    /** Places taken from the queue; how much work it was. */
    int expanded;
    /** The search met the edge of the rectangle: a bigger one may know more. */
    boolean outside;
    Cells cells;
    float total;

    /** Goal in world coordinates, {@code deadline} in {@link System#nanoTime()}. */
    Search(Grid grid, double gx, double gy, double gz, double reach, boolean gentle, long deadline) {
        this.grid = grid;
        this.gx = gx;
        this.gy = gy;
        this.gz = gz;
        this.reach = reach;
        this.deadline = deadline;
        this.gentle = gentle;
        this.best = new float[grid.parts.length][];
        this.parent = new int[grid.parts.length][];
        this.state = new byte[grid.parts.length][];
    }

    Route.Status run(double sx, double sy, double sz) {
        int start = start(sx, sy, sz);
        if (start < 0) return Route.Status.START_BLOCKED;
        if (!seedGoals()) return Route.Status.GOAL_BLOCKED;
        touch(start >> 13)[start & 8191] = 0;
        push(start, 0);
        int goal = -1;
        float goalCost = Float.MAX_VALUE;
        while (size > 0) {
            float key = keys[0];
            if (key >= goalCost) break;
            int node = pop();
            int slot = node >> 13, cell = node & 8191;
            if ((state[slot][cell] & 1) != 0) continue;
            state[slot][cell] |= 1;
            if ((state[slot][cell] & 4) != 0) backOn = false; // the two searches met: there is a route
            if ((state[slot][cell] & 2) != 0) {
                Grid.Part p = grid.parts[slot];
                int col = columnOf(p.chunk, cell);
                float end = best[slot][cell] + finish(p.x + (col & 15), p.z + (col >> 4));
                if (end < goalCost) {
                    goalCost = end;
                    goal = node;
                }
            }
            expand(node);
            if (backOn && !backwards() && !backOutside) return Route.Status.NO_ROUTE;
            if ((++expanded & 1023) == 0 && System.nanoTime() > deadline) return Route.Status.TIMED_OUT;
        }
        if (goal < 0) return Route.Status.NO_ROUTE;
        total = goalCost;
        cells = trace(goal);
        return Route.Status.FOUND;
    }

    // ------------------------------------------------------------------ start and goal

    /** The place under the feet, or the closest one when they are in the air or half over an edge. */
    private int start(double x, double y, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), h = (int) Math.round(y * 16);
        int found = -1;
        double nearest = Double.MAX_VALUE;
        for (int r = 0; r <= 6; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    Grid.Part p = grid.part(bx + dx, bz + dz);
                    if (p == null) continue;
                    int c = Grid.column(bx + dx, bz + dz);
                    for (int i = p.chunk.start[c]; i < p.chunk.start[c + 1]; i++) {
                        int up = p.chunk.height[i] - h;
                        if (up > Grid.JUMP || up < -8 * 16 || grid.closed(p, i, bx + dx, bz + dz)) continue;
                        double d = Math.hypot(bx + dx + 0.5 - x, bz + dz + 0.5 - z) + Math.abs(up) / 12.0 + (up > Grid.STEP ? 1 : 0);
                        if (d < nearest) {
                            nearest = d;
                            found = p.index << 13 | i;
                        }
                    }
                }
            }
            if (found >= 0 && nearest < r + 0.5) return found;
        }
        return found;
    }

    private boolean seedGoals() {
        int r = (int) Math.ceil(reach), bx = (int) Math.floor(gx), bz = (int) Math.floor(gz), h = (int) Math.round(gy * 16);
        boolean any = false;
        for (int x = bx - r; x <= bx + r; x++) {
            for (int z = bz - r; z <= bz + r; z++) {
                if ((x != bx || z != bz) && Math.hypot(x + 0.5 - gx, z + 0.5 - gz) > reach) continue;
                Grid.Part p = grid.part(x, z);
                if (p == null) continue;
                int c = Grid.column(x, z);
                for (int i = p.chunk.start[c]; i < p.chunk.start[c + 1]; i++) {
                    int up = p.chunk.height[i] - h;
                    if (up > 24 || up < -40 || grid.closed(p, i, x, z)) continue;
                    touch(p.index);
                    state[p.index][i] |= 2 | 4;
                    pushBack(p.index << 13 | i);
                    any = true;
                }
            }
        }
        return any;
    }

    private float finish(int x, int z) {
        return (float) (2 * Math.hypot(x + 0.5 - gx, z + 0.5 - gz));
    }

    private float guess(int x, int z) {
        double dx = Math.abs(x + 0.5 - gx), dz = Math.abs(z + 0.5 - gz);
        return (float) Math.max(0, Math.max(dx, dz) + (DIAGONAL - 1) * Math.min(dx, dz) - 0.01);
    }

    // ------------------------------------------------------------------ steps

    private final int[] nextNode = new int[40], nextX = new int[40], nextZ = new int[40];
    private final float[] nextCost = new float[40];
    private final int[] flatCell = new int[4];
    private final Grid.Part[] flatPart = new Grid.Part[4];

    /** A bench, a kerb, a slab: no jump, but people walk around it when they can. */
    static float lowStep(int up) {
        return Math.abs(up) >= LOW_STEP && Math.abs(up) <= Grid.STEP ? 1.2f : 0;
    }

    private void expand(int node) {
        int slot = node >> 13, cell = node & 8191;
        Grid.Part p = grid.parts[slot];
        WalkChunk a = p.chunk;
        int col = columnOf(a, cell), x = p.x + (col & 15), z = p.z + (col >> 4), ha = a.height[cell];
        float ga = best[slot][cell];
        int n = 0, around = 0;
        for (int dir = 0; dir < 4; dir++) {
            flatCell[dir] = -1;
            int tx = x + Grid.DX[dir], tz = z + Grid.DZ[dir];
            Grid.Part q = grid.part(tx, tz);
            if (q == null) {
                outside = true;
                continue;
            }
            WalkChunk b = q.chunk;
            int c = Grid.column(tx, tz);
            for (int i = b.start[c]; i < b.start[c + 1]; i++) {
                if (!Grid.passable(a, cell, b, i, dir) || grid.closed(q, i, tx, tz) || n >= 36) continue;
                int up = b.height[i] - ha;
                if (gentle && rough(a, cell, b, i, dir)) continue;
                float cost = (a.cost[cell] + b.cost[i]) / 2;
                if (up > Grid.STEP) cost += (b.flags[i] & 1 << (dir + 2 & 3)) != 0 ? 0.2f : 2;
                else if (up < -JUMPABLE) cost += 2.5f;
                else if (up < -Grid.STEP) cost += (a.flags[cell] & 1 << dir) != 0 ? 0.2f : 0.5f;
                else cost += lowStep(up);
                if (b.door(i)) cost += 1.5f;
                if (Grid.flat(up, 0)) {
                    flatCell[dir] = i;
                    flatPart[dir] = q;
                    around++;
                } else if (Math.abs(up) <= Grid.JUMP && cost < 3.5f) around++;
                nextNode[n] = q.index << 13 | i;
                nextX[n] = tx;
                nextZ[n] = tz;
                nextCost[n++] = cost;
            }
        }
        if (!a.door(cell)) {
            for (int dir = 0; dir < 4; dir++) {
                int other = dir + 1 & 3;
                int ci = flatCell[dir], cj = flatCell[other];
                if (ci < 0 || cj < 0 || flatPart[dir].chunk.door(ci) || flatPart[other].chunk.door(cj)) continue;
                int tx = x + Grid.DX[dir] + Grid.DX[other], tz = z + Grid.DZ[dir] + Grid.DZ[other];
                Grid.Part q = grid.part(tx, tz);
                if (q == null) continue;
                WalkChunk b = q.chunk;
                int c = Grid.column(tx, tz);
                for (int i = b.start[c]; i < b.start[c + 1]; i++) {
                    if (!Grid.flat(b.height[i], ha) || b.door(i) || grid.closed(q, i, tx, tz)
                            || !flatPass(flatPart[dir].chunk, ci, b, i, other) || !flatPass(flatPart[other].chunk, cj, b, i, dir)) continue;
                    around++;
                    nextNode[n] = q.index << 13 | i;
                    nextX[n] = tx;
                    nextZ[n] = tz;
                    nextCost[n++] = DIAGONAL * (a.cost[cell] + b.cost[i]) / 2 + lowStep(b.height[i] - ha);
                }
            }
        }
        // Next to a wall, a hedge or an edge: walk in the open where there is room.
        float tight = Math.max(0, 8 - around) * 0.1f;
        for (int i = 0; i < n; i++) relax(node, nextNode[i], nextX[i], nextZ[i], ga + nextCost[i] + tight);
    }

    private static final int JUMPABLE = 20;

    /** A step that needs a jump or ends in a drop, unless it is a stair taken from its low side. */
    private static boolean rough(WalkChunk a, int ca, WalkChunk b, int cb, int dir) {
        int up = b.height[cb] - a.height[ca];
        if (Math.abs(up) <= Grid.STEP) return false;
        return Math.abs(up) > 16 || (up > 0 ? (b.flags[cb] & 1 << (dir + 2 & 3)) == 0 : (a.flags[ca] & 1 << dir) == 0);
    }

    private static boolean flatPass(WalkChunk a, int ca, WalkChunk b, int cb, int dir) {
        return Grid.flat(a.height[ca], b.height[cb]) && Grid.passable(a, ca, b, cb, dir);
    }

    private void relax(int from, int node, int x, int z, float cost) {
        int slot = node >> 13, cell = node & 8191;
        float[] g = touch(slot);
        if ((state[slot][cell] & 1) != 0 || g[cell] <= cost) return;
        g[cell] = cost;
        parent[slot][cell] = from;
        push(node, cost + guess(x, z));
    }

    /** One place backwards from the goal. False when there are no more: nothing else leads to the goal. */
    private boolean backwards() {
        if (backHead == backTail) return false;
        if (backHead > REVERSE_LIMIT) {
            backOn = false;
            return true;
        }
        int node = back[backHead++];
        int slot = node >> 13, cell = node & 8191;
        Grid.Part p = grid.parts[slot];
        int col = columnOf(p.chunk, cell), x = p.x + (col & 15), z = p.z + (col >> 4);
        for (int dir = 0; dir < 4; dir++) {
            int tx = x - Grid.DX[dir], tz = z - Grid.DZ[dir];
            Grid.Part q = grid.part(tx, tz);
            if (q == null) {
                backOutside = outside = true;
                continue;
            }
            int c = Grid.column(tx, tz);
            for (int i = q.chunk.start[c]; i < q.chunk.start[c + 1]; i++) {
                touch(q.index);
                if ((state[q.index][i] & 4) != 0 || !Grid.passable(q.chunk, i, p.chunk, cell, dir) || grid.closed(q, i, tx, tz)
                        || gentle && rough(q.chunk, i, p.chunk, cell, dir)) continue;
                state[q.index][i] |= 4;
                if ((state[q.index][i] & 1) != 0) {
                    backOn = false;
                    return true;
                }
                pushBack(q.index << 13 | i);
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ bookkeeping

    private float[] touch(int slot) {
        float[] g = best[slot];
        if (g == null) {
            int n = grid.parts[slot].chunk.height.length;
            best[slot] = g = new float[n];
            Arrays.fill(g, Float.MAX_VALUE);
            parent[slot] = new int[n];
            Arrays.fill(parent[slot], -1);
            state[slot] = new byte[n];
        }
        return g;
    }

    static int columnOf(WalkChunk chunk, int cell) {
        int low = 0, high = 256;
        while (high - low > 1) {
            int mid = (low + high) >>> 1;
            if (chunk.start[mid] <= cell) low = mid;
            else high = mid;
        }
        return low;
    }

    private Cells trace(int goal) {
        int n = 0;
        for (int node = goal; node >= 0; node = parent[node >> 13][node & 8191]) n++;
        int[] x = new int[n], z = new int[n], cell = new int[n];
        Grid.Part[] part = new Grid.Part[n];
        for (int node = goal; node >= 0; node = parent[node >> 13][node & 8191]) {
            n--;
            part[n] = grid.parts[node >> 13];
            cell[n] = node & 8191;
            int col = columnOf(part[n].chunk, cell[n]);
            x[n] = part[n].x + (col & 15);
            z[n] = part[n].z + (col >> 4);
        }
        return new Cells(x, z, part, cell);
    }

    private void pushBack(int node) {
        if (backTail == back.length) back = Arrays.copyOf(back, backTail * 2);
        back[backTail++] = node;
    }

    private void push(int node, float key) {
        if (size == heap.length) {
            heap = Arrays.copyOf(heap, size * 2);
            keys = Arrays.copyOf(keys, size * 2);
        }
        int i = size++;
        while (i > 0) {
            int up = (i - 1) >>> 1;
            if (keys[up] <= key) break;
            heap[i] = heap[up];
            keys[i] = keys[up];
            i = up;
        }
        heap[i] = node;
        keys[i] = key;
    }

    private int pop() {
        int first = heap[0], node = heap[--size];
        float key = keys[size];
        int i = 0;
        while (true) {
            int child = 2 * i + 1;
            if (child >= size) break;
            if (child + 1 < size && keys[child + 1] < keys[child]) child++;
            if (keys[child] >= key) break;
            heap[i] = heap[child];
            keys[i] = keys[child];
            i = child;
        }
        heap[i] = node;
        keys[i] = key;
        return first;
    }
}
