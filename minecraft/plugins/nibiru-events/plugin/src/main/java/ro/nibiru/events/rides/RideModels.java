package ro.nibiru.events.rides;

import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.joml.Vector3f;

/**
 * The Blockbench bodies of the rides ({@code models/rides}), served by BetterModel. Every ride model is one bone, so it
 * fits on one item display. The rides move that display in the same server tick as the seats, which keeps riders and
 * models together; no BetterModel tracker runs, so nothing here touches its animation thread.
 *
 * <p>The real source is loaded by reflection, only when BetterModel is on the server.
 */
public interface RideModels {
    /** The item of a model, with its pivot (blocks from the model origin) and the scale that undoes the pack's shrinking. */
    record Body(ItemStack item, Vector3f pivot, float scale) {}

    /** The body of a model, or null while BetterModel does not have it. Main thread. */
    Body body(String model);

    /** The body of one named part of a model that has moving parts; null when it has no such part. */
    default Body body(String model, String bone) {
        return null;
    }

    default boolean has(String model) {
        return body(model) != null;
    }

    /** True when BetterModel is there at all. */
    default boolean present() {
        return true;
    }

    /** Runs the task (on any thread) after BetterModel reloaded its models. */
    default void onReload(Runnable task) {
    }

    static RideModels load(Plugin plugin) {
        if (plugin.getServer().getPluginManager().isPluginEnabled("BetterModel")) {
            try {
                return (RideModels) Class.forName("ro.nibiru.events.rides.BetterModelBodies")
                        .getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException | LinkageError ex) {
                plugin.getLogger().warning("BetterModel: modelele atractiilor nu pornesc (" + ex + "). Raman blocurile.");
            }
        }
        return new RideModels() {
            @Override public Body body(String model) { return null; }

            @Override public boolean present() { return false; }
        };
    }
}
