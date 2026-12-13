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

    /**
     * The spot itself when somebody can stand there, also on a carpet or a slab (a player in adventure mode reaches only 3
     * blocks, so the attendant must not wander off), else the nearest free floor.
     */
    static Location place(Location spot) {
        var at = spot.clone();
        at.setY(Math.floor(at.getY()));
        var feet = at.getBlock();
        var floor = feet.getRelative(org.bukkit.block.BlockFace.DOWN);
        var head = feet.getRelative(org.bukkit.block.BlockFace.UP);
        double top = feet.getCollisionShape().getBoundingBoxes().stream().mapToDouble(org.bukkit.util.BoundingBox::getMaxY).max().orElse(0);
        if (floor.getType().isSolid() && top <= .5 && !feet.isLiquid() && head.isPassable() && !head.isLiquid())
            return at.add(0, top, 0);
        return Walkable.near(at, l -> true).orElse(spot).clone();
    }

    public static Mannequin spawn(Location spot, Location face, String owner, String skin, String name, String hint, Logger log) {
        var at = place(spot);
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
