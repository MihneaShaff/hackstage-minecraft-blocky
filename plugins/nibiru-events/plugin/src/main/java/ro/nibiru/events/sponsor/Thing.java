package ro.nibiru.events.sponsor;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.life.LifeService;
import ro.nibiru.events.util.Props;

/** One flying or falling thing. Moved every second tick; the client draws the way in between. */
final class Thing {

    final ItemDisplay display;
    final Location from;
    final Location to;
    final double size;
    int age;

    Thing(Location from, Location to, MomentSpec.Moment moment) {
        this.from = from;
        this.to = to;
        this.size = moment.size();
        var random = ThreadLocalRandom.current();
        ItemStack item = moment.items().isEmpty() ? new ItemStack(Material.SUNFLOWER)
                : LifeService.item(moment.items().get(random.nextInt(moment.items().size()))).orElseGet(() -> new ItemStack(Material.SUNFLOWER));
        display = from.getWorld().spawn(from, ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setTeleportDuration(2);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateZ(random.nextFloat(-0.3f, 0.3f)), new Vector3f((float) size), new Quaternionf()));
            Props.tag(d, MomentService.OWNER);
        });
    }

    void move(Location at) {
        display.teleport(at);
    }

    boolean touches(Player p, Location at, double reach) {
        Location feet = p.getLocation();
        double dx = feet.getX() - at.getX();
        double dz = feet.getZ() - at.getZ();
        double dy = at.getY() - feet.getY();
        return dx * dx + dz * dz < reach * reach && dy > -0.8 && dy < 2.6;
    }

    void remove() {
        display.remove();
    }
}
