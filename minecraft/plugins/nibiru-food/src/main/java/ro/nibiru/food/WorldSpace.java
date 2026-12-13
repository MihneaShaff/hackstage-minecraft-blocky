package ro.nibiru.food;

import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;

/** The real blocks, for {@link Grid}. What is not loaded is solid, so a route never loads chunks. */
record WorldSpace(World world, boolean load) implements Grid.Space {
    private static final double[][] EMPTY = {}, SOLID = {{0, 0, 0, 1, 1, 1}};

    @Override
    public double[][] boxes(int x, int y, int z) {
        if (!load && !world.isChunkLoaded(x >> 4, z >> 4)) return SOLID;
        Block block = world.getBlockAt(x, y, z);
        if (block.getType().isAir() || Place.doorway(block.getType())) return EMPTY;
        return block.getCollisionShape().getBoundingBoxes().stream().map(b -> new double[]{b.getMinX(), b.getMinY(),
                b.getMinZ(), b.getMaxX(), b.getMaxY(), b.getMaxZ()}).toArray(double[][]::new);
    }

    @Override
    public boolean stairs(int x, int y, int z) {
        return (load || world.isChunkLoaded(x >> 4, z >> 4)) && Tag.STAIRS.isTagged(world.getBlockAt(x, y, z).getType());
    }

    @Override
    public boolean bad(int x, int y, int z) {
        if (!load && !world.isChunkLoaded(x >> 4, z >> 4)) return true;
        Block block = world.getBlockAt(x, y, z);
        return block.isLiquid() || switch (block.getType()) {
            case FIRE, SOUL_FIRE, CACTUS, MAGMA_BLOCK, CAMPFIRE, SOUL_CAMPFIRE, POWDER_SNOW, SWEET_BERRY_BUSH, WITHER_ROSE,
                 COBWEB -> true;
            default -> false;
        };
    }
}
