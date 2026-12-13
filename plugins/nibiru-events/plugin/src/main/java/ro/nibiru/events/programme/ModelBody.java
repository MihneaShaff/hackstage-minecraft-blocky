package ro.nibiru.events.programme;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.ModelScaler;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** Loaded by reflection, only when BetterModel is on the server. */
public final class ModelBody implements Body {

    /** The movements of models/acts are written at this tempo. */
    private static final double WRITTEN_AT = 120;

    private final DummyTracker tracker;
    private final Set<UUID> viewers = new HashSet<>();
    private String movement = "";
    private double tempo;

    private ModelBody(DummyTracker tracker) {
        this.tracker = tracker;
    }

    public static Body create(String model, double scale, Location at) {
        return BetterModel.model(model).map(renderer -> {
            DummyTracker tracker = renderer.create(BukkitAdapter.adapt(at));
            if (scale != 1) tracker.scaler(ModelScaler.value((float) scale));
            return new ModelBody(tracker);
        }).orElse(null);
    }

    @Override
    public void move(Location at) {
        if (!tracker.isClosed()) tracker.location(BukkitAdapter.adapt(at));
    }

    @Override
    public void loop(String next, double bpm) {
        if (tracker.isClosed() || next.equals(movement) && bpm == tempo) return;
        if (!movement.isEmpty()) tracker.stopAnimation(movement);
        movement = next;
        tempo = bpm;
        tracker.animate(next, AnimationModifier.builder().type(AnimationIterator.Type.LOOP).start(5).end(5).speed((float) (bpm / WRITTEN_AT)).build());
    }

    @Override
    public void once(String once) {
        if (!tracker.isClosed()) tracker.animate(once, AnimationModifier.builder().type(AnimationIterator.Type.PLAY_ONCE).start(4).end(6).build());
    }

    @Override
    public void audience(Collection<? extends Player> near) {
        if (tracker.isClosed()) return;
        Set<UUID> now = new HashSet<>();
        for (Player player : near) {
            now.add(player.getUniqueId());
            if (!tracker.isSpawned(player.getUniqueId())) tracker.spawn(BukkitAdapter.adapt(player));
        }
        for (UUID id : viewers) {
            Player gone = now.contains(id) ? null : Bukkit.getPlayer(id);
            if (gone != null && tracker.isSpawned(id)) tracker.remove(BukkitAdapter.adapt(gone));
        }
        viewers.clear();
        viewers.addAll(now);
    }

    @Override
    public void remove() {
        if (!tracker.isClosed()) tracker.close();
    }
}
