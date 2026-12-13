package ro.nibiru.events.programme;

import java.util.Collection;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ro.nibiru.events.util.Text;

/** The visible artist: a BetterModel character, or a mannequin with a pack skin on servers without BetterModel. */
public interface Body {

    /** Two blocks tall at scale 1. */
    void move(Location at);

    /** Loops a movement of models/acts (idle, walk, sing, hype, talk, dj, dance, photo) at this tempo. */
    void loop(String movement, double bpm);

    /** Plays a movement once on top of the loop: wave, bow. */
    void once(String movement);

    /** Call about once a second: shows the body to players who came near and hides it from those who left. */
    void audience(Collection<? extends Player> near);

    void remove();

    static Body create(Plugin plugin, String model, String skin, double scale, Location at, Logger logger) {
        if (!model.isBlank() && plugin.getServer().getPluginManager().isPluginEnabled("BetterModel")) {
            try {
                Body body = (Body) Class.forName("ro.nibiru.events.programme.ModelBody")
                        .getMethod("create", String.class, double.class, Location.class).invoke(null, model, scale, at);
                if (body != null) return body;
                logger.warning(Text.romanian("Programul: lipseste modelul " + model + " din BetterModel; artistul apare ca NPC simplu."));
            } catch (ReflectiveOperationException | LinkageError e) {
                logger.warning("Programul: BetterModel nu raspunde (" + e + "); artistul apare ca NPC simplu.");
            }
        }
        return new NpcBody(plugin, skin, at, scale, logger);
    }
}
