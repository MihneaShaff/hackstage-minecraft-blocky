package ro.nibiru.events.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import org.bukkit.command.CommandSender;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.stage.AccessZones;
import ro.nibiru.events.stage.StagePlayback;
import ro.nibiru.events.util.Text;

final class StageCommands {
    static void help(CommandSender sender) {
        if (AccessZones.crew(sender)) sender.sendMessage(Text.mm("<gray>/ne foh play | loop | stop | blackout</gray>"));
        if (AccessZones.operator(sender)) sender.sendMessage(Text.mm("<gray>/ne console</gray>"));
    }

    static void attach(NibiruEventsPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root) {
        var playback = new StagePlayback(plugin);
        var desk = Commands.literal("foh").requires(s -> AccessZones.crew(s.getSender()));
        for (String action : List.of("play", "loop", "stop", "blackout")) {
            desk.then(Commands.literal(action).executes(ctx -> {
                var sender = ctx.getSource().getSender();
                if (!AccessZones.crew(sender)) return 0;
                sender.sendMessage(Text.prefixed(playback.control(action)));
                return 1;
            }));
        }
        root.then(desk);
    }
}
