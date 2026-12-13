package ro.nibiru.events.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.function.Predicate;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.util.Text;

/** {@code /ne program}: who sings where, and the organiser's hand on it (docs/PROGRAMME.md). */
final class ProgrammeCommands {

    private ProgrammeCommands() {
    }

    static void attach(NibiruEventsPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root, Predicate<CommandSourceStack> admin) {
        root.then(Commands.literal("program").requires(admin)
                .executes(ctx -> reply(ctx, status(plugin)))
                .then(Commands.literal("status").executes(ctx -> reply(ctx, status(plugin))))
                .then(Commands.literal("list").executes(ctx -> reply(ctx, plugin.programme().list())))
                .then(Commands.literal("next").executes(ctx -> reply(ctx, List.of(plugin.programme().next()))))
                .then(Commands.literal("on").executes(ctx -> reply(ctx, List.of(plugin.programme().enable(true)))))
                .then(Commands.literal("off").executes(ctx -> reply(ctx, List.of(plugin.programme().enable(false)))))
                .then(Commands.literal("start").then(act(plugin).executes(ctx -> reply(ctx, List.of(plugin.programme().start(id(ctx)))))))
                .then(Commands.literal("skip").then(act(plugin).executes(ctx -> reply(ctx, List.of(plugin.programme().skip(id(ctx)))))))
                .then(Commands.literal("stop").executes(ctx -> reply(ctx, List.of(plugin.programme().stop(null))))
                        .then(act(plugin).executes(ctx -> reply(ctx, List.of(plugin.programme().stop(id(ctx))))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> act(NibiruEventsPlugin plugin) {
        return Commands.argument("act", StringArgumentType.word()).suggests((ctx, builder) -> {
            plugin.programme().actIds().stream().filter(a -> a.startsWith(builder.getRemainingLowerCase())).forEach(builder::suggest);
            return builder.buildFuture();
        });
    }

    private static String id(CommandContext<CommandSourceStack> ctx) {
        return StringArgumentType.getString(ctx, "act");
    }

    private static int reply(CommandContext<CommandSourceStack> ctx, List<String> lines) {
        lines.forEach(line -> ctx.getSource().getSender().sendMessage(Text.prefixed(line)));
        return Command.SINGLE_SUCCESS;
    }

    private static List<String> status(NibiruEventsPlugin plugin) {
        List<String> out = new java.util.ArrayList<>(plugin.programme().status());
        var arena = plugin.arena();
        if (arena != null) out.add("<gray>Arena A: " + arena.crowdSize() + " oameni in public" + (arena.nowPlaying().isEmpty() ? "" : ", se aude " + ro.nibiru.events.util.Text.escape(arena.nowPlaying()))
                + ", " + arena.lightShowCount() + " show-uri de lumini</gray>");
        return out;
    }
}
