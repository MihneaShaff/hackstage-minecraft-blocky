package ro.nibiru.core.api.menu;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.Optional;

/**
 * Opens NEBUNIRU's full-screen menus from any module. NibiruUI registers the implementation in the Bukkit
 * {@code ServicesManager}; add {@code NibiruUI} as a soft dependency and ask for it when you need it, not at start-up.
 * Main thread only.
 */
public interface Menus {

    /** The running implementation, or empty while NibiruUI is not on the server. */
    static Optional<Menus> find() {
        RegisteredServiceProvider<Menus> reg = Bukkit.getServicesManager().getRegistration(Menus.class);
        return reg == null ? Optional.empty() : Optional.of(reg.getProvider());
    }

    /** Shows the page, or replaces the one on screen (same id: the page is refreshed and keeps its scroll position). */
    void open(Player player, MenuPage page);

    void close(Player player);

    /** Id of the page on the player's screen, also NibiruUI's own pages, or empty. */
    Optional<String> page(Player player);
}
