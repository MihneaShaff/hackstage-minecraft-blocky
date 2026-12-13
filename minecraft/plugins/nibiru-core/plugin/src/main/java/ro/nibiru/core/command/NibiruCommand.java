package ro.nibiru.core.command;

import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import ro.nibiru.core.NibiruCore;
import ro.nibiru.core.api.module.ModuleInfo;

import java.util.List;

/**
 * The original /nebuniru subcommands (info, reload, anchor, gen) with string arguments. /nebuniru itself is now a
 * Brigadier command (see {@code service.command.NibiruCommands}) that forwards these subcommands here unchanged.
 */
public final class NibiruCommand implements TabExecutor {

    private final NibiruCore plugin;

    public NibiruCommand(NibiruCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "info" : args[0].toLowerCase();
        switch (sub) {
            case "reload" -> {
                if (!sender.hasPermission("nibiru.admin")) return deny(sender);
                List<ModuleInfo> modules = plugin.reload();
                long failed = modules.stream().filter(m -> m.state() == ModuleInfo.State.FAILED).count();
                sender.sendMessage(NibiruCore.msg("<green>Config, points, zones and brands reloaded, world setup re-applied, "
                        + modules.size() + " module(s) reloaded" + (failed > 0 ? " <red>(" + failed + " failed, /nebuniru modules)" : ".")));
            }
            case "gen" -> {
                if (!sender.hasPermission("nibiru.admin")) return deny(sender);
                if (!worldEditPresent()) {
                    sender.sendMessage(NibiruCore.msg("<red>Generators need WorldEdit or FastAsyncWorldEdit."));
                    return true;
                }
                new ro.nibiru.core.gen.GenCommand(plugin).run(sender, args);
            }
            case "anchor" -> {
                if (!sender.hasPermission("nibiru.admin")) return deny(sender);
                World world = plugin.getServer().getWorld(plugin.getConfig().getString("build-world", "world"));
                if (world == null) {
                    sender.sendMessage(NibiruCore.msg("<red>Build world is not loaded."));
                    return true;
                }
                plugin.worldSetup().placeAnchor(world, true);
                sender.sendMessage(NibiruCore.msg("<green>Anchor block re-placed."));
            }
            default -> {
                sender.sendMessage(NibiruCore.msg("<white>NEBUNIRU <gray>core " + plugin.getPluginMeta().getVersion()));
                sender.sendMessage(NibiruCore.raw("<gray> /spawn <dark_gray>-</dark_gray> back to the anchor (0 80 0)"));
                sender.sendMessage(NibiruCore.raw("<gray> /wp list|tp|set|del <name> <dark_gray>-</dark_gray> shared build waypoints"));
                sender.sendMessage(NibiruCore.raw("<gray> /fs <1-10> <dark_gray>-</dark_gray> fly speed, <gray>/nv</gray> night vision"));
                sender.sendMessage(NibiruCore.raw("<gray> /bp files|place|list|clear <dark_gray>-</dark_gray> reference-image ground layers"));
                sender.sendMessage(NibiruCore.raw("<gray> /nebuniru gen <name> [paste] <dark_gray>-</dark_gray> generate structures (mainstage)"));
                sender.sendMessage(NibiruCore.raw("<gray> /nebuniru zone|brand|modules|pack <dark_gray>-</dark_gray> core registries (zones, brands, modules, resource pack)"));
                var extra = plugin.api().commands().registered();
                if (!extra.isEmpty()) {
                    sender.sendMessage(NibiruCore.raw("<gray> /nebuniru " + String.join("|", extra.stream().sorted().toList())
                            + " <dark_gray>-</dark_gray> module commands"));
                }
                sender.sendMessage(NibiruCore.raw("<gray> //wand, //set, //schem ... <dark_gray>-</dark_gray> WorldEdit"));
            }
        }
        return true;
    }

    /** Generator names for tab completion (empty without WorldEdit). */
    public List<String> genNames() {
        return worldEditPresent() ? ro.nibiru.core.gen.GenCommand.names() : List.of();
    }

    private boolean worldEditPresent() {
        var pm = plugin.getServer().getPluginManager();
        return pm.isPluginEnabled("WorldEdit") || pm.isPluginEnabled("FastAsyncWorldEdit");
    }

    private static boolean deny(CommandSender sender) {
        sender.sendMessage(NibiruCore.msg("<red>No permission."));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("info", "reload", "anchor", "gen");
        if (args.length == 2 && args[0].equalsIgnoreCase("gen") && worldEditPresent()) return ro.nibiru.core.gen.GenCommand.names();
        if (args.length == 3 && args[0].equalsIgnoreCase("gen")) return List.of("paste");
        return List.of();
    }
}
