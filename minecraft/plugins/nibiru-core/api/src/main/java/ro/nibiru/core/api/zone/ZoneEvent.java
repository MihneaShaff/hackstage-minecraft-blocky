package ro.nibiru.core.api.zone;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerEvent;

/** Base of {@link ZoneEnterEvent} and {@link ZoneExitEvent}. Always fired on the main thread; not cancellable. */
public abstract class ZoneEvent extends PlayerEvent {

    private final Zone zone;
    private final ZoneChangeCause cause;
    private final Location location;

    protected ZoneEvent(Player player, Zone zone, ZoneChangeCause cause, Location location) {
        super(player);
        this.zone = zone;
        this.cause = cause;
        this.location = location == null ? null : location.clone();
    }

    public Zone getZone() {
        return zone;
    }

    public String getZoneId() {
        return zone.id();
    }

    public ZoneChangeCause getCause() {
        return cause;
    }

    /** Where the player is (or will be, for teleports and respawns) when the change happens. */
    public Location getLocation() {
        return location == null ? null : location.clone();
    }
}
