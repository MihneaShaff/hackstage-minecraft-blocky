package ro.nibiru.core.api.zone;

import org.bukkit.Location;
import ro.nibiru.core.api.Ids;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * A named cuboid area of the site (stage, food court, minigame arena…).
 *
 * @param id       stable id ({@link Ids}), referenced from module YAML files
 * @param name     display name
 * @param world    world name
 * @param box      the area
 * @param tags     free-form ids for grouping, e.g. {@code stage}, {@code food}; sorted, lower-case
 * @param brand    brand id ({@link ro.nibiru.core.api.brand.BrandService}) or {@code null}
 * @param priority higher wins when zones overlap ({@link ZoneService#zonesAt} sorts by it)
 */
public record Zone(String id, String name, String world, Cuboid box, Set<String> tags, String brand, int priority) {

    public Zone {
        Ids.require(id, "zone");
        if (world == null || world.isBlank()) throw new IllegalArgumentException("Zone " + id + " has no world");
        Objects.requireNonNull(box, "box");
        name = name == null || name.isBlank() ? id : name;
        TreeSet<String> t = new TreeSet<>();
        if (tags != null) for (String tag : tags) t.add(Ids.require(tag.toLowerCase(Locale.ROOT), "tag"));
        tags = Set.copyOf(t);
        if (brand != null && brand.isBlank()) brand = null;
        if (brand != null) Ids.require(brand, "brand");
    }

    /** A zone with no tags, brand or priority. */
    public static Zone of(String id, String name, String world, Cuboid box) {
        return new Zone(id, name, world, box, Set.of(), null, 0);
    }

    public Optional<String> brandId() {
        return Optional.ofNullable(brand);
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    public boolean contains(String worldName, int x, int y, int z) {
        return world.equals(worldName) && box.contains(x, y, z);
    }

    public boolean contains(Location location) {
        return location.getWorld() != null
                && contains(location.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public Zone withName(String newName) {
        return new Zone(id, newName, world, box, tags, brand, priority);
    }

    public Zone withBox(String newWorld, Cuboid newBox) {
        return new Zone(id, name, newWorld, newBox, tags, brand, priority);
    }

    public Zone withTags(Set<String> newTags) {
        return new Zone(id, name, world, box, newTags, brand, priority);
    }

    public Zone withBrand(String newBrand) {
        return new Zone(id, name, world, box, tags, newBrand, priority);
    }

    public Zone withPriority(int newPriority) {
        return new Zone(id, name, world, box, tags, brand, newPriority);
    }
}
