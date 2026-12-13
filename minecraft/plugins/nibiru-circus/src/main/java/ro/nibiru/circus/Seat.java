package ro.nibiru.circus;

import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;

/** An invisible seat that glides: a display the player sits on, moved every tick and smoothed by the client. */
final class Seat {

    private final Stage stage;
    private final ItemDisplay mount;
    final Player rider;

    private Seat(Stage stage, ItemDisplay mount, Player rider) {
        this.stage = stage;
        this.mount = mount;
        this.rider = rider;
    }

    /** Null when this player can't sit down now. */
    static Seat sit(Stage stage, Player p, Location at) {
        if (p.isInsideVehicle() || p.isDead() || p.isSneaking() || p.getGameMode() == GameMode.SPECTATOR) return null;
        ItemDisplay mount = stage.spawn(at, ItemDisplay.class, d -> d.setTeleportDuration(2));
        p.setFlying(false);
        p.setRotation(at.getYaw(), at.getPitch());
        if (!mount.addPassenger(p)) {
            stage.remove(mount);
            return null;
        }
        return new Seat(stage, mount, p);
    }

    boolean holds() {
        return mount.isValid() && rider.isOnline() && !rider.isDead() && mount.equals(rider.getVehicle());
    }

    void move(double x, double y, double z) {
        Location at = mount.getLocation();
        at.set(x, y, z);
        mount.teleport(at, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        rider.setFallDistance(0);
    }

    /** Puts the rider down at {@code exit}; somebody who was taken elsewhere meanwhile stays there. */
    void free(Location exit) {
        boolean here = mount.equals(rider.getVehicle());
        Location was = mount.getLocation();
        if (here) rider.leaveVehicle();
        stage.remove(mount);
        if (rider.isDead() || !here && (rider.getWorld() != was.getWorld() || rider.getLocation().distanceSquared(was) > 16)) return;
        Location to = exit.clone();
        to.setYaw(rider.getYaw());
        to.setPitch(rider.getPitch());
        rider.setFallDistance(0);
        rider.teleport(to);
    }
}
