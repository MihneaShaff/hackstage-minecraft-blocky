package ro.nibiru.core.gen;

import org.bukkit.Bukkit;
import org.bukkit.block.data.BlockData;

import java.util.HashMap;
import java.util.Map;

/**
 * Block buffer in a structure's local axes:
 * <ul>
 *   <li>{@code x}: to the audience's right (for a stage)</li>
 *   <li>{@code h}: height above the standing level (h = -1 is the ground layer)</li>
 *   <li>{@code d}: towards the audience (front = +d, backstage = -d)</li>
 * </ul>
 * World mapping when facing north: worldX = -x, worldY = h, worldZ = -d (relative to the paste origin).
 * Later writes overwrite earlier ones, so build from coarse to fine.
 */
public final class Canvas {

    private final Map<Long, BlockData> blocks = new HashMap<>();
    private final Map<String, BlockData> cache = new HashMap<>();
    private int minX = Integer.MAX_VALUE, minH = Integer.MAX_VALUE, minD = Integer.MAX_VALUE;
    private int maxX = Integer.MIN_VALUE, maxH = Integer.MIN_VALUE, maxD = Integer.MIN_VALUE;

    private static long key(int x, int h, int d) {
        return ((long) (x & 0x1FFFFF) << 42) | ((long) (h & 0x1FFFFF) << 21) | (d & 0x1FFFFF);
    }

    private static int unpack(long v, int shift) {
        int raw = (int) ((v >>> shift) & 0x1FFFFF);
        return (raw << 11) >> 11; // sign-extend 21 bits
    }

    public BlockData data(String id) {
        return cache.computeIfAbsent(id, Bukkit::createBlockData);
    }

    public void set(int x, int h, int d, String id) {
        set(x, h, d, data(id));
    }

    public void set(int x, int h, int d, BlockData data) {
        blocks.put(key(x, h, d), data);
        minX = Math.min(minX, x); maxX = Math.max(maxX, x);
        minH = Math.min(minH, h); maxH = Math.max(maxH, h);
        minD = Math.min(minD, d); maxD = Math.max(maxD, d);
    }

    public boolean has(int x, int h, int d) {
        return blocks.containsKey(key(x, h, d));
    }

    /** Inclusive box, corners in any order. */
    public void box(int x1, int h1, int d1, int x2, int h2, int d2, String id) {
        BlockData data = data(id);
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int h = Math.min(h1, h2); h <= Math.max(h1, h2); h++)
                for (int d = Math.min(d1, d2); d <= Math.max(d1, d2); d++)
                    set(x, h, d, data);
    }

    /** 3D line of blocks between two points (inclusive). */
    public void line(int x1, int h1, int d1, int x2, int h2, int d2, String id) {
        int steps = Math.max(Math.abs(x2 - x1), Math.max(Math.abs(h2 - h1), Math.abs(d2 - d1)));
        BlockData data = data(id);
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0 : (double) i / steps;
            set((int) Math.round(x1 + (x2 - x1) * t), (int) Math.round(h1 + (h2 - h1) * t), (int) Math.round(d1 + (d2 - d1) * t), data);
        }
    }

    /** Thick horizontal line on one layer (paths, barriers). */
    public void band(int x1, int d1, int x2, int d2, int h, int width, String id) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(d2 - d1));
        int r = width / 2;
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0 : (double) i / steps;
            int cx = (int) Math.round(x1 + (x2 - x1) * t), cd = (int) Math.round(d1 + (d2 - d1) * t);
            for (int ox = -r; ox <= r; ox++) for (int od = -r; od <= r; od++) set(cx + ox, h, cd + od, id);
        }
    }

    /** Filled disc on one layer. */
    public void disc(int cx, int cd, int h, double radius, String id) {
        int r = (int) Math.ceil(radius);
        for (int x = -r; x <= r; x++)
            for (int d = -r; d <= r; d++)
                if (x * x + d * d <= radius * radius) set(cx + x, h, cd + d, id);
    }

    public int size() {
        return blocks.size();
    }

    public int minX() { return minX; }
    public int maxX() { return maxX; }
    public int minH() { return minH; }
    public int maxH() { return maxH; }
    public int minD() { return minD; }
    public int maxD() { return maxD; }

    public void forEach(BlockSink sink) {
        blocks.forEach((k, v) -> sink.accept(unpack(k, 42), unpack(k, 21), unpack(k, 0), v));
    }

    @FunctionalInterface
    public interface BlockSink {
        void accept(int x, int h, int d, BlockData data);
    }
}
