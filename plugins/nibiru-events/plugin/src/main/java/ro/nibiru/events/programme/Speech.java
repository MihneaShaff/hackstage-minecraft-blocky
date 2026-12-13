package ro.nibiru.events.programme;

import java.util.Collection;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/** What somebody on a stage says: a bubble over their head for everyone near and the line above the hotbar of the audience. */
public final class Speech {

    private final String name;
    private final String color;
    private final double scale;
    private TextDisplay bubble;
    private int left;

    public Speech(String name, String color, double scale) {
        this.name = name;
        this.color = color;
        this.scale = scale;
    }

    /** @param feet where the speaker stands */
    public void say(Location feet, String line, int ticks, Collection<? extends Player> audience) {
        silence();
        Location head = head(feet);
        bubble = head.getWorld().spawn(head, TextDisplay.class, d -> {
            d.text(Text.mm("<#211637>" + Text.escape(line)));
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBackgroundColor(Color.fromARGB(0xF0F5F1EA));
            d.setLineWidth(150);
            d.setViewRange(1.2f);
            d.setTeleportDuration(2);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) (1.1 * scale)), new Quaternionf()));
            Props.tag(d, Fans.OWNER);
        });
        left = ticks;
        var text = Text.mm("<" + color + "><b>" + Text.escape(name) + "</b></" + color + "><white>: " + Text.escape(line));
        audience.forEach(p -> p.sendActionBar(text));
    }

    /** Every tick; {@code feet} is null while the speaker stands still. */
    public void tick(Location feet) {
        if (bubble == null) return;
        if (--left < 0 || !bubble.isValid()) silence();
        else if (feet != null) bubble.teleport(head(feet));
    }

    public boolean talking() {
        return bubble != null;
    }

    public void silence() {
        if (bubble != null) bubble.remove();
        bubble = null;
    }

    private Location head(Location feet) {
        Location head = feet.clone().add(0, 2.35 * scale, 0);
        head.setPitch(0);
        return head;
    }
}
