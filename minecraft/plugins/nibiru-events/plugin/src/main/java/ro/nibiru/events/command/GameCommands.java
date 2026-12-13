package ro.nibiru.events.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.function.Predicate;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.util.Text;

/** {@code /ne chess ...} and {@code /ne maze ...}: the giant chess board and the hedge maze (docs/CHESS-MAZE.md). */
final class GameCommands {

    private GameCommands() {
    }

    static void help(CommandSender sender, boolean admin) {
        sender.sendMessage(Text.mm("<gold>/ne chess resign <gray>• abandoneaza partida de Sah Gigant"));
        if (admin) sender.sendMessage(Text.mm("<gray>/ne chess|maze build | restore | status"));
    }

    static void attach(NibiruEventsPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root,
                       Predicate<CommandSourceStack> admin) {
        var chess = Commands.literal("chess");
        var maze = Commands.literal("maze");
        for (String action : List.of("build", "restore", "status")) {
            chess.then(Commands.literal(action).requires(admin).executes(ctx -> reply(ctx, plugin.chess().command(action))));
            maze.then(Commands.literal(action).requires(admin).executes(ctx -> reply(ctx, plugin.maze().command(action))));
        }
        chess.then(Commands.literal("resign").executes(ctx -> {
            if (!(ctx.getSource().getExecutor() instanceof Player player)) return reply(ctx, "<red>Doar pentru jucatori.");
            return reply(ctx, plugin.chess().resignCommand(player));
        }));
        root.then(chess);
        root.then(maze);
    }

    private static int reply(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().getSender().sendMessage(Text.prefixed(message));
        return message.startsWith("<red>") ? 0 : Command.SINGLE_SUCCESS;
    }
}
