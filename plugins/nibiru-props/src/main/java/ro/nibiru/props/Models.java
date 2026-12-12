package ro.nibiru.props;

import java.util.*;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bone.BonePosition;
import kr.toxicity.model.api.bukkit.platform.*;
import kr.toxicity.model.api.event.*;
import kr.toxicity.model.api.tracker.*;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.joml.Vector3f;

/** One shown model, sent as packets only. Kept separate so Paper can load the plugin without BetterModel. */
record Models(DummyTracker tracker) {
  static Models create(Prop p, Location at) {
    var renderer = BetterModel.modelOrNull(p.model());
    if (renderer == null) return null;
    var tracker = renderer.create(new BukkitLocation(at));
    tracker.scaler(ModelScaler.value((float) p.scale()));
    String animation = p.animation() == null ? "idle" : p.animation();
    if (renderer.animation(animation).isPresent()) tracker.animate(animation);
    return new Models(tracker);
  }

  static Set<String> ids() {
    return BetterModel.modelKeys();
  }

  /** Runs the task (off the main thread) whenever BetterModel has reloaded its models. */
  static Runnable onReload(Runnable task) {
    ModelEventListener l = BetterModel.eventBus().subscribe(() -> true, PluginEndReloadEvent.class, e -> task.run());
    return l::unregister;
  }

  void show(Player p) {
    tracker.spawn(new BukkitPlayer(p));
  }

  void hide(Player p) {
    tracker.remove(new BukkitPlayer(p));
  }

  void close() {
    tracker.close();
  }

  /** Where a point hanging from a moving bone is right now. BetterModel space has X and Z negated. */
  Location at(String bone, double[] offset) {
    var b = tracker.bone(bone);
    if (b == null) return null;
    Vector3f hang = new Vector3f((float) -offset[0], (float) offset[1], (float) -offset[2]);
    Vector3f v = b.worldPosition(new BonePosition(hang, new Vector3f(), null));
    return ((BukkitLocation) tracker.location()).source().clone().add(v.x, v.y, v.z);
  }
}
