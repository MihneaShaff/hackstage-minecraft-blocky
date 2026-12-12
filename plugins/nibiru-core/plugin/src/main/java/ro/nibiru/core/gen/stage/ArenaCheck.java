package ro.nibiru.core.gen.stage;

import ro.nibiru.core.gen.site.Site;
import ro.nibiru.core.gen.site.VoxelBuffer;
import ro.nibiru.core.gen.zones.Arena;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static ro.nibiru.core.gen.zones.Arena.OX;
import static ro.nibiru.core.gen.zones.Kit.Y;

/** Offline geometry regression check. Run from the built core jar. No world or Bukkit required. */
public final class ArenaCheck {
    private record Pos(int x, int h, int z) {
        Pos shift(int dx, int dy, int dz) { return new Pos(x + dx, h + dy, z + dz); }
    }

    private final Site site = new Site(null);
    private final VoxelBuffer blocks = site.out;
    private final Set<Pos> reached = new HashSet<>();
    private int checks;

    private String at(Pos p) {
        String b = blocks.get(OX + p.x, Y + p.h, p.z);
        return b == null ? VoxelBuffer.AIR : b;
    }

    private boolean empty(Pos p) {
        return at(p).equals(VoxelBuffer.AIR);
    }

    private boolean clear(Pos p) {
        String b = at(p);
        return b.equals(VoxelBuffer.AIR) || b.contains("_door[") || b.contains("_fence_gate[")
                || b.contains("ladder[") || b.endsWith("_carpet");
    }

    private boolean floor(Pos p) {
        String b = at(p);
        return !clear(p) && !b.contains("pane") && !b.contains("_fence") && !b.contains("_wall")
                && !b.contains("iron_bars") && !b.contains("water[") && !b.contains("lantern[");
    }

    private static final int[][] DIRECTIONS = {{1,0}, {-1,0}, {0,1}, {0,-1}};

    private void walk() {
        ArrayDeque<Pos> q = new ArrayDeque<>();
        q.add(new Pos(0, 0, 40));
        while (!q.isEmpty()) {
            Pos p = q.remove();
            if (!reached.add(p)) continue;
            boolean ladder = at(p).contains("ladder[");
            if (ladder && clear(p.shift(0, 2, 0))) q.add(p.shift(0, 1, 0));
            for (int[] d : DIRECTIONS) {
                for (int dh = -1; dh <= 1; dh++) {
                    Pos n = p.shift(d[0], dh, d[1]);
                    if (!clear(n) || !clear(n.shift(0, 1, 0))) continue;
                    Pos below = n.shift(0, -1, 0);
                    if (!floor(below) && !at(n).contains("ladder[")) continue;
                    if (dh > 0 && (!clear(p.shift(0, 2, 0)) ||
                            !(at(below).contains("stairs[") || at(below).contains("slab[")
                              || at(p.shift(0, -1, 0)).contains("slab[") || ladder))) continue;
                    if (dh < 0 && !clear(n.shift(0, 2, 0))) continue;
                    q.add(n);
                }
            }
        }
        for (int[] p : new int[][]{
                {-4,3,80},{4,3,80},{-5,8,83},{5,8,83},{37,2,83},{-62,4,87},{62,4,87},
                {0,3,106},{0,5,129},{0,7,137},{-21,5,141},{21,5,141},{-21,0,148},{21,0,148},
                {-16,25,144},{16,25,144},{-42,18,141},{42,18,141},
                {-55,0,124},{-45,2,160},{-33,2,154},{-62,0,158},{-8,0,158},{12,0,154},
                {52,0,154},{62,0,158},{63,0,137},{63,0,146}})
            require(new Pos(p[0], p[1], p[2]));
        int doors = 0;
        for (int x = -73; x <= 73; x++) for (int z = 122; z <= 174; z++) {
            Pos p = new Pos(x, 0, z);
            String b = at(p);
            if (!b.contains("_door[")) continue;
            doors++;
            if (!at(p.shift(0, 1, 0)).equals(b.replace("lower", "upper"))) throw new AssertionError(p);
            require(p.shift(0, 0, b.contains("north") ? 2 : -2));
        }
        if (doors != 14) throw new AssertionError("Doors: " + doors);
        System.out.println(checks + " destinations, " + doors + " usable doors");
    }

    private void require(Pos p) {
        if (!reached.contains(p)) throw new AssertionError("Unreachable " + p + ": " + at(p));
        checks++;
    }

    private void supports() {
        Set<Pos> connected = new HashSet<>();
        ArrayDeque<Pos> q = new ArrayDeque<>();
        q.add(new Pos(0, -1, 40));
        while (!q.isEmpty()) {
            Pos p = q.remove();
            if (empty(p) || !connected.add(p)) continue;
            for (int[] d : DIRECTIONS) q.add(p.shift(d[0], 0, d[1]));
            q.add(p.shift(0, 1, 0));
            q.add(p.shift(0, -1, 0));
        }
        Set<Pos> floating = new HashSet<>();
        blocks.forEach((x,y,z,id) -> {
            Pos p = new Pos(x - OX, y - Y, z);
            if (!empty(p) && !connected.contains(p)) floating.add(p);
        });
        if (!floating.isEmpty()) throw new AssertionError("Detached: " + floating.size() + " "
                + floating.stream().limit(12).map(p -> p + at(p)).toList());
        if (blocks.minX() < -100 || blocks.maxX() > 70 || blocks.minZ() < 30 || blocks.maxZ() > 175)
            throw new AssertionError("Outside Arena A");
        System.out.printf("%d connected voxels, bounds [%d,%d] x [%d,%d] x [%d,%d]%n",
                connected.size(), blocks.minX(), blocks.maxX(), blocks.minY(), blocks.maxY(), blocks.minZ(), blocks.maxZ());
    }

    private void sightlines() {
        for (int x : new int[]{-4,4}) {
            for (int i = 0; i < 560; i++) {
                double t = i / 560.;
                Pos p = new Pos((int) Math.floor(.5 + x * (1-t)), (int) (4.62 + 4 * t), (int) (80.5 + 56 * t));
                if (!empty(p) && !at(p).contains("pressure_plate") && !at(p).contains("daylight_detector"))
                    throw new AssertionError("Sightline: " + p + at(p));
            }
        }
        System.out.println("Both operator sightlines clear");
    }

    public static void main(String[] args) {
        ArenaCheck test = new ArenaCheck();
        Arena.build(test.site);
        test.walk();
        test.sightlines();
        test.supports();
    }
}
