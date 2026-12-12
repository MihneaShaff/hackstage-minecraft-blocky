package ro.nibiru.whack;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.*;
import kr.toxicity.model.api.tracker.DummyTracker;
import org.bukkit.Location;
import org.bukkit.entity.Player;

// Kept separate so Paper can load the game without BetterModel.
record Models(DummyTracker tracker) implements Visual {
  static Visual create(String id, Location at) {
    return BetterModel.model("whack_" + id)
        .map(renderer -> new Models(renderer.create(new BukkitLocation(at))))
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
    tracker.stopAnimation("pop");
    tracker.stopAnimation("idle");
    tracker.animate(action);
  }
}
