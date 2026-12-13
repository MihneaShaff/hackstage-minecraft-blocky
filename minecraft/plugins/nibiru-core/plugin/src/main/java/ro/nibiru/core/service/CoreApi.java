package ro.nibiru.core.service;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.NibiruCore;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.audience.Audiences;
import ro.nibiru.core.api.brand.BrandService;
import ro.nibiru.core.api.clock.WallClock;
import ro.nibiru.core.api.command.CommandService;
import ro.nibiru.core.api.data.PlayerDataService;
import ro.nibiru.core.api.module.ModuleRegistry;
import ro.nibiru.core.api.pack.ResourcePackService;
import ro.nibiru.core.api.point.PointService;
import ro.nibiru.core.api.telemetry.Telemetry;
import ro.nibiru.core.api.zone.ZoneService;
import ro.nibiru.core.service.audience.AudienceService;
import ro.nibiru.core.service.brand.BrandRegistry;
import ro.nibiru.core.service.clock.WallClockService;
import ro.nibiru.core.service.command.NibiruCommands;
import ro.nibiru.core.service.data.PlayerDataStore;
import ro.nibiru.core.service.module.ModuleManager;
import ro.nibiru.core.service.pack.ResourcePackManager;
import ro.nibiru.core.service.path.PathService;
import ro.nibiru.core.service.point.PointRegistry;
import ro.nibiru.core.service.point.WaypointMigration;
import ro.nibiru.core.service.telemetry.JsonlTelemetry;
import ro.nibiru.core.service.zone.ZoneManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/** Owns every service and wires them to Bukkit. One instance per enable. */
public final class CoreApi implements NibiruCoreApi, Listener {

    private final NibiruCore plugin;
    private final Path dataDir;
    private final ExecutorService io;
    private final PointRegistry points;
    private final ZoneManager zones;
    private final BrandRegistry brands;
    private final JsonlTelemetry telemetry;
    private final PlayerDataStore playerData;
    private final ResourcePackManager resourcePack;
    private final NibiruCommands commands;
    private final AudienceService audiences;
    private final WallClockService clock;
    private final ModuleManager modules;
    private final PathService paths;

    public CoreApi(NibiruCore plugin) {
        this.plugin = plugin;
        this.dataDir = plugin.getDataFolder().toPath();
        this.io = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "NibiruCore-io");
            t.setDaemon(true);
            return t;
        });
        this.clock = new WallClockService(plugin);
        this.points = new PointRegistry(dataDir.resolve("points.yml"), plugin.getLogger());
        this.zones = new ZoneManager(plugin, dataDir.resolve("zones.yml"));
        this.brands = new BrandRegistry(dataDir.resolve("brands.yml"), plugin.getLogger());
        this.telemetry = new JsonlTelemetry(dataDir.resolve("telemetry"), Clock.systemUTC(), clock::zone, io, plugin.getLogger());
        this.playerData = new PlayerDataStore(dataDir.resolve("playerdata"), plugin.getLogger());
        this.resourcePack = new ResourcePackManager(plugin);
        this.audiences = new AudienceService(zones);
        this.paths = new PathService(plugin, zones);
        this.commands = new NibiruCommands(plugin, this);
        this.modules = new ModuleManager(dataDir.resolve("modules"), plugin.getLogger(), () -> this, id -> {
            commands.unregisterAll(id);
            resourcePack.withdraw(id);
        });
    }

    /** Loads every file, migrates waypoints, registers listeners and timers. */
    public void start() {
        copyDefault("brands.yml");
        migrateWaypoints();
        loadConfigValues();
        points.load();
        brands.load();
        zones.load();
        resourcePack.ensureBase();
        zones.observer((r, entered) -> {
            if (plugin.getConfig().getBoolean("telemetry.zone-events", true)) {
                telemetry.track(entered ? "core.zone_enter" : "core.zone_exit", r.player().getUniqueId(),
                        Map.of("zone", r.zone().id(), "cause", r.cause()));
            }
        });

        var pm = plugin.getServer().getPluginManager();
        pm.registerEvents(this, plugin);
        pm.registerEvents(zones, plugin);
        pm.registerEvents(resourcePack, plugin);
        pm.registerEvents(modules, plugin);
        clock.start();
        paths.start();
        plugin.getServer().getScheduler().runTaskTimer(plugin, zones::sweep, 20L, 20L);
        long autosave = Math.max(10, plugin.getConfig().getLong("player-data.autosave-seconds", 60)) * 20L;
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> io.execute(playerData::flush), autosave, autosave);
    }

    private void loadConfigValues() {
        clock.loadConfig(plugin.getConfig());
        telemetry.setEnabled(plugin.getConfig().getBoolean("telemetry.enabled", true));
        resourcePack.loadConfig();
        paths.loadConfig(plugin.getConfig());
    }

    /** /nebuniru reload: core files first, then every module. */
    public List<ro.nibiru.core.api.module.ModuleInfo> reload() {
        loadConfigValues();
        points.load();
        brands.load();
        zones.load();
        return modules.reloadAll();
    }

    public void stop() {
        modules.disableAll();
        paths.stop();
        zones.shutdown();
        try {
            io.execute(playerData::flush);
            io.shutdown();
            if (!io.awaitTermination(10, TimeUnit.SECONDS)) plugin.getLogger().warning("I/O queue did not drain in 10 s");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void migrateWaypoints() {
        Path old = dataDir.resolve("waypoints.yml");
        if (!Files.exists(old)) return;
        try {
            points.load();
            WaypointMigration.Result r = WaypointMigration.migrate(old, points);
            if (r == null) return;
            plugin.getLogger().info("Migrated " + r.points().size() + " waypoints from waypoints.yml to points.yml"
                    + " (old file kept as waypoints.yml.migrated)");
            r.skipped().forEach(s -> plugin.getLogger().warning("Waypoint not migrated: " + s));
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Waypoint migration failed; waypoints.yml left in place", e);
        }
    }

    private void copyDefault(String name) {
        if (!Files.exists(dataDir.resolve(name))) plugin.saveResource(name, false);
    }

    // --- player lifecycle for player data + core telemetry ---

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED) playerData.preload(event.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        telemetry.track("core.join", event.getPlayer().getUniqueId(), Map.of("name", event.getPlayer().getName()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        var uuid = event.getPlayer().getUniqueId();
        telemetry.track("core.quit", uuid, Map.of());
        // Next tick, so MONITOR handlers of modules that write on quit are included.
        Bukkit.getScheduler().runTask(plugin, () -> {
            boolean back = Bukkit.getPlayer(uuid) != null; // rejoined within a tick: keep the cache
            io.execute(() -> {
                if (back) playerData.flush();
                else playerData.unload(uuid);
            });
        });
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin() != plugin) clock.cancelOwner(event.getPlugin());
    }

    // --- NibiruCoreApi ---

    @Override
    public String version() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public Plugin plugin() {
        return plugin;
    }

    @Override
    public ModuleRegistry modules() {
        return modules;
    }

    @Override
    public PointService points() {
        return points;
    }

    @Override
    public ZoneService zones() {
        return zones;
    }

    @Override
    public BrandService brands() {
        return brands;
    }

    @Override
    public Telemetry telemetry() {
        return telemetry;
    }

    @Override
    public PlayerDataService playerData() {
        return playerData;
    }

    @Override
    public ResourcePackService resourcePack() {
        return resourcePack;
    }

    @Override
    public CommandService commands() {
        return commands;
    }

    /** Registered in the ServicesManager as {@link ro.nibiru.core.api.path.PathFinder}. */
    public PathService paths() {
        return paths;
    }

    public NibiruCommands commandTree() {
        return commands;
    }

    @Override
    public Audiences audiences() {
        return audiences;
    }

    @Override
    public WallClock clock() {
        return clock;
    }
}
