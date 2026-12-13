package ro.nibiru.core.command;

import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import ro.nibiru.core.NibiruCore;

public final class SpawnCommand implements CommandExecutor {

    private final NibiruCore plugin;

    public SpawnCommand(NibiruCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(NibiruCore.msg("<red>Players only."));
            return true;
        }
        World world = plugin.getServer().getWorld(plugin.getConfig().getString("build-world", "world"));
        if (world == null) world = player.getWorld();
        player.teleportAsync(plugin.worldSetup().spawn(world), PlayerTeleportEvent.TeleportCause.COMMAND);
        player.sendMessage(NibiruCore.msg("<gray>Teleported to the anchor."));
        return true;
    }
}
