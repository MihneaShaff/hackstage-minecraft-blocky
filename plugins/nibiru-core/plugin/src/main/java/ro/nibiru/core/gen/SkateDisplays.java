package ro.nibiru.core.gen;

import com.google.gson.Gson;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.DummyTracker;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.NibiruCore;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Optional BetterModel integration. The marker is written only after a successful backed-up paste. */
public final class SkateDisplays {
    private record Piece(String id, double[] at, float yaw) {}
    private record Layout(List<Piece> models) {}
    private record Display(Location origin, DummyTracker tracker) {}

    private final NibiruCore plugin;
    private final Path marker;
    private final List<Display> active = new ArrayList<>();
    private final List<Piece> pieces;
    private BukkitTask refresh;

    public SkateDisplays(NibiruCore plugin) {
        this.plugin=plugin;
        marker=plugin.getDataFolder().toPath().resolve("skate.world");
        try (var reader=new InputStreamReader(Objects.requireNonNull(plugin.getResource("skate.json")),StandardCharsets.UTF_8)) {
            pieces=new Gson().fromJson(reader,Layout.class).models();
            if (Files.exists(marker)) {
                World world=plugin.getServer().getWorld(Files.readString(marker).trim());
                if (world!=null) start(world);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<String> missing() {
        return pieces.stream().map(Piece::id).distinct().filter(id -> BetterModel.model(id).isEmpty()).toList();
    }

    public void pasted(World world) throws IOException {
        Files.writeString(marker,world.getName());
        start(world);
    }

    private void start(World world) {
        close();
        refresh=plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (active.isEmpty() || active.stream().anyMatch(d -> d.tracker().isClosed())) {
                clear();
                if (!missing().isEmpty()) return; // pack generation may still be running at startup
                for (Piece p : pieces) {
                    var loc=new Location(world,p.at[0],p.at[1],p.at[2],p.yaw,0);
                    var tracker=BetterModel.model(p.id).orElseThrow().create(BukkitAdapter.adapt(loc));
                    active.add(new Display(loc,tracker));
                }
            }
            for (var player : plugin.getServer().getOnlinePlayers()) {
                var here=player.getLocation();
                for (var d : active) {
                    boolean show=here.getWorld()==world && here.distanceSquared(d.origin)<=100*100;
                    boolean shown=d.tracker.isSpawned(player.getUniqueId());
                    if (show && !shown) d.tracker.spawn(BukkitAdapter.adapt(player));
                    if (!show && shown) d.tracker.remove(BukkitAdapter.adapt(player));
                }
            }
        },1L,10L);
    }

    private void clear() {
        active.forEach(d -> d.tracker.close());
        active.clear();
    }

    public void close() {
        if (refresh!=null) refresh.cancel();
        clear();
    }

    public void remove() throws IOException {
        Files.deleteIfExists(marker);
        close();
    }
}
