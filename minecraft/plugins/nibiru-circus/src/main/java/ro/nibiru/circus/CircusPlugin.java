package ro.nibiru.circus;

import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.Nibiru;

/** The Big Top and the funny beach scenes, as the core module {@code circus}. */
public final class CircusPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        Nibiru.api().modules().register(this, new CircusModule(this));
    }
}
