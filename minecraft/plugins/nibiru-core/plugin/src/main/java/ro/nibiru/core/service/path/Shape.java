package ro.nibiru.core.service.path;

import java.util.Arrays;
import java.util.List;

/**
 * What one block means for somebody walking: which heights it fills in the middle of the block and towards each side,
 * how high one stands on it, and how pleasant that is. Heights are in sixteenths of a block. Immutable.
 *
 * <p>A player is 0.6 wide, so walking through the middle of a block uses the middle 0.2 to 0.8 of it ({@link #CENTRE})
 * and then the strip between that square and one of the sides. A pane along the way leaves the strips ahead free; one
 * across it fills them.
 */
final class Shape {

    static final int EAST = 0, SOUTH = 1, WEST = 2, NORTH = 3, CENTRE = 4;
    /** Nobody may be inside it: water, lava, fire, cobweb. */
    static final int FORBIDDEN = 1;
    /** Standing on it hurts. */
    static final int HURTS = 2;
    /** A door or gate a hand can open: no obstacle, but the line has to go straight through. */
    static final int DOOR = 4;

    private static final double IN = 0.2, OUT = 0.8;
    private static final double[][] REGIONS = {
            {OUT, IN, 1, OUT}, {IN, OUT, OUT, 1}, {0, IN, IN, OUT}, {IN, 0, OUT, IN}, {IN, IN, OUT, OUT}};

    static final Shape AIR = new Shape(List.of(), 0, 1);
    static final Shape FULL = new Shape(List.of(new double[]{0, 0, 0, 1, 1, 1}), 0, 1);

    /** Bottom and top pairs per region. */
    final int[][] spans = new int[5][];
    /** Height of the floor in the middle, 0 when there is nothing to stand on. */
    final int top;
    /** Bit per side (1 << EAST ...): the block is a stair and this is its low side. */
    final int low;
    final int flags;
    /** 1 is paving; more is worse. At most 12. */
    final float cost;

    /** @param boxes collision boxes: min x, y, z, max x, y, z inside the block */
    Shape(List<double[]> boxes, int flags, double cost) {
        this.flags = flags;
        int highest = 0;
        double area = 0;
        int[] tops = new int[5];
        for (int r = 0; r < 5; r++) {
            double[] q = REGIONS[r];
            int[] out = new int[boxes.size() * 2];
            int n = 0;
            for (double[] b : boxes) {
                double w = Math.min(b[3], q[2]) - Math.max(b[0], q[0]), d = Math.min(b[5], q[3]) - Math.max(b[2], q[1]);
                if (w <= 1e-3 || d <= 1e-3) continue;
                int y0 = (int) Math.round(b[1] * 16), y1 = Math.max(y0 + 1, (int) Math.round(b[4] * 16));
                out[n++] = y0;
                out[n++] = y1;
                tops[r] = Math.max(tops[r], y1);
                if (r == CENTRE) {
                    if (y1 > highest) {
                        highest = y1;
                        area = 0;
                    }
                    if (y1 == highest) area += w * d;
                }
            }
            spans[r] = Arrays.copyOf(out, n);
        }
        this.top = highest;
        int side = 0;
        for (int r = 0; r < 4; r++) if (highest >= 16 && tops[r] > 0 && tops[r] <= 9) side |= 1 << r;
        this.low = side;
        // A lantern, a chain or a fence post: you can balance on it, but nobody walks that way.
        this.cost = (float) Math.min(12, area < 0.17 && highest > 0 ? cost + 5 : cost);
    }

    boolean is(int flag) {
        return (flags & flag) != 0;
    }
}
