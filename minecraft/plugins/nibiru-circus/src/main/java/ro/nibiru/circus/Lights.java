package ro.nibiru.circus;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Light;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The tent has no windows, so the act would play in the dark. Invisible light blocks are sent to the visitors' clients
 * only, under the roof where there is air: the world itself never changes, and they go away with the visitor.
 */
final class Lights {

    private final Stage stage;
    private final List<Location> spots = new ArrayList<>();
    private final Set<UUID> lit = new HashSet<>();
    private final BlockData light;

    Lights(Stage stage, double x, double z) {
        this.stage = stage;
        Light l = (Light) Bukkit.createBlockData(org.bukkit.Material.LIGHT);
        l.setLevel(14);
        this.light = l;
        for (int a = -18; a <= 18; a += 6)
            for (int b = -18; b <= 18; b += 6)
                if (Math.hypot(a, b) <= 18) spots.add(stage.at(Math.floor(x) + a, 85, Math.floor(z) + b));
    }

    /** Sends the lights again to everybody inside: a chunk sent by the server would take them away. */
    void refresh(java.util.Collection<Player> inside) {
        Set<UUID> now = new HashSet<>();
        for (Player p : inside) {
            now.add(p.getUniqueId());
            for (Location at : spots) if (at.getBlock().isEmpty()) p.sendBlockChange(at, light);
        }
        for (UUID id : lit) if (!now.contains(id)) dark(Bukkit.getPlayer(id));
        lit.clear();
        lit.addAll(now);
    }

    private void dark(Player p) {
        if (p == null || !p.isOnline() || p.getWorld() != stage.world) return;
        for (Location at : spots) p.sendBlockChange(at, at.getBlock().getBlockData());
    }

    void close() {
        for (UUID id : lit) dark(Bukkit.getPlayer(id));
        lit.clear();
    }
}
