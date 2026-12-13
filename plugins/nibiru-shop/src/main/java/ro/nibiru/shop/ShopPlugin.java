package ro.nibiru.shop;

import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.Nibiru;

/** Registers {@link ShopModule} in NibiruCore; everything else happens there. */
public final class ShopPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        Nibiru.api().modules().register(this, new ShopModule(this));
    }
}
