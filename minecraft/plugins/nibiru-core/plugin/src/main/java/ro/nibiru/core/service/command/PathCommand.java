package ro.nibiru.core.service.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.FinePositionResolver;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.path.Route;
import ro.nibiru.core.api.path.RoutePoint;
import ro.nibiru.core.service.path.PathService;

import java.util.Locale;

import static ro.nibiru.core.NibiruCore.msg;

/** {@code /nebuniru path [<from>] <to>}: try a route and see it as green dust for 20 seconds. Admins only. */
final class PathCommand {

    private final Plugin plugin;
    private final PathService paths;

    PathCommand(Plugin plugin, PathService paths) {
        this.plugin = plugin;
        this.paths = paths;
    }

    LiteralArgumentBuilder<CommandSourceStack> tree() {
        return Commands.literal("path").requires(s -> s.getSender().hasPermission("nibiru.admin"))
                .executes(ctx -> stats(ctx.getSource().getSender()))
                .then(Commands.argument("a", ArgumentTypes.finePosition(true))
                        .executes(ctx -> run(ctx, ctx.getSource().getLocation(), place(ctx, "a")))
                        .then(Commands.argument("b", ArgumentTypes.finePosition(true))
                                .executes(ctx -> run(ctx, place(ctx, "a"), place(ctx, "b")))));
    }

    private static Location place(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
        World world = ctx.getSource().getLocation().getWorld();
        return ctx.getArgument(name, FinePositionResolver.class).resolve(ctx.getSource()).toLocation(world);
    }

    private int stats(CommandSender to) {
        PathService.Stats s = paths.stats();
        to.sendMessage(msg(String.format(Locale.ROOT, "<gray>%d chunks, %d places to stand, %d block shapes, %d chunks queued. "
                        + "%d routes; the last search took %.1f ms for %d places. Main thread: %.0f ms in all, at most %.1f ms in a tick.",
                s.chunks(), s.cells(), s.shapes(), s.queued(), s.routes(), s.lastSearchMs(), s.lastExpanded(), s.totalTickMs(), s.worstTickMs())));
        return Command.SINGLE_SUCCESS;
    }

    private int run(CommandContext<CommandSourceStack> ctx, Location from, Location to) {
        CommandSender sender = ctx.getSource().getSender();
        paths.route(from, to).thenAccept(route -> {
            PathService.Stats s = paths.stats();
            sender.sendMessage(msg(String.format(Locale.ROOT, "<white>%s</white> <gray>%.0f m, %d corners, answer in %d ms (search %.1f ms, %d places)",
                    route.status().name().toLowerCase(Locale.ROOT), route.length(), route.points().size(), route.took().toMillis(),
                    s.lastSearchMs(), s.lastExpanded())));
            if (route.found() && sender instanceof Player player) show(player, route);
        });
        return Command.SINGLE_SUCCESS;
    }

    private void show(Player player, Route route) {
        Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(0x5cf27a), 0.8f);
        long end = System.currentTimeMillis() + 20_000;
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!player.isOnline() || System.currentTimeMillis() > end) {
                task.cancel();
                return;
            }
            Location eye = player.getLocation();
            double near = route.nearest(eye.getX(), eye.getY(), eye.getZ()).at();
            for (double at = Math.max(0, near - 30); at <= Math.min(route.length(), near + 50); at += 0.5) {
                RoutePoint p = route.at(at);
                player.spawnParticle(Particle.DUST, p.x(), p.y() + 0.2, p.z(), 1, 0, 0, 0, 0, dust);
            }
        }, 1L, 5L);
    }
}
