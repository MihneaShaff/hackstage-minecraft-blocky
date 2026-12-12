package ro.nibiru.core.api.zone;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

/** A player left a zone (moved out, teleported away, quit, or the zone was edited/deleted). */
public final class ZoneExitEvent extends ZoneEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    public ZoneExitEvent(Player player, Zone zone, ZoneChangeCause cause, Location location) {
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
