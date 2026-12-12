package ro.nibiru.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.blueprint.BlueprintCommand;
import ro.nibiru.core.blueprint.BlueprintService;
import ro.nibiru.core.command.FlySpeedCommand;
import ro.nibiru.core.command.NibiruCommand;
import ro.nibiru.core.command.NightVisionCommand;
import ro.nibiru.core.command.SpawnCommand;
import ro.nibiru.core.waypoint.WaypointCommand;
import ro.nibiru.core.waypoint.WaypointStore;

public final class NibiruCore extends JavaPlugin {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final String PREFIX = "<gradient:#ff4fd8:#a05cff><b>NEBUNIRU</b></gradient> <dark_gray>»</dark_gray> ";

    private WorldSetup worldSetup;
    private WaypointStore waypoints;
    private BlueprintService blueprints;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        worldSetup = new WorldSetup(this);
        waypoints = new WaypointStore(this);
        blueprints = new BlueprintService(this);

        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(worldSetup, this);

        register("spawn", new SpawnCommand(this));
        register("nv", new NightVisionCommand());
        register("flyspeed", new FlySpeedCommand());
        register("wp", new WaypointCommand(this, waypoints));
        register("blueprint", new BlueprintCommand(this, blueprints));
        register("nibiru", new NibiruCommand(this));

        // Worlds loaded before this plugin enabled (the main world always is).
        for (World world : Bukkit.getWorlds()) {
            worldSetup.apply(world);
        }
    }

    @Override
    public void onDisable() {
        if (blueprints != null) blueprints.cancelAll();
    }

    private void register(String name, CommandExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command == null) throw new IllegalStateException("Command missing from plugin.yml: " + name);
        command.setExecutor(executor);
        if (executor instanceof TabCompleter completer) command.setTabCompleter(completer);
    }

    public void reload() {
        reloadConfig();
        waypoints.load();
        for (World world : Bukkit.getWorlds()) worldSetup.apply(world);
    }

    public WorldSetup worldSetup() {
        return worldSetup;
    }

    public static Component msg(String miniMessage) {
        return MM.deserialize(PREFIX + miniMessage);
    }

    public static Component raw(String miniMessage) {
        return MM.deserialize(miniMessage);
    }
}
