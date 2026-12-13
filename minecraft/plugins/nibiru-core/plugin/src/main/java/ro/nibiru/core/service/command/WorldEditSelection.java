package ro.nibiru.core.service.command;

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.zone.Cuboid;

import java.util.Optional;

/** Reads a player's WorldEdit/FAWE selection. Only load this class when WorldEdit is enabled. */
final class WorldEditSelection {

    record Box(String world, Cuboid box) {
    }

    private WorldEditSelection() {
    }

    static Optional<Box> of(Player player) {
        LocalSession session = WorldEdit.getInstance().getSessionManager().get(BukkitAdapter.adapt(player));
        com.sk89q.worldedit.world.World world = session.getSelectionWorld();
        if (world == null) return Optional.empty();
        try {
            Region region = session.getSelection(world);
            BlockVector3 a = region.getMinimumPoint();
            BlockVector3 b = region.getMaximumPoint();
            return Optional.of(new Box(world.getName(), Cuboid.of(a.x(), a.y(), a.z(), b.x(), b.y(), b.z())));
        } catch (IncompleteRegionException e) {
            return Optional.empty();
        }
    }
}
