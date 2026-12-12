package ro.nibiru.events.cinematic;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Frames;
import ro.nibiru.events.util.Props;

/**
 * Cinematic tours for presentation videos: loads {@code cinematics/*.yml}, plays them for a viewer and always gives
 * the viewer their game mode, position and flight back (at the end, on {@code /ne cinematic stop}, quit, death,
 * world change or plugin disable; after a crash, on the next join). Format and recording guide: docs/CINEMATIC.md.
 */
public final class CinematicService implements Listener {

    private final NibiruEventsPlugin plugin;
    private final Logger logger;
    private final NamespacedKey backKey;
    private final Map<String, CinematicSpec> specs = new LinkedHashMap<>();
    private final Map<String, String> errors = new LinkedHashMap<>();
    private final Map<UUID, CinematicSession> sessions = new HashMap<>();
    private BukkitTask task;

    public CinematicService(NibiruEventsPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.backKey = new NamespacedKey(plugin, "cinematic_back");
    }

    // ------------------------------------------------------------------ load / lifecycle

    /** Reads every .yml in the folder. A broken file is reported and skipped; the others still load. */
    public void load(File directory) {
        stopAll();
        specs.clear();
        errors.clear();
        if (directory.isDirectory()) {
            try (Stream<Path> files = Files.walk(directory.toPath())) {
                files.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml")).sorted().forEach(p -> {
                    try {
                        CinematicSpec spec = CinematicLoader.load(p.toFile());
                        specs.put(spec.id(), spec);
                    } catch (IllegalArgumentException e) {
                        errors.put(p.getFileName().toString(), e.getMessage());
                        logger.severe("Cinematicul din " + p.getFileName() + " nu s-a putut incarca: " + e.getMessage());
                    }
                });
            } catch (IOException e) {
                logger.severe("Nu am putut citi folderul cinematics: " + e.getMessage());
            }
        }
        logger.info("Cinematice: " + specs.size());
    }

    public void start() {
        Props.removeAll(Actors.OWNER);
        Bukkit.getOnlinePlayers().forEach(this::restore);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
        }
        stopAll();
    }

    private void tick() {
        if (sessions.isEmpty()) {
            return;
        }
        long now = EventClock.now().toEpochMilli();
        for (CinematicSession session : List.copyOf(sessions.values())) {
            boolean alive;
            try {
                alive = session.viewer.isOnline() && session.tick(now);
            } catch (RuntimeException e) {
                logger.warning("Cinematicul " + session.spec.id() + " s-a oprit: " + e);
                alive = false;
            }
            if (!alive) {
                finish(session, true, true);
            }
        }
    }

    // ------------------------------------------------------------------ play / stop

    public Collection<CinematicSpec> all() {
        return Collections.unmodifiableCollection(specs.values());
    }

    public Optional<CinematicSpec> get(String id) {
        return Optional.ofNullable(specs.get(id));
    }

    /** Files that failed to load, with the reason. */
    public Map<String, String> errors() {
        return Collections.unmodifiableMap(errors);
    }

    public boolean isWatching(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    /**
     * Plays a cinematic (or only shot {@code shotNumber}, 1-based) for a viewer. Throws with a readable reason
     * (unknown id, missing anchors...). Returns warnings for things that will be skipped (unknown shows, presets).
     */
    public List<String> play(Player viewer, String id, int shotNumber) {
        CinematicSpec spec = get(id).orElseThrow(() -> new IllegalArgumentException("cinematic necunoscut '" + id
                + "'. Disponibile: " + specs.keySet()));
        List<CinematicSpec.Shot> shots = spec.shots();
        if (shotNumber > 0) {
            if (shotNumber > shots.size()) {
                throw new IllegalArgumentException(id + " are doar " + shots.size() + " shot-uri");
            }
            shots = List.of(shots.get(shotNumber - 1));
        }
        List<CinematicSession.Plan> plans = CinematicSession.resolve(shots, plugin.zones()::anchor);
        World world = plugin.zones().anchor(shots.getFirst().keys().getFirst().anchor()).orElseThrow().getWorld();
        CinematicSession old = sessions.get(viewer.getUniqueId());
        if (old != null) {
            finish(old, false, true);
        }
        saveBack(viewer);
        if (viewer.getWorld() != world) {
            // Change worlds before the session exists: a world change during a cinematic stops it.
            CameraTrack.Pose first = plans.getFirst().track().start();
            viewer.teleport(new Location(world, first.x(), first.y(), first.z(), first.yaw(), first.pitch()));
        }
        CinematicSession session = new CinematicSession(plugin, viewer, spec, plans);
        sessions.put(viewer.getUniqueId(), session);
        session.begin(EventClock.now().toEpochMilli());
        plugin.analytics().track("cinematic.start", viewer.getUniqueId(), Map.of("cinematic", id, "shot", shotNumber));
        return warnings(spec, shots);
    }

    public boolean stop(Player viewer) {
        CinematicSession session = sessions.get(viewer.getUniqueId());
        if (session == null) {
            return false;
        }
        finish(session, false, true);
        return true;
    }

    public int stopAll() {
        int stopped = sessions.size();
        for (CinematicSession session : List.copyOf(sessions.values())) {
            finish(session, false, true);
        }
        return stopped;
    }

    private void finish(CinematicSession session, boolean completed, boolean restore) {
        if (sessions.get(session.viewer.getUniqueId()) != session) {
            return;
        }
        sessions.remove(session.viewer.getUniqueId());
        session.cleanup(completed);
        if (restore) {
            restore(session.viewer);
        }
        plugin.analytics().track(completed ? "cinematic.final" : "cinematic.oprit", session.viewer.getUniqueId(),
                Map.of("cinematic", session.spec.id()));
    }

    /** Things that won't work as written but don't stop the cinematic: unknown shows, presets or fixture targets. */
    private List<String> warnings(CinematicSpec spec, List<CinematicSpec.Shot> shots) {
        List<String> out = new ArrayList<>();
        Set<String> targets = new java.util.HashSet<>(plugin.fixtures().groups());
        plugin.fixtures().all().forEach(f -> targets.add(f.id()));
        for (CinematicSpec.Shot shot : shots) {
            for (CinematicSpec.Action action : shot.actions()) {
                String problem = switch (action) {
                    case CinematicSpec.PlayShow a when plugin.shows().get(a.show()).isEmpty() -> "show necunoscut '" + a.show() + "'";
                    case CinematicSpec.Preset a when !plugin.fixtures().presets().names().contains(a.name()) ->
                            "preset necunoscut '" + a.name() + "'";
                    case CinematicSpec.Fixture a when a.targets().stream().noneMatch(t -> targets.contains(t.toLowerCase(Locale.ROOT))
                            || targets.contains(t)) -> "tinta necunoscuta " + a.targets();
                    case CinematicSpec.Crowd a when plugin.zones().anchor(a.anchor()).isEmpty() -> "ancora lipsa '" + a.anchor() + "'";
                    case CinematicSpec.Host a when plugin.zones().anchor(a.anchor()).isEmpty() -> "ancora lipsa '" + a.anchor() + "'";
                    default -> null;
                };
                if (problem != null) {
                    out.add(shot.label() + ": " + problem);
                }
            }
        }
        return out;
    }

    /** Anchors a cinematic uses that don't exist right now. */
    public List<String> missingAnchors(CinematicSpec spec) {
        return spec.anchors().stream().filter(a -> plugin.zones().anchor(a).isEmpty()).toList();
    }

    // ------------------------------------------------------------------ authoring

    /**
     * A keyframe line for where {@code player}'s eyes are, relative to the nearest anchor. {@code hint}: an anchor id
     * (use that anchor), a cinematic id (nearest of the anchors it uses) or null (nearest anchor overall).
     */
    public String here(Player player, String hint) {
        Location eye = player.getEyeLocation();
        Collection<String> candidates;
        if (hint != null && plugin.zones().anchor(hint).isPresent()) {
            candidates = List.of(hint);
        } else if (hint != null && specs.containsKey(hint)) {
            candidates = specs.get(hint).anchors();
        } else {
            candidates = plugin.zones().anchorIds();
        }
        String best = null;
        double bestDistance = Double.MAX_VALUE;
        for (String id : candidates) {
            Optional<Location> at = plugin.zones().anchor(id);
            if (at.isPresent() && at.get().getWorld() == eye.getWorld()) {
                double d = at.get().distanceSquared(eye);
                if (d < bestDistance) {
                    bestDistance = d;
                    best = id;
                }
            }
        }
        if (best == null) {
            throw new IllegalArgumentException("nicio ancora in lumea ta");
        }
        Location anchor = plugin.zones().anchor(best).orElseThrow();
        return keyLine(best, anchor, eye);
    }

    /** {@code - {anchor: id, offset: [r, u, f], yaw: y, pitch: p}} for {@code eye} in {@code anchor}'s frame. */
    static String keyLine(String id, Location anchor, Location eye) {
        Vector d = eye.toVector().subtract(anchor.toVector());
        double right = d.dot(Frames.right(anchor.getYaw()));
        double forward = d.dot(Frames.forward(anchor.getYaw()));
        double yaw = Spline.wrap(eye.getYaw() - anchor.getYaw());
        return String.format(Locale.ROOT, "- {anchor: %s, offset: [%.1f, %.1f, %.1f], yaw: %.1f, pitch: %.1f}",
                id, right, d.getY(), forward, yaw, eye.getPitch());
    }

    // ------------------------------------------------------------------ way back

    private void saveBack(Player player) {
        if (player.getPersistentDataContainer().has(backKey)) {
            return; // already saved by an earlier cinematic that is still being undone
        }
        Location at = player.getLocation();
        player.getPersistentDataContainer().set(backKey, PersistentDataType.STRING,
                at.getWorld().getName() + ";" + at.getX() + ";" + at.getY() + ";" + at.getZ() + ";" + at.getYaw() + ";"
                        + at.getPitch() + ";" + player.getGameMode().name() + ";" + player.getAllowFlight() + ";"
                        + player.isFlying());
    }

    private record Back(Location at, GameMode mode, boolean allowFlight, boolean flying) {
    }

    private Back readBack(Player player) {
        String saved = player.getPersistentDataContainer().get(backKey, PersistentDataType.STRING);
        if (saved == null) {
            return null;
        }
        player.getPersistentDataContainer().remove(backKey);
        String[] p = saved.split(";");
        try {
            World world = Bukkit.getWorld(p[0]);
            Location at = world == null ? null : new Location(world, Double.parseDouble(p[1]), Double.parseDouble(p[2]),
                    Double.parseDouble(p[3]), Float.parseFloat(p[4]), Float.parseFloat(p[5]));
            return new Back(at, GameMode.valueOf(p[6]), Boolean.parseBoolean(p[7]), Boolean.parseBoolean(p[8]));
        } catch (RuntimeException e) {
            return new Back(null, GameMode.ADVENTURE, false, false);
        }
    }

    /** Gives a player their game mode, position and flight back, if a way back is saved on them. */
    public void restore(Player player) {
        if (!player.isOnline()) {
            return;
        }
        Back back = readBack(player);
        if (back == null) {
            return;
        }
        if (player.getSpectatorTarget() != null) {
            player.setSpectatorTarget(null);
        }
        player.setGameMode(back.mode());
        if (back.at() != null) {
            player.teleport(back.at());
        }
        applyFlight(player, back);
    }

    private static void applyFlight(Player player, Back back) {
        if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
            player.setAllowFlight(back.allowFlight());
            player.setFlying(back.allowFlight() && back.flying());
        } else if (player.getGameMode() == GameMode.CREATIVE) {
            player.setFlying(back.flying());
        }
    }

    // ------------------------------------------------------------------ events

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        CinematicSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null) {
            finish(session, false, true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        restore(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        CinematicSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null) {
            finish(session, false, false); // the way back stays saved; used on respawn
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (!player.getPersistentDataContainer().has(backKey)) {
            return;
        }
        Back back = readBack(player);
        if (back.at() != null) {
            event.setRespawnLocation(back.at());
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.setGameMode(back.mode());
                applyFlight(player, back);
            }
        });
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        CinematicSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null) {
            finish(session, false, true);
        }
    }

    @EventHandler
    public void onGameMode(PlayerGameModeChangeEvent event) {
        CinematicSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null && !session.ending() && event.getNewGameMode() != GameMode.SPECTATOR) {
            // Someone else changed the game mode mid-cinematic: stop it but keep their choice and position.
            event.getPlayer().getPersistentDataContainer().remove(backKey);
            finish(session, false, false);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onStopSpectating(PlayerStopSpectatingEntityEvent event) {
        CinematicSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session == null || session.ending() || !session.isCamera(event.getSpectatorTarget())) {
            return;
        }
        if (session.reattaching()) {
            return; // the session re-sends the camera after a long cut
        }
        if (session.recovering()) {
            return; // the camera entity died, not a SHIFT: the session makes a new one and looks through it again
        }
        if (!session.spec.skippable()) {
            event.setCancelled(true);
            return;
        }
        // SHIFT: skip. Finish on the next tick, after the client has left the camera.
        session.skip();
        Bukkit.getScheduler().runTask(plugin, () -> finish(session, false, true));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (Props.isOurs(event.getEntity(), Actors.OWNER)) {
            event.setCancelled(true);
        }
    }
}
