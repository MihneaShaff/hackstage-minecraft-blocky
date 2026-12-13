package ro.nibiru.courier;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.EntityHideOption;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.tracker.TrackerModifier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** {@link Gear} with the models of {@code models/courier}. Only loaded while BetterModel is on the server. */
final class ModelGear implements Gear {

    private static final TrackerModifier PLAIN = new TrackerModifier(false, false, false);

    private final Plugin plugin;
    private final Map<UUID, EntityTracker> worn = new HashMap<>();
    private final Set<DummyTracker> parcels = new HashSet<>();
    private final Set<String> missing = new HashSet<>();

    ModelGear(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void wear(Player player) {
        EntityTracker old = worn.get(player.getUniqueId());
        if (old != null && !old.isClosed()) return;
        try {
            // The model rides along on the client and turns with the body; the player under it stays visible.
            EntityTracker t = BetterModel.model(BACKPACK).map(m -> m.getOrCreate(BukkitAdapter.adapt((Entity) player), PLAIN,
                    tracker -> tracker.hideOption(EntityHideOption.FALSE))).orElse(null);
            if (t == null) lacks(BACKPACK);
            else {
                worn.put(player.getUniqueId(), t);
                for (Player p : player.getWorld().getPlayers()) t.registry().spawnIfNotSpawned(BukkitAdapter.adapt(p));
            }
        } catch (RuntimeException | LinkageError e) {
            if (missing.add("error")) plugin.getLogger().warning("Backpack model: " + e);
        }
    }

    @Override
    public void takeOff(Player player) {
        EntityTracker t = worn.remove(player.getUniqueId());
        if (t != null && !t.isClosed()) t.close();
    }

    @Override
    public void parcel(String size, Location at, Collection<Player> viewers, int ticks) {
        String model = "courier_parcel_" + size;
        try {
            DummyTracker t = BetterModel.model(model).map(m -> m.create(BukkitAdapter.adapt(at))).orElse(null);
            if (t == null) {
                lacks(model);
                return;
            }
            parcels.add(t);
            viewers.forEach(p -> t.spawn(BukkitAdapter.adapt(p)));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (parcels.remove(t)) t.close();
            }, ticks);
        } catch (RuntimeException | LinkageError e) {
            if (missing.add("error")) plugin.getLogger().warning("Parcel model: " + e);
        }
    }

    private void lacks(String model) {
        if (missing.add(model)) plugin.getLogger().warning("BetterModel has no model '" + model + "': copy models/courier/*.bbmodel");
    }

    @Override
    public void close() {
        worn.values().forEach(t -> {
            if (!t.isClosed()) t.close();
        });
        parcels.forEach(DummyTracker::close);
        worn.clear();
        parcels.clear();
    }
}
