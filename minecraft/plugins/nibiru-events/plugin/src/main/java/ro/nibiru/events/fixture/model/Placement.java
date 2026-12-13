package ro.nibiru.events.fixture.model;

import org.bukkit.Location;

/** When placing a model again may keep the tracker that already shows it. Kept apart from BetterModel classes. */
final class Placement {
    private Placement() {
    }

    /**
     * True when a piece is placed again with the same model, in the same world, at the same spot and facing. Closing the
     * tracker and making a new one would send every viewer a remove and a spawn: the model blinks out for a frame.
     */
    static boolean same(String oldModel, Location oldAt, String model, Location at) {
        if (oldModel == null || oldAt == null || !oldModel.equals(model) || oldAt.getWorld() != at.getWorld()) return false;
        double dx = oldAt.getX() - at.getX(), dy = oldAt.getY() - at.getY(), dz = oldAt.getZ() - at.getZ();
        return dx * dx + dy * dy + dz * dz < 1e-6 && Float.compare(oldAt.getYaw(), at.getYaw()) == 0
                && Float.compare(oldAt.getPitch(), at.getPitch()) == 0;
    }
}
