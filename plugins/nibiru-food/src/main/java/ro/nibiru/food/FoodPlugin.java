package ro.nibiru.food;

import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.Nibiru;

/** Entry point. Everything lives in {@link FoodModule}, the core module {@code food10}. */
public final class FoodPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        Nibiru.api().modules().register(this, new FoodModule(this, getFile()));
    }
}
