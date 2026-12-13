package ro.nibiru.shop;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.DummyTracker;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.function.DoubleSupplier;

/** One BetterModel model in the world. Only this class touches BetterModel, so the shop also runs without it. */
final class Models {

    private final DummyTracker tracker;

    private Models(DummyTracker tracker) {
        this.tracker = tracker;
    }

    /** Null while BetterModel doesn't know the model (yet: it loads its files after the server started). */
    static Models create(String id, Location at) {
        return BetterModel.model(id).map(r -> new Models(r.create(BukkitAdapter.adapt(at)))).orElse(null);
    }

    boolean gone() {
        return tracker.isClosed();
    }

    void show(Player p, boolean visible) {
        if (tracker.isClosed() || tracker.isSpawned(p.getUniqueId()) == visible) return;
        if (visible) tracker.spawn(BukkitAdapter.adapt(p));
        else tracker.remove(BukkitAdapter.adapt(p));
    }

    /**
     * Turns a bone clockwise, seen from the front, to {@code degrees} (sign: {@link Wheel#boneRadians}). Asked on BetterModel's thread whenever a keyframe
     * passes, so {@code animation} must have one every tick.
     */
    boolean turn(String bone, String animation, DoubleSupplier degrees) {
        RenderedBone found = tracker.bone(bone);
        if (found == null) return false;
        return found.addLocalRotModifier(b -> true, q -> q.rotateZ(Wheel.boneRadians(degrees.getAsDouble())))
                && tracker.animate(animation, AnimationModifier.builder().type(AnimationIterator.Type.LOOP).build());
    }

    void close() {
        tracker.close();
    }
}
