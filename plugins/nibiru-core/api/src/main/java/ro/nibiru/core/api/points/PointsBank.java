package ro.nibiru.core.api.points;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.Optional;
import java.util.UUID;

/**
 * The one currency of the resort. NibiruEvents keeps the balances and registers the implementation in the Bukkit
 * {@code ServicesManager}. Main thread only.
 */
public interface PointsBank {

    /** The running implementation, or empty while NibiruEvents is not on the server. */
    static Optional<PointsBank> find() {
        RegisteredServiceProvider<PointsBank> reg = Bukkit.getServicesManager().getRegistration(PointsBank.class);
        return reg == null ? Optional.empty() : Optional.of(reg.getProvider());
    }

    int balance(UUID player);

    /**
     * Gives earned points and tells the player in chat. A daily cap applies to everything a player earns.
     *
     * @param source stable id of what paid, for example {@code courier.delivery}
     * @param reason text the player sees
     * @return the points really given, 0 at the cap
     */
    int award(Player player, int amount, String source, String reason);

    /**
     * Takes points, all or nothing.
     *
     * @param order unique id of this purchase (up to 64 characters): the same order is never paid twice, so a click that
     *              arrives twice is harmless. Use a fresh {@link UUID} per purchase.
     * @return true if it is paid, also when this order was already paid before
     */
    boolean spend(Player player, int amount, String order, String reason);

    /** Puts spent points back, outside the daily cap, when a purchase could not be delivered. */
    void refund(Player player, int amount, String reason);

    /** Name of the currency, for example {@code puncte}. */
    String unit();
}
