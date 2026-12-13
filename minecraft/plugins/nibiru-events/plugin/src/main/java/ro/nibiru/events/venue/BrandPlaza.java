package ro.nibiru.events.venue;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.fixture.model.FixtureModels;
import ro.nibiru.events.screen.ScreenService;
import ro.nibiru.events.util.Props;

/** Decorations follow the physical paste and undo. Never load a chunk to look for one. */
public final class BrandPlaza {
    private record Piece(String id, double[] at, float yaw) {}
    private record Layout(List<Piece> models, Map<String, double[]> points) {}

    private final Plugin plugin;
    private final FixtureModels models;
    private final ScreenService screens;
    private BukkitTask task;

    public BrandPlaza(Plugin plugin, FixtureModels models, ScreenService screens) {
        this.plugin = plugin;
        this.models = models;
        this.screens = screens;
    }

    public void load() {
        close();
        World world = plugin.getServer().getWorld(plugin.getConfig().getString("venues.world", "world"));
        if (world == null) return;
        try (var stream = plugin.getResource("layouts/brands.json")) {
            if (stream == null) throw new IOException("layouts/brands.json");
            var layout = new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), Layout.class);
            layout.points.forEach((name, p) -> {
                if (name.endsWith(".screen")) screens.addPlazaWall(name.substring(0, name.indexOf('.')),
                        new Location(world, p[0], p[1], p[2], (float) p[3], 0));
            });
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
                for (Piece piece : layout.models) refresh(layout, world, piece);
            }, 20L, 40L);
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("Nu pot incarca piata de branduri: " + e.getMessage());
        }
    }

    private void refresh(Layout layout, World world, Piece piece) {
        double[] p = piece.at;
        Location at = new Location(world, p[0], p[1], p[2], piece.yaw, 0);
        Location marker;
        Material expected;
        if (piece.id.equals("brand_carousel")) {
            marker = at.clone().subtract(0, 1, 0);
            expected = Material.PEARLESCENT_FROGLIGHT;
        } else {
            String brand = piece.id.substring("brand_".length(), piece.id.lastIndexOf('_'));
            double[] door = layout.points.get(brand + ".door");
            marker = new Location(world, door[0] + 3, door[1] + 2, door[2]);
            expected = Material.SEA_LANTERN;
        }
        if (Props.loaded(marker) && Props.anyPlayerNear(at, 56) && marker.getBlock().getType() == expected) {
            models.nearby(piece.id, piece.id, at);
        } else {
            models.remove(piece.id);
        }
    }

    public void close() {
        if (task != null) task.cancel();
        task = null;
        models.closeAll();
    }
}
