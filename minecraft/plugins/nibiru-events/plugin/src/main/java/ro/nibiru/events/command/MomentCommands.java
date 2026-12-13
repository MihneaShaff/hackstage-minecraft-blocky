package ro.nibiru.events.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.function.Predicate;
import org.bukkit.command.CommandSender;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.util.Text;

/** {@code /ne moment}: sponsored moments on the main stage (docs/PROGRAMME.md). */
final class MomentCommands {

    private MomentCommands() {
    }

    static void attach(NibiruEventsPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root, Predicate<CommandSourceStack> admin) {
        root.then(Commands.literal("moment").requires(admin)
                .executes(ctx -> reply(ctx.getSource().getSender(), plugin.moments().list()))
                .then(Commands.literal("list").executes(ctx -> reply(ctx.getSource().getSender(), plugin.moments().list())))
                .then(Commands.literal("stop").executes(ctx -> reply(ctx.getSource().getSender(), List.of(plugin.moments().stop()))))
                .then(Commands.literal("start").then(Commands.argument("moment", StringArgumentType.word()).suggests((ctx, builder) -> {
                    plugin.moments().ids().stream().filter(id -> id.startsWith(builder.getRemainingLowerCase())).forEach(builder::suggest);
                    return builder.buildFuture();
                }).executes(ctx -> reply(ctx.getSource().getSender(), List.of(plugin.moments().start(StringArgumentType.getString(ctx, "moment"))))))));
    }

    private static int reply(CommandSender sender, List<String> lines) {
        lines.forEach(line -> sender.sendMessage(Text.prefixed(line)));
        return Command.SINGLE_SUCCESS;
    }
}
