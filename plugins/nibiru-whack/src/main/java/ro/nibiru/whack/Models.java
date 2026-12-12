package ro.nibiru.whack;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.*;
import kr.toxicity.model.api.tracker.DummyTracker;
import org.bukkit.Location;
import org.bukkit.entity.Player;

// Kept separate so Paper can load the game without BetterModel.
record Models(DummyTracker tracker) implements Visual {
  static Visual create(String id, Location at) {
    // Models are built facing north and BetterModel turns that side along the yaw. The player is behind us.
    Location turned = at.clone();
    turned.setYaw(at.getYaw() + 180);
    return BetterModel.model("whack_" + id)
        .map(renderer -> new Models(renderer.create(new BukkitLocation(turned))))
        .orElse(null);
  }

  public void show(Player p) {
    tracker.spawn(new BukkitPlayer(p));
  }

  public void hide(Player p) {
    tracker.remove(new BukkitPlayer(p));
  }

  public void close() {
    tracker.close();
  }

  public void animate(String action) {
    // BetterModel animates on its own thread. Calling it from ours throws now and then.
    tracker.task(
        () -> {
          tracker.stopAnimation("pop");
          tracker.stopAnimation("idle");
          tracker.animate(action);
        });
  }
}
