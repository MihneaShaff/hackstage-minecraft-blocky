package ro.nibiru.events.world;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.util.Text;

/**
 * Repaints the biome of the whole resort ({@code /ne biome paint}). The world is a superflat void, so grass and leaves
 * take the grey-green colours of {@code minecraft:the_void}; the {@code nibiru:resort} biome from the
 * {@code nibiru-resort} datapack (docs/BIOME.md) gives them a brighter green. Biomes are stored per 4x4x4 cell, so one
 * call per cell is enough. Chunks load asynchronously, a few per tick; chunks that were never generated are skipped.
 */
public final class BiomePainter {

    /** The site (SiteMap bounds -343..420 x -285..230) with a margin, and the height band where anything is built. */
    static final int MIN_X = -368, MAX_X = 447, MIN_Z = -304, MAX_Z = 255, MIN_Y = 48, MAX_Y = 207;
    private static final int PER_TICK = 4, IN_FLIGHT = 16;

    private final Plugin plugin;
    private BukkitTask task;
    private int total, done;

    public BiomePainter(Plugin plugin) {
        this.plugin = plugin;
    }

    /** The biome with this key ({@code nibiru:resort}, {@code minecraft:plains}), or null when it is not registered. */
    public static Biome biome(String key) {
        try {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(Key.key(key.toLowerCase()));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Chunk coordinates covered by the paint area, west to east, north to south. */
    static List<long[]> chunks() {
        var list = new ArrayList<long[]>();
        for (int cx = MIN_X >> 4; cx <= MAX_X >> 4; cx++)
            for (int cz = MIN_Z >> 4; cz <= MAX_Z >> 4; cz++) list.add(new long[]{cx, cz});
        return list;
    }

    public boolean busy() {
        return task != null;
    }

    public String status() {
        return busy() ? "biome: " + done + "/" + total + " chunkuri" : "biome: liber";
    }

    public boolean paint(World world, Biome biome, CommandSender who) {
        if (busy()) return false;
        List<long[]> all = chunks();
        Iterator<long[]> next = all.iterator();
        AtomicInteger flying = new AtomicInteger();
        total = all.size();
        done = 0;
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (int i = 0; i < PER_TICK && next.hasNext() && flying.get() < IN_FLIGHT; i++) {
                long[] c = next.next();
                flying.incrementAndGet();
                world.getChunkAtAsync((int) c[0], (int) c[1], false).whenComplete((chunk, error) -> {
                    if (chunk != null) paint(world, chunk, biome);
                    flying.decrementAndGet();
                    done++;
                });
            }
            if (!next.hasNext() && flying.get() == 0) {
                task.cancel();
                task = null;
                who.sendMessage(Text.mm("<green>Biome " + biome.key().asString() + " pus pe " + total
                        + " chunkuri. Jucatorii care nu vad culorile noi intra din nou pe server.</green>"));
            }
        }, 1, 1);
        return true;
    }

    private static void paint(World world, Chunk chunk, Biome biome) {
        int x0 = chunk.getX() << 4, z0 = chunk.getZ() << 4;
        for (int x = x0; x < x0 + 16; x += 4)
            for (int z = z0; z < z0 + 16; z += 4)
                for (int y = MIN_Y; y <= MAX_Y; y += 4) world.setBiome(x, y, z, biome);
        try {
            world.refreshChunk(chunk.getX(), chunk.getZ());
        } catch (RuntimeException | LinkageError ignored) {
            // Players who still see old colours rejoin; documented in docs/BIOME.md.
        }
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
    }
}
