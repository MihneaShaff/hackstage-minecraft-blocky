package ro.nibiru.plaza;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.DummyTracker;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/** {@link Drops} with BetterModel. Only loaded while BetterModel is on the server. */
final class ModelDrops implements Drops {

    private final Plugin plugin;
    private final Set<DummyTracker> shown = new HashSet<>();
    private final Set<String> missing = new HashSet<>();

    ModelDrops(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void rise(String model, Location from, Collection<Player> viewers, int ticks) {
        try {
            DummyTracker t = BetterModel.model(model).map(m -> m.create(BukkitAdapter.adapt(from))).orElse(null);
            if (t == null) {
                if (missing.add(model)) plugin.getLogger().warning("BetterModel has no model '" + model + "': copy models/brands/*.bbmodel");
                return;
            }
            shown.add(t);
            viewers.forEach(p -> t.spawn(BukkitAdapter.adapt(p)));
            for (int i = 1; i <= ticks / 2; i++) {
                int n = i;
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!shown.contains(t)) return;
                    if (n >= ticks / 2) {
                        shown.remove(t);
                        t.close();
                        return;
                    }
                    Location l = from.clone().add(0, Math.min(2.2, n * 0.08), 0);
                    l.setYaw(from.getYaw() + n * 9);
                    t.location(BukkitAdapter.adapt(l));
                }, i * 2L);
            }
        } catch (RuntimeException | LinkageError e) {
            if (missing.add("error")) plugin.getLogger().warning("Brand model: " + e);
        }
    }

    @Override
    public void close() {
        shown.forEach(DummyTracker::close);
        shown.clear();
    }
}
