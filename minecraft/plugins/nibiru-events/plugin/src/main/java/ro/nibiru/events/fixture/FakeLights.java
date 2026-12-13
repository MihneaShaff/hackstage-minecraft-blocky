package ro.nibiru.events.fixture;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;

/**
 * Lumina reala, doar pentru public: trimitem clientului un bloc {@code minecraft:light} invizibil
 * (prin {@code sendBlockChange}), iar clientul isi recalculeaza iluminarea. Asa o flacara lumineaza
 * scena si un spot lumineaza podeaua unde cade, fara sa schimbam lumea de pe server.
 *
 * <p>Se pune doar in blocuri de aer. La stingere, jucatorii primesc inapoi blocul real.
 */
final class FakeLights {

    private record Spot(Location block, int level, Set<UUID> viewers) {
    }

    private final Map<String, Spot> spots = new HashMap<>();

    /** Aprinde (sau muta) lumina {@code key} in blocul de la {@code at}. */
    void set(String key, Location at, int level, Collection<? extends Player> viewers) {
        if (at.getWorld() == null) {
            return;
        }
        Block block = at.getBlock();
        Location blockLocation = block.getLocation();
        Spot current = spots.get(key);
        if (current != null && current.level() == level && current.block().equals(blockLocation)) {
            return;
        }
        clear(key);
        if (!block.getType().isAir()) {
            return;
        }
        int clamped = Math.max(0, Math.min(15, level));
        BlockData light = Material.LIGHT.createBlockData(data -> ((Levelled) data).setLevel(clamped));
        Set<UUID> sentTo = new HashSet<>();
        for (Player viewer : viewers) {
            if (viewer.isOnline() && viewer.getWorld() == at.getWorld()) {
                viewer.sendBlockChange(blockLocation, light);
                sentTo.add(viewer.getUniqueId());
            }
        }
        spots.put(key, new Spot(blockLocation, level, sentTo));
    }

    void clear(String key) {
        Spot spot = spots.remove(key);
        if (spot == null) {
            return;
        }
        BlockData real = spot.block().getBlock().getBlockData();
        for (UUID id : spot.viewers()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.getWorld() == spot.block().getWorld()) {
                player.sendBlockChange(spot.block(), real);
            }
        }
    }

    /** Stinge toate luminile al caror nume incepe cu prefixul (ex. toate luminile unui echipament). */
    void clearPrefix(String prefix) {
        for (String key : new ArrayList<>(spots.keySet())) {
            if (key.startsWith(prefix)) {
                clear(key);
            }
        }
    }

    void clearAll() {
        for (String key : new ArrayList<>(spots.keySet())) {
            clear(key);
        }
    }
}
