package ro.nibiru.core.gen;

import ro.nibiru.core.api.path.PathFinder;
import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.WorldEditException;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.BlockArrayClipboard;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.BuiltInClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardWriter;
import com.sk89q.worldedit.function.operation.ForwardExtentCopy;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.session.ClipboardHolder;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** WorldEdit glue: canvas → clipboard → .schem, backups and pastes. Only loaded when WorldEdit/FAWE is enabled. */
final class StructureService {

    record Result(File schematic, File backup, int changed) {}

    private StructureService() {
    }

    static File schematicsDir() {
        Plugin we = Bukkit.getPluginManager().getPlugin("FastAsyncWorldEdit");
        if (we == null || !we.isEnabled()) we = Bukkit.getPluginManager().getPlugin("WorldEdit");
        File dir = new File(we.getDataFolder(), "schematics");
        dir.mkdirs();
        return dir;
    }

    /** Clipboard whose origin (0,0,0) is the structure's local origin; front faces north. */
    static Clipboard toClipboard(Canvas c) {
        CuboidRegion region = new CuboidRegion(
                BlockVector3.at(-c.maxX(), c.minH(), -c.maxD()),
                BlockVector3.at(-c.minX(), c.maxH(), -c.minD()));
        BlockArrayClipboard clipboard = new BlockArrayClipboard(region);
        clipboard.setOrigin(BlockVector3.ZERO);
        java.util.Map<String, com.sk89q.worldedit.world.block.BlockState> states = new java.util.HashMap<>();
        c.forEach((x, h, d, id) -> clipboard.setBlock(BlockVector3.at(-x, h, -d),
                states.computeIfAbsent(id, k -> BukkitAdapter.adapt(Bukkit.createBlockData(k)))));
        return clipboard;
    }

    static File save(Clipboard clipboard, String name) throws IOException {
        File file = new File(schematicsDir(), name + ".schem");
        try (ClipboardWriter writer = BuiltInClipboardFormat.SPONGE_V3_SCHEMATIC.getWriter(new FileOutputStream(file))) {
            writer.write(clipboard);
        }
        return file;
    }

    static File saveOnly(Canvas canvas, String name) throws IOException {
        return save(toClipboard(canvas), name);
    }

    /**
     * Saves the generated schematic, backs up the target area (restore with {@code //schem load <backup>} then
     * {@code //paste -o}), then pastes without overwriting existing blocks with air.
     */
    static Result paste(Canvas canvas, String name, World world, int x, int y, int z, Player player) throws IOException, WorldEditException {
        return paste(canvas, name, world, x, y, z, player, false);
    }

    /** Fixed world plan. Write explicitly requested air and leave all unmentioned positions untouched. */
    static Result pasteExplicit(Canvas canvas, String name, World world, Player player) throws IOException, WorldEditException {
        return paste(canvas, name, world, 0, 0, 0, player, true);
    }

    private static Result paste(Canvas canvas, String name, World world, int x, int y, int z, Player player,
                                boolean explicit) throws IOException, WorldEditException {
        Clipboard clipboard = toClipboard(canvas);
        File schematic = save(clipboard, name);
        BlockVector3 to = BlockVector3.at(x, y, z);
        com.sk89q.worldedit.world.World weWorld = BukkitAdapter.adapt(world);

        CuboidRegion target = new CuboidRegion(weWorld,
                clipboard.getRegion().getMinimumPoint().add(to),
                clipboard.getRegion().getMaximumPoint().add(to));
        BlockArrayClipboard backup = new BlockArrayClipboard(target);
        backup.setOrigin(to);
        try (EditSession read = WorldEdit.getInstance().newEditSession(weWorld)) {
            ForwardExtentCopy copy = new ForwardExtentCopy(read, target, backup, target.getMinimumPoint());
            copy.setCopyingEntities(false);
            Operations.complete(copy);
        }
        File backupFile = save(backup, name + "-before-" + System.currentTimeMillis() / 1000);

        var builder = WorldEdit.getInstance().newEditSessionBuilder().world(weWorld);
        if (player != null) builder.actor(BukkitAdapter.adapt(player));
        Result result;
        try (EditSession edit = builder.build()) {
            if (explicit) {
                for (BlockVector3 pos : clipboard.getRegion()) {
                    if (canvas.has(-pos.x(), pos.y(), -pos.z())) edit.setBlock(pos, clipboard.getBlock(pos));
                }
            } else {
                Operations.complete(new ClipboardHolder(clipboard).createPaste(edit).to(to).ignoreAirBlocks(true).build());
            }
            if (player != null) {
                WorldEdit.getInstance().getSessionManager().get(BukkitAdapter.adapt(player)).remember(edit);
            }
            result = new Result(schematic, backupFile, edit.getBlockChangeCount());
        }
        BlockVector3 low = target.getMinimumPoint(), high = target.getMaximumPoint();
        PathFinder.find().ifPresent(p -> p.changed(world, low.x(), low.z(), high.x(), high.z()));
        return result;
    }
}
