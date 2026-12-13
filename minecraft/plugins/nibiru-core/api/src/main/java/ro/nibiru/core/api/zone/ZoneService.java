package ro.nibiru.core.api.zone;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The registry of cuboid zones ({@code plugins/NibiruCore/zones.yml}, editable with {@code /nebuniru zone}) and who is
 * in them. The core fires {@link ZoneEnterEvent} and {@link ZoneExitEvent} on the main thread when a player's zone
 * set changes: block move, teleport, join, quit, respawn, or a zone being edited. Main thread only.
 */
public interface ZoneService {

    Optional<Zone> get(String id);

    /** All zones, sorted by id. */
    List<Zone> list();

    /** Zones carrying {@code tag}, sorted by id. */
    List<Zone> withTag(String tag);

    /** Zones containing the location, highest priority first, then smallest first. */
    List<Zone> zonesAt(Location location);

    /** Zones containing the block, highest priority first, then smallest first. */
    List<Zone> zonesAt(String world, int x, int y, int z);

    /** Online players currently inside the zone (as tracked by the core). Empty for an unknown zone. */
    Collection<Player> playersIn(String zoneId);

    /** Zones the player is currently in, highest priority first. */
    List<Zone> zonesOf(Player player);

    default boolean isIn(Player player, String zoneId) {
        return zonesOf(player).stream().anyMatch(z -> z.id().equals(zoneId));
    }

    /**
     * Creates or replaces a zone, saves, and re-evaluates every online player (firing enter/exit events with
     * {@link ZoneChangeCause#ZONES_CHANGED}).
     */
    Zone save(Zone zone);

    /** Deletes a zone (players inside get a {@link ZoneExitEvent}). False if there was no such zone. */
    boolean delete(String id);
}
