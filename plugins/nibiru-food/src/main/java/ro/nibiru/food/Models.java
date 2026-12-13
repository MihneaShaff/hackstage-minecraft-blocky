package ro.nibiru.food;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.ModelScaler;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** One BetterModel model, sent only to the players it is shown to. Loaded only when the plugin is there. */
final class Models implements Prop.Model {
    private static final AnimationModifier LOOP = AnimationModifier.builder().type(AnimationIterator.Type.LOOP).build();
    private final DummyTracker tracker;
    private final boolean blinks;
    private String playing;

    private Models(DummyTracker tracker, boolean blinks) {
        this.tracker = tracker;
        this.blinks = blinks;
    }

    static Prop.Model create(String id, Location at, double scale) {
        var renderer = BetterModel.modelOrNull(id);
        if (renderer == null) return null;
        var model = new Models(renderer.create(BukkitAdapter.adapt(at)), renderer.animation("blink").isPresent());
        if (scale != 1) model.tracker.scaler(ModelScaler.value((float) scale));
        if (renderer.animation("idle").isPresent()) model.loop("idle");
        return model;
    }

    @Override
    public void loop(String animation) {
        if (animation.equals(playing) || animation.equals("blink") && !blinks) return;
        if (playing != null) tracker.stopAnimation(playing);
        playing = animation;
        tracker.animate(animation, LOOP);
    }

    @Override
    public void move(Location to) {
        tracker.location(BukkitAdapter.adapt(to));
    }

    @Override
    public boolean closed() {
        return tracker.isClosed();
    }

    @Override
    public void view(Player p, boolean show) {
        if (tracker.isClosed() || tracker.isSpawned(p.getUniqueId()) == show) return;
        if (show) tracker.spawn(BukkitAdapter.adapt(p));
        else tracker.remove(BukkitAdapter.adapt(p));
    }

    @Override
    public void close() {
        tracker.close();
    }
}
