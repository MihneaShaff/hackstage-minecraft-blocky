package ro.nibiru.plaza;

import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.Nibiru;

/** The ten games of the brand plaza, as the core module {@code plaza}. */
public final class PlazaPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        Nibiru.api().modules().register(this, new PlazaModule(this));
    }
}
