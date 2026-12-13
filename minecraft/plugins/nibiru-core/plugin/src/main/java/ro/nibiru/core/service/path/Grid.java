package ro.nibiru.core.service.path;

import ro.nibiru.core.api.zone.Cuboid;

import java.util.ArrayList;
import java.util.List;

/** A rectangle of {@link WalkChunk}s seen as one walkable map, plus the rule for going from one place to the next. */
final class Grid {

    static final int[] DX = {1, 0, -1, 0}, DZ = {0, 1, 0, -1};
    /** Up a step without jumping (0.6 of a block), and the highest jump. */
    static final int STEP = 9, JUMP = 18, DROP = 48;

    interface Chunks {
        WalkChunk at(int cx, int cz);
    }

    /** One chunk inside the rectangle. */
    static final class Part {
        final WalkChunk chunk;
        final int x, z, index;
        final Cuboid[] avoid;

        Part(WalkChunk chunk, int cx, int cz, int index, List<Cuboid> avoid) {
            this.chunk = chunk;
            this.x = cx << 4;
            this.z = cz << 4;
            this.index = index;
            List<Cuboid> here = new ArrayList<>();
            for (Cuboid c : avoid) if (c.minX() <= x + 15 && c.maxX() >= x && c.minZ() <= z + 15 && c.maxZ() >= z) here.add(c);
            this.avoid = here.isEmpty() ? null : here.toArray(Cuboid[]::new);
        }
    }

    final int cx0, cz0, width, depth;
    final Part[] parts;

    Grid(Chunks chunks, int cx0, int cz0, int cx1, int cz1, List<Cuboid> avoid) {
        this.cx0 = cx0;
        this.cz0 = cz0;
        this.width = cx1 - cx0 + 1;
        this.depth = cz1 - cz0 + 1;
        this.parts = new Part[width * depth];
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                WalkChunk c = chunks.at(cx0 + x, cz0 + z);
                parts[z * width + x] = new Part(c == null ? WalkChunk.EMPTY : c, cx0 + x, cz0 + z, z * width + x, avoid);
            }
        }
    }

    /** The chunk with this column, or null outside the rectangle. */
    Part part(int x, int z) {
        int cx = (x >> 4) - cx0, cz = (z >> 4) - cz0;
        return cx < 0 || cz < 0 || cx >= width || cz >= depth ? null : parts[cz * width + cx];
    }

    static int column(int x, int z) {
        return (z & 15) << 4 | x & 15;
    }

    boolean closed(Part p, int cell, int x, int z) {
        if (p.avoid == null) return false;
        int y = p.chunk.height[cell] >> 4;
        for (Cuboid c : p.avoid) if (c.contains(x, y, z)) return true;
        return false;
    }

    /** Can somebody standing in cell a walk straight into cell b, the next column in this direction? */
    static boolean passable(WalkChunk a, int ca, WalkChunk b, int cb, int dir) {
        int ha = a.height[ca], hb = b.height[cb], up = hb - ha;
        if (up > JUMP || up < -DROP) return false;
        int high = Math.max(ha, hb);
        if (a.room[ca * 5 + dir] < high - ha + WalkChunk.BODY) return false;
        if (b.room[cb * 5 + (dir + 2 & 3)] < high - hb + WalkChunk.BODY) return false;
        return up > 0 ? a.room[ca * 5 + Shape.CENTRE] >= up + WalkChunk.BODY
                : b.room[cb * 5 + Shape.CENTRE] >= WalkChunk.BODY - up;
    }

    static boolean flat(int ha, int hb) {
        return Math.abs(ha - hb) <= STEP;
    }

    /** The cell of this column at about this height, free on all sides and without a door, or -1. */
    int open(Part p, int x, int z, int height) {
        int c = column(x, z);
        for (int i = p.chunk.start[c]; i < p.chunk.start[c + 1]; i++) {
            if (!flat(p.chunk.height[i], height)) continue;
            byte[] room = p.chunk.room;
            for (int r = 0; r < 4; r++) if (room[i * 5 + r] < WalkChunk.BODY) return -1;
            return p.chunk.door(i) || closed(p, i, x, z) ? -1 : i;
        }
        return -1;
    }
}
