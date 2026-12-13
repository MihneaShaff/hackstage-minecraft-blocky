package ro.nibiru.core.service.path;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Block states as {@link Shape}s, each worked out once. Asking the server for a collision shape needs the main thread,
 * reading the ones already known does not.
 */
final class BlockShapes {

    private final Map<BlockData, Shape> known = new ConcurrentHashMap<>();

    Shape get(BlockData data) {
        return known.get(data);
    }

    int size() {
        return known.size();
    }

    /** Main thread. {@code at}: any place in a loaded chunk. */
    void learn(BlockData data, Location at) {
        known.computeIfAbsent(data, d -> shape(d, at));
    }

    private static Shape shape(BlockData data, Location at) {
        Material type = data.getMaterial();
        if (type.isAir()) return Shape.AIR;
        int flags = 0;
        if (data instanceof Waterlogged w && w.isWaterlogged() || inside(type)) flags |= Shape.FORBIDDEN;
        if (hurts(type)) flags |= Shape.HURTS;
        boolean opens = Tag.FENCE_GATES.isTagged(type) || Tag.DOORS.isTagged(type) && type != Material.IRON_DOOR;
        List<double[]> boxes = new ArrayList<>();
        if (opens) {
            flags |= Shape.DOOR;
        } else {
            for (BoundingBox b : data.getCollisionShape(at).getBoundingBoxes()) {
                boxes.add(new double[]{b.getMinX(), b.getMinY(), b.getMinZ(), b.getMaxX(), b.getMaxY(), b.getMaxZ()});
            }
        }
        double cost = cost(type);
        if (boxes.isEmpty() && flags == 0) return Shape.AIR;
        if (boxes.size() == 1 && flags == 0 && cost == 1 && full(boxes.getFirst())) return Shape.FULL;
        return new Shape(boxes, flags, cost);
    }

    private static boolean full(double[] b) {
        return b[0] <= 0 && b[1] <= 0 && b[2] <= 0 && b[3] >= 1 && b[4] == 1 && b[5] >= 1;
    }

    /** Nobody walks through these, even those without a collision box. */
    private static boolean inside(Material type) {
        return switch (type) {
            case WATER, LAVA, BUBBLE_COLUMN, SEAGRASS, TALL_SEAGRASS, KELP, KELP_PLANT, FIRE, SOUL_FIRE, COBWEB,
                 SWEET_BERRY_BUSH, WITHER_ROSE, POWDER_SNOW, NETHER_PORTAL, END_PORTAL, END_GATEWAY, MOVING_PISTON -> true;
            default -> false;
        };
    }

    private static boolean hurts(Material type) {
        return switch (type) {
            case MAGMA_BLOCK, CACTUS, CAMPFIRE, SOUL_CAMPFIRE, POINTED_DRIPSTONE -> true;
            default -> false;
        };
    }

    /** 1 = paving and everything built as a floor. Grass is passable, just not where people are led. */
    private static double cost(Material type) {
        return switch (type) {
            case GRASS_BLOCK, DIRT, COARSE_DIRT, ROOTED_DIRT, PODZOL, MYCELIUM, MOSS_BLOCK, PALE_MOSS_BLOCK, MUD, CLAY -> 1.8;
            case SAND, RED_SAND, GRAVEL, SUSPICIOUS_SAND, SOUL_SAND, SOUL_SOIL -> 1.4;
            case FARMLAND, SLIME_BLOCK, HONEY_BLOCK, SNOW -> 3;
            case BARRIER, LILY_PAD -> 6;
            default -> Tag.LEAVES.isTagged(type) ? 5 : type.getHardness() == 0 ? 3 : 1;
        };
    }
}
