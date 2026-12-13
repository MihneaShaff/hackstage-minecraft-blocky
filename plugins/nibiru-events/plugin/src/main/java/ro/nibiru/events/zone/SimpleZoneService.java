package ro.nibiru.events.zone;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.BoundingBox;
import ro.nibiru.events.api.analytics.AnalyticsService;
import ro.nibiru.events.api.zone.Zone;
import ro.nibiru.events.api.zone.ZoneEnterEvent;
import ro.nibiru.events.api.zone.ZoneExitEvent;
import ro.nibiru.events.api.zone.ZoneService;

/**
 * Zone si ancore din {@code zones.yml}, plus urmarirea jucatorilor: cine e in ce zona,
 * intrari/iesiri (ca Bukkit events) si timpul petrecut in fiecare zona (analytics).
 */
public final class SimpleZoneService implements ZoneService, Listener {

    private final Logger logger;
    private final AnalyticsService analytics;

    private final Map<String, Zone> zones = new LinkedHashMap<>();
    private final Map<String, Location> anchors = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> inside = new HashMap<>();
    private final Map<UUID, Map<String, Long>> enteredAt = new HashMap<>();

    private File file;
    private YamlConfiguration yaml;

    /** NibiruCore's points and zones, when the module is connected to the core; otherwise null. */
    private volatile LinkedPlaces linked;
    private volatile String pointPrefix = "events-";

    /**
     * Places that live outside {@code zones.yml}: NibiruCore's shared points (the {@code /wp} registry) and zones.
     * The core bridge implements it; this class never touches the core API, so it also works without NibiruCore.
     */
    public interface LinkedPlaces {
        Optional<Location> point(String pointId);

        void savePoint(String pointId, Location location);

        List<String> pointIds(String prefix);

        boolean hasZone(String zoneId);

        Collection<? extends Player> playersIn(String zoneId);
    }

    /**
     * Connects (or with {@code null} disconnects) NibiruCore's points and zones. Anchor lookup order:
     * the core point {@code <prefix><anchor>} (so builders can move it with {@code /wp set events-stage_front}),
     * then {@code zones.yml}, then a core point named exactly like the anchor (for example {@code arena}).
     * A zone missing from {@code zones.yml} is looked up in the core (for example {@code arena}).
     */
    public void link(LinkedPlaces places, String prefix) {
        this.linked = places;
        this.pointPrefix = prefix == null ? "" : prefix;
    }

    public boolean isLinked() {
        return linked != null;
    }

    public String pointPrefix() {
        return pointPrefix;
    }

    public SimpleZoneService(Logger logger, AnalyticsService analytics) {
        this.logger = logger;
        this.analytics = analytics;
    }

    // ------------------------------------------------------------------ incarcare

    public void load(File file) {
        this.file = file;
        this.yaml = YamlConfiguration.loadConfiguration(file);
        zones.clear();
        anchors.clear();

        ConfigurationSection zoneRoot = yaml.getConfigurationSection("zones");
        if (zoneRoot != null) {
            for (String id : zoneRoot.getKeys(false)) {
                ConfigurationSection section = zoneRoot.getConfigurationSection(id);
                if (section == null) {
                    continue;
                }
                List<Double> min = section.getDoubleList("min");
                List<Double> max = section.getDoubleList("max");
                if (min.size() != 3 || max.size() != 3) {
                    logger.warning("Zona '" + id + "': 'min' si 'max' trebuie sa fie [x, y, z]. O sar.");
                    continue;
                }
                // +1 pe max ca blocul din colt sa fie inclus in zona.
                BoundingBox box = BoundingBox.of(
                        new org.bukkit.util.Vector(min.get(0), min.get(1), min.get(2)),
                        new org.bukkit.util.Vector(max.get(0) + 1, max.get(1) + 1, max.get(2) + 1));
                zones.put(id, new Zone(
                        id,
                        section.getString("name", id),
                        section.getString("world", "world"),
                        box,
                        Optional.ofNullable(section.getString("brand")),
                        new LinkedHashSet<>(section.getStringList("tags"))));
            }
        }

        ConfigurationSection anchorRoot = yaml.getConfigurationSection("anchors");
        if (anchorRoot != null) {
            for (String id : anchorRoot.getKeys(false)) {
                ConfigurationSection section = anchorRoot.getConfigurationSection(id);
                if (section == null) {
                    continue;
                }
                String worldName = section.getString("world", "world");
                World world = Bukkit.getWorld(worldName);
                if (world == null) {
                    logger.warning("Ancora '" + id + "': lumea '" + worldName + "' nu exista. O sar.");
                    continue;
                }
                anchors.put(id, new Location(world,
                        section.getDouble("x"), section.getDouble("y"), section.getDouble("z"),
                        (float) section.getDouble("yaw"), (float) section.getDouble("pitch")));
            }
        }
        logger.info("Zone incarcate: " + zones.size() + ", ancore: " + anchors.size());

        // Recalculam apartenenta pentru cine e deja online (ex. dupa /ne reload).
        for (Player player : Bukkit.getOnlinePlayers()) {
            update(player, player.getLocation());
        }
    }

    /** An anchor another file brings along. Anything already known under this name (zones.yml, a core point) wins. */
    public void addDefaultAnchor(String anchorId, Location location) {
        if (anchor(anchorId).isEmpty()) anchors.put(anchorId, location.clone());
    }

    /** Salveaza (sau muta) o ancora in zones.yml. Folosit de {@code /ne anchor set}. */
    public void setAnchor(String anchorId, Location location) {
        anchors.put(anchorId, location.clone());
        LinkedPlaces places = linked;
        if (places != null) {
            places.savePoint(pointPrefix + anchorId, location);
        }
        if (yaml == null || file == null) {
            return;
        }
        String path = "anchors." + anchorId;
        yaml.set(path + ".world", location.getWorld().getName());
        yaml.set(path + ".x", round(location.getX()));
        yaml.set(path + ".y", round(location.getY()));
        yaml.set(path + ".z", round(location.getZ()));
        yaml.set(path + ".yaw", round(location.getYaw()));
        yaml.set(path + ".pitch", round(location.getPitch()));
        try {
            yaml.save(file);
        } catch (IOException e) {
            logger.log(Level.WARNING, "Nu am putut salva ancora '" + anchorId + "'", e);
        }
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    // ------------------------------------------------------------------ API

    @Override
    public Collection<Zone> all() {
        return Collections.unmodifiableCollection(zones.values());
    }

    @Override
    public Optional<Zone> get(String zoneId) {
        return Optional.ofNullable(zones.get(zoneId));
    }

    @Override
    public List<Zone> zonesAt(Location location) {
        List<Zone> result = new ArrayList<>();
        for (Zone zone : zones.values()) {
            if (zone.contains(location)) {
                result.add(zone);
            }
        }
        return result;
    }

    @Override
    public Collection<? extends Player> playersIn(String zoneId) {
        LinkedPlaces places = linked;
        if (!zones.containsKey(zoneId) && places != null && places.hasZone(zoneId)) {
            return places.playersIn(zoneId);
        }
        List<Player> result = new ArrayList<>();
        inside.forEach((uuid, ids) -> {
            if (ids.contains(zoneId)) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null) {
                    result.add(player);
                }
            }
        });
        return result;
    }

    @Override
    public Optional<Location> anchor(String anchorId) {
        LinkedPlaces places = linked;
        if (places != null) {
            Optional<Location> shared = places.point(pointPrefix + anchorId);
            if (shared.isPresent()) {
                return shared;
            }
        }
        Location location = anchors.get(anchorId);
        if (location != null) {
            return Optional.of(location.clone());
        }
        return places == null ? Optional.empty() : places.point(anchorId);
    }

    /** Where an anchor comes from, for {@code /ne anchor list}: "core", "zones.yml", "core (point)" or "-". */
    public String anchorSource(String anchorId) {
        LinkedPlaces places = linked;
        if (places != null && places.point(pointPrefix + anchorId).isPresent()) {
            return "core " + pointPrefix + anchorId;
        }
        if (anchors.containsKey(anchorId)) {
            return "zones.yml";
        }
        if (places != null && places.point(anchorId).isPresent()) {
            return "core " + anchorId;
        }
        return "-";
    }

    /** Anchors from {@code zones.yml} plus the core points with the module prefix (prefix removed). */
    public Set<String> anchorIds() {
        LinkedPlaces places = linked;
        if (places == null) {
            return Collections.unmodifiableSet(anchors.keySet());
        }
        Set<String> ids = new LinkedHashSet<>(anchors.keySet());
        for (String pointId : places.pointIds(pointPrefix)) {
            ids.add(pointId.substring(pointPrefix.length()));
        }
        return Collections.unmodifiableSet(ids);
    }

    // ------------------------------------------------------------------ urmarire jucatori

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.hasChangedBlock()) {
            update(event.getPlayer(), event.getTo());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        update(event.getPlayer(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        update(event.getPlayer(), event.getRespawnLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        update(event.getPlayer(), event.getPlayer().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Set<String> previous = inside.remove(player.getUniqueId());
        if (previous != null) {
            for (String zoneId : previous) {
                exit(player, zoneId);
            }
        }
        enteredAt.remove(player.getUniqueId());
    }

    private void update(Player player, Location location) {
        Set<String> now = new HashSet<>();
        for (Zone zone : zones.values()) {
            if (zone.contains(location)) {
                now.add(zone.id());
            }
        }
        Set<String> previous = inside.getOrDefault(player.getUniqueId(), Set.of());
        if (now.equals(previous)) {
            return;
        }
        inside.put(player.getUniqueId(), now);
        for (String zoneId : previous) {
            if (!now.contains(zoneId)) {
                exit(player, zoneId);
            }
        }
        for (String zoneId : now) {
            if (!previous.contains(zoneId)) {
                enter(player, zoneId);
            }
        }
    }

    private void enter(Player player, String zoneId) {
        Zone zone = zones.get(zoneId);
        if (zone == null) {
            return;
        }
        enteredAt.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>()).put(zoneId, System.currentTimeMillis());
        analytics.track("zona.intrare", player.getUniqueId(), Map.of("zona", zoneId));
        Bukkit.getPluginManager().callEvent(new ZoneEnterEvent(player, zone));
    }

    private void exit(Player player, String zoneId) {
        Map<String, Long> times = enteredAt.get(player.getUniqueId());
        Long since = times == null ? null : times.remove(zoneId);
        long seconds = since == null ? 0 : (System.currentTimeMillis() - since) / 1000;
        analytics.track("zona.iesire", player.getUniqueId(), Map.of("zona", zoneId, "secunde", seconds));
        Zone zone = zones.get(zoneId);
        if (zone != null) {
            Bukkit.getPluginManager().callEvent(new ZoneExitEvent(player, zone));
        }
    }
}
