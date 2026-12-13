package ro.nibiru.events.sponsor;

import java.util.Collection;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.programme.Body;
import ro.nibiru.events.programme.ProgrammeSpec;
import ro.nibiru.events.programme.Speech;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;

/** The host of the main stage in flesh: runs in from the wings, talks, runs out. Who it is: {@code settings.host} in moments.yml. */
public final class Presenter {

    private static final double SPEED = 6.0 / 20;

    private final MomentSpec.Host host;
    private final Location anchor;
    private final double scale;
    private final Body body;
    private final Speech speech;
    private Location at;
    private Location goal;

    Presenter(NibiruEventsPlugin plugin, MomentSpec.Host host, ProgrammeSpec.Stage stage, Location anchor) {
        this.host = host;
        this.anchor = anchor;
        scale = stage.scale();
        at = Frames.offset(anchor, host.enter());
        speech = new Speech(host.name(), host.color(), scale);
        body = Body.create(plugin, host.model(), host.skin(), scale, at, plugin.getLogger());
        seen();
        run(host.mark());
    }

    private void run(double[] to) {
        goal = Frames.offset(anchor, to);
        body.loop("walk", 180);
    }

    /** Back on to the stage, after {@link #leave()}. */
    public void enter() {
        run(host.mark());
    }

    public void leave() {
        run(host.enter());
    }

    public boolean arrived() {
        return goal == null;
    }

    /** Every tick. */
    public void tick() {
        speech.tick(goal == null ? null : at);
        if (goal == null) return;
        Vector way = goal.toVector().subtract(at.toVector());
        if (way.length() <= SPEED) {
            at = goal;
            at.setYaw(anchor.getYaw());
            goal = null;
            body.loop("talk", 120);
        } else {
            at.add(way.clone().normalize().multiply(SPEED));
            at.setDirection(way.setY(0));
        }
        body.move(at);
    }

    /** About once a second: the model is sent to those who came near. */
    public void seen() {
        body.audience(Props.playersNear(at, 96));
    }

    public void say(String line, int ticks, Collection<? extends Player> audience) {
        speech.say(at, line, ticks, audience);
    }

    public boolean talking() {
        return speech.talking();
    }

    public void loop(String movement) {
        body.loop(movement, 120);
    }

    public void once(String movement) {
        body.once(movement);
    }

    Location hands() {
        return at.clone().add(0, 1.4 * scale, 0);
    }

    public void remove() {
        speech.silence();
        body.remove();
    }
}
