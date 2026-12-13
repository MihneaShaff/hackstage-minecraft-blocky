package ro.nibiru.events.life;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/** A temporary rival, owned by a match and never registered as a zone actor. */
public final class MatchNpc {
    public static final long WAIT_MS = 5000;
    private final Plugin plugin;
    private final Mannequin actor;
    private long refresh;

    public MatchNpc(Plugin plugin, Location at) {
        this.plugin = plugin;
        actor = at.getWorld().spawn(at, Mannequin.class, m -> {
            Props.tag(m, "match");
            m.setVisibleByDefault(false);
            m.setGravity(false);
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setRemoveWhenFarAway(false);
            m.setDescription(null);
            m.customName(Text.mm("<gold>NPC"));
            m.setCustomNameVisible(true);
            NpcSkins.apply(m, "coach_1", false, plugin.getLogger());
        });
    }

    public static void audience(Plugin plugin, Entity entity, double radius) {
        for (Player p : entity.getWorld().getPlayers()) {
            boolean near = p.getLocation().distanceSquared(entity.getLocation()) <= radius * radius;
            if (near && !p.canSee(entity)) p.showEntity(plugin, entity);
            if (!near && p.canSee(entity)) p.hideEntity(plugin, entity);
        }
    }

    public void update(long time, Location at) {
        if (at != null) actor.teleport(at);
        if (time >= refresh) {
            audience(plugin, actor, 36);
            refresh = time + 250;
        }
    }

    public void swing() { actor.swingMainHand(); }
    public void remove() { actor.remove(); }
}
