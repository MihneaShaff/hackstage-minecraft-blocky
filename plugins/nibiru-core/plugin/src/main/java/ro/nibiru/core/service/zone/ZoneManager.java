package ro.nibiru.core.service.zone;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.zone.Zone;
import ro.nibiru.core.api.zone.ZoneChangeCause;
import ro.nibiru.core.api.zone.ZoneEnterEvent;
import ro.nibiru.core.api.zone.ZoneExitEvent;
import ro.nibiru.core.api.zone.ZoneService;
import ro.nibiru.core.service.YamlIO;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** {@link ZoneService}: zones.yml + membership tracking + enter/exit events. */
public final class ZoneManager implements ZoneService, Listener {

    static final String HEADER = """
            # NibiruCore zones: named cuboids. Edit here or with /nebuniru zone (then /nebuniru reload if edited by hand).
            # Ids (zone, tag, brand): a-z 0-9 - _ ; modules reference them from their own YAML, so keep them stable.
            # zones:
            #   arena:
            #     name: Arena A - Beach, Please!
            #     world: world
            #     min: [-95, 60, 120]
            #     max: [95, 140, 350]
            #     tags: [stage]
            #     brand: beach-please
            #     priority: 0        # higher wins where zones overlap
            """;

    private final Plugin plugin;
    private final Path file;
    private final Logger log;
    private final ZoneRegistry registry = new ZoneRegistry();
    private final ZoneMembership membership = new ZoneMembership();
    /** Optional observer (telemetry) for every enter (true) / exit (false). */
    private BiConsumer<ZoneEventRecord, Boolean> observer = (r, b) -> { };

    public record ZoneEventRecord(Player player, Zone zone, ZoneChangeCause cause) {
    }

    public ZoneManager(Plugin plugin, Path file) {
        this.plugin = plugin;
        this.file = file;
        this.log = plugin.getLogger();
    }

    public void observer(BiConsumer<ZoneEventRecord, Boolean> observer) {
        this.observer = observer;
    }

    /** Reads zones.yml and re-evaluates every online player. */
    public void load() {
        Map<String, Zone> before = registry.snapshot();
        try {
            List<String> errors = new ArrayList<>();
            registry.replaceAll(ZoneRegistry.decode(YamlIO.read(file), errors));
            errors.forEach(e -> log.warning("zones.yml: " + e));
        } catch (IOException | RuntimeException e) {
            log.log(Level.SEVERE, "Could not read " + file + "; keeping " + before.size() + " zones in memory", e);
        }
        refreshAll(before);
    }

    private void save() {
        try {
            YamlIO.write(file, ZoneRegistry.encode(registry.list()), HEADER);
        } catch (IOException e) {
            log.log(Level.SEVERE, "Could not save " + file, e);
        }
    }

    // --- ZoneService ---

    @Override
    public Optional<Zone> get(String id) {
        return registry.get(id);
    }

    @Override
    public List<Zone> list() {
        return registry.list();
    }

    @Override
    public List<Zone> withTag(String tag) {
        return registry.withTag(tag);
    }

    @Override
    public List<Zone> zonesAt(Location location) {
        if (location == null || location.getWorld() == null) return List.of();
        return registry.zonesAt(location.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    @Override
    public List<Zone> zonesAt(String world, int x, int y, int z) {
        return registry.zonesAt(world, x, y, z);
    }

    @Override
    public Collection<Player> playersIn(String zoneId) {
        List<Player> out = new ArrayList<>();
        for (UUID uuid : membership.playersIn(zoneId)) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) out.add(p);
        }
        return out;
    }

    @Override
    public List<Zone> zonesOf(Player player) {
        List<Zone> out = new ArrayList<>();
        for (String id : membership.orderedZonesOf(player.getUniqueId())) registry.get(id).ifPresent(out::add);
        return out;
    }

    @Override
    public Zone save(Zone zone) {
        Map<String, Zone> before = registry.snapshot();
        registry.put(zone);
        save();
        refreshAll(before);
        return zone;
    }

    @Override
    public boolean delete(String id) {
        Map<String, Zone> before = registry.snapshot();
        if (registry.remove(id).isEmpty()) return false;
        save();
        refreshAll(before);
        return true;
    }

    // --- tracking ---

    /** Re-evaluates every online player after the zone set changed; {@code before} resolves deleted zones. */
    private void refreshAll(Map<String, Zone> before) {
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(plugin, () -> refreshAll(before));
            return;
        }
        for (Player p : Bukkit.getOnlinePlayers()) update(p, p.getLocation(), ZoneChangeCause.ZONES_CHANGED, before);
    }

    private void update(Player player, Location at, ZoneChangeCause cause, Map<String, Zone> fallback) {
        List<Zone> now = zonesAt(at);
        ZoneMembership.Diff diff = membership.update(player.getUniqueId(), now.stream().map(Zone::id).toList());
        if (diff.isEmpty()) return;
        for (String id : diff.exited()) {
            Zone zone = registry.get(id).orElse(fallback.get(id));
            if (zone == null) continue;
            Bukkit.getPluginManager().callEvent(new ZoneExitEvent(player, zone, cause, at));
            observer.accept(new ZoneEventRecord(player, zone, cause), false);
        }
        for (String id : diff.entered()) {
            Zone zone = registry.get(id).orElse(null);
            if (zone == null) continue;
            Bukkit.getPluginManager().callEvent(new ZoneEnterEvent(player, zone, cause, at));
            observer.accept(new ZoneEventRecord(player, zone, cause), true);
        }
    }

    /** Safety net for movement no event reports (e.g. riding entities): call every second. */
    public void sweep() {
        for (Player p : Bukkit.getOnlinePlayers()) update(p, p.getLocation(), ZoneChangeCause.MOVE, Map.of());
    }

    private static boolean sameBlock(Location a, Location b) {
        return a.getWorld() == b.getWorld() && a.getBlockX() == b.getBlockX() && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event instanceof PlayerTeleportEvent) return;
        if (sameBlock(event.getFrom(), event.getTo())) return;
        update(event.getPlayer(), event.getTo(), ZoneChangeCause.MOVE, Map.of());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        update(event.getPlayer(), event.getTo(), ZoneChangeCause.TELEPORT, Map.of());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVehicleMove(VehicleMoveEvent event) {
        if (sameBlock(event.getFrom(), event.getTo())) return;
        for (Entity passenger : event.getVehicle().getPassengers()) {
            if (passenger instanceof Player p) update(p, event.getTo(), ZoneChangeCause.MOVE, Map.of());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        update(event.getPlayer(), event.getPlayer().getLocation(), ZoneChangeCause.JOIN, Map.of());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        update(event.getPlayer(), event.getRespawnLocation(), ZoneChangeCause.RESPAWN, Map.of());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Location at = player.getLocation();
        for (String id : membership.remove(player.getUniqueId())) {
            registry.get(id).ifPresent(zone -> {
                Bukkit.getPluginManager().callEvent(new ZoneExitEvent(player, zone, ZoneChangeCause.QUIT, at));
                observer.accept(new ZoneEventRecord(player, zone, ZoneChangeCause.QUIT), false);
            });
        }
    }

    /** Forgets all membership (core shutdown). */
    public void shutdown() {
        membership.clear();
    }
}
