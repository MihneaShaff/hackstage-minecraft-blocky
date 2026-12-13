package ro.nibiru.events.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.util.Text;

/** {@code /scena} for players and {@code /ne scena} for organisers: a player's own show on the main stage (docs/YOUR-SHOW.md). */
public final class OpenStageCommands {

    private OpenStageCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> player(NibiruEventsPlugin plugin) {
        return Commands.literal("scena")
                .executes(ctx -> as(ctx, plugin.openStage()::open))
                .then(Commands.literal("urca").executes(ctx -> as(ctx, plugin.openStage()::climb)))
                .then(Commands.literal("iesi").executes(ctx -> as(ctx, plugin.openStage()::leave)))
                .then(Commands.literal("top").executes(ctx -> as(ctx, plugin.openStage()::top)))
                .build();
    }

    static void attach(NibiruEventsPlugin plugin, LiteralArgumentBuilder<CommandSourceStack> root, Predicate<CommandSourceStack> admin) {
        root.then(Commands.literal("scena").requires(admin)
                .executes(ctx -> reply(ctx, plugin.openStage().status()))
                .then(Commands.literal("status").executes(ctx -> reply(ctx, plugin.openStage().status())))
                .then(Commands.literal("on").executes(ctx -> reply(ctx, List.of(plugin.openStage().enable(true)))))
                .then(Commands.literal("off").executes(ctx -> reply(ctx, List.of(plugin.openStage().enable(false)))))
                .then(Commands.literal("stop").executes(ctx -> reply(ctx, List.of(plugin.openStage().stop()))))
                .then(Commands.literal("invite").then(Commands.argument("player", StringArgumentType.word()).suggests((ctx, builder) -> {
                    Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n -> n.toLowerCase().startsWith(builder.getRemainingLowerCase())).forEach(builder::suggest);
                    return builder.buildFuture();
                }).executes(ctx -> invite(plugin, ctx, null)).then(Commands.argument("song", StringArgumentType.word()).suggests((ctx, builder) -> {
                    plugin.openStage().songIds().stream().filter(id -> id.startsWith(builder.getRemainingLowerCase())).forEach(builder::suggest);
                    return builder.buildFuture();
                }).executes(ctx -> invite(plugin, ctx, StringArgumentType.getString(ctx, "song")))))));
    }

    private static int invite(NibiruEventsPlugin plugin, CommandContext<CommandSourceStack> ctx, String song) {
        Player player = Bukkit.getPlayerExact(StringArgumentType.getString(ctx, "player"));
        return reply(ctx, List.of(player == null ? "<red>Jucatorul nu e pe server.</red>" : plugin.openStage().invite(player, song)));
    }

    private static int as(CommandContext<CommandSourceStack> ctx, Consumer<Player> action) {
        if (ctx.getSource().getExecutor() instanceof Player player) action.accept(player);
        else ctx.getSource().getSender().sendMessage(Text.prefixed("<red>Doar din joc.</red>"));
        return Command.SINGLE_SUCCESS;
    }

    private static int reply(CommandContext<CommandSourceStack> ctx, List<String> lines) {
        lines.forEach(line -> ctx.getSource().getSender().sendMessage(Text.prefixed(line)));
        return Command.SINGLE_SUCCESS;
    }
}
