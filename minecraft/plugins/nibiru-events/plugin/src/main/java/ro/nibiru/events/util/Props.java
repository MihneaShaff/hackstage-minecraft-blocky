package ro.nibiru.events.util;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Entities the module spawns in the world (NPCs, screen frames, activation props). They are never saved with the
 * world ({@code setPersistent(false)}) and carry a tag, so leftovers from a crash can be found and removed.
 */
public final class Props {

    private static NamespacedKey key;

    private Props() {
    }

    public static void init(Plugin plugin) {
        key = new NamespacedKey(plugin, "prop");
    }

    /** Marks an entity as ours ({@code owner} = "life", "screen", "activation"...) and keeps it out of the save. */
    public static <T extends Entity> T tag(T entity, String owner) {
        entity.setPersistent(false);
        if (key != null) {
            entity.getPersistentDataContainer().set(key, PersistentDataType.STRING, owner);
        }
        return entity;
    }

    public static boolean isOurs(Entity entity, String owner) {
        if (key == null) {
            return false;
        }
        String value = entity.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return owner == null ? value != null : owner.equals(value);
    }

    /** Removes every tagged entity of an owner in all loaded worlds. */
    public static int removeAll(String owner) {
        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (isOurs(entity, owner)) {
                    entity.remove();
                    removed++;
                }
            }
        }
        return removed;
    }

    /** Online players in the same world within {@code radius} blocks. */
    public static List<Player> playersNear(Location at, double radius) {
        List<Player> result = new ArrayList<>();
        if (at == null || at.getWorld() == null) {
            return result;
        }
        double r2 = radius * radius;
        for (Player player : at.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= r2) {
                result.add(player);
            }
        }
        return result;
    }

    public static boolean anyPlayerNear(Location at, double radius) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        double r2 = radius * radius;
        for (Player player : at.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= r2) {
                return true;
            }
        }
        return false;
    }

    /** For hidden-by-default props, revoke visibility as soon as a viewer leaves. */
    public static void audience(Plugin plugin, Entity entity, List<Player> viewers) {
        for (Player p : entity.getWorld().getPlayers()) {
            boolean show = viewers.contains(p);
            if (show && !p.canSee(entity)) p.showEntity(plugin, entity);
            if (!show && p.canSee(entity)) p.hideEntity(plugin, entity);
        }
    }

    /** True when the chunk holding the location is loaded (spawning there is safe and cheap). */
    public static boolean loaded(Location at) {
        return at != null && at.getWorld() != null && at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4);
    }
}
