package ro.nibiru.core.service.zone;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Pure bookkeeping of which zones each player is in, and what changed. */
public final class ZoneMembership {

    /** Zones left and entered by one update, in the order events should fire (exits first). */
    public record Diff(List<String> exited, List<String> entered) {
        public boolean isEmpty() {
            return exited.isEmpty() && entered.isEmpty();
        }
    }

    private final Map<UUID, Set<String>> current = new HashMap<>();

    /**
     * Records that the player is now in exactly {@code now} (ordered, e.g. by priority) and returns the change.
     */
    public Diff update(UUID player, Collection<String> now) {
        Set<String> before = current.getOrDefault(player, Set.of());
        Set<String> after = new LinkedHashSet<>(now);
        List<String> exited = before.stream().filter(id -> !after.contains(id)).toList();
        List<String> entered = after.stream().filter(id -> !before.contains(id)).toList();
        if (after.isEmpty()) current.remove(player);
        else current.put(player, after);
        return new Diff(exited, entered);
    }

    /** Forgets the player and returns the zones they were in. */
    public List<String> remove(UUID player) {
        Set<String> before = current.remove(player);
        return before == null ? List.of() : List.copyOf(before);
    }

    public Set<String> zonesOf(UUID player) {
        return Set.copyOf(current.getOrDefault(player, Set.of()));
    }

    public List<String> orderedZonesOf(UUID player) {
        return List.copyOf(current.getOrDefault(player, Set.of()));
    }

    public Set<UUID> playersIn(String zoneId) {
        Set<UUID> out = new LinkedHashSet<>();
        current.forEach((uuid, zones) -> {
            if (zones.contains(zoneId)) out.add(uuid);
        });
        return out;
    }

    public void clear() {
        current.clear();
    }
}
