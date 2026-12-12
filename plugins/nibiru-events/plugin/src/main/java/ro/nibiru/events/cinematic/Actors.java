package ro.nibiru.events.cinematic;

import java.util.Collection;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.MainHand;
import org.bukkit.plugin.Plugin;
import ro.nibiru.events.life.LifeSpec;
import ro.nibiru.events.life.NpcSkins;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * Spawning helpers for what a cinematic puts in the world: mannequins with pack skins (the same skins and setup as
 * the living-site NPCs) and text bubbles. Everything is tagged {@value #OWNER}, never saved with the world, and by
 * default visible only to the cinematic's viewer.
 */
final class Actors {

    static final String OWNER = "cinematic";

    private Actors() {
    }

    static Mannequin mannequin(Plugin plugin, Location at, String skin, String name, boolean everyone,
                               Collection<? extends Player> viewers, Logger log) {
        var spec = new LifeSpec.Npc("cinematic", new double[3], null, name, !name.isBlank(), skin, NpcSkins.slim(skin),
                "", "", "", "standing", List.of());
        Mannequin npc = at.getWorld().spawn(at, Mannequin.class, m -> {
            m.setVisibleByDefault(everyone);
            NpcSkins.apply(m, spec, log);
            m.setDescription(null);
            m.setMainHand(MainHand.RIGHT);
            if (!name.isBlank()) {
                m.customName(Text.mm(name));
                m.setCustomNameVisible(true);
            }
            m.setInvulnerable(true);
            m.setSilent(true);
            m.setCollidable(false);
            Props.tag(m, OWNER);
        });
        show(plugin, npc, everyone, viewers);
        return npc;
    }

    /** A speech bubble or popup: camera-facing text on a dark translucent card, hidden until {@link #fade}. */
    static TextDisplay text(Plugin plugin, Location at, boolean everyone, Collection<? extends Player> viewers,
                            int teleportTicks) {
        TextDisplay display = at.getWorld().spawn(at, TextDisplay.class, d -> {
            d.setVisibleByDefault(everyone);
            d.setBillboard(Display.Billboard.CENTER);
            d.setLineWidth(180);
            d.setShadowed(true);
            d.setTeleportDuration(teleportTicks);
            d.setInterpolationDuration(6);
            d.setBrightness(new Display.Brightness(15, 15));
            fade(d, false);
            Props.tag(d, OWNER);
        });
        show(plugin, display, everyone, viewers);
        return display;
    }

    static void fade(TextDisplay display, boolean visible) {
        display.setInterpolationDelay(0);
        display.setTextOpacity((byte) (visible ? 255 : 4));
        display.setBackgroundColor(Color.fromARGB(visible ? 170 : 0, 18, 10, 31));
    }

    static void show(Plugin plugin, Entity entity, boolean everyone, Collection<? extends Player> viewers) {
        if (!everyone) {
            for (Player viewer : viewers) {
                viewer.showEntity(plugin, entity);
            }
        }
    }

    /** The standing spot near {@code at}: on top of the highest solid block from 3 above to 8 below, else as is. */
    static Location ground(Location at) {
        World world = at.getWorld();
        int x = at.getBlockX();
        int z = at.getBlockZ();
        for (int y = at.getBlockY() + 3; y >= at.getBlockY() - 8; y--) {
            Block block = world.getBlockAt(x, y, z);
            if (block.getType().isSolid() && !block.getRelative(0, 1, 0).getType().isSolid()
                    && !block.getRelative(0, 2, 0).getType().isSolid()) {
                Location out = at.clone();
                out.setY(y + Math.max(0.5, Math.min(1, block.getBoundingBox().getMaxY() - y)));
                return out;
            }
        }
        return at.clone();
    }
}
