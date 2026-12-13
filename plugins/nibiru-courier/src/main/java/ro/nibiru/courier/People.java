package ro.nibiru.courier;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import ro.nibiru.courier.Config.Spot;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The dispatcher and everybody who waits for a parcel. Like the cast of NibiruEvents: mannequins that are only there
 * while somebody is near, never saved with the world. Everybody nearby sees and hears them.
 */
final class People {

    static final String DEPOT = "@depot";
    private static final double NEAR = 60, KEEP = 72;

    private static final class Person {
        final String id, name, skin, sign;
        final Location at;
        Mannequin body;
        TextDisplay bubble, label;
        long quietAt;

        Person(String id, String name, String skin, String sign, Location at) {
            this.id = id;
            this.name = name;
            this.skin = skin;
            this.sign = sign;
            this.at = at;
        }
    }

    private final Plugin plugin;
    private final NamespacedKey key;
    private final String color;
    private final Map<String, Person> people = new HashMap<>();
    private long tick;

    People(Plugin plugin, String color) {
        this.plugin = plugin;
        this.color = color;
        this.key = new NamespacedKey(plugin, "person");
    }

    void add(String id, String name, String skin, String sign, World world, Spot at) {
        people.put(id, new Person(id, name, skin, sign, new Location(world, at.x(), at.y(), at.z(), at.yaw(), 0)));
    }

    /** Removes what a crash may have left behind. */
    void sweep() {
        for (World w : Bukkit.getWorlds())
            for (Entity e : w.getEntities()) if (e.getPersistentDataContainer().has(key)) e.remove();
    }

    void close() {
        people.values().forEach(this::hide);
        people.clear();
    }

    Optional<Location> where(String id) {
        Person p = people.get(id);
        return p == null ? Optional.empty() : Optional.of(p.at.clone());
    }

    /** The person somebody clicked on. */
    Optional<String> clicked(Entity e) {
        return Optional.ofNullable(e.getPersistentDataContainer().get(key, PersistentDataType.STRING)).filter(people::containsKey);
    }

    /** Every 2 ticks. */
    void tick() {
        tick += 2;
        for (Person p : people.values()) {
            if (tick % 20 == 0) presence(p);
            if (p.bubble != null && tick >= p.quietAt) {
                p.bubble.remove();
                p.bubble = null;
            }
            if (tick % 6 == 0 && p.body != null && p.body.isValid()) look(p);
        }
    }

    private void presence(Person p) {
        boolean there = p.body != null && p.body.isValid();
        boolean wanted = p.at.getWorld().isChunkLoaded(p.at.getBlockX() >> 4, p.at.getBlockZ() >> 4)
                && p.at.getWorld().getPlayers().stream().anyMatch(v -> v.getLocation().distanceSquared(p.at) < (there ? KEEP * KEEP : NEAR * NEAR));
        if (wanted && !there) show(p);
        else if (!wanted && there) hide(p);
    }

    private void show(Person p) {
        hide(p);
        p.body = p.at.getWorld().spawn(p.at, Mannequin.class, m -> {
            try {
                Skins.wear(m, p.skin);
            } catch (LinkageError | RuntimeException e) {
                plugin.getLogger().warning("Skin " + p.skin + ": " + e);
            }
            m.setDescription(null);
            m.customName(Text.mm("<" + color + ">" + p.name + "</" + color + ">"));
            m.setCustomNameVisible(true);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setImmovable(true);
            m.setRemoveWhenFarAway(false);
            mark(m, p.id);
        });
        if (!p.sign.isBlank()) {
            p.label = p.at.getWorld().spawn(p.at.clone().add(0, 2.45, 0), TextDisplay.class, d -> {
                d.text(Text.mm(p.sign));
                d.setBillboard(Display.Billboard.VERTICAL);
                d.setBackgroundColor(Color.fromARGB(180, 18, 10, 31));
                d.setShadowed(true);
                scale(d, 0.75f);
                mark(d, p.id);
            });
        }
    }

    private void hide(Person p) {
        for (Entity e : new Entity[]{p.body, p.bubble, p.label}) if (e != null) e.remove();
        p.body = null;
        p.bubble = p.label = null;
    }

    private void mark(Entity e, String id) {
        e.setPersistent(false);
        e.getPersistentDataContainer().set(key, PersistentDataType.STRING, id);
    }

    static void scale(Display d, float scale) {
        var t = d.getTransformation();
        t.getScale().set(scale);
        d.setTransformation(t);
    }

    private void look(Person p) {
        Player closest = null;
        double best = 36;
        for (Player v : p.at.getWorld().getPlayers()) {
            double d = v.getLocation().distanceSquared(p.at);
            if (d < best && !v.isInvisible()) {
                best = d;
                closest = v;
            }
        }
        float yaw = p.at.getYaw(), pitch = 0;
        if (closest != null) {
            Location l = p.at.clone().setDirection(closest.getEyeLocation().toVector().subtract(p.at.toVector().add(new Vector(0, 1.62, 0))));
            yaw = l.getYaw();
            pitch = Math.clamp(l.getPitch(), -30f, 30f);
        }
        if (Math.abs(p.body.getYaw() - yaw) > 2 || Math.abs(p.body.getPitch() - pitch) > 2) p.body.setRotation(yaw, pitch);
    }

    /** A line in a bubble over the head, for four seconds. */
    void say(String id, String line) {
        Person p = people.get(id);
        if (p == null || p.body == null || line.isBlank()) return;
        if (p.bubble != null) p.bubble.remove();
        p.bubble = p.at.getWorld().spawn(p.at.clone().add(0, p.sign.isBlank() ? 2.35 : 3.5, 0), TextDisplay.class, d -> {
            d.text(Text.mm("<white>" + Text.esc(line) + "</white>"));
            d.setBillboard(Display.Billboard.CENTER);
            d.setLineWidth(130);
            d.setShadowed(true);
            d.setBackgroundColor(Color.fromARGB(190, 18, 10, 31));
            d.setViewRange(0.5f);
            scale(d, 0.75f);
            mark(d, p.id);
        });
        p.quietAt = tick + 80;
    }

    void cheer(String id, boolean happy) {
        Person p = people.get(id);
        if (p == null || p.body == null) return;
        for (int i = 0; i < 4; i++) {
            int n = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.body == null || !p.body.isValid()) return;
                if (happy && n % 2 == 0) p.body.swingMainHand();
                else if (happy) p.body.swingOffHand();
                else p.body.setRotation(p.body.getYaw() + (n % 2 == 0 ? 18 : -18), 10);
            }, i * 4L);
        }
    }
}
