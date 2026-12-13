package ro.nibiru.events.venue;

import java.util.List;

/**
 * One zipline and where its rider hangs. {@code (x, y, z)} is the standing block in the middle of the start platform,
 * {@code (endX, endY, endZ)} the same at the landing. The cable is a straight line {@code height} blocks above both.
 * Pure maths, docs/ZIPLINES.md.
 */
record Cable(String id, int x, int y, int z, int endX, int endY, int endZ, double height) {
    /** The two lines of the generated site ({@code Fun.zipline}). The ziplines overlay is built from these. */
    static final List<Cable> LINES = List.of(new Cable("west",-143,97,-84,-80,87,-24,1.5),
            new Cable("east",124,99,-186,210,87,-80,1.5));
    /** Never faster than this, in blocks per second, however long the line. */
    static final double MAX_SPEED = 16;
    /** Speed on the last metres, so the rider brakes into the landing deck. */
    static final double LANDING_SPEED = 3;
    /** The cable is this far above the seat entity, which is where the rider's hips are. models/venues ride_trolley. */
    static final double DROP = 31/16.0;
    /** From the seat entity: underside of the seat, back of the harness, toes of the rider, half the harness. */
    static final double SEAT = 2.5/16, BACK = .35, TOES = .85, SIDE = .7;
    /** Half a platform, from the middle of its centre block. */
    static final double DECK = 2.5;

    record Point(double x, double y, double z) {}

    double length() {
        return Math.hypot(Math.hypot(endX-x, endZ-z), endY-y);
    }

    /** Cable position after {@code distance} blocks along it, clamped to both ends. */
    Point at(double distance) {
        double t = Math.clamp(distance / length(), 0, 1);
        return new Point(x+.5 + (endX-x)*t, y+height + (endY-y)*t, z+.5 + (endZ-z)*t);
    }

    /** Where the seat entity hangs after {@code distance} blocks: straight under the cable. */
    Point seat(double distance) {
        Point p = at(distance);
        return new Point(p.x(), p.y()-DROP, p.z());
    }

    /** Bukkit yaw that looks along the cable, and the pitch of its slope (positive is down). */
    float yaw() {
        return (float) Math.toDegrees(Math.atan2(x-endX, endZ-z));
    }

    float pitch() {
        return (float) Math.toDegrees(Math.atan2(y-endY, Math.hypot(endX-x, endZ-z)));
    }

    /** True if a seated rider fits between the cable and a platform. On the site's own towers it does not. */
    boolean overDeck() {
        return height-DROP-SEAT > .1;
    }

    /** Blocks along the cable from the middle of a platform until a harness is past its edge. */
    private double edge() {
        double far = 0, flat = Math.hypot(endX-x, endZ-z), ux = (endX-x)/flat, uz = (endZ-z)/flat;
        for (double a=-DECK; a<=DECK; a+=.05) for (double[] p : new double[][]{{a,DECK},{a,-DECK},{DECK,a},{-DECK,a}})
            if (Math.abs(p[0]*uz-p[1]*ux) <= SIDE) far = Math.max(far, p[0]*ux+p[1]*uz);
        return far*length()/flat;
    }

    /** The trolley waits here: over the platform if there is room, otherwise hanging just off its edge. */
    double board() {
        return overDeck() ? 1.5 : edge()+BACK;
    }

    /** The ride ends here, before the toes of the rider meet the landing deck. */
    double arrive() {
        return overDeck() ? length()-1.5 : length()-edge()-TOES;
    }

    /**
     * Speed in blocks per second: a 6 m/s push-off, then the speed a trolley would have after falling the drop so
     * far (v = sqrt(v0^2 + 2 g h)), capped, and braking smoothly over the last metres (v^2 = 9 + 25 d).
     */
    double speed(double distance) {
        double drop = at(0).y() - at(distance).y();
        double free = Math.sqrt(36 + 2*9.81*Math.max(0, drop));
        double brake = Math.sqrt(LANDING_SPEED*LANDING_SPEED + 25*Math.max(0, arrive()-distance));
        return Math.min(MAX_SPEED, Math.min(free, brake));
    }

    /** True if a block position is part of this line's launch deck (5 x 5, at the deck level). */
    boolean startDeck(int bx, int bz) {
        return Math.abs(bx-x) <= 2 && Math.abs(bz-z) <= 2;
    }

    boolean endDeck(int bx, int bz) {
        return Math.abs(bx-endX) <= 2 && Math.abs(bz-endZ) <= 2;
    }
}
