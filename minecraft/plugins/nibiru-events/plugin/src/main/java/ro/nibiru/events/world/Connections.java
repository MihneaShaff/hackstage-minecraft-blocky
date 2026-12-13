package ro.nibiru.events.world;

import java.util.Iterator;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.data.type.Gate;
import org.bukkit.block.data.type.Wall;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.util.Text;

/**
 * Connects glass panes, iron bars, fences and walls across the resort ({@code /ne blocks connect}). The site generator
 * and the overlays place blocks without block updates, so these blocks keep the state they were written with and
 * stand as lone posts next to each other. This recomputes their sides the way vanilla does when a block is placed by
 * hand. Only loaded or generated chunks are touched; nothing else changes.
 */
public final class Connections {

    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
    private static final int MIN_Y = 60, MAX_Y = 200, PER_TICK = 3;

    private final Plugin plugin;
    private BukkitTask task;
    private int total, done, changed;

    public Connections(Plugin plugin) {
        this.plugin = plugin;
    }

    public boolean busy() {
        return task != null;
    }

    public String status() {
        return busy() ? "conectare: " + done + "/" + total + " chunkuri, " + changed + " blocuri" : "conectare: liber";
    }

    public boolean run(World world, CommandSender who) {
        if (busy()) return false;
        List<long[]> all = BiomePainter.chunks();
        Iterator<long[]> next = all.iterator();
        total = all.size();
        done = 0;
        changed = 0;
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (int i = 0; i < PER_TICK && next.hasNext(); i++) {
                long[] c = next.next();
                done++;
                int cx = (int) c[0], cz = (int) c[1];
                if (!world.isChunkGenerated(cx, cz)) continue;
                changed += connect(world.getChunkAt(cx, cz));
            }
            if (!next.hasNext()) {
                task.cancel();
                task = null;
                who.sendMessage(Text.mm("<green>Am conectat " + changed + " geamuri, bare, garduri si ziduri.</green>"));
            }
        }, 1, 1);
        return true;
    }

    /** Fixes every connectable block of one chunk; returns how many changed. */
    static int connect(Chunk chunk) {
        var snap = chunk.getChunkSnapshot(false, false, false);
        int count = 0;
        World world = chunk.getWorld();
        int top = Math.min(MAX_Y, world.getMaxHeight() - 1);
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                for (int y = MIN_Y; y <= top; y++) {
                    Material m = snap.getBlockType(x, y, z);
                    if (!connectable(m)) continue;
                    Block b = chunk.getBlock(x, y, z);
                    BlockData data = b.getBlockData();
                    BlockData fixed = shape(b, data);
                    if (fixed != null && !fixed.equals(data)) {
                        b.setBlockData(fixed, false);
                        count++;
                    }
                }
        return count;
    }

    static boolean pane(Material m) {
        String n = m.name();
        return n.endsWith("_PANE") || n.endsWith("_BARS");
    }

    static boolean connectable(Material m) {
        return pane(m) || Tag.FENCES.isTagged(m) || Tag.WALLS.isTagged(m);
    }

    private static BlockData shape(Block b, BlockData data) {
        BlockData copy = data.clone();
        Material self = b.getType();
        if (copy instanceof Wall wall) {
            boolean[] on = new boolean[4];
            Material above = b.getRelative(BlockFace.UP).getType();
            boolean tall = above.isSolid() && !Tag.WALLS.isTagged(above);
            for (int i = 0; i < 4; i++) {
                on[i] = attaches(self, b.getRelative(SIDES[i]), SIDES[i]);
                wall.setHeight(SIDES[i], !on[i] ? Wall.Height.NONE : tall ? Wall.Height.TALL : Wall.Height.LOW);
            }
            boolean straight = on[0] && on[2] && !on[1] && !on[3] || on[1] && on[3] && !on[0] && !on[2];
            wall.setUp(!straight || Tag.WALLS.isTagged(above) || above.name().endsWith("_TORCH") || above.name().endsWith("LANTERN"));
            return wall;
        }
        if (copy instanceof MultipleFacing facing) {
            for (BlockFace f : SIDES) if (facing.getAllowedFaces().contains(f)) facing.setFace(f, attaches(self, b.getRelative(f), f));
            return facing;
        }
        return null;
    }

    /** Whether a pane, bar, fence or wall of type {@code self} joins the block on side {@code side}. */
    static boolean attaches(Material self, Block other, BlockFace side) {
        Material m = other.getType();
        if (m.isAir()) return false;
        boolean selfPane = pane(self), selfFence = Tag.FENCES.isTagged(self), selfWall = Tag.WALLS.isTagged(self);
        if (selfPane && (pane(m) || Tag.WALLS.isTagged(m))) return true;
        if (selfWall && (Tag.WALLS.isTagged(m) || pane(m))) return true;
        if (selfFence && Tag.FENCES.isTagged(m))
            return Tag.WOODEN_FENCES.isTagged(self) == Tag.WOODEN_FENCES.isTagged(m);
        if ((selfFence || selfWall) && Tag.FENCE_GATES.isTagged(m) && other.getBlockData() instanceof Gate gate) {
            BlockFace g = gate.getFacing();
            boolean gateAlongX = g == BlockFace.NORTH || g == BlockFace.SOUTH;
            return gateAlongX == (side == BlockFace.EAST || side == BlockFace.WEST);
        }
        if (exception(m)) return false;
        return other.getBlockData().isFaceSturdy(side.getOppositeFace(), BlockSupport.FULL);
    }

    /** Blocks vanilla never connects to even though their faces are full. */
    private static boolean exception(Material m) {
        return Tag.LEAVES.isTagged(m) || Tag.SHULKER_BOXES.isTagged(m) || m == Material.BARRIER || m == Material.PUMPKIN
                || m == Material.CARVED_PUMPKIN || m == Material.JACK_O_LANTERN || m == Material.MELON;
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
    }
}
