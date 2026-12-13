package ro.nibiru.events.stage;

import org.bukkit.Location;

/** One independent set of public displays, also usable on servers without BetterModel. */
public interface StageModels {
    default void place(String id, String model, Location at) {
    }

    void closeAll();

    String describe();
}
