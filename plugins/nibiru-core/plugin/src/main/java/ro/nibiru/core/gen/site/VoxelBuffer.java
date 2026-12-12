package ro.nibiru.core.gen.site;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sparse world-coordinate block buffer: 16³ sections of palette indices, allocated on first write.
 * A whole festival site (~3 M blocks) fits in a few tens of MB, and later writes overwrite earlier ones.
 * Index 0 means "untouched"; {@link #AIR} can be written explicitly to carve.
 */
public final class VoxelBuffer implements Out {

    public static final String AIR = "minecraft:air";

    private final Map<Long, short[]> sections = new HashMap<>();
    private final List<String> palette = new ArrayList<>(List.of("<none>"));
    private final Map<String, Short> index = new HashMap<>();
    private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
    private int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
    private long count;

    // Enabled only by the offline audit. Observe writes before the next object
    // can erase evidence of a collision (including an intentional air carve).
    interface Observer {
        void write(String object, int x, int y, int z, String state);
    }
    Observer observer;
    String object;

    private static long key(int sx, int sy, int sz) {
        return ((long) (sx & 0xFFFFF) << 40) | ((long) (sy & 0xFFFFF) << 20) | (sz & 0xFFFFF);
    }

    private static int unpack(long v, int shift) {
        int raw = (int) ((v >>> shift) & 0xFFFFF);
        return (raw << 12) >> 12;
    }

    @Override
    public void set(int x, int y, int z, String blockState) {
        if (blockState == null) return;
        if (observer != null && y > Draw.GROUND) observer.write(object, x, y, z, blockState);
        short id = index.computeIfAbsent(blockState, s -> {
            palette.add(s);
            if (palette.size() >= Short.MAX_VALUE) throw new IllegalStateException("palette overflow");
            return (short) (palette.size() - 1);
        });
        short[] sec = sections.computeIfAbsent(key(x >> 4, y >> 4, z >> 4), k -> new short[4096]);
        int i = ((y & 15) << 8) | ((z & 15) << 4) | (x & 15);
        if (sec[i] == 0) count++;
        sec[i] = id;
        if (x < minX) minX = x; if (x > maxX) maxX = x;
        if (y < minY) minY = y; if (y > maxY) maxY = y;
        if (z < minZ) minZ = z; if (z > maxZ) maxZ = z;
    }

    @Override
    public String get(int x, int y, int z) {
        short[] sec = sections.get(key(x >> 4, y >> 4, z >> 4));
        if (sec == null) return null;
        short id = sec[((y & 15) << 8) | ((z & 15) << 4) | (x & 15)];
        return id == 0 ? null : palette.get(id);
    }

    public boolean isEmpty(int x, int y, int z) {
        String s = get(x, y, z);
        return s == null || s.equals(AIR);
    }

    /** Highest written non-air y in the column, or Integer.MIN_VALUE. */
    public int top(int x, int z) {
        for (int y = maxY; y >= minY; y--) if (!isEmpty(x, y, z)) return y;
        return Integer.MIN_VALUE;
    }

    public List<String> palette() { return palette; }
    public long count() { return count; }
    public int minX() { return minX; }
    public int minY() { return minY; }
    public int minZ() { return minZ; }
    public int maxX() { return maxX; }
    public int maxY() { return maxY; }
    public int maxZ() { return maxZ; }

    @FunctionalInterface
    public interface Sink {
        void accept(int x, int y, int z, int paletteIndex);
    }

    /** Visits every written cell section by section (cache-friendly for chunked world writes). */
    public void forEach(Sink sink) {
        for (Map.Entry<Long, short[]> e : sections.entrySet()) {
            int bx = unpack(e.getKey(), 40) << 4, by = unpack(e.getKey(), 20) << 4, bz = unpack(e.getKey(), 0) << 4;
            short[] sec = e.getValue();
            for (int i = 0; i < 4096; i++) {
                if (sec[i] == 0) continue;
                sink.accept(bx + (i & 15), by + (i >> 8), bz + ((i >> 4) & 15), sec[i]);
            }
        }
    }
}
