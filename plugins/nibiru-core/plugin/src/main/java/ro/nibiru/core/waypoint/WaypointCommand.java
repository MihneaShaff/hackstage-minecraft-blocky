package ro.nibiru.core.waypoint;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import ro.nibiru.core.NibiruCore;

import java.util.List;
import java.util.Locale;

public final class WaypointCommand implements TabExecutor {

    private final WaypointStore store;

    public WaypointCommand(NibiruCore plugin, WaypointStore store) {
        this.store = store;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("list")) {
            List<String> names = store.names();
            if (names.isEmpty()) {
                sender.sendMessage(NibiruCore.msg("<gray>No waypoints yet. <white>/wp set <name></white>"));
                return true;
            }
            sender.sendMessage(NibiruCore.msg("<gray>Waypoints (" + names.size() + "):"));
            for (String name : names) {
                Location l = store.get(name);
                String where = l == null ? "<red>world missing" : l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ();
                sender.sendMessage(NibiruCore.raw("<click:run_command:/wp tp " + name + "><hover:show_text:'Teleport'>"
                        + " <light_purple>" + name + "</light_purple> <dark_gray>" + where + " · " + store.creator(name) + "</dark_gray></hover></click>"));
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
        String name = WaypointStore.normalize(args[1]);
        if (name == null) {
            player.sendMessage(NibiruCore.msg("<red>Names: a-z, 0-9, _ and -, up to 32 chars."));
            return true;
        }
        switch (sub) {
            case "tp", "go" -> {
                Location l = store.get(name);
                if (l == null) {
                    player.sendMessage(NibiruCore.msg("<red>No waypoint <white>" + name + "</white>."));
                } else {
                    player.teleportAsync(l, PlayerTeleportEvent.TeleportCause.COMMAND);
                    player.sendMessage(NibiruCore.msg("<gray>Teleported to <light_purple>" + name + "</light_purple>."));
                }
            }
            case "set" -> {
                if (!player.hasPermission("nibiru.wp.manage")) return deny(player);
                store.set(name, player.getLocation(), player.getName());
                player.sendMessage(NibiruCore.msg("<green>Waypoint <light_purple>" + name + "</light_purple> saved."));
            }
            case "del", "delete" -> {
                if (!player.hasPermission("nibiru.wp.manage")) return deny(player);
                player.sendMessage(store.delete(name)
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
        if (args.length == 2 && !args[0].equalsIgnoreCase("set")) return filter(store.names(), args[1]);
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.startsWith(p)).toList();
    }
}
