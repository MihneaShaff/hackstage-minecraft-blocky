package ro.nibiru.events.stage;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import ro.nibiru.events.api.music.BeatGrid;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.api.show.ShowContext;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.util.Props;

/** Two travelling pools of light. Change only the audience's view of the glass, never the saved floor. */
final class RunwayChase {
    private final List<Location> lit = new ArrayList<>();
    private final List<UUID> viewers = new ArrayList<>();
    private ShowPlayback source;
    private Track track;
    private long musicMs;
    private int previous = -1;

    static int phase(long showMs, long musicMs, BeatGrid grid, long length) {
        long elapsed = showMs - musicMs;
        if (elapsed < 0 || elapsed < grid.offsetMillis() || (length > 0 && elapsed >= length)) return -1;
        return (int) Math.floor((elapsed - grid.offsetMillis()) * 4 / grid.beatMillis()) % 8;
    }

    void update(StagePlayback playback, World world, List<StageBox> edges) {
        var current = playback.current(true).orElse(null);
        if (current != source) {
            clear();
            source = current;
            track = source == null ? null : playback.track(current).orElse(null);
            if (track != null) {
                musicMs = source.show().cues().stream().filter(c -> c.params().containsKey("_music_ms"))
                        .mapToLong(c -> Math.round(c.number("_music_ms", 0))).findFirst().orElse(0);
            }
        }
        if (track == null || !(source instanceof ShowContext context)) return;
        int next = phase(source.currentTick() * 50L, musicMs, track.grid(), track.lengthMillis());
        if (next == previous) return;
        clear();
        if (next < 0) return;
        previous = next;
        for (var edge : edges) {
            for (int z = edge.z1() - next; z >= edge.z0(); z -= 8) {
                var at = new Location(world, edge.x0(), edge.y0(), z);
                if (Props.loaded(at)) lit.add(at);
            }
        }
        if (lit.isEmpty()) return;
        var led = (next % 4 == 0 ? Material.SEA_LANTERN : Material.PEARLESCENT_FROGLIGHT).createBlockData();
        for (var p : context.audience().players()) {
            if (p.getWorld() != world || p.getLocation().distanceSquared(lit.getFirst()) > 112 * 112) continue;
            viewers.add(p.getUniqueId());
            for (var at : lit) p.sendBlockChange(at, led);
        }
    }

    void clear() {
        for (var at : lit) {
            if (!Props.loaded(at)) continue;
            var data = at.getBlock().getBlockData();
            for (UUID id : viewers) {
                var player = Bukkit.getPlayer(id);
                if (player != null && player.getWorld() == at.getWorld()) player.sendBlockChange(at, data);
            }
        }
        lit.clear();
        viewers.clear();
        previous = -1;
    }
}
