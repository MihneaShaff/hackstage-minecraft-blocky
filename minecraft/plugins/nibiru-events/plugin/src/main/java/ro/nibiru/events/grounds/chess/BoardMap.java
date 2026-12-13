package ro.nibiru.events.grounds.chess;

/**
 * Where the 64 squares lie on ey's giant board ({@code Fun.chess(s, 94, 72)}): 16 x 16 blocks of 2 x 2 tiles, corner
 * anchor {@code chess} at the north-west block. Coordinates here are local: x and z from the anchor, y from the floor
 * top (world Y 80). White plays from the north (low z) towards +Z, so file a is at the east end (local tile column 7)
 * and a1 lands on a dark tile, as on a real board. ey's block pieces stood mirrored (king on the d file); the overlay
 * removes them and the display pieces follow the real setup.
 */
public final class BoardMap {
    public static final int TILE = 2, SIZE = 16;

    private BoardMap() {
    }

    /** Local tile column (0 = west) of a square. */
    public static int column(int square) {
        return 7 - square % 8;
    }

    /** Local tile row (0 = north) of a square. */
    public static int row(int square) {
        return square / 8;
    }

    public static double centreX(int square) {
        return column(square) * TILE + TILE / 2.0;
    }

    public static double centreZ(int square) {
        return row(square) * TILE + TILE / 2.0;
    }

    /** The square under a local point, or -1 off the board. */
    public static int squareAt(double x, double z) {
        if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) return -1;
        int col = (int) Math.floor(x / TILE), row = (int) Math.floor(z / TILE);
        return row * 8 + (7 - col);
    }

    /** True when ey's generator painted that tile white: {@code (x / 2 + z / 2) % 2 == 0}. */
    public static boolean lightTile(int square) {
        return (column(square) + row(square)) % 2 == 0;
    }

    /**
     * The square a look ray points at: the first piece it passes through (a cylinder of radius 0.7 and the piece's
     * height) or else the tile where it meets the floor. {@code heights[sq]} is 0 for an empty square. Returns -1
     * when the ray misses the board within {@code reach} blocks.
     */
    public static int pick(double ex, double ey, double ez, double dx, double dy, double dz, double[] heights, double reach) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1e-9) return -1;
        dx /= length;
        dy /= length;
        dz /= length;
        for (double t = 0; t <= reach; t += 0.04) {
            double x = ex + dx * t, y = ey + dy * t, z = ez + dz * t;
            int square = squareAt(x, z);
            if (square < 0) {
                if (y < 0) return -1;                     // went under the ground outside the board
                continue;
            }
            if (y <= 0) return square;
            double h = heights[square];
            if (h > 0 && y <= h && Math.hypot(x - centreX(square), z - centreZ(square)) <= 0.7) return square;
        }
        return -1;
    }
}
