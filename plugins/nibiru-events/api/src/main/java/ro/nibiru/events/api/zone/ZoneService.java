package ro.nibiru.events.api.zone;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public interface ZoneService {

    Collection<Zone> all();

    Optional<Zone> get(String zoneId);

    /** Zonele in care se afla o locatie (zonele se pot suprapune). */
    List<Zone> zonesAt(Location location);

    /** Jucatorii aflati acum in zona. */
    Collection<? extends Player> playersIn(String zoneId);

    /**
     * Ancora = punct numit din harta (ex. {@code stage_left}, {@code pyro_1}).
     * Show-urile folosesc ancore, nu coordonate, ca build-ul sa se poata muta fara sa rescriem show-urile.
     */
    Optional<Location> anchor(String anchorId);
}
