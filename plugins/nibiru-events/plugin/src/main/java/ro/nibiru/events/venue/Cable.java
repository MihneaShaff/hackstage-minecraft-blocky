package ro.nibiru.events.venue;

import java.util.List;

/**
 * One zipline, as ey's generator builds it ({@code Fun.zipline}): a launch tower at (x, z) whose deck is
 * {@code height} blocks above the ground, and a landing tower at (endX, endZ) whose deck is {@link #END_HEIGHT}
 * blocks up. The cable is the display beam from 2.5 blocks above one deck to 2.5 blocks above the other.
 */
record Cable(int x, int z, int height, int endX, int endZ) {
    static final int END_HEIGHT = 6;
    /** Ground standing level of the site (Draw.GROUND + 1). */
    static final int GROUND = 80;
    static final List<Cable> LINES = List.of(new Cable(-143,-84,16,-80,-24), new Cable(124,-186,18,210,-80));
    /** Never faster than this, in blocks per second, however long the line. */
    static final double MAX_SPEED = 16;
    /** Speed on the last metres, so the rider brakes into the landing deck. */
    static final double LANDING_SPEED = 3;

    record Point(double x, double y, double z) {}

    double length() {
        return Math.hypot(Math.hypot(endX-x, endZ-z), height-END_HEIGHT);
    }

    /** Cable position after {@code distance} blocks along it, clamped to both ends. */
    Point at(double distance) {
        double t = Math.clamp(distance / length(), 0, 1);
        return new Point(x+.5 + (endX-x)*t, GROUND + 2.5 + height + (END_HEIGHT-height)*t, z+.5 + (endZ-z)*t);
    }

    /**
     * Speed in blocks per second: a 6 m/s push-off, then the speed a trolley would have after falling the drop so
     * far (v = sqrt(v0^2 + 2 g h)), capped, and braking smoothly over the last metres (v^2 = 9 + 25 d).
     */
    double speed(double distance) {
        double drop = at(0).y() - at(distance).y();
        double free = Math.sqrt(36 + 2*9.81*Math.max(0, drop));
        double brake = Math.sqrt(LANDING_SPEED*LANDING_SPEED + 25*Math.max(0, length()-distance));
        return Math.min(MAX_SPEED, Math.min(free, brake));
    }

    /** Seconds from start to end at {@link #speed}, stepping like the server does (20 steps a second). */
    double rideSeconds() {
        double d = 0;
        int ticks = 0;
        while (d < length() && ticks < 20 * 120) {
            d += speed(d) / 20;
            ticks++;
        }
        return ticks / 20.0;
    }

    /** True if a block position is part of this line's launch deck (5 x 5, at the deck level). */
    boolean startDeck(int bx, int bz) {
        return Math.abs(bx-x) <= 2 && Math.abs(bz-z) <= 2;
    }

    boolean endDeck(int bx, int bz) {
        return Math.abs(bx-endX) <= 2 && Math.abs(bz-endZ) <= 2;
    }
}
