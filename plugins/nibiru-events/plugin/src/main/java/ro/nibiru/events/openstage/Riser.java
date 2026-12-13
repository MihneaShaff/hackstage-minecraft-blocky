package ro.nibiru.events.openstage;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ro.nibiru.events.util.Frames;

import java.util.HashMap;
import java.util.Map;

/**
 * A step behind the DJ console, which is taller than a player. Only the performer's client gets the blocks, so nothing is built in
 * the world; the server sees the player in the air, so they may "fly" for that time (and {@link OpenStageService} refuses to let them).
 */
final class Riser {

    private static final BlockData STEP = Material.BARRIER.createBlockData();

    private final Player player;
    private final Map<Location, BlockData> blocks = new HashMap<>();
    private final double top;
    private int tick;
    private final boolean flight;

    /** @param mark on the deck, facing the audience */
    Riser(Player player, Location mark, int rise) {
        this.player = player;
        this.flight = player.getAllowFlight();
        this.top = mark.getBlockY() + rise;
        Vector right = Frames.right(mark.getYaw());
        Vector forward = Frames.forward(mark.getYaw());
        for (int y = 0; y < rise; y++) for (int r = -2; r <= 2; r++) for (int f = -1; f <= 1; f++) {
            Location at = mark.clone().add(right.clone().multiply(r)).add(forward.clone().multiply(f)).add(0, y, 0);
            if (at.getBlock().isPassable()) blocks.put(cell(at), STEP);
        }
        player.setAllowFlight(true);
        player.sendMultiBlockChange(blocks);
    }

    /** Again and again: right after the teleport and when a chunk loads again the client forgets them. */
    void tick() {
        tick++;
        if (tick > 20 && tick % 10 != 0) return;
        Location at = player.getLocation();
        if (at.getY() < top - 0.1 && blocks.containsKey(cell(at))) { // inside the step, the client would push them out sideways
            at.setY(top);
            player.teleport(at);
        }
        player.sendMultiBlockChange(blocks);
    }

    void remove() {
        blocks.keySet().forEach(at -> player.sendBlockChange(at, at.getBlock().getBlockData()));
        player.setAllowFlight(flight);
    }

    /** The block's corner without the direction, which would count in equals. */
    private static Location cell(Location at) {
        return new Location(at.getWorld(), at.getBlockX(), at.getBlockY(), at.getBlockZ());
    }

    /** After a crash the player file may still say that they may fly. */
    static void reset(Player player) {
        if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) player.setAllowFlight(false);
    }
}
