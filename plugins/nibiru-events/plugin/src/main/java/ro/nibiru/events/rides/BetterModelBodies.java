package ro.nibiru.events.rides;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitItemStack;
import kr.toxicity.model.api.event.PluginEndReloadEvent;
import org.joml.Vector3f;

/** Reads the baked items of a model from BetterModel. Loaded only when the plugin is on the server. */
final class BetterModelBodies implements RideModels {
    @Override
    public Body body(String model) {
        return body(model, null);
    }

    @Override
    public Body body(String model, String bone) {
        var renderer = BetterModel.modelOrNull(model);
        if (renderer == null) return null;
        for (var group : renderer.flatten().toList()) {
            var part = group.getItemStack();
            if (part.isAir() || bone != null && !bone.equals(group.name().rawName())) continue;
            // White is BetterModel's "no tint"; an item without it can come out black.
            var item = ((BukkitItemStack) BetterModel.nms().tint(part.itemStack(), 0xFFFFFF)).source();
            return new Body(item.clone(), new Vector3f(group.getPosition()), part.scale().x);
        }
        return null;
    }

    @Override
    public boolean has(String model) {
        return BetterModel.modelOrNull(model) != null;
    }

    @Override
    public void onReload(Runnable task) {
        BetterModel.eventBus().subscribe(() -> true, PluginEndReloadEvent.class, e -> task.run());
    }
}
