package ro.nibiru.skate;

import java.util.random.RandomGenerator;

/**
 * An NPC's lap: a smooth closed curve through the control points of {@code skate.json}, ridden with the same gravity as
 * a player. It follows the surface, flies off edges, hops onto steps and now and then does a trick.
 */
final class Line {

    private static final double STEP = 1 / 60.0, SAMPLE = .05;

    private final Park park;
    private final RandomGenerator random;
    private final double[] xs, zs;
    final double cruise;
    final Stance stance = new Stance();
    double x, y, z, speed = 3;
    boolean air;
    /** Set for one call of {@link #advance} when wheels leave or touch the ground. */
    boolean popped, landed;
    private double at, vy, airTime, spin, spun, leftOver, nextTrick = 2, flipTime;
    private Trick planned;

    Line(Park park, double[][] control, double cruise, RandomGenerator random) {
        this.park = park;
        this.random = random;
        this.cruise = cruise;
        var px = new java.util.ArrayList<double[]>();
        int n = control.length;
        for (int i = 0; i < n; i++) {
            double[] a = control[(i + n - 1) % n], b = control[i], c = control[(i + 1) % n], d = control[(i + 2) % n];
            int steps = 60;
            for (int k = 0; k < steps; k++) {
                double t = k / (double) steps;
                px.add(new double[]{spline(a[0], b[0], c[0], d[0], t), spline(a[2], b[2], c[2], d[2], t)});
            }
        }
        // Same distance between all samples, so the position is just speed times time.
        var even = new java.util.ArrayList<double[]>();
        double carry = 0;
        for (int i = 0; i < px.size(); i++) {
            double[] a = px.get(i), b = px.get((i + 1) % px.size());
            double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
            while (carry < len) {
                even.add(new double[]{a[0] + (b[0] - a[0]) * carry / len, a[1] + (b[1] - a[1]) * carry / len});
                carry += SAMPLE;
            }
            carry -= len;
        }
        xs = even.stream().mapToDouble(p -> p[0]).toArray();
        zs = even.stream().mapToDouble(p -> p[1]).toArray();
        x = xs[0];
        z = zs[0];
        y = park.height(x, z);
        stance.heading = heading(0);
    }

    private static double spline(double a, double b, double c, double d, double t) {
        return b + .5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
    }

    double length() {
        return xs.length * SAMPLE;
    }

    private double heading(double at) {
        int i = index(at - .2), j = index(at + .2);
        return Math.atan2(-(xs[j] - xs[i]), zs[j] - zs[i]);
    }

    private int index(double at) {
        return Math.floorMod((int) Math.floor(at / SAMPLE), xs.length);
    }

    private double ground(double at) {
        int i = index(at);
        return park.height(xs[i], zs[i]);
    }

    void advance(double seconds) {
        popped = landed = false;
        leftOver += Math.min(seconds, .5);
        while (leftOver >= STEP) {
            leftOver -= STEP;
            step();
        }
    }

    private void step() {
        double h = ground(at), ahead = ground(at + .25), slope = Math.abs(ahead - h) < .7 ? (ahead - h) / .25 : 0;
        double cos = 1 / Math.sqrt(1 + slope * slope);
        nextTrick -= STEP;
        if (!air) {
            speed += (-Board.GRAVITY * slope * cos + (cruise - speed) * .7) * STEP;
            speed = Math.clamp(speed, 1.3, cruise * 1.6);
        }
        at += speed * cos * STEP;
        if (at >= length()) at -= length();
        double next = ground(at);
        if (!air) {
            double up = speed * cos * slope, rise = step(speed * cos * .45);
            boolean flat = Math.abs(slope) < .1 && speed > 3;
            if (next - y > .34) { // a step nobody saw coming: never ride through it
                y = next;
            } else if (rise > .34) {
                pop(Math.sqrt(2 * Board.GRAVITY * (rise + .35)));
            } else if (y - next > .3) {
                pop(Math.max(up, 3.6)); // an ollie down the steps
            } else if (flat && nextTrick < 0 && room(.95)) {
                planned = switch (random.nextInt(6)) {
                    case 0 -> Trick.HEELFLIP;
                    case 1 -> Trick.SHOVE_IT;
                    case 2 -> null;
                    case 3 -> Trick.TRE_FLIP;
                    default -> Trick.KICKFLIP;
                };
                pop(5.6);
                nextTrick = 3 + random.nextDouble() * 4;
            } else if (up > 2 && y + up * .12 - .09 - ground(at + speed * cos * .12) > .13) {
                fly(up);
            } else {
                y = next;
            }
        }
        double nose = stance.heading, want = heading(at);
        if (air) {
            airTime += STEP;
            vy -= Board.GRAVITY * STEP;
            y += vy * STEP;
            if (planned != null && stance.flip == null && stance.grab == null && airTime > .1) {
                if (planned.grab()) stance.grab = planned;
                else {
                    stance.flip = planned;
                    flipTime = 0;
                }
                planned = null;
            }
            if (stance.grab != null && vy < -1.5) stance.grab = null;
            if (y <= next) {
                y = next;
                air = false;
                landed = true;
                stance.flip = stance.grab = null;
            }
        }
        if (stance.flip != null && (flipTime += STEP / Trick.FLIP_TIME) >= 1) stance.flip = null;
        stance.flipAt = flipTime;
        int i = index(at);
        double f = at / SAMPLE - Math.floor(at / SAMPLE);
        x = xs[i] + (xs[(i + 1) % xs.length] - xs[i]) * f;
        z = zs[i] + (zs[(i + 1) % zs.length] - zs[i]) * f;

        double turn = Board.wrap(want - nose);
        stance.heading = Board.wrap(nose + turn * Math.min(1, STEP * 14));
        stance.carve += (Math.clamp(turn * 6, -1, 1) - stance.carve) * STEP * 6;
        double dx = -Math.sin(stance.heading), dz = Math.cos(stance.heading), k = STEP * (air ? 4 : 14);
        stance.pitch += (Math.atan(park.slope(x, z, dx, dz)) - stance.pitch) * k;
        stance.roll += (Math.atan(park.slope(x, z, dz, -dx)) - stance.roll) * k;
        boolean pushing = !air && Math.abs(slope) < .1 && speed < cruise * .9;
        stance.push = pushing ? (stance.push < 0 ? 0 : (stance.push + STEP / .8) % 1) : -1;
        stance.ease(stance.grab != null ? 1 : air ? .55 : pushing ? .1 : .3 + Math.min(.35, Math.abs(stance.pitch) * .5),
                air ? 1 : .3 + .4 * Math.abs(stance.carve), STEP);
    }

    /** The highest step up within the next {@code reach} metres. */
    private double step(double reach) {
        double last = ground(at), most = 0;
        for (double d = SAMPLE; d < Math.max(.5, reach); d += SAMPLE) {
            double h = ground(at + d);
            most = Math.max(most, h - last);
            last = h;
        }
        return most;
    }

    /** Flat ground for a whole ollie. */
    private boolean room(double seconds) {
        for (double d = 0; d < speed * seconds; d += .25) if (Math.abs(ground(at + d) - y) > .05) return false;
        return true;
    }

    private void pop(double up) {
        fly(up);
        popped = true;
    }

    private void fly(double up) {
        air = true;
        airTime = 0;
        vy = up;
        if (planned == null && up > 3.2 && nextTrick < 2) {
            planned = random.nextBoolean() ? Trick.INDY : Trick.MELON;
            nextTrick = 3;
        }
    }
}
