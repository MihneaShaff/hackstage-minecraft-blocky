package ro.nibiru.events.api.show;

import org.bukkit.entity.Player;

import java.util.Collection;

@FunctionalInterface
public interface ShowAudience {
    Collection<? extends Player> players();
}
