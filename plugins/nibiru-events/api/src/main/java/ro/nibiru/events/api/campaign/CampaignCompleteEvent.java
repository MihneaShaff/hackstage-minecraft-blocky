package ro.nibiru.events.api.campaign;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Declansat cand un jucator termina toate obiectivele unei campanii (dupa acordarea recompenselor). */
public final class CampaignCompleteEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Campaign campaign;

    public CampaignCompleteEvent(Player player, Campaign campaign) {
        super(player);
        this.campaign = campaign;
    }

    public Campaign campaign() {
        return campaign;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
