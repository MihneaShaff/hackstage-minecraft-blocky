package ro.nibiru.events.programme;

import java.util.Collection;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ro.nibiru.events.life.Animations;

/** The artist without BetterModel: a mannequin that swings, jumps and bows. */
final class NpcBody implements Body {

    private final Plugin plugin;
    private final Mannequin npc;
    private String movement = "idle";
    private int calls;

    NpcBody(Plugin plugin, String skin, Location at, double scale, Logger logger) {
        this.plugin = plugin;
        this.npc = Fans.mannequin(at, skin, logger);
        npc.setGravity(false);
        var attribute = npc.getAttribute(Attribute.SCALE);
        if (attribute != null) attribute.setBaseValue(scale);
    }

    @Override
    public void move(Location at) {
        npc.teleport(at);
    }

    @Override
    public void loop(String next, double bpm) {
        movement = next;
    }

    @Override
    public void once(String once) {
        Animations.play(plugin, npc, once);
    }

    @Override
    public void audience(Collection<? extends Player> near) {
        if (!npc.isValid()) return;
        // About once a second: enough life for a stand-in.
        switch (movement) {
            case "sing", "talk", "dj" -> Animations.play(plugin, npc, calls % 2 == 0 ? "swing" : "wave");
            case "hype", "photo" -> Animations.play(plugin, npc, "cheer");
            case "dance" -> {
                if (calls % 2 == 0) Animations.play(plugin, npc, "dance");
            }
            default -> {
            }
        }
        calls++;
    }

    @Override
    public void remove() {
        npc.remove();
    }
}
