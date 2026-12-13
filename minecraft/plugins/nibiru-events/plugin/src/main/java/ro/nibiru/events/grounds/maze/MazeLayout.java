package ro.nibiru.events.grounds.maze;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * ey's hedge maze, regenerated: {@code Fun.maze(s, 60, 100)} in NibiruCore carves a 19 x 19 grid (9 x 9 cells) with a
 * randomised depth-first search seeded 2027, then opens the west entrance and the east exit. The loop below is a
 * verbatim copy of that algorithm (same seed, same direction order, same {@code Random} calls), so the dead ends found
 * here are the real dead ends of the hedges. Grid square (i, j) covers blocks {@code x0 + 2i .. +1}, {@code z0 + 2j .. +1}.
 * A unit test pins the generator's constants in ey's source, so a change there shows up as a failing test.
 */
public final class MazeLayout {
    public static final int CELLS = 9, SIZE = CELLS * 2 + 1, SEED = 2027;
    /** The lit goal: the centre cell, where ey put the froglight. */
    public static final int GOAL = CELLS;
    private final boolean[][] open;

    private MazeLayout(boolean[][] open) {
        this.open = open;
    }

    public static MazeLayout generate() {
        return generate(SEED);
    }

    public static MazeLayout generate(long seed) {
        int cells = CELLS, size = cells * 2 + 1;
        boolean[][] open = new boolean[size][size];
        Random rnd = new Random(seed);
        ArrayDeque<int[]> stack = new ArrayDeque<>();
        open[1][1] = true;
        stack.push(new int[]{1, 1});
        int[][] dirs = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};
        while (!stack.isEmpty()) {
            int[] c = stack.peek();
            java.util.List<int[]> nb = new java.util.ArrayList<>();
            for (int[] d : dirs) {
                int nx = c[0] + d[0], nz = c[1] + d[1];
                if (nx > 0 && nz > 0 && nx < size - 1 && nz < size - 1 && !open[nx][nz]) nb.add(new int[]{nx, nz, d[0] / 2, d[1] / 2});
            }
            if (nb.isEmpty()) { stack.pop(); continue; }
            int[] n = nb.get(rnd.nextInt(nb.size()));
            open[c[0] + n[2]][c[1] + n[3]] = true;
            open[n[0]][n[1]] = true;
            stack.push(new int[]{n[0], n[1]});
        }
        open[0][1] = true;                  // entrance (west)
        open[size - 1][size - 2] = true;    // exit (east)
        return new MazeLayout(open);
    }

    public boolean open(int i, int j) {
        return i >= 0 && j >= 0 && i < SIZE && j < SIZE && open[i][j];
    }

    /** Grid square of a local block coordinate (blocks from the anchor), or -1 outside. */
    public static int grid(int local) {
        return local < 0 || local >= SIZE * 2 ? -1 : local / 2;
    }

    public int neighbours(int i, int j) {
        int n = 0;
        if (open(i + 1, j)) n++;
        if (open(i - 1, j)) n++;
        if (open(i, j + 1)) n++;
        if (open(i, j - 1)) n++;
        return n;
    }

    /** Cells (odd i and j) with a single way out, except the goal. Each is {i, j}. */
    public List<int[]> deadEnds() {
        List<int[]> out = new ArrayList<>();
        for (int i = 1; i < SIZE; i += 2) {
            for (int j = 1; j < SIZE; j += 2) {
                if (open[i][j] && !(i == GOAL && j == GOAL) && neighbours(i, j) == 1) out.add(new int[]{i, j});
            }
        }
        return out;
    }

    /** Walking distance in grid squares from the entrance to every square (-1 = unreachable). */
    public int[][] distances() {
        int[][] d = new int[SIZE][SIZE];
        for (int[] row : d) java.util.Arrays.fill(row, -1);
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        d[0][1] = 0;
        queue.add(new int[]{0, 1});
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            for (int[] s : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int i = c[0] + s[0], j = c[1] + s[1];
                if (open(i, j) && d[i][j] < 0) {
                    d[i][j] = d[c[0]][c[1]] + 1;
                    queue.add(new int[]{i, j});
                }
            }
        }
        return d;
    }

    /**
     * {@code count} dead ends for one run, spread over the maze: shuffled, then each new one at least 8 grid squares
     * (Manhattan) from those already chosen when possible.
     */
    public List<int[]> pick(int count, Random random) {
        List<int[]> pool = deadEnds();
        Collections.shuffle(pool, random);
        List<int[]> chosen = new ArrayList<>();
        for (int spread = 8; spread >= 0 && chosen.size() < count; spread -= 4) {
            for (int[] c : pool) {
                if (chosen.size() >= count) break;
                if (chosen.contains(c)) continue;
                boolean far = true;
                for (int[] o : chosen) far &= Math.abs(o[0] - c[0]) + Math.abs(o[1] - c[1]) >= spread;
                if (far) chosen.add(c);
            }
        }
        return chosen;
    }
}
