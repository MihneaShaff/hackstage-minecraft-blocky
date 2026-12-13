package ro.nibiru.events.api.zone;

import java.util.Optional;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.util.BoundingBox;

/**
 * O zona din harta: Arena, Center Stage, zona unui brand, promenada etc.
 *
 * @param id      identificator, ex. {@code arena}
 * @param name    nume afisat
 * @param world   numele lumii
 * @param box     limitele zonei
 * @param brandId brandul care "detine" zona, daca e o zona de brand
 * @param tags    etichete libere, ex. {@code stage}, {@code lobby}, {@code brand}
 */
public record Zone(String id, String name, String world, BoundingBox box, Optional<String> brandId, Set<String> tags) {

    public Zone {
        box = box.clone();
        tags = Set.copyOf(tags);
    }

    public boolean contains(Location location) {
        return location.getWorld() != null
                && location.getWorld().getName().equals(world)
                && box.contains(location.toVector());
    }
}
