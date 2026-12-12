package ro.nibiru.events.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Bukkit event declansat cand o rulare isi schimba starea (ex. WARMUP -> LIVE).
 * Pluginurile de brand il asculta ca sa porneasca minigame-uri, sa dea recompense etc.
 */
public final class EventStateChangeEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final NibiruEvent event;
    private final EventRun run;
    private final EventState from;
    private final EventState to;

    public EventStateChangeEvent(NibiruEvent event, EventRun run, EventState from, EventState to) {
        this.event = event;
        this.run = run;
        this.from = from;
        this.to = to;
    }

    public NibiruEvent event() {
        return event;
    }

    public EventRun run() {
        return run;
    }

    public EventState from() {
        return from;
    }

    public EventState to() {
        return to;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
