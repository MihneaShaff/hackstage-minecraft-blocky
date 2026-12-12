package ro.nibiru.events.rides;

import io.papermc.paper.entity.TeleportFlag;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.util.Props;

/**
 * A ride seat: a block display the rider sits on (the passenger's hips are at the display position), moved by
 * teleporting it every tick with its passenger; the client interpolates over two ticks, so it glides. The body
 * block (horse, chair, car, cabin) is the display itself; extra parts (poles, chains) follow it. Hidden by
 * default and shown to the audience, like every ride prop.
 */
final class Seat {
    static final String TAG = "rides";

    final BlockDisplay mount;
    final List<BlockDisplay> parts = new ArrayList<>();
    Player rider;
    /** Set while the ride itself takes the rider off, so the dismount listener lets it through. */
    boolean ending;

    Seat(Location at, String block, Vector3f scale, Vector3f offset) {
        mount = spawn(at, block, scale, offset);
    }

    static BlockDisplay spawn(Location at, String block, Vector3f scale, Vector3f offset) {
        BlockData data = Bukkit.createBlockData(block == null ? "minecraft:air" : block);
        return at.getWorld().spawn(at, BlockDisplay.class, d -> {
            Props.tag(d, TAG);
            d.setVisibleByDefault(false);
            d.setBlock(data);
            d.setTeleportDuration(2);
            d.setInterpolationDuration(2);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(offset, new Quaternionf(), scale, new Quaternionf()));
        });
    }

    BlockDisplay part(Location at, String block, Vector3f scale, Vector3f offset) {
        var part = spawn(at, block, scale, offset);
        parts.add(part);
        return part;
    }

    boolean mount(RidesService service, Player player) {
        service.reveal(mount, player);
        player.setFlying(false);
        if (!mount.addPassenger(player)) return false;
        rider = player;
        return true;
    }

    /** True while the rider is still seated on this display. */
    boolean seated() {
        return rider != null && rider.isOnline() && !rider.isDead() && mount.isValid()
                && mount.equals(rider.getVehicle());
    }

    void move(Location at) {
        mount.teleport(at, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        if (rider != null) rider.setFallDistance(0);
    }

    static void move(Display display, Location at) {
        display.teleport(at);
    }

    /**
     * Turns and stretches a display so its unit block runs from the display position along {@code direction}
     * for {@code length} blocks, {@code width} wide and centred on that line (chains, poles).
     */
    static void beam(Display display, Vector3f direction, float length, float width) {
        var rotation = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f(direction).normalize());
        var scale = new Vector3f(width, length, width);
        var offset = rotation.transform(new Vector3f(-width / 2, 0, -width / 2));
        display.setInterpolationDelay(0);
        display.setTransformation(new Transformation(offset, rotation, scale, new Quaternionf()));
    }

    /** Takes the rider off (if still seated) and removes every entity of the seat. Returns the rider or null. */
    Player remove() {
        ending = true;
        Player was = rider;
        if (was != null && mount.equals(was.getVehicle())) was.leaveVehicle();
        rider = null;
        mount.remove();
        parts.forEach(BlockDisplay::remove);
        parts.clear();
        return was;
    }

    List<Display> entities() {
        List<Display> all = new ArrayList<>(parts);
        all.add(mount);
        return all;
    }
}
