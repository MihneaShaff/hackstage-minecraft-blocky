package ro.nibiru.events.rides;

import java.util.random.RandomGenerator;

/**
 * A tourist who wanders over the arena floor, in blocks relative to the anchor. A car sends them up in an arc: they bounce
 * once, lie there seeing stars, shake themselves and walk on. Nothing ever happens to them.
 */
final class Tourist {
    enum State { WALK, FLY, DOWN, SHAKE }

    static final double GRAVITY = 16, DOWN = 1.1, SHAKE = .9, RADIUS = .4;
    /** Highest the feet get: the grid with the sparks is 5 blocks up and a tourist lies flat up there. */
    static final double TOP = 3.2;

    final double minX, minZ, maxX, maxZ;
    double x, y, z, yaw;
    private double vx, vy, vz, tx, tz, time, rest;
    private boolean bounced;
    private State state = State.WALK;

    Tourist(double minX, double minZ, double maxX, double maxZ, double x, double z) {
        this.minX = minX + RADIUS;
        this.minZ = minZ + RADIUS;
        this.maxX = maxX - RADIUS;
        this.maxZ = maxZ - RADIUS;
        this.x = tx = x;
        this.z = tz = z;
    }

    State state() {
        return state;
    }

    /** Seconds in this state. */
    double time() {
        return time;
    }

    /** Standing around, looking at something. */
    boolean resting() {
        return state == State.WALK && rest > 0;
    }

    /** Hit by something that moves at (vx, vz). Only somebody on their feet can be hit. */
    boolean launch(double carX, double carZ, double spread) {
        if (state != State.WALK) return false;
        double speed = Math.hypot(carX, carZ), angle = Math.atan2(carZ, carX) + spread, out = Math.min(9, 3 + speed * .45);
        vx = Math.cos(angle) * out;
        vz = Math.sin(angle) * out;
        vy = Math.min(Math.sqrt(2 * GRAVITY * TOP), 6 + speed * .3);
        bounced = false;
        enter(State.FLY);
        return true;
    }

    private void enter(State next) {
        state = next;
        time = 0;
    }

    /** Moves on by dt seconds. Returns true in the step in which the tourist touches the floor. */
    boolean step(double dt, RandomGenerator random) {
        time += dt;
        switch (state) {
            case WALK -> walk(dt, random);
            case FLY -> {
                return fly(dt);
            }
            case DOWN -> {
                if (time >= DOWN) enter(State.SHAKE);
            }
            case SHAKE -> {
                if (time >= SHAKE) {
                    enter(State.WALK);
                    tx = x;
                    tz = z;
                    rest = 0;
                }
            }
        }
        return false;
    }

    private void walk(double dt, RandomGenerator random) {
        if (rest > 0) {
            rest -= dt;
            return;
        }
        double dx = tx - x, dz = tz - z, d = Math.hypot(dx, dz);
        if (d < .3) {
            tx = random.nextDouble(minX, maxX);
            tz = random.nextDouble(minZ, maxZ);
            if (random.nextDouble() < .4) rest = random.nextDouble(.8, 2.4);
            return;
        }
        double step = Math.min(d, 1.5 * dt);
        x += dx / d * step;
        z += dz / d * step;
        yaw = RideMath.yaw(dx, dz);
    }

    private boolean fly(double dt) {
        x += vx * dt;
        z += vz * dt;
        // The rail is padded too.
        if (x < minX || x > maxX) {
            vx = -vx * .7;
            x = Math.clamp(x, minX, maxX);
        }
        if (z < minZ || z > maxZ) {
            vz = -vz * .7;
            z = Math.clamp(z, minZ, maxZ);
        }
        y += vy * dt - GRAVITY * dt * dt / 2;
        vy -= GRAVITY * dt;
        yaw = BumperPhysics.wrap(yaw + 540 * dt);
        if (y > 0) return false;
        y = 0;
        if (bounced) {
            enter(State.DOWN);
            return true;
        }
        bounced = true;
        vy = Math.min(4, -vy * .45);
        vx *= .5;
        vz *= .5;
        return true;
    }
}
