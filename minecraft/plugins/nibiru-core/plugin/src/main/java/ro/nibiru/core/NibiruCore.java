package ro.nibiru.core;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.module.ModuleInfo;
import ro.nibiru.core.api.path.PathFinder;
import ro.nibiru.core.blueprint.BlueprintCommand;
import ro.nibiru.core.blueprint.BlueprintService;
import ro.nibiru.core.command.FlySpeedCommand;
import ro.nibiru.core.command.NightVisionCommand;
import ro.nibiru.core.command.SpawnCommand;
import ro.nibiru.core.service.CoreApi;
import ro.nibiru.core.gen.resort.ResortEdits;
import ro.nibiru.core.gen.SkateDisplays;
import ro.nibiru.core.waypoint.WaypointCommand;

import java.util.List;

/**
 * NibiruCore: build helpers (/spawn, /wp, /fs, /nv, /bp, /nebuniru gen), world setup, and the core API that modules
 * build on ({@link NibiruCoreApi}, registered in the Bukkit ServicesManager).
 */
public final class NibiruCore extends JavaPlugin {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final String PREFIX = "<gradient:#ff4fd8:#a05cff><b>NEBUNIRU</b></gradient> <dark_gray>»</dark_gray> ";

    private WorldSetup worldSetup;
    private BlueprintService blueprints;
    private CoreApi core;
    private SkyTraffic sky;
    private final ResortEdits edits = new ResortEdits(this);

    public ResortEdits resortEdits() { return edits; }
    private SkateDisplays skate;

    public SkateDisplays skate() {
        return skate;
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        worldSetup = new WorldSetup(this);
        blueprints = new BlueprintService(this);

        core = new CoreApi(this);
        core.start();
        startSky();
        if (getServer().getPluginManager().isPluginEnabled("BetterModel")) skate = new SkateDisplays(this);
        getServer().getServicesManager().register(NibiruCoreApi.class, core, this, ServicePriority.Normal);
        getServer().getServicesManager().register(PathFinder.class, core.paths(), this, ServicePriority.Normal);

        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(worldSetup, this);

        register("spawn", new SpawnCommand(this));
        register("nv", new NightVisionCommand());
        register("flyspeed", new FlySpeedCommand());
        register("wp", new WaypointCommand(core.points()));
        register("blueprint", new BlueprintCommand(this, blueprints));
        // /nebuniru is a Brigadier command so modules can add subcommands; rebuilt whenever Paper reloads commands.
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(core.commandTree().build(), "NEBUNIRU: info, admin and module commands", List.of("nibiru")));

        // Players don't need the names of our plugins: /plugins, /version and /help are for operators.
        Bukkit.getScheduler().runTask(this, () -> {
            for (String command : List.of("plugins", "version", "help")) {
                Permission permission = Bukkit.getPluginManager().getPermission("bukkit.command." + command);
                if (permission != null) permission.setDefault(PermissionDefault.OP);
            }
        });

        // Worlds loaded before this plugin enabled (the main world always is).
        for (World world : Bukkit.getWorlds()) {
            worldSetup.apply(world);
        }
    }

    private void startSky() {
        if (sky != null) sky.stop();
        sky = getConfig().getBoolean("sky.enabled", true) && getServer().getPluginManager().isPluginEnabled("BetterModel")
                ? new SkyTraffic(this) : null;
    }

    @Override
    public void onDisable() {
        if (sky != null) sky.stop();
        if (skate != null) skate.close();
        if (blueprints != null) blueprints.cancelAll();
        if (core != null) {
            core.stop();
            getServer().getServicesManager().unregisterAll(this);
        }
    }

    private void register(String name, CommandExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command == null) throw new IllegalStateException("Command missing from plugin.yml: " + name);
        command.setExecutor(executor);
        if (executor instanceof TabCompleter completer) command.setTabCompleter(completer);
    }

    /** Reloads config, world setup and every core file, then every module. Returns the modules' states. */
    public List<ModuleInfo> reload() {
        reloadConfig();
        startSky();
        for (World world : Bukkit.getWorlds()) worldSetup.apply(world);
        return core.reload();
    }

    public WorldSetup worldSetup() {
        return worldSetup;
    }

    /** The core API instance (same object as in the ServicesManager). */
    public NibiruCoreApi api() {
        return core;
    }

    public static Component msg(String miniMessage) {
        return MM.deserialize(PREFIX + miniMessage);
    }

    public static Component raw(String miniMessage) {
        return MM.deserialize(miniMessage);
    }

    /** Escapes user-provided text before it goes into a MiniMessage string. */
    public static String esc(String text) {
        return text == null ? "" : MM.escapeTags(text);
    }
}
