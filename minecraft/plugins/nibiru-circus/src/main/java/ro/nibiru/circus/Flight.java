package ro.nibiru.circus;

import java.util.ArrayList;
import java.util.List;

/**
 * One shot of the human cannon, from the muzzle to the net or the deck. The whole flight is worked out when the cannon
 * fires; after that it only answers "where is the rider after t seconds", so the server's tick rate changes nothing.
 * Positions are the middle of the rider. Degrees for angles, blocks and seconds for the rest, yaw as in Minecraft.
 */
final class Flight {

    record Point(double x, double y, double z) {
        Point plus(Point d, double k) {
            return new Point(x + d.x * k, y + d.y * k, z + d.z * k);
        }

        Point times(double k) {
            return new Point(x * k, y * k, z * k);
        }
    }

    /** The tent, read from the layout. */
    record Field(Point pivot, Point muzzle, Point target, List<Point> hoops, double west, double east, double deck, Point mast) {

        static Field of(Layout l) {
            double[] lane = l.box("flight");
            return new Field(point(l, "cannon.pivot"), point(l, "cannon.muzzle"), point(l, "arc.target"),
                    List.of(point(l, "hoop.1"), point(l, "hoop.2"), point(l, "hoop.3")), lane[0] + .4, lane[3] + .6, lane[1],
                    new Point(-257.5, 97, 132.5));
        }

        private static Point point(Layout l, String name) {
            double[] p = l.point(name);
            return new Point(p[0], p[1], p[2]);
        }

        double barrel() {
            return Math.hypot(muzzle.y - pivot.y, muzzle.z - pivot.z);
        }

        /** How high the middle of a rider fits under the roof: a smooth cone just inside the steps of Landmarks.bigTop. */
        double ceiling(double x, double z) {
            return mast.y - (Math.hypot(x - mast.x, z - mast.z) + 1) / 2 - 1.7;
        }
    }

    enum End {NET, DECK}

    /** Seconds of the perfect shot, and the bump of its arc: y is the straight line plus CLIMB * t * (1 - t), t in 0..1. */
    static final double SECONDS = 2.3, CLIMB = 25.5;
    /** The barrel: straight north at 45 degrees is the perfect shot. */
    static final double NORTH = 180, SIDE = 8, REST = 45, LOW = 33, HIGH = 58;
    /** The power meter reads 0..1; this much is the perfect shot. */
    static final double PERFECT = .8;
    static final double HOOP = 2, NET_HALF = 3.09, BODY = .9;
    private static final double STEP = .005, LONGEST = 8;

    /** A piece of the way under gravity alone, or falling after a bump against the canvas. */
    private record Leg(double start, Point from, Point speed) {
    }

    private final Field field;
    private final double gravity;
    private final List<Leg> legs = new ArrayList<>();
    private final List<Double> bumps = new ArrayList<>();
    /** When each hoop was passed, or -1 for a miss. */
    private final double[] hoops;
    private double seconds;
    private Point landing;
    private End end = End.DECK;

    Flight(Field field, double yaw, double elevation, double power) {
        this.field = field;
        this.gravity = 2 * CLIMB / (SECONDS * SECONDS);
        this.hoops = new double[field.hoops.size()];
        java.util.Arrays.fill(hoops, -1);
        double speed = Math.hypot(field.target.y - field.muzzle.y + CLIMB, field.muzzle.z - field.target.z) / SECONDS * (.7 + .375 * power);
        legs.add(new Leg(0, muzzle(field, yaw, elevation), direction(yaw, elevation).times(speed)));
        fly();
    }

    /** Where the barrel points. */
    static Point direction(double yaw, double elevation) {
        double a = Math.toRadians(yaw), e = Math.toRadians(elevation);
        return new Point(-Math.sin(a) * Math.cos(e), Math.sin(e), Math.cos(a) * Math.cos(e));
    }

    static Point muzzle(Field f, double yaw, double elevation) {
        return f.pivot.plus(direction(yaw, elevation), f.barrel());
    }

    /** The look of the rider turns the barrel: left and right one to one, up and down around a comfortable 20 degrees. */
    static double aimYaw(double look) {
        double off = ((look - NORTH) % 360 + 540) % 360 - 180;
        return NORTH + Math.clamp(off, -SIDE, SIDE);
    }

    static double aimElevation(double lookPitch) {
        return Math.clamp(REST + (-lookPitch - 20) * .6, LOW, HIGH);
    }

    /** The meter while the player holds on: empty, full, empty in 1.8 seconds. */
    static double charge(double held) {
        return held <= 0 ? 0 : (1 - Math.cos(2 * Math.PI * held / 1.8)) / 2;
    }

    private void fly() {
        Point was = at(0);
        for (double t = STEP; t < LONGEST; t += STEP) {
            Point p = at(t);
            for (int i = 0; i < hoops.length; i++) {
                Point h = field.hoops.get(i);
                if (was.z > h.z && p.z <= h.z) {
                    double k = (was.z - h.z) / (was.z - p.z);
                    if (Math.hypot(was.x + (p.x - was.x) * k - h.x, was.y + (p.y - was.y) * k - h.y) <= HOOP) hoops[i] = t;
                }
            }
            double net = field.target.y;
            if (was.y > net && p.y <= net && Math.abs(p.x - field.target.x) <= NET_HALF && Math.abs(p.z - field.target.z) <= NET_HALF) {
                finish(t, new Point(p.x, net, p.z), End.NET);
                return;
            }
            if (p.y <= field.deck + BODY) {
                finish(t, new Point(p.x, field.deck + BODY, p.z), End.DECK);
                return;
            }
            Point speed = speed(t);
            if (p.y > field.ceiling(p.x, p.z) && (bumps.isEmpty() || t - bumps.getLast() > .3)) bump(t, p, new Point(0, -1, speed.z * .35));
            // The round wall, a step before the canvas and the bunting.
            else if (Math.hypot(p.x - field.mast.x, p.z - field.mast.z) > 17.6 && p.z < field.target.z && speed.z < 0)
                bump(t, p, new Point(0, Math.min(speed.y, 0), 0));
            was = p;
        }
        finish(LONGEST, was, End.DECK);
    }

    private void finish(double t, Point at, End end) {
        this.seconds = t;
        this.landing = at;
        this.end = end;
    }

    private void bump(double t, Point at, Point speed) {
        legs.add(new Leg(t, at, speed));
        bumps.add(t);
    }

    private Leg leg(double t) {
        Leg now = legs.getFirst();
        for (Leg l : legs) if (l.start <= t) now = l;
        return now;
    }

    private Point speed(double t) {
        Leg l = leg(t);
        return new Point(l.speed.x, l.speed.y - gravity * (t - l.start), l.speed.z);
    }

    /** The middle of the rider {@code t} seconds after the shot. Ropes keep the lane clear of the mast and the audience. */
    Point at(double t) {
        if (landing != null && t >= seconds) return landing;
        Leg l = leg(t);
        double s = Math.max(0, t - l.start);
        return new Point(Math.clamp(l.from.x + l.speed.x * s, field.west, field.east),
                l.from.y + l.speed.y * s - gravity * s * s / 2, l.from.z + l.speed.z * s);
    }

    double seconds() {
        return seconds;
    }

    Point landing() {
        return landing;
    }

    End end() {
        return end;
    }

    List<Double> bumps() {
        return bumps;
    }

    /** Seconds at which hoop {@code i} (0..2) was passed, -1 for a miss. */
    double hoop(int i) {
        return hoops[i];
    }

    /** 1, 2 and 3 points for the hoops. */
    int hoopPoints() {
        int sum = 0;
        for (int i = 0; i < hoops.length; i++) if (hoops[i] >= 0) sum += i + 1;
        return sum;
    }

    /** Gold 3, pink 2, cyan 1, next to it nothing. */
    int landingPoints() {
        if (end != End.NET) return 0;
        double off = Math.hypot(landing.x - field.target.x, landing.z - field.target.z);
        return off <= 1 ? 3 : off <= 2 ? 2 : off <= 3 ? 1 : 0;
    }

    int total() {
        return hoopPoints() + landingPoints();
    }
}
