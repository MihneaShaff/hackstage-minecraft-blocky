package ro.nibiru.events.fair;

import java.util.function.IntPredicate;

/**
 * Where every balloon of the gallery is, from the clock alone: three rows that sway at their own pace, and a golden
 * balloon that runs along the top. Coordinates are those of the world, {@code x1..x2} is the inside of the booth.
 */
record BalloonField(double x1, double y1, double z1, double x2) {
    static final int ROWS = 3, COLUMNS = 5, GOLD = ROWS*COLUMNS, COUNT = GOLD+1;
    static final double RADIUS = .5;
    /** A dart may pass this far beside a balloon and still count. */
    static final double KIND = .12;
    private static final double[] PACE = {1.3, 1.7, 2.2};

    record Point(double x, double y, double z) {}

    /** Middle of balloon {@code i} after {@code t} seconds. */
    Point at(int i, double t) {
        double width = x2-x1;
        if (i == GOLD) {
            double phase = (t % 5) / 5 * 2;
            double run = phase < 1 ? phase : 2-phase;
            return new Point(x1+RADIUS + run*(width-2*RADIUS), y1+ROWS*1.3 + .1*Math.sin(t*3), z1+ROWS*.6);
        }
        int row = i/COLUMNS;
        double pitch = width/COLUMNS, sway = pitch/2-RADIUS;
        return new Point(x1 + (i%COLUMNS+.5)*pitch + sway*Math.sin(t*PACE[row] + row*2.1),
                y1 + row*1.3 + .12*Math.sin(t*2 + i), z1 + row*.6);
    }

    /** The first balloon in the way of a dart from {@code (x, y, z)} along the unit vector {@code (dx, dy, dz)}, or -1. */
    int hit(double x, double y, double z, double dx, double dy, double dz, double t, IntPredicate alive) {
        int best = -1;
        double nearest = Double.MAX_VALUE;
        for (int i=0; i<COUNT; i++) {
            if (!alive.test(i)) continue;
            Point p = at(i,t);
            double along = (p.x-x)*dx + (p.y-y)*dy + (p.z-z)*dz;
            if (along <= 0 || along >= nearest) continue;
            double ex = x+dx*along-p.x, ey = y+dy*along-p.y, ez = z+dz*along-p.z;
            if (Math.sqrt(ex*ex+ey*ey+ez*ez) > RADIUS+KIND) continue;
            nearest = along;
            best = i;
        }
        return best;
    }
}
