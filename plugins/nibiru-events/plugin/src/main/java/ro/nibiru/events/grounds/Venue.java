package ro.nibiru.events.grounds;

import java.io.File;
import java.io.IOException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.Listener;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.hypeplay.HallOverlay;
import ro.nibiru.events.hypeplay.HallPlan.Pos;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * An overlay venue (sports, food court): a sparse block overlay with a backup of the original blocks (restorable,
 * like the stage and Hype Play), plus a display layer (models, labels, click targets) that only exists while
 * players are near. Build refuses when solid blocks stand where models and players go.
 */
public abstract class Venue implements Listener {
    final NibiruEventsPlugin plugin;
    final FixtureModels models;
    final File folder;
    final String id;
    final ZoneId zone;
    final HallOverlay overlay;
    final Map<Pos, String> blocks = new LinkedHashMap<>();
    final java.util.Set<Pos> clearance = new java.util.LinkedHashSet<>();
    final Map<UUID, String> hits = new HashMap<>();
    final List<Entity> entities = new ArrayList<>();
    Limit limits;
    World world;
    Location origin;
    boolean active;
    String error = "";

    Venue(NibiruEventsPlugin plugin, FixtureModels models, ZoneId zone, String id) {
        this.plugin = plugin;
        this.models = models;
        this.zone = zone;
        this.id = id;
        folder = new File(plugin.getDataFolder(), "data/" + id);
        overlay = new HallOverlay(folder.toPath().resolve("original.bin"));
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::presence, 20, 20);
    }

    abstract void layout() throws Exception;
    abstract void spawn();
    abstract void stop();

    Location anchor(String key) {
        var loc = plugin.zones().anchor(key).orElseThrow(() -> new IllegalArgumentException(key));
        if (world != null && loc.getWorld() != world) throw new IllegalArgumentException("Lumi diferite");
        world = loc.getWorld();
        return loc;
    }

    void block(Location l, int x, int y, int z, String block) {
        blocks.put(new Pos(l.getBlockX()+x, l.getBlockY()+y, l.getBlockZ()+z), block);
    }

    /** Space that must already be free (air, grass, flowers) before a build: models and players go there. */
    void keepClear(Location l, int x0, int x1, int z0, int z1, int height) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = 0; y < height; y++)
            clearance.add(new Pos(l.getBlockX()+x, l.getBlockY()+y, l.getBlockZ()+z));
    }

    /** The first solid block in the way, or empty. Includes the future pitch perimeter. */
    String obstacle() {
        int count = 0;
        Pos first = null;
        for (Pos p : clearance) {
            if (world.getBlockAt(p.x(), p.y(), p.z()).isPassable()) continue;
            if (first == null) first = p;
            count++;
        }
        return first == null ? "" : count + " blocuri in cale, primul la " + first.x() + " " + first.y() + " " + first.z();
    }

    public void load() {
        shutdown();
        world = null;
        blocks.clear();
        clearance.clear();
        try {
            limits = new Limit(new File(folder, "limits.yml"), zone);
            layout();
            if (overlay.exists() && !overlay.matches(world, blocks)) throw new IOException("Ancore schimbate. Foloseste restore.");
            active = overlay.exists();
            error = "";
        } catch (Exception ex) {
            error = ex.toString();
            plugin.getLogger().log(Level.WARNING, id, ex);
        }
    }

    public String command(String action) {
        try {
            if (action.equals("restore")) {
                shutdown();
                overlay.restore();
                load();
            } else if (action.equals("build")) {
                if (overlay.exists()) return "<red>" + id + " • exista deja o copie. Foloseste restore.";
                load();
                if (error.isEmpty()) {
                    String blocked = obstacle();
                    if (!blocked.isEmpty())
                        return "<red>" + id + " • " + blocked + ". Muta ancora sau elibereaza locul.";
                    overlay.build(world, blocks);
                    active = true;
                }
            }
            return (error.isEmpty() ? "<aqua>" : "<red>") + id + " • " + (active ? "activ" : "inchis")
                    + " • " + blocks.size() + " blocuri • copie " + overlay.exists() + " " + Text.escape(error);
        } catch (Exception ex) {
            return "<red>" + Text.escape(ex.toString());
        }
    }

    private void presence() {
        if (!active) return;
        boolean nearby = Props.loaded(origin) && Props.anyPlayerNear(origin, 56);
        if (!entities.isEmpty() && (!nearby || entities.stream().anyMatch(e -> !e.isValid()))) clear();
        if (nearby && entities.isEmpty()) spawn();
    }

    private void clear() {
        stop();
        models.closeAll();
        hits.clear();
        entities.forEach(Entity::remove);
        entities.clear();
    }

    public void shutdown() {
        active = false;
        clear();
    }

    void target(Entity e, String name) {
        entities.add(Props.tag(e, id));
        hits.put(e.getUniqueId(), name);
    }

    void button(Location l, float width, float height, String name) {
        target(world.spawn(l, Interaction.class, i -> {
            if (id.equals("sports")) i.setVisibleByDefault(false);
            i.setInteractionWidth(width);
            i.setInteractionHeight(height);
            i.setResponsive(true);
        }), name);
    }

    TextDisplay label(Location l, String message) {
        var sign = world.spawn(l, TextDisplay.class, d -> {
            if (id.equals("sports")) d.setVisibleByDefault(false);
            d.text(Text.mm(message));
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setLineWidth(240);
            var tr = d.getTransformation();
            tr.getScale().set(.76f);
            d.setTransformation(tr);
        });
        entities.add(Props.tag(sign, id));
        return sign;
    }

    void mark(Player player, String game) {
        try {
            limits.mark(game, player.getUniqueId(), ro.nibiru.events.util.EventClock.now());
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Saving limits", ex);
        }
    }
}
