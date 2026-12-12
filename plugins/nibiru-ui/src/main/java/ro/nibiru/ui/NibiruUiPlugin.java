package ro.nibiru.ui;

import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.Nibiru;

/** Registers {@link UiModule} with the core, which then owns its lifecycle. */
public final class NibiruUiPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        Nibiru.api().modules().register(this, new UiModule(this));
    }
}
