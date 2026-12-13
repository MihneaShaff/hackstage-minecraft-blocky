package ro.nibiru.events.stage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import ro.nibiru.events.util.Text;

public final class AccessZones {
    private AccessZones() {}

    public static boolean operator(CommandSender player) {
        return player.hasPermission("nibiru.events.operator") || player.hasPermission("nibiru.events.admin");
    }

    public static boolean crew(CommandSender player) {
        return operator(player) || player.hasPermission("nibiru.events.crew");
    }

    private static final java.util.Set<java.util.UUID> GUESTS = new java.util.HashSet<>();

    /** Lets one player through the crew gates and lanes for a while, for their own show. Whoever gives a pass takes it back. */
    public static void pass(Player player, boolean on) {
        if (on) GUESTS.add(player.getUniqueId());
        else GUESTS.remove(player.getUniqueId());
    }

    /** The player has a pass: their own show is on. */
    public static boolean guest(Player player) {
        return GUESTS.contains(player.getUniqueId());
    }

    public static boolean admitted(Player player) {
        return crew(player) || guest(player);
    }

    record Exit(int x, int z) {}

    static boolean inside(List<StageBox> zones, int x, int y, int z) {
        for (var b : zones) if (b.contains(x, y, z)) return true;
        return false;
    }

    // Try the nearest outside face first. Overlapping regions and solid railings can rule out an exit.
    static List<Exit> exits(List<StageBox> zones, int x, int y, int z) {
        var exits = new ArrayList<Exit>();
        // Include intersections of faces from different boxes, e.g. beside the runway
        // AND in front of the pit. Only computed for an actual trespass.
        var xs = new ArrayList<>(List.of(x));
        var zs = new ArrayList<>(List.of(z));
        for (var b : zones) {
            xs.add(b.x0() - 1);
            xs.add(b.x1() + 1);
            zs.add(b.z0() - 1);
            zs.add(b.z1() + 1);
        }
        for (int ex : xs) {
            for (int ez : zs) {
                if (!inside(zones, ex, y, ez)) exits.add(new Exit(ex, ez));
            }
        }
        exits.sort(Comparator.comparingInt(e -> Math.abs(e.x - x) + Math.abs(e.z - z)));
        return exits;
    }

    static void check(World world, List<StageBox> zones) {
        int ground = zones.stream().mapToInt(StageBox::y0).min().orElseThrow();
        for (Player p : world.getPlayers()) {
            if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) continue;
            Location at = p.getLocation();
            int x = at.getBlockX(), y = at.getBlockY(), z = at.getBlockZ();
            if (!inside(zones, x, y, z) || admitted(p)) continue;
            p.sendActionBar(Text.mm("<gold>Zona echipei. Te rugam sa ramai in public.</gold>"));
            for (Exit exit : exits(zones, x, y, z)) {
                if (!world.isChunkLoaded(exit.x >> 4, exit.z >> 4)) continue;
                // Return to the plaza, never drop somebody off the deck or push through iron bars.
                if (inside(zones, exit.x, ground, exit.z)
                        || !world.getBlockAt(exit.x, ground - 1, exit.z).getType().isSolid()
                        || !world.getBlockAt(exit.x, ground, exit.z).isEmpty()
                        || !world.getBlockAt(exit.x, ground + 1, exit.z).isEmpty()) continue;
                var target = new Location(world, exit.x + .5, ground, exit.z + .5, at.getYaw(), at.getPitch());
                Vector direction = target.toVector().subtract(at.toVector()).setY(0).normalize();
                if (y == ground && at.distanceSquared(target) < 1.1 && at.getBlock().isEmpty()) {
                    p.setVelocity(direction.multiply(.34).setY(.1));
                } else if (p.teleport(target)) {
                    p.setFallDistance(0);
                    p.setVelocity(direction.multiply(.12));
                }
                break;
            }
        }
    }
}
