package ro.nibiru.events.life;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import org.bukkit.Location;
import org.bukkit.block.Block;

/** Full, dry floors only. Check all columns touched by a 0.6-wide mannequin, including seams. */
public final class Walkable {
    private Walkable() {}

    record Step(int x, int y, int z) {
        int distance() { return x*x + y*y + z*z; }
    }

    private static final List<Step> STEPS = steps();

    private static List<Step> steps() {
        var result = new ArrayList<Step>();
        for (int y : new int[]{0, -1, 1})
            for (int x = -4; x <= 4; x++)
                for (int z = -4; z <= 4; z++)
                    result.add(new Step(x,y,z));
        result.sort(Comparator.comparingInt(Step::distance));
        return result;
    }

    static Optional<Step> nearest(Predicate<Step> valid) {
        return STEPS.stream().filter(valid).findFirst();
    }

    static boolean clear(boolean floor, boolean feet, boolean head, boolean hazard) {
        return floor && feet && head && !hazard;
    }

    private static boolean empty(Block b) {
        return b.isPassable() && !b.isLiquid() && b.getCollisionShape().getBoundingBoxes().isEmpty()
                && switch (b.getType()) {
                    case FIRE, SOUL_FIRE, SWEET_BERRY_BUSH, WITHER_ROSE, POWDER_SNOW, NETHER_PORTAL -> false;
                    default -> !(b.getBlockData() instanceof org.bukkit.block.data.Waterlogged w && w.isWaterlogged());
                };
    }

    public static boolean valid(Location at) {
        var world = at.getWorld();
        int y = at.getBlockY();
        if (Math.abs(at.getY()-y) > .001 || y <= world.getMinHeight() || y+1 >= world.getMaxHeight()) return false;
        for (int x = (int)Math.floor(at.getX()-.3); x <= (int)Math.floor(at.getX()+.3); x++) {
            for (int z = (int)Math.floor(at.getZ()-.3); z <= (int)Math.floor(at.getZ()+.3); z++) {
                Block floor = world.getBlockAt(x,y-1,z);
                boolean full = floor.getCollisionShape().getBoundingBoxes().stream().anyMatch(box ->
                        box.getMinX() <= 0 && box.getMaxX() >= 1 && box.getMinZ() <= 0 && box.getMaxZ() >= 1
                                && box.getMaxY() == 1);
                if (!clear(full, empty(world.getBlockAt(x,y,z)), empty(world.getBlockAt(x,y+1,z)),
                        switch (floor.getType()) {
                            case MAGMA_BLOCK, CACTUS, CAMPFIRE, SOUL_CAMPFIRE, POWDER_SNOW -> true;
                            default -> false;
                        })) return false;
            }
        }
        return true;
    }

    public static Optional<Location> near(Location at, Predicate<Location> available) {
        if (valid(at) && available.test(at)) return Optional.of(at);
        Location base = at.toBlockLocation().add(.5,0,.5);
        return nearest(step -> {
            Location test = base.clone().add(step.x,step.y,step.z);
            return valid(test) && available.test(test);
        }).map(step -> base.add(step.x,step.y,step.z));
    }

    static boolean segment(Location a, Location b) {
        if (a.getY() != b.getY() || a.distanceSquared(b) > 64) return false;
        int n = Math.max(1, (int)Math.ceil(a.distance(b)*10));
        var delta = b.toVector().subtract(a.toVector()).multiply(1.0/n);
        Location point = a.clone();
        for (int i=0; i<n; i++) if (!valid(point.add(delta))) return false;
        return true;
    }
}
