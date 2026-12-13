package ro.nibiru.plaza;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;

/** The brand's prop of models/brands, rising and turning over the court at a big ending. Nothing without BetterModel. */
interface Drops {

    Drops NONE = new Drops() {
    };

    default void rise(String model, Location from, Collection<Player> viewers, int ticks) {
    }

    default void close() {
    }
}
