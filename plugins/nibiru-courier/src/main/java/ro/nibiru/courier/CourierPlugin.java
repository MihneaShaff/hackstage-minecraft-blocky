package ro.nibiru.courier;

import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.Nibiru;

/** The eMagie delivery game, as the core module {@code courier}. */
public final class CourierPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        Nibiru.api().modules().register(this, new CourierModule(this));
    }
}
