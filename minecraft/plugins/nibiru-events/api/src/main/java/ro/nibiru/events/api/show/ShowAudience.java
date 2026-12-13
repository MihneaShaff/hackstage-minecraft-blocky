package ro.nibiru.events.api.show;

import java.util.Collection;
import org.bukkit.entity.Player;

/**
 * Cine vede un show. Se evalueaza la fiecare cue, deci cine intra in zona
 * in timpul show-ului il vede de acolo inainte.
 */
@FunctionalInterface
public interface ShowAudience {

    Collection<? extends Player> players();
}
