package ro.nibiru.events.api.zone;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Declansat cand un jucator iese dintr-o zona (inclusiv la deconectare). */
public final class ZoneExitEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Zone zone;

    public ZoneExitEvent(Player player, Zone zone) {
        super(player);
        this.zone = zone;
    }

    public Zone zone() {
        return zone;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
