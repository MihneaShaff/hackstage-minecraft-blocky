package ro.nibiru.core.service.path;

import java.util.Arrays;

/**
 * Every place in a 16 x 16 column of blocks where a player can stand, with the room around it: the walkable map the
 * search runs on. Built once per chunk, off the main thread, then never changed.
 */
final class WalkChunk {

    /** Body height in sixteenths (1.8 blocks, rounded up). */
    static final int BODY = 29;
    static final int MAX_CELLS = 8192;
    static final WalkChunk EMPTY = nothing();

    interface Blocks {
        /** @param x 0 to 15, {@code z} 0 to 15, {@code y} a world height; null is air */
        Shape at(int x, int y, int z);
    }

    /** Cells of column {@code z * 16 + x} are {@code start[column]} to {@code start[column + 1]}, lowest first. */
    final short[] start;
    /** Feet height in sixteenths, from world height 0. */
    final int[] height;
    final float[] cost;
    /** Low nibble: {@link Shape#low}. Bit 4: in a door. */
    final byte[] flags;
    /** Free room above the feet in sixteenths, up to 127: five per cell, in {@link Shape}'s region order. */
    final byte[] room;
    final int hash;
    volatile long checkedAt = System.nanoTime();

    private WalkChunk(short[] start, int[] height, float[] cost, byte[] flags, byte[] room) {
        this.start = start;
        this.height = height;
        this.cost = cost;
        this.flags = flags;
        this.room = room;
        this.hash = 31 * (31 * Arrays.hashCode(height) + Arrays.hashCode(room)) + Arrays.hashCode(cost);
    }

    /** Nowhere to stand. A new one each time: it has its own {@link #checkedAt}, as somebody may build there later. */
    static WalkChunk nothing() {
        return new WalkChunk(new short[257], new int[0], new float[0], new byte[0], new byte[0]);
    }

    boolean door(int cell) {
        return (flags[cell] & 16) != 0;
    }

    static WalkChunk build(Blocks blocks, int minY, int maxY) {
        short[] start = new short[257];
        int[] height = new int[512];
        float[] cost = new float[512];
        byte[] flags = new byte[512], room = new byte[2560];
        int n = 0, layers = maxY - minY;
        Shape[] column = new Shape[layers + 8];
        int[] free = new int[5];
        for (int c = 0; c < 256; c++) {
            start[c] = (short) n;
            boolean any = false;
            for (int i = 0; i < layers; i++) {
                Shape s = blocks.at(c & 15, minY + i, c >> 4);
                column[i] = s == null ? Shape.AIR : s;
                any |= column[i] != Shape.AIR;
            }
            if (!any) continue;
            Arrays.fill(column, layers, column.length, Shape.AIR);
            for (int i = 0; i < layers && n < MAX_CELLS - 1; i++) {
                Shape s = column[i];
                if (s.top == 0 || s.is(Shape.HURTS) || s.is(Shape.FORBIDDEN)) continue;
                int h = i * 16 + s.top;
                boolean ok = true, door = false;
                for (int b = h >> 4; ok && b <= (h + BODY - 1) >> 4; b++) {
                    ok = !column[b].is(Shape.FORBIDDEN);
                    door |= column[b].is(Shape.DOOR);
                }
                if (!ok || (free[Shape.CENTRE] = room(column, h, Shape.CENTRE)) < BODY) continue;
                for (int r = 0; r < 4; r++) free[r] = room(column, h, r);
                if (n == height.length) {
                    height = Arrays.copyOf(height, n * 2);
                    cost = Arrays.copyOf(cost, n * 2);
                    flags = Arrays.copyOf(flags, n * 2);
                    room = Arrays.copyOf(room, n * 10);
                }
                height[n] = minY * 16 + h;
                cost[n] = s.cost;
                flags[n] = (byte) (s.low | (door ? 16 : 0));
                for (int r = 0; r < 5; r++) room[n * 5 + r] = (byte) free[r];
                n++;
            }
        }
        start[256] = (short) n;
        if (n == 0) return nothing();
        return new WalkChunk(start, Arrays.copyOf(height, n), Arrays.copyOf(cost, n), Arrays.copyOf(flags, n),
                Arrays.copyOf(room, n * 5));
    }

    /** From the feet up to the first thing in the way, in one region of the column. */
    private static int room(Shape[] column, int h, int region) {
        int best = 127;
        // One block lower as well: a fence reaches half a block into the space above it.
        for (int b = Math.max(0, (h >> 4) - 1); b <= Math.min(column.length - 1, (h >> 4) + 5); b++) {
            int[] spans = column[b].spans[region];
            for (int i = 0; i < spans.length; i += 2) {
                if (b * 16 + spans[i + 1] > h) best = Math.min(best, Math.max(0, b * 16 + spans[i] - h));
            }
        }
        return best;
    }
}
