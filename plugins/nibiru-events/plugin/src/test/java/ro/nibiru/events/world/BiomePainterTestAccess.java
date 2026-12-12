package ro.nibiru.events.world;

public final class BiomePainterTestAccess {
    private BiomePainterTestAccess() {
    }

    /** Whether the chunk holding block (x, z) is in the paint list. */
    public static boolean covers(int x, int z) {
        return BiomePainter.chunks().stream().anyMatch(c -> c[0] == (x >> 4) && c[1] == (z >> 4));
    }
}