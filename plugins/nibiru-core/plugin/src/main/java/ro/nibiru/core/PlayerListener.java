package ro.nibiru.core;

import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.Locale;

/** Join gamemode, first-join spawn and void rescue. */
final class PlayerListener implements Listener {

    private final NibiruCore plugin;

    PlayerListener(NibiruCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String mode = plugin.getConfig().getString("join-gamemode", "creative").toUpperCase(Locale.ROOT);
        if (!mode.equals("NONE") && !player.hasPermission("nibiru.keepgamemode")) {
            try {
                player.setGameMode(GameMode.valueOf(mode));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Invalid join-gamemode: " + mode);
            }
        }
        if (!player.hasPlayedBefore()) {
            World world = player.getServer().getWorld(plugin.getConfig().getString("build-world", "world"));
            if (world != null) player.teleport(plugin.worldSetup().spawn(world), PlayerTeleportEvent.TeleportCause.PLUGIN);
        }
        player.sendMessage(NibiruCore.msg("<gray>Welcome to the build server. <white>/nebuniru</white> for helpers."));
    }

    /** The old name of the command still works for operators, but nobody sees it: not /nibiru, not nibirucore:nebuniru. */
    @EventHandler
    public void onCommandList(PlayerCommandSendEvent event) {
        event.getCommands().removeIf(c -> c.startsWith("nibiru"));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockY() == event.getTo().getBlockY()) return;
        World world = event.getTo().getWorld();
        int margin = plugin.getConfig().getInt("void-rescue-margin", 16);
        if (event.getTo().getY() < world.getMinHeight() - margin) rescue(event.getPlayer(), world);
    }

    @EventHandler(ignoreCancelled = true)
    public void onVoidDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.VOID || !(event.getEntity() instanceof Player player)) return;
        event.setCancelled(true);
        rescue(player, player.getWorld());
    }

    private void rescue(Player player, World world) {
        World target = plugin.worldSetup().isBuildWorld(world) ? world
                : player.getServer().getWorld(plugin.getConfig().getString("build-world", "world"));
        if (target == null) target = world;
        player.setFallDistance(0);
        player.setVelocity(player.getVelocity().zero());
        player.teleportAsync(plugin.worldSetup().spawn(target), PlayerTeleportEvent.TeleportCause.PLUGIN);
        player.sendActionBar(NibiruCore.raw("<light_purple>Caught you! Back to spawn."));
    }
}
