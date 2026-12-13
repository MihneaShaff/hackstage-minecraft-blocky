package ro.nibiru.circus;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.event.ModelEventListener;
import kr.toxicity.model.api.event.PluginEndReloadEvent;
import kr.toxicity.model.api.tracker.DummyTracker;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;

import java.util.Set;
import java.util.function.Supplier;

/** A BetterModel dummy, sent as packets only. Kept separate so the games load without BetterModel. */
record Models(DummyTracker tracker) implements Visual {

    static Visual create(String id, Location at) {
        return BetterModel.model(id).map(r -> {
            Models m = new Models(r.create(BukkitAdapter.adapt(at)));
            // The trapeze swing is driven from code, so a rider stays on the bar; its idle would add up with it.
            if (!id.equals("circus_trapeze")) m.play("idle");
            return m;
        }).orElse(null);
    }

    static Set<String> ids() {
        return BetterModel.modelKeys();
    }

    /** Runs the task, off the main thread, whenever BetterModel has loaded its models again. */
    static Runnable onReload(Runnable task) {
        ModelEventListener l = BetterModel.eventBus().subscribe(() -> true, PluginEndReloadEvent.class, e -> task.run());
        return l::unregister;
    }

    @Override
    public void show(Player p) {
        tracker.spawn(BukkitAdapter.adapt(p));
    }

    @Override
    public void hide(Player p) {
        tracker.remove(BukkitAdapter.adapt(p));
    }

    @Override
    public void move(Location at) {
        tracker.location(BukkitAdapter.adapt(at));
    }

    @Override
    public void play(String animation) {
        if (tracker.renderer().animation(animation).isPresent()) tracker.animate(animation);
    }

    @Override
    public void stop(String animation) {
        tracker.stopAnimation(animation);
    }

    @Override
    public void turn(String bone, Supplier<Quaternionf> by) {
        var b = tracker.bone(bone);
        // A copy: the quaternion handed in belongs to BetterModel, and changing it would add up every frame.
        if (b != null) b.addLocalRotModifier(x -> x == b, q -> new Quaternionf(q).mul(by.get()));
    }

    @Override
    public void close() {
        tracker.close();
    }
}
