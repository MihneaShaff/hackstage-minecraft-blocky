package ro.nibiru.events.activation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import ro.nibiru.events.life.Walkable;
import ro.nibiru.events.util.Frames;

/**
 * Checks a brand stand on the live world ({@code /ne brands check}): the booth footprint, the game area in front of
 * it and the space for a small crowd must be open, on solid ground, and reachable on foot from the stand's route
 * sign. All rectangles are in the stand's frame [right, forward], so they follow the anchor. Format: docs/BRAND-EXPERIENCES.md.
 */
public final class StandCheck {

    /** A rectangle in the stand's frame: right from..to, forward from..to (blocks), and the clear height it needs. */
    record Area(String name, int right0, int right1, int forward0, int forward1, int height, boolean walk) {
    }

    /** The booth model (7 wide, 3 deep, 5 high) with its back wall; the game area; the crowd behind the players. */
    static final List<Area> AREAS = List.of(
            new Area("stand", -3, 3, -3, 0, 5, false),
            new Area("joc", -3, 3, 1, 4, 2, true),
            new Area("public", -4, 4, 5, 8, 2, true));

    public record Problem(String area, int x, int y, int z, String what) {
        public String text() {
            return area + " " + x + " " + y + " " + z + ": " + what;
        }
    }

    /** Result for one stand. {@code approach} = blocks walked from the route sign, -1 when there is no way. */
    public record Report(List<Problem> problems, int approach, Location from, Location suggestion) {
        public boolean ok() {
            return problems.isEmpty() && approach >= 0;
        }
    }

    private StandCheck() {
    }

    public static Report check(Location base, Location sign) {
        List<Problem> problems = problems(base, Integer.MAX_VALUE);
        int approach = sign == null ? 0 : approach(base, sign);
        Location suggestion = problems.isEmpty() ? null : nearestClear(base, 16).orElse(null);
        return new Report(problems, approach, sign, suggestion);
    }

    /** Problems of a stand at {@code base}, stopping after {@code limit}. */
    static List<Problem> problems(Location base, int limit) {
        List<Problem> out = new ArrayList<>();
        World world = base.getWorld();
        int y = base.getBlockY();
        for (Area area : AREAS) {
            for (int r = area.right0(); r <= area.right1(); r++) {
                for (int f = area.forward0(); f <= area.forward1(); f++) {
                    Location at = Frames.offset(base, r, 0, f);
                    int x = at.getBlockX(), z = at.getBlockZ();
                    String what = cell(world, x, y, z, area.height(), area.walk());
                    if (what != null) {
                        out.add(new Problem(area.name(), x, y, z, what));
                        if (out.size() >= limit) {
                            return out;
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Null when the column is fine: solid ground below, nothing solid from the feet up to {@code height}. */
    static String cell(World world, int x, int y, int z, int height, boolean walk) {
        Block floor = world.getBlockAt(x, y - 1, z);
        if (!fullTop(floor)) {
            return "fara podea solida (" + name(floor) + ")";
        }
        if (walk && hazard(floor)) {
            return "podea periculoasa (" + name(floor) + ")";
        }
        for (int h = 0; h < height; h++) {
            Block b = world.getBlockAt(x, y + h, z);
            if (!b.isPassable() || b.isLiquid() || !b.getCollisionShape().getBoundingBoxes().isEmpty()) {
                return "bloc la " + (h == 0 ? "picioare" : h == 1 ? "cap" : "inaltimea " + h) + " (" + name(b) + ")";
            }
        }
        return null;
    }

    private static boolean fullTop(Block floor) {
        return floor.getCollisionShape().getBoundingBoxes().stream().anyMatch(box -> box.getMinX() <= 0
                && box.getMaxX() >= 1 && box.getMinZ() <= 0 && box.getMaxZ() >= 1 && box.getMaxY() == 1);
    }

    private static boolean hazard(Block floor) {
        return switch (floor.getType()) {
            case MAGMA_BLOCK, CACTUS, CAMPFIRE, SOUL_CAMPFIRE, POWDER_SNOW, SLIME_BLOCK, HONEY_BLOCK -> true;
            default -> false;
        };
    }

    private static String name(Block b) {
        return b.getType().getKey().getKey();
    }

    /**
     * Walks (4 directions, steps of one block up or down) from the route sign to the crowd area. Returns the number of
     * blocks walked, or -1 when the crowd area can't be reached within {@code 96} blocks of the stand.
     */
    static int approach(Location base, Location sign) {
        if (sign.getWorld() != base.getWorld() || sign.distanceSquared(base) > 96 * 96) {
            return -1;
        }
        World world = base.getWorld();
        Set<Long> goal = new HashSet<>();
        for (int r = -4; r <= 4; r++) {
            for (int f = 1; f <= 8; f++) {
                Location at = Frames.offset(base, r, 0, f);
                goal.add(key(at.getBlockX(), at.getBlockZ()));
            }
        }
        int minX = Math.min(base.getBlockX(), sign.getBlockX()) - 24, maxX = Math.max(base.getBlockX(), sign.getBlockX()) + 24;
        int minZ = Math.min(base.getBlockZ(), sign.getBlockZ()) - 24, maxZ = Math.max(base.getBlockZ(), sign.getBlockZ()) + 24;
        Optional<Location> start = Walkable.near(sign.toBlockLocation().add(.5, 0, .5), l -> true);
        if (start.isEmpty()) {
            return -1;
        }
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        Location s = start.get();
        queue.add(new int[]{s.getBlockX(), s.getBlockY(), s.getBlockZ(), 0});
        seen.add(key(s.getBlockX(), s.getBlockZ()));
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty() && seen.size() < 40_000) {
            int[] c = queue.poll();
            if (goal.contains(key(c[0], c[2]))) {
                return c[3];
            }
            for (int[] d : dirs) {
                int x = c[0] + d[0], z = c[2] + d[1];
                if (x < minX || x > maxX || z < minZ || z > maxZ || !seen.add(key(x, z))) {
                    continue;
                }
                for (int dy : new int[]{0, 1, -1}) {
                    if (Walkable.valid(new Location(world, x + .5, c[1] + dy, z + .5))) {
                        queue.add(new int[]{x, c[1] + dy, z, c[3] + 1});
                        break;
                    }
                }
            }
        }
        return -1;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /** The nearest stand position (same facing, same height or one block up or down) with no problems. */
    static Optional<Location> nearestClear(Location base, int radius) {
        Location center = base.toBlockLocation().add(.5, 0, .5);
        center.setYaw(base.getYaw());
        for (int ring = 1; ring <= radius; ring++) {
            Location best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    for (int dy : new int[]{0, 1, -1}) {
                        Location test = center.clone().add(dx, dy, dz);
                        if (problems(test, 1).isEmpty()) {
                            double d = dx * dx + dz * dz + dy * dy;
                            if (d < bestDistance) {
                                bestDistance = d;
                                best = test;
                            }
                            break;
                        }
                    }
                }
            }
            if (best != null) {
                return Optional.of(best);
            }
        }
        return Optional.empty();
    }
}
