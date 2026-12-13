package ro.nibiru.core.api.reward;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * What players own: {@code /inventar}. NibiruShop keeps it and registers the implementation in the Bukkit
 * {@code ServicesManager}. Main thread only.
 */
public interface Rewards {

    /** The running implementation, or empty while NibiruShop is not on the server. */
    static Optional<Rewards> find() {
        RegisteredServiceProvider<Rewards> reg = Bukkit.getServicesManager().getRegistration(Rewards.class);
        return reg == null ? Optional.empty() : Optional.of(reg.getProvider());
    }

    /** Adds it and tells the player. Nothing happens if they already have a reward with this id. */
    void grant(Player player, Reward reward);

    /** Newest first. */
    List<Reward> of(UUID player);

    boolean has(UUID player, String rewardId);

    /** What a click on this reward does in {@code /inventar}, for GEAR that another module owns. */
    void onUse(String rewardId, Consumer<Player> use);
}
