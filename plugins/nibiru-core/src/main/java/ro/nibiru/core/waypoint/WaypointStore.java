package ro.nibiru.core.waypoint;

import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import ro.nibiru.core.NibiruCore;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.regex.Pattern;

/** Shared, named build locations persisted to waypoints.yml. */
public final class WaypointStore {

    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    private final NibiruCore plugin;
    private final File file;
    private YamlConfiguration yaml;

    public WaypointStore(NibiruCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "waypoints.yml");
        load();
    }

    public void load() {
        yaml = YamlConfiguration.loadConfiguration(file);
    }

    public static String normalize(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return NAME.matcher(n).matches() ? n : null;
    }

    public Location get(String name) {
        return yaml.getLocation(name + ".location");
    }

    public String creator(String name) {
        return yaml.getString(name + ".by", "?");
    }

    public List<String> names() {
        return new ArrayList<>(yaml.getKeys(false));
    }

    public void set(String name, Location location, String by) {
        yaml.set(name + ".location", location);
        yaml.set(name + ".by", by);
        save();
    }

    public boolean delete(String name) {
        if (!yaml.contains(name)) return false;
        yaml.set(name, null);
        save();
        return true;
    }

    private void save() {
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save waypoints.yml", e);
        }
    }
}
