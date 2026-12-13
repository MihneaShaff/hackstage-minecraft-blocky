package ro.nibiru.events.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.function.Predicate;
import org.bukkit.command.CommandSender;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.rides.RidesService;
import ro.nibiru.events.util.Text;

/** {@code /ne rides status|reload|open|close|start|stop <ride>|swap|restore <ride|all>}: the Lunapark rides and the roller rink (docs/RIDES.md). */
final class RideCommands {

    private RideCommands() {
    }

    static void help(CommandSender sender) {
        sender.sendMessage(Text.mm("<gray>/ne rides status | reload | open|close|start|stop <atractie> | swap|restore <atractie|all></gray>"));
    }

    static void attach(NibiruEventsPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root,
                       Predicate<CommandSourceStack> admin) {
        var rides = Commands.literal("rides").requires(admin)
                .executes(ctx -> run(ctx.getSource().getSender(), plugin, "status", null));
        for (String action : new String[]{"status", "reload"})
            rides.then(Commands.literal(action).executes(ctx -> run(ctx.getSource().getSender(), plugin, action, null)));
        for (String action : new String[]{"open", "close", "start", "stop", "swap", "restore"})
            rides.then(Commands.literal(action).then(Commands.argument("ride", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        java.util.stream.Stream.concat(RidesService.IDS.stream(),
                                        action.equals("swap") || action.equals("restore") ? java.util.stream.Stream.of("all")
                                                : java.util.stream.Stream.empty()).filter(id -> id.startsWith(builder.getRemainingLowerCase()))
                                .forEach(builder::suggest);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> run(ctx.getSource().getSender(), plugin, action,
                            StringArgumentType.getString(ctx, "ride")))));
        root.then(rides);
    }

    private static int run(CommandSender sender, NibiruEventsPlugin plugin, String action, String ride) {
        var lines = plugin.rides().command(action, ride);
        for (String line : lines) sender.sendMessage(Text.prefixed(line));
        return lines.stream().anyMatch(l -> l.startsWith("<red>Atractie")) ? 0 : Command.SINGLE_SUCCESS;
    }
}
