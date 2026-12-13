package ro.nibiru.circus;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.NibiruCoreApi;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** What every game here needs: entities that never stay behind, click boxes, sounds and particles for those nearby. */
final class Stage {

    final Plugin plugin;
    final NibiruCoreApi api;
    final World world;
    private final NamespacedKey key;
    private final Set<Entity> entities = new HashSet<>();
    private final Map<UUID, Consumer<Player>> clicks = new HashMap<>();

    Stage(Plugin plugin, NibiruCoreApi api, World world) {
        this.plugin = plugin;
        this.api = api;
        this.world = world;
        this.key = new NamespacedKey(plugin, "circus");
    }

    /** Seconds of the wall clock. */
    double now() {
        return api.clock().now().toEpochMilli() / 1000.0;
    }

    Location at(double x, double y, double z) {
        return new Location(world, x, y, z);
    }

    Location at(double[] p) {
        return new Location(world, p[0], p[1], p[2], (float) p[3], 0);
    }

    <E extends Entity> E spawn(Location at, Class<E> type, Consumer<? super E> setup) {
        E made = world.spawn(at, type, e -> {
            e.setPersistent(false);
            e.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            setup.accept(e);
        });
        entities.add(made);
        return made;
    }

    boolean ours(Entity e) {
        return e.getPersistentDataContainer().has(key);
    }

    Interaction box(Location at, float width, float height, Consumer<Player> click) {
        Interaction box = spawn(at, Interaction.class, i -> {
            i.setInteractionWidth(width);
            i.setInteractionHeight(height);
            i.setResponsive(true);
        });
        clicks.put(box.getUniqueId(), click);
        return box;
    }

    Consumer<Player> clicked(Entity e) {
        return clicks.get(e.getUniqueId());
    }

    TextDisplay sign(Location at, String text, float scale) {
        return spawn(at, TextDisplay.class, d -> {
            d.text(Text.mm(text));
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(true);
            d.setLineWidth(220);
            d.setBackgroundColor(Color.fromARGB(170, 18, 10, 31));
            d.setViewRange(.6f);
            d.setBrightness(new Display.Brightness(15, 15));
            var t = d.getTransformation();
            t.getScale().set(scale);
            d.setTransformation(t);
        });
    }

    void remove(Entity e) {
        if (e == null) return;
        clicks.remove(e.getUniqueId());
        entities.remove(e);
        e.remove();
    }

    void later(int ticks, Runnable task) {
        Bukkit.getScheduler().runTaskLater(plugin, task, ticks);
    }

    Collection<Player> near(Location at, double radius) {
        return api.audiences().near(at, radius);
    }

    void sound(Location at, double radius, String sound, float volume, float pitch) {
        for (Player p : near(at, radius)) p.playSound(at, "minecraft:" + sound, volume, pitch);
    }

    void particle(Location at, Particle particle, int count, double spread, double speed) {
        particle(at, particle, count, spread, speed, null);
    }

    <T> void particle(Location at, Particle particle, int count, double spread, double speed, T data) {
        api.audiences().particle(near(at, 40), particle, at, count, spread, spread, spread, speed, data);
    }

    void close() {
        entities.forEach(Entity::remove);
        entities.clear();
        clicks.clear();
    }

    /** What a killed server may have left in loaded chunks. */
    void sweep() {
        for (Entity e : world.getEntities()) if (ours(e)) e.remove();
    }
}
