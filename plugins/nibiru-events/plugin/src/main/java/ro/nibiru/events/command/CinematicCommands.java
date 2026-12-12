package ro.nibiru.events.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.cinematic.CinematicService;
import ro.nibiru.events.cinematic.CinematicSpec;
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.util.Text;

/** {@code /ne cinematic ...}: play, preview and author the presentation tours (docs/CINEMATIC.md). */
final class CinematicCommands {

    private CinematicCommands() {
    }

    static void help(CommandSender sender) {
        sender.sendMessage(Text.mm("<gray>/ne cinematic play <id> [jucator] | stop [jucator] | list | shot <id> <n> | here [id]</gray>"));
    }

    static void attach(NibiruEventsPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root,
                       Predicate<CommandSourceStack> admin) {
        CinematicService cinematics = plugin.cinematics();
        SuggestionProvider<CommandSourceStack> ids = suggest(() -> cinematics.all().stream().map(CinematicSpec::id).toList());
        SuggestionProvider<CommandSourceStack> players = suggest(() -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
        root.then(Commands.literal("cinematic").requires(admin)
                .then(Commands.literal("list").executes(ctx -> list(ctx, cinematics)))
                .then(Commands.literal("play")
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                                .executes(ctx -> play(ctx, cinematics, null, 0))
                                .then(Commands.argument("player", StringArgumentType.word()).suggests(players)
                                        .executes(ctx -> play(ctx, cinematics, StringArgumentType.getString(ctx, "player"), 0)))))
                .then(Commands.literal("shot")
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(ids)
                                .then(Commands.argument("n", IntegerArgumentType.integer(1, 999))
                                        .executes(ctx -> play(ctx, cinematics, null, IntegerArgumentType.getInteger(ctx, "n"))))))
                .then(Commands.literal("stop")
                        .executes(ctx -> stop(ctx, cinematics, null))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(players)
                                .executes(ctx -> stop(ctx, cinematics, StringArgumentType.getString(ctx, "player")))))
                .then(Commands.literal("here")
                        .executes(ctx -> here(ctx, cinematics, null))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> {
                                    List<String> all = new ArrayList<>(cinematics.all().stream().map(CinematicSpec::id).toList());
                                    all.addAll(plugin.zones().anchorIds());
                                    return all;
                                }))
                                .executes(ctx -> here(ctx, cinematics, StringArgumentType.getString(ctx, "id"))))));
    }

    private static int list(CommandContext<CommandSourceStack> ctx, CinematicService cinematics) {
        CommandSender sender = ctx.getSource().getSender();
        sender.sendMessage(Text.prefixed("<white>Cinematice:</white>"));
        for (CinematicSpec spec : cinematics.all()) {
            List<String> missing = cinematics.missingAnchors(spec);
            sender.sendMessage(Text.mm("<gray>•</gray> <white>" + spec.id() + "</white> <dark_gray>(" + Text.escape(spec.name())
                    + ", " + spec.shots().size() + " shot-uri, " + Durations.clock(Math.round(spec.length())) + ")</dark_gray>"
                    + (missing.isEmpty() ? "" : " <red>ancore lipsa: " + String.join(", ", missing) + "</red>")));
        }
        cinematics.errors().forEach((file, error) ->
                sender.sendMessage(Text.mm("<red>• " + file + ": " + Text.escape(error) + "</red>")));
        return Command.SINGLE_SUCCESS;
    }

    private static int play(CommandContext<CommandSourceStack> ctx, CinematicService cinematics, String name, int shot) {
        Player viewer = viewer(ctx, name);
        if (viewer == null) {
            return 0;
        }
        String id = StringArgumentType.getString(ctx, "id");
        try {
            List<String> warnings = cinematics.play(viewer, id, shot);
            reply(ctx, "<green>Cinematic</green> <white>" + id + "</white>" + (shot > 0 ? " <green>shot " + shot + "</green>" : "")
                    + " <green>pentru " + viewer.getName() + ". SHIFT sau /ne cinematic stop il opreste.</green>");
            warnings.forEach(w -> reply(ctx, "<yellow>" + Text.escape(w) + "</yellow>"));
            return Command.SINGLE_SUCCESS;
        } catch (IllegalArgumentException e) {
            reply(ctx, "<red>" + Text.escape(e.getMessage()) + "</red>");
            return 0;
        }
    }

    private static int stop(CommandContext<CommandSourceStack> ctx, CinematicService cinematics, String name) {
        Player viewer = viewer(ctx, name);
        if (viewer == null) {
            return 0;
        }
        reply(ctx, cinematics.stop(viewer) ? "<yellow>Cinematic oprit pentru " + viewer.getName() + ".</yellow>"
                : "<gray>" + viewer.getName() + " nu urmareste niciun cinematic.</gray>");
        return Command.SINGLE_SUCCESS;
    }

    private static int here(CommandContext<CommandSourceStack> ctx, CinematicService cinematics, String hint) {
        if (!(ctx.getSource().getExecutor() instanceof Player player)) {
            reply(ctx, "<red>Doar pentru jucatori.</red>");
            return 0;
        }
        try {
            String line = cinematics.here(player, hint);
            reply(ctx, "<gray>Keyframe pentru pozitia si privirea ta (click = copiaza):</gray>");
            player.sendMessage(Component.text(line, NamedTextColor.WHITE)
                    .clickEvent(ClickEvent.copyToClipboard(line))
                    .hoverEvent(HoverEvent.showText(Text.mm("<gray>Copiaza in clipboard</gray>"))));
            return Command.SINGLE_SUCCESS;
        } catch (IllegalArgumentException e) {
            reply(ctx, "<red>" + Text.escape(e.getMessage()) + "</red>");
            return 0;
        }
    }

    private static Player viewer(CommandContext<CommandSourceStack> ctx, String name) {
        if (name != null) {
            Player target = Bukkit.getPlayerExact(name);
            if (target == null) {
                reply(ctx, "<red>Jucatorul " + Text.escape(name) + " nu e online.</red>");
            }
            return target;
        }
        if (ctx.getSource().getExecutor() instanceof Player player) {
            return player;
        }
        reply(ctx, "<red>Din consola, spune si jucatorul.</red>");
        return null;
    }

    private static void reply(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().getSender().sendMessage(Text.prefixed(message));
    }

    private static SuggestionProvider<CommandSourceStack> suggest(Supplier<List<String>> values) {
        return (ctx, builder) -> {
            String typed = builder.getRemainingLowerCase();
            for (String value : values.get()) {
                if (value.toLowerCase().startsWith(typed)) {
                    builder.suggest(value);
                }
            }
            return builder.buildFuture();
        };
    }
}
