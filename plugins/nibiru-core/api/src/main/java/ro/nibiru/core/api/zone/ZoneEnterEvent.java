package ro.nibiru.core.api.zone;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

/**
 * A player entered a zone. When one change leaves some zones and enters others, all exits fire before the enters.
 * For teleports and respawns it fires just before the player arrives: use {@link #getLocation()}, not
 * {@code player.getLocation()}.
 */
public final class ZoneEnterEvent extends ZoneEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public ZoneEnterEvent(Player player, Zone zone, ZoneChangeCause cause, Location location) {
        super(player, zone, cause, location);
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
