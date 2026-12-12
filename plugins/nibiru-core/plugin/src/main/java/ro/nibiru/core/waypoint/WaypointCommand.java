package ro.nibiru.core.waypoint;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import ro.nibiru.core.NibiruCore;
import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.point.Point;
import ro.nibiru.core.api.point.PointService;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** /wp: shared build waypoints, stored as core points (points.yml) so modules see the same locations. */
public final class WaypointCommand implements TabExecutor {

    private final PointService points;

    public WaypointCommand(PointService points) {
        this.points = points;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("list")) {
            List<Point> all = points.list();
            if (all.isEmpty()) {
                sender.sendMessage(NibiruCore.msg("<gray>No waypoints yet. <white>/wp set <name></white>"));
                return true;
            }
            sender.sendMessage(NibiruCore.msg("<gray>Waypoints (" + all.size() + "):"));
            for (Point p : all) {
                String where = p.toLocation().isEmpty() ? "<red>world missing</red>" : p.blockX() + " " + p.blockY() + " " + p.blockZ();
                sender.sendMessage(NibiruCore.raw("<click:run_command:/wp tp " + p.id() + "><hover:show_text:'Teleport'>"
                        + " <light_purple>" + p.id() + "</light_purple> <dark_gray>" + where + " · " + NibiruCore.esc(p.createdBy())
                        + "</dark_gray></hover></click>"));
            }
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(NibiruCore.msg("<red>Players only."));
            return true;
        }
        if (args.length < 2) {
            player.sendMessage(NibiruCore.msg("<red>Usage: /wp <list|tp|set|del> <name>"));
            return true;
        }
        Optional<String> parsed = Ids.normalize(args[1]);
        if (parsed.isEmpty()) {
            player.sendMessage(NibiruCore.msg("<red>Names: a-z, 0-9, _ and -, up to 64 chars, starting and ending with a letter or digit."));
            return true;
        }
        String name = parsed.get();
        switch (sub) {
            case "tp", "go" -> {
                Optional<Point> point = points.get(name);
                Optional<Location> l = point.flatMap(Point::toLocation);
                if (point.isEmpty()) {
                    player.sendMessage(NibiruCore.msg("<red>No waypoint <white>" + name + "</white>."));
                } else if (l.isEmpty()) {
                    player.sendMessage(NibiruCore.msg("<red>World <white>" + NibiruCore.esc(point.get().world()) + "</white> is not loaded."));
                } else {
                    player.teleportAsync(l.get(), PlayerTeleportEvent.TeleportCause.COMMAND);
                    player.sendMessage(NibiruCore.msg("<gray>Teleported to <light_purple>" + name + "</light_purple>."));
                }
            }
            case "set" -> {
                if (!player.hasPermission("nibiru.wp.manage")) return deny(player);
                points.set(name, player.getLocation(), player.getName());
                player.sendMessage(NibiruCore.msg("<green>Waypoint <light_purple>" + name + "</light_purple> saved."));
            }
            case "del", "delete" -> {
                if (!player.hasPermission("nibiru.wp.manage")) return deny(player);
                player.sendMessage(points.delete(name)
                        ? NibiruCore.msg("<gray>Deleted <light_purple>" + name + "</light_purple>.")
                        : NibiruCore.msg("<red>No waypoint <white>" + name + "</white>."));
            }
            default -> player.sendMessage(NibiruCore.msg("<red>Usage: /wp <list|tp|set|del> <name>"));
        }
        return true;
    }

    private static boolean deny(CommandSender sender) {
        sender.sendMessage(NibiruCore.msg("<red>No permission."));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return filter(List.of("list", "tp", "set", "del"), args[0]);
        if (args.length == 2 && !args[0].equalsIgnoreCase("set")) {
            return filter(points.list().stream().map(Point::id).toList(), args[1]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.startsWith(p)).toList();
    }
}
