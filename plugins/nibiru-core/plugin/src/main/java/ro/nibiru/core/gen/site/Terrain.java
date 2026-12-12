package ro.nibiru.core.gen.site;

import ro.nibiru.core.gen.site.SiteMap.T;
import ro.nibiru.core.gen.tex.Mix;
import ro.nibiru.core.gen.tex.Noise;
import ro.nibiru.core.gen.tex.Palettes;

import java.util.ArrayDeque;

import static ro.nibiru.core.gen.site.Draw.GROUND;
import static ro.nibiru.core.gen.site.SiteMap.MAX_X;
import static ro.nibiru.core.gen.site.SiteMap.MAX_Z;
import static ro.nibiru.core.gen.site.SiteMap.MIN_X;
import static ro.nibiru.core.gen.site.SiteMap.MIN_Z;

/**
 * Ground layer of the whole site, painted from the official map.
 * Follows docs/STYLE.md: clumped palettes, worn path centres, coarse-dirt lawn edges, kerbs,
 * shoreline gradient (dry sand → wet band → shallows → deep), plants in drifts, a diorama edge skirt.
 */
public final class Terrain {

    public static final int W = MAX_X - MIN_X + 1, H = MAX_Z - MIN_Z + 1;
    public static final int SEA_LEVEL = GROUND - 1; // water surface sits one below the promenade

    private final T[] grid = new T[W * H];
    /** Distance (4-connected) from each cell to the nearest cell of a different class group. */
    private final int[] edgeDist = new int[W * H];
    /** Distance from land cells to the sea, and from sea cells to land. */
    private final int[] seaDist = new int[W * H];

    public Terrain(SiteMap map) {
        for (int z = MIN_Z; z <= MAX_Z; z++)
            for (int x = MIN_X; x <= MAX_X; x++) {
                T t = map.classify(x, z);
                if (t == T.ACCENT) t = T.PAVING; // map icons/building art: paved plaza, zones build on top
                if (x > 262 && (t == T.PAVING || t == T.LINE || t == T.UNKNOWN)) t = x > 290 ? T.SEA : T.BEACH;
                if (x > 306 && t == T.BEACH) t = T.SEA; // the wreck icon / sea labels are water
                grid[i(x, z)] = t;
            }
        fillUnknown();
        despeckle();
        despeckle();
        bfs(edgeDist, (a, b) -> group(a) == group(b));
        bfs(seaDist, (a, b) -> (a == T.SEA) == (b == T.SEA));
    }

    /** Text and icon cells take the class of their nearest known neighbour (multi-source BFS). */
    private void fillUnknown() {
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int c = 0; c < grid.length; c++) if (grid[c] != T.UNKNOWN) q.add(c);
        int[] dx = {1, -1, 0, 0}, dz = {0, 0, 1, -1};
        while (!q.isEmpty()) {
            int c = q.poll(), cx = c % W, cz = c / W;
            for (int k = 0; k < 4; k++) {
                int nx = cx + dx[k], nz = cz + dz[k];
                if (nx < 0 || nz < 0 || nx >= W || nz >= H) continue;
                int n = nz * W + nx;
                if (grid[n] != T.UNKNOWN) continue;
                grid[n] = grid[c] == T.LINE ? T.PAVING : grid[c];
                q.add(n);
            }
        }
    }

    /** Majority filter: a cell whose class group covers < 8 of its 5×5 window takes the window's dominant class. */
    private void despeckle() {
        T[] next = grid.clone();
        int[] count = new int[T.values().length];
        for (int z = 2; z < H - 2; z++)
            for (int x = 2; x < W - 2; x++) {
                T self = grid[z * W + x];
                if (self == T.LINE) continue;
                java.util.Arrays.fill(count, 0);
                int same = 0;
                for (int dz = -2; dz <= 2; dz++)
                    for (int dx = -2; dx <= 2; dx++) {
                        T n = grid[(z + dz) * W + x + dx];
                        count[(n == T.LINE ? T.PAVING : n).ordinal()]++;
                        if (group(n) == group(self)) same++;
                    }
                if (same >= 8) continue;
                int best = 0;
                for (int k = 1; k < count.length; k++) if (count[k] > count[best]) best = k;
                next[z * W + x] = T.values()[best];
            }
        System.arraycopy(next, 0, grid, 0, grid.length);
    }

    private static int group(T t) {
        return switch (t) {
            case PAVING, ACCENT, LINE, UNKNOWN -> 0;
            case LAWN, TREE, OUTSIDE -> 1;
            case BEACH -> 2;
            case SEA -> 3;
        };
    }

    private interface Same {
        boolean test(T a, T b);
    }

    /** Multi-source BFS: cells with a 4-neighbour that is "not same" start at distance 1. */
    private void bfs(int[] dist, Same same) {
        ArrayDeque<Integer> q = new ArrayDeque<>();
        java.util.Arrays.fill(dist, Integer.MAX_VALUE);
        int[] dx = {1, -1, 0, 0}, dz = {0, 0, 1, -1};
        for (int z = 0; z < H; z++)
            for (int x = 0; x < W; x++) {
                T t = grid[z * W + x];
                for (int k = 0; k < 4; k++) {
                    int nx = x + dx[k], nz = z + dz[k];
                    if (nx < 0 || nz < 0 || nx >= W || nz >= H) continue;
                    if (!same.test(t, grid[nz * W + nx])) { dist[z * W + x] = 1; q.add(z * W + x); break; }
                }
            }
        while (!q.isEmpty()) {
            int c = q.poll(), cx = c % W, cz = c / W;
            for (int k = 0; k < 4; k++) {
                int nx = cx + dx[k], nz = cz + dz[k];
                if (nx < 0 || nz < 0 || nx >= W || nz >= H) continue;
                int n = nz * W + nx;
                if (dist[n] != Integer.MAX_VALUE || !same.test(grid[c], grid[n])) continue;
                dist[n] = dist[c] + 1;
                q.add(n);
            }
        }
    }

    private static int i(int x, int z) {
        return (z - MIN_Z) * W + (x - MIN_X);
    }

    public static boolean inside(int x, int z) {
        return x >= MIN_X && x <= MAX_X && z >= MIN_Z && z <= MAX_Z;
    }

    public T at(int x, int z) {
        return inside(x, z) ? grid[i(x, z)] : T.OUTSIDE;
    }

    public int edgeDist(int x, int z) {
        return inside(x, z) ? edgeDist[i(x, z)] : 0;
    }

    public int seaDist(int x, int z) {
        return inside(x, z) ? seaDist[i(x, z)] : 0;
    }

    // ------------------------------------------------------------------ painting

    private static final Mix LINE_INLAY = Mix.of("polished_andesite", 55, "light_gray_concrete", 45).clump(0.6, 5);
    private static final Mix KERB = Mix.of("polished_andesite", 70, "polished_tuff", 30).clump(0.5, 4);
    private static final String[] FLOWERS = {"poppy", "dandelion", "cornflower", "oxeye_daisy", "azure_bluet",
            "allium", "pink_tulip", "white_tulip", "lily_of_the_valley"};
    private static final String[] FACING = {"north", "east", "south", "west"};

    // Keep vegetation separate from the substrate. A later plaza may replace
    // soil and an object may occupy just the upper half of a tall plant.
    private final VoxelBuffer shoots = new VoxelBuffer();

    public void plant(VoxelBuffer out) {
        shoots.forEach((x,y,z,id) -> {
            if (y != GROUND+1 || !out.isEmpty(x,y,z) || !out.isEmpty(x,y+1,z)) return;
            String floor = out.get(x,GROUND,z);
            if (floor == null) return;
            String b = shoots.palette().get(id);
            if (at(x,z) == T.BEACH) {
                if (!floor.equals("minecraft:sand")) return;
            } else if (!floor.equals("minecraft:grass_block") && !floor.equals("minecraft:moss_block")
                    && !floor.endsWith("dirt") && !floor.endsWith("podzol")) return;
            out.set(x,y,z,b);
            out.set(x,y+1,z,shoots.get(x,y+1,z));
        });
    }

    public void paint(Out o) {
        for (int z = MIN_Z; z <= MAX_Z; z++)
            for (int x = MIN_X; x <= MAX_X; x++) column(o, x, z);
        skirt(o);
    }

    private void column(Out o, int x, int z) {
        T t = at(x, z);
        int ed = edgeDist(x, z);
        double r = Noise.hash(4242, x, z);
        switch (t) {
            case LINE -> {
                o.set(x, GROUND - 1, z, Palettes.SUB_STONE);
                o.set(x, GROUND, z, LINE_INLAY);
            }
            case PAVING -> {
                o.set(x, GROUND - 1, z, Palettes.SUB_STONE);
                if (ed == 1 && neighbourGroup(x, z, 1)) o.set(x, GROUND, z, KERB);
                else if (ed == 2 && neighbourGroupAtTwo(x,z)) {
                    boolean stud = Math.floorMod(x+z,12) == 0;
                    o.set(x,GROUND,z,stud ? "minecraft:ochre_froglight" : "minecraft:cut_sandstone");
                }
                else if (ed >= 6 && Noise.value(91, x, z, 13) > 0.72) o.set(x, GROUND, z, Palettes.PAVING_WORN);
                else o.set(x, GROUND, z, Palettes.PAVING);
            }
            case LAWN, OUTSIDE -> {
                o.set(x, GROUND - 1, z, Palettes.SUB_DIRT);
                boolean pathEdge = ed <= 2 && neighbourGroup(x, z, 0);
                o.set(x, GROUND, z, pathEdge ? Palettes.LAWN_EDGE : t == T.OUTSIDE ? Palettes.MEADOW : Palettes.LAWN);
                if (!pathEdge) plants(shoots, x, z, t == T.OUTSIDE ? 1.6 : 1.0);
            }
            case TREE -> {
                o.set(x, GROUND - 1, z, Palettes.SUB_DIRT);
                o.set(x, GROUND, z, Palettes.TREE_FLOOR);
                if (r < 0.18) shoots.set(x, GROUND + 1, z, "minecraft:leaf_litter[facing=" + FACING[(int) (r * 100) % 4]
                        + ",segment_amount=" + (1 + (int) (r * 40) % 4) + "]");
                else if (r < 0.26) shoots.set(x, GROUND + 1, z, "minecraft:fern");
            }
            case BEACH -> beach(o, x, z, r);
            case SEA -> sea(o, x, z, r);
            default -> {
            }
        }
    }

    /** True if any 4-neighbour belongs to class group {@code g}. */
    private boolean neighbourGroup(int x, int z, int g) {
        return group(at(x + 1, z)) == g || group(at(x - 1, z)) == g || group(at(x, z + 1)) == g || group(at(x, z - 1)) == g;
    }

    private boolean neighbourGroupAtTwo(int x, int z) {
        for (int d = 0; d < 4; d++) if (group(at(x + 2*Connect.DX[d], z + 2*Connect.DZ[d])) == 1) return true;
        return false;
    }

    private void plants(Out o, int x, int z, double density) {
        double r = Noise.hash(777, x, z);
        double drift = Noise.value(555, x, z, 11); // flower drifts, not confetti
        if (drift > 0.78 && r < 0.22 * density) {
            String f = FLOWERS[(int) (Noise.value(556, x, z, 23) * FLOWERS.length) % FLOWERS.length];
            if (Noise.hash(557, x, z) < 0.35)
                o.set(x, GROUND + 1, z, "minecraft:wildflowers[facing=" + FACING[(int) (r * 97) % 4] + ",flower_amount=" + (1 + (int) (r * 53) % 4) + "]");
            else o.set(x, GROUND + 1, z, "minecraft:" + f);
        } else if (r < 0.10 * density) {
            o.set(x, GROUND + 1, z, "minecraft:short_grass");
        } else if (r < 0.115 * density) {
            o.set(x, GROUND + 1, z, "minecraft:tall_grass[half=lower]");
            o.set(x, GROUND + 2, z, "minecraft:tall_grass[half=upper]");
        }
    }

    private void beach(Out o, int x, int z, double r) {
        int sd = seaDist(x, z);
        int top = sd <= 3 ? SEA_LEVEL : GROUND; // wet band slopes to the waterline
        o.set(x, top - 1, z, "minecraft:sandstone");
        o.set(x, top, z, sd <= 4 ? Palettes.WET_SAND : Palettes.BEACH);
        if (top < GROUND) o.set(x, GROUND, z, VoxelBuffer.AIR);
        if (sd > 8 && Noise.value(311, x, z, 7) > 0.66 && r < 0.3) {
            String p = r < 0.1 ? "minecraft:short_dry_grass" : r < 0.17 ? "minecraft:dead_bush" : null;
            if (p != null) shoots.set(x, top + 1, z, p);
            else {
                shoots.set(x, top + 1, z, "minecraft:tall_dry_grass");
            }
        }
    }

    private static int depth(int x, int z, int distance) {
        double shelf = Math.min(1, distance / 16.0) * (Noise.fbm(32,x,z,21)-.5)*5;
        return Math.max(1, Math.min(9, 1 + (int)(distance / 3.0 + shelf)));
    }

    private void sea(Out o, int x, int z, double r) {
        int d = seaDist(x, z);
        int depth = depth(x,z,d);
        int bed = SEA_LEVEL - depth;
        o.set(x, bed - 1, z, "minecraft:stone");
        o.set(x, bed, z, depth > 4 ? Palettes.DEEP_BED : Palettes.SEABED);
        for (int y = bed + 1; y <= SEA_LEVEL; y++) o.set(x, y, z, "minecraft:water");
        for (int y = SEA_LEVEL + 1; y <= GROUND + 2; y++) o.set(x, y, z, VoxelBuffer.AIR); // clean re-pastes
        if (depth >= 3 && depth <= 6 && Noise.fbm(918,x,z,9) > .72) {
            o.set(x,bed,z,"minecraft:prismarine");
            o.set(x,bed+1,z,r < .09 ? "minecraft:sea_lantern" : "minecraft:dark_prismarine");
            if (r > .78) o.set(x,bed+2,z,"minecraft:sea_pickle[pickles=3,waterlogged=true]");
        } else if (depth >= 2 && depth <= 4 && Noise.value(612, x, z, 5) > 0.6 && r < 0.5) {
            o.set(x, bed + 1, z, "minecraft:seagrass");
        } else if (depth > 5 && Noise.value(613, x, z, 6) > 0.7 && r < 0.4) {
            int len = 2 + (int) (r * 10) % (depth - 2);
            for (int y = bed + 1; y < bed + len; y++) o.set(x, y, z, "minecraft:kelp_plant");
            o.set(x, bed + len, z, "minecraft:kelp[age=25]");
        }
    }

    /** Diorama edge: the site reads as a cut slab of land floating in the void, layered soil then stone. */
    private void skirt(Out o) {
        for (int x = MIN_X; x <= MAX_X; x++) {
            skirtColumn(o, x, MIN_Z);
            skirtColumn(o, x, MAX_Z);
        }
        for (int z = MIN_Z; z <= MAX_Z; z++) {
            skirtColumn(o, MIN_X, z);
            skirtColumn(o, MAX_X, z);
        }
    }

    private void skirtColumn(Out o, int x, int z) {
        T t = at(x, z);
        int top = t == T.SEA ? SEA_LEVEL - depth(x,z,seaDist(x,z)) - 2 : GROUND - 2;
        if (t == T.SEA) {
            // Glass wall keeps the sea in (the edge of the diorama aquarium).
            for (int y = top + 2; y <= SEA_LEVEL; y++) o.set(x, y, z, "minecraft:light_blue_stained_glass");
        }
        for (int y = top; y >= GROUND - 9; y--) {
            int depth = top - y;
            String s = depth < 2 ? (t == T.BEACH || t == T.SEA ? "minecraft:sandstone" : "minecraft:dirt")
                    : depth < 4 ? (Noise.hash(9, x, y, z) < 0.5 ? "minecraft:coarse_dirt" : "minecraft:dirt")
                    : Noise.hash(10, x, y, z) < 0.25 ? "minecraft:tuff" : Noise.hash(11, x, y, z) < 0.3 ? "minecraft:andesite" : "minecraft:stone";
            o.set(x, y, z, s);
        }
    }
}
