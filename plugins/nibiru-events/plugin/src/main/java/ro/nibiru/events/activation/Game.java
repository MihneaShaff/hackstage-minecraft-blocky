package ro.nibiru.events.activation;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * One play of an activation by one player. Subclasses are the mini-games; this class gives them the stand's
 * position, helpers for temporary props (removed when the game ends) and the way to report a score.
 */
abstract class Game {

    final ActivationService service;
    final Activation activation;
    final Player player;
    final Location base;
    final List<Entity> temp = new ArrayList<>();
    long ticks;
    boolean over;
    /** When the game started, from the clock (play time in the analytics). */
    final java.time.Instant started = ro.nibiru.events.util.EventClock.now();

    Game(ActivationService service, Activation activation, Player player, Location base) {
        this.service = service;
        this.activation = activation;
        this.player = player;
        this.base = base;
    }

    /** Sets up the game (props, first message). */
    abstract void begin();

    /** Called every 2 ticks while the game runs. */
    void tick() {
    }

    /** The player clicked one of the game's targets ({@code "station"} is the stand itself). */
    abstract void click(String target, boolean left);

    /** Ends the game with a score from 0 to 1. */
    final void end(double score, String summary) {
        if (over) {
            return;
        }
        over = true;
        service.finish(this, score, summary);
    }

    void cleanup() {
        temp.forEach(e -> {
            service.forget(e);
            e.remove();
        });
        temp.clear();
    }

    double seconds() {
        return ticks / 20.0;
    }

    // ------------------------------------------------------------------ helpers

    Location at(double right, double up, double forward) {
        return Frames.offset(base, right, up, forward);
    }

    Location at(double[] offset) {
        return Frames.offset(base, offset);
    }

    Interaction button(String target, Location at, float width, float height) {
        Interaction hit = at.getWorld().spawn(at, Interaction.class, i -> {
            i.setInteractionWidth(width);
            i.setInteractionHeight(height);
            i.setResponsive(true);
            Props.tag(i, ActivationService.OWNER);
        });
        temp.add(hit);
        service.route(hit, this, target);
        return hit;
    }

    TextDisplay label(Location at, String text, float scale) {
        TextDisplay label = at.getWorld().spawn(at, TextDisplay.class, d -> {
            d.text(Text.mm(text));
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBackgroundColor(Color.fromARGB(170, 18, 10, 31));
            d.setShadowed(true);
            d.setLineWidth(220);
            d.setTransformation(scaled(scale));
            Props.tag(d, ActivationService.OWNER);
        });
        temp.add(label);
        return label;
    }

    ItemDisplay item(Location at, ItemStack stack, float scale) {
        ItemDisplay display = at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(stack);
            d.setBillboard(Display.Billboard.FIXED);
            d.setTransformation(scaled(scale));
            d.setInterpolationDuration(3);
            d.setBrightness(new Display.Brightness(15, 15));
            Props.tag(d, ActivationService.OWNER);
        });
        temp.add(display);
        return display;
    }

    void remove(Entity entity) {
        temp.remove(entity);
        service.forget(entity);
        entity.remove();
    }

    static Transformation scaled(float scale) {
        return new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(scale, scale, scale), new AxisAngle4f());
    }

    static Transformation tilted(float scale, float degrees) {
        return new Transformation(new Vector3f(), new AxisAngle4f((float) Math.toRadians(degrees), 0, 0, 1),
                new Vector3f(scale, scale, scale), new AxisAngle4f());
    }

    void actionbar(String text) {
        player.sendActionBar(Text.mm(text, player));
    }

    void sound(String key, float pitch) {
        try {
            Sound sound = Sound.sound(Key.key(key), Sound.Source.MASTER, 1f, pitch);
            for (Player p : Props.playersNear(base, 20)) {
                p.playSound(sound, base.getX(), base.getY(), base.getZ());
            }
        } catch (RuntimeException ignored) {
            // bad key: silent
        }
    }

    static String bar(int done, int total, int width) {
        int filled = total <= 0 ? 0 : Math.min(width, done * width / total);
        return "<green>" + "|".repeat(filled) + "</green><dark_gray>" + "|".repeat(width - filled) + "</dark_gray>";
    }
}
