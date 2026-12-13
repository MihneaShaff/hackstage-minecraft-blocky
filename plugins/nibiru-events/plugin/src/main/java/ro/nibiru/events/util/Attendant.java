package ro.nibiru.events.util;

import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.inventory.MainHand;
import ro.nibiru.events.life.NpcSkins;
import ro.nibiru.events.life.Walkable;

/**
 * The person you talk to before a game or a ride: every action starts at a visible NPC, never at an invisible click spot
 * (organizers' rule, 2026-12-13). A mannequin with a name and, under it, what a right click does. It stands on the nearest
 * free floor to the spot it was given and looks at {@code face}. Nobody can hurt it: the owner cancels damage to its tag.
 */
public final class Attendant {
    private Attendant() {}

    public static Mannequin spawn(Location spot, Location face, String owner, String skin, String name, String hint, Logger log) {
        var at = Walkable.near(spot.clone().set(spot.getX(), Math.floor(spot.getY()), spot.getZ()), l -> true).orElse(spot).clone();
        at.setYaw((float) Math.toDegrees(Math.atan2(-(face.getX() - at.getX()), face.getZ() - at.getZ())));
        at.setPitch(0);
        return at.getWorld().spawn(at, Mannequin.class, m -> {
            Props.tag(m, owner);
            NpcSkins.apply(m, skin, NpcSkins.slim(skin), log);
            m.setMainHand(MainHand.RIGHT);
            m.customName(Text.mm("<gold><b>" + Text.escape(name) + "</b></gold>"));
            m.setCustomNameVisible(true);
            m.setDescription(Text.mm("<white>" + hint));
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            m.setImmovable(true);
        });
    }
}
