package ro.nibiru.core.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import ro.nibiru.core.NibiruCore;

import java.util.List;
import java.util.stream.IntStream;

public final class FlySpeedCommand implements TabExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(NibiruCore.msg("<red>Players only."));
            return true;
        }
        int level;
        try {
            level = args.length == 0 ? 1 : Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            level = -1;
        }
        if (level < 1 || level > 10) {
            player.sendMessage(NibiruCore.msg("<red>Usage: /flyspeed <1-10></red> <gray>(1 = vanilla)"));
            return true;
        }
        // Vanilla fly speed is 0.1; 10 maps to the maximum of 1.0.
        player.setFlySpeed(level / 10f);
        player.sendMessage(NibiruCore.msg("<gray>Fly speed set to <white>" + level + "</white>."));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return args.length == 1 ? IntStream.rangeClosed(1, 10).mapToObj(String::valueOf).toList() : List.of();
    }
}
