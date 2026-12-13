package ro.nibiru.skate;

import io.papermc.paper.entity.TeleportFlag;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.core.api.audience.Audiences;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A skater in the world: one invisible mount that moves, and on it the board, the body parts and (for a player's ride)
 * the player, who looks out from just above the figure's head. Everything rides on the same entity, so nothing can lag
 * behind anything else. Only the audience sees it; nothing is saved with the world.
 */
final class Figure {

    /** Mount above the wheels. A seated player's eyes are 1.02 above the mount: just over a 1.9 m tall skater on a board. */
    static final double SEAT = 1.3;
    private static final int GLIDE = 2; // ticks the client takes to move to a new position
    private static final Quaternionf HALF_TURN = new Quaternionf().rotateY((float) Math.PI); // the client draws item displays turned around

    private final Plugin plugin;
    private final Audiences audiences;
    private final Pose pose = new Pose();
    private final Set<Player> viewers = new HashSet<>();
    private final List<Entity> extras = new ArrayList<>();
    final ItemDisplay mount;
    private final ItemDisplay[] parts = new ItemDisplay[Pose.PARTS];

    Figure(Plugin plugin, Audiences audiences, Location wheels, String board, Skin skin, boolean helmet, Stance stance) {
        this.plugin = plugin;
        this.audiences = audiences;
        Location at = new Location(wheels.getWorld(), wheels.getX(), wheels.getY() + SEAT, wheels.getZ());
        mount = spawn(at, null);
        pose.set(stance);
        for (int i = 0; i < Pose.PARTS; i++) {
            if (i == Pose.HELMET && !helmet) continue;
            ItemStack item = new ItemStack(Material.PAPER);
            int part = i;
            item.editMeta(m -> {
                m.setItemModel(switch (part) {
                    case Pose.BOARD -> NamespacedKey.fromString(board);
                    case Pose.HELMET -> new NamespacedKey("nibiru", "skate/skate_helmet");
                    default -> new NamespacedKey("skate", "limb/" + Skin.model(part));
                });
                if (part != Pose.BOARD && part != Pose.HELMET) {
                    var colors = m.getCustomModelDataComponent();
                    colors.setColors(skin.colors(part));
                    m.setCustomModelDataComponent(colors);
                }
            });
            parts[i] = spawn(at, item);
            parts[i].setTransformation(transformation(i));
            mount.addPassenger(parts[i]);
        }
    }

    private ItemDisplay spawn(Location at, ItemStack item) {
        return audiences.spawnFor(plugin, at, ItemDisplay.class, List.of(), d -> {
            d.setItemStack(item);
            d.setTeleportDuration(GLIDE);
            d.setInterpolationDuration(GLIDE);
            d.setBrightness(new Display.Brightness(0, 15));
            d.setViewRange(1.2f);
        });
    }

    /** A name over the head, for everybody but the rider. */
    void label(Component name, Player except) {
        TextDisplay label = audiences.spawnFor(plugin, mount.getLocation(), TextDisplay.class, List.of(), d -> {
            d.text(name);
            d.setBillboard(Display.Billboard.CENTER);
            d.setTransformation(new Transformation(new Vector3f(0, 1.05f, 0), new Quaternionf(), new Vector3f(.8f), new Quaternionf()));
            d.setViewRange(.35f);
        });
        mount.addPassenger(label);
        extras.add(label);
        this.except = except;
    }

    private Player except;

    @SuppressWarnings("removal") // 26.4 keeps passengers by itself, 26.3 needs the flag
    void move(double x, double y, double z, Stance stance) {
        pose.set(stance);
        mount.teleport(new Location(mount.getWorld(), x, y + SEAT, z), TeleportFlag.EntityState.RETAIN_PASSENGERS);
        for (int i = 0; i < Pose.PARTS; i++) {
            if (parts[i] == null) continue;
            parts[i].setInterpolationDelay(0);
            parts[i].setTransformation(transformation(i));
        }
    }

    private Transformation transformation(int part) {
        float scale = part == Pose.BOARD ? 1 : Pose.PX * 16;
        return new Transformation(new Vector3f(pose.at[part]).sub(0, (float) SEAT, 0), new Quaternionf(pose.turn[part]).mul(HALF_TURN),
                new Vector3f(scale), new Quaternionf());
    }

    /** Shows it to exactly these players. */
    void audience(Collection<Player> near) {
        viewers.removeIf(p -> {
            if (p.isOnline() && near.contains(p)) return false;
            if (p.isOnline()) each(e -> audiences.hide(plugin, e, List.of(p)));
            return true;
        });
        for (Player p : near) {
            if (!viewers.add(p)) continue;
            each(e -> {
                if (!extras.contains(e) || p != except) audiences.show(plugin, e, List.of(p));
            });
        }
    }

    Set<Player> viewers() {
        return viewers;
    }

    private void each(java.util.function.Consumer<Entity> use) {
        use.accept(mount);
        for (ItemDisplay p : parts) if (p != null) use.accept(p);
        extras.forEach(use);
    }

    boolean valid() {
        return mount.isValid();
    }

    void remove() {
        List<Entity> all = new ArrayList<>();
        each(all::add);
        mount.eject();
        all.forEach(Entity::remove);
        viewers.clear();
    }
}
