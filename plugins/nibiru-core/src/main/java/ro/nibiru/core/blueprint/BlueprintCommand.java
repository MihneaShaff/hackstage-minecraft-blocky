package ro.nibiru.core.blueprint;

import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import ro.nibiru.core.NibiruCore;

import java.util.List;
import java.util.Locale;

/**
 * /bp files
 * /bp place <file> <widthBlocks> [y] [centerX centerZ]   (centre defaults to your position)
 * /bp list
 * /bp clear <id>
 */
public final class BlueprintCommand implements TabExecutor {

    private final NibiruCore plugin;
    private final BlueprintService service;

    public BlueprintCommand(NibiruCore plugin, BlueprintService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "files" -> {
                List<String> files = service.files();
                sender.sendMessage(NibiruCore.msg(files.isEmpty()
                        ? "<gray>No images. Drop PNG/JPG files into <white>plugins/NibiruCore/blueprints/</white>."
                        : "<gray>Images: <white>" + String.join("<dark_gray>, </dark_gray>", files)));
            }
            case "list" -> {
                List<String> placed = service.describe();
                if (placed.isEmpty()) sender.sendMessage(NibiruCore.msg("<gray>No blueprints placed."));
                else placed.forEach(line -> sender.sendMessage(NibiruCore.raw(" <light_purple>" + line)));
            }
            case "place" -> place(sender, args);
            case "clear" -> {
                if (args.length < 2) return usage(sender);
                try {
                    String error = service.clear(sender, Integer.parseInt(args[1].replace("#", "")));
                    if (error != null) sender.sendMessage(NibiruCore.msg("<red>" + error));
                } catch (NumberFormatException e) {
                    return usage(sender);
                }
            }
            default -> usage(sender);
        }
        return true;
    }

    private void place(CommandSender sender, String[] args) {
        if (args.length < 3) {
            usage(sender);
            return;
        }
        try {
            int width = Integer.parseInt(args[2]);
            if (width < 2) throw new NumberFormatException();
            int y = args.length >= 4 ? Integer.parseInt(args[3]) : plugin.getConfig().getInt("blueprint.default-y", 64);
            World world;
            int cx, cz;
            if (args.length >= 6) {
                cx = Integer.parseInt(args[4]);
                cz = Integer.parseInt(args[5]);
                world = sender instanceof Player p ? p.getWorld()
                        : plugin.getServer().getWorld(plugin.getConfig().getString("build-world", "world"));
            } else if (sender instanceof Player p) {
                cx = p.getLocation().getBlockX();
                cz = p.getLocation().getBlockZ();
                world = p.getWorld();
            } else {
                sender.sendMessage(NibiruCore.msg("<red>From console give centerX centerZ."));
                return;
            }
            if (world == null) {
                sender.sendMessage(NibiruCore.msg("<red>Build world is not loaded."));
                return;
            }
            String error = service.place(sender, args[1], width, world, y, cx, cz);
            if (error != null) sender.sendMessage(NibiruCore.msg("<red>" + error));
        } catch (NumberFormatException e) {
            usage(sender);
        }
    }

    private static boolean usage(CommandSender sender) {
        sender.sendMessage(NibiruCore.msg("<gray>/bp files <dark_gray>|</dark_gray> /bp list <dark_gray>|</dark_gray> /bp clear <id>"));
        sender.sendMessage(NibiruCore.raw("<gray>/bp place <file> <widthBlocks> [y] [centerX centerZ] <dark_gray>- top of image = north"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return filter(List.of("files", "place", "list", "clear"), args[0]);
        if (args.length == 2 && args[0].equalsIgnoreCase("place")) return filter(service.files(), args[1]);
        if (args.length == 2 && args[0].equalsIgnoreCase("clear")) return filter(service.ids(), args[1]);
        if (args.length == 3 && args[0].equalsIgnoreCase("place")) return List.of("256", "512", "700", "1000");
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(p)).toList();
    }
}
