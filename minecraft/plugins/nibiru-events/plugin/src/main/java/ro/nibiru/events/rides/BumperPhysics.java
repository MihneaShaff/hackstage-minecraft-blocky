package ro.nibiru.events.rides;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Bumper car physics on the arena floor, in blocks relative to the anchor (x east, z south). Cars are circles; the
 * arena walls and solid cells (ey's parked block cars) bounce them back. A collision between two cars pushes both
 * apart with a knock that decays, and reports a bump for the sound. Steps use the clock's elapsed seconds.
 */
final class BumperPhysics {
    static final double RADIUS = .72;
    static final double ACCEL = 7, TURN = 120;

    final double minX, minZ, maxX, maxZ;
    final Set<Long> blocked;
    final double maxSpeed;

    static final class Car {
        double x, z, yaw, speed, knockX, knockZ;
        /** Arena extras, neutral by default: top speed and pull, how hard it shoves others, how fast it turns. */
        double power = 1, push = 1, agility = 1;
        /** Seconds left of spinning on an oil slick: the wheel does nothing meanwhile. */
        double slip;
        final boolean npc;

        Car(double x, double z, double yaw, boolean npc) {
            this.x = x;
            this.z = z;
            this.yaw = yaw;
            this.npc = npc;
        }

        double vx() {
            return -Math.sin(Math.toRadians(yaw)) * speed + knockX;
        }

        double vz() {
            return Math.cos(Math.toRadians(yaw)) * speed + knockZ;
        }
    }

    /**
     * Two cars met. {@code strength} is the closing speed, {@code byA} and {@code byB} what each of them brought to it,
     * (nx, nz) the direction from a to b.
     */
    record Bump(Car a, Car b, double x, double z, double strength, double byA, double byB, double nx, double nz) {}

    BumperPhysics(double minX, double minZ, double maxX, double maxZ, Set<Long> blocked, double maxSpeed) {
        this.minX = minX;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxZ = maxZ;
        this.blocked = blocked;
        this.maxSpeed = maxSpeed;
    }

    static long cell(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /** Throttle -1/0/1 (back/coast/forward), steer -1 to 1 (left to right). */
    void drive(Car car, int throttle, double steer, double dt) {
        if (car.slip > 0) {
            car.slip = Math.max(0, car.slip - dt);
            car.speed *= Math.exp(-.8 * dt);
            car.yaw = wrap(car.yaw + 560 * dt);
            return;
        }
        double top = maxSpeed * car.power;
        // After a boost the car rolls back to its normal top speed instead of braking on the spot.
        if (throttle > 0) car.speed = car.speed > top ? Math.max(top, car.speed - ACCEL * dt)
                : Math.min(top, car.speed + ACCEL * car.power * car.power * dt);
        else if (throttle < 0) car.speed = Math.max(-maxSpeed / 2, car.speed - ACCEL * 1.4 * dt);
        else car.speed *= Math.exp(-1.6 * dt);
        double grip = Math.min(1, Math.abs(car.speed) / 2 + .35);
        car.yaw = wrap(car.yaw + steer * TURN * car.agility * dt * grip * (car.speed < -.05 ? -1 : 1));
    }

    static double wrap(double yaw) {
        return ((yaw + 180) % 360 + 360) % 360 - 180;
    }

    /** Moves every car by dt seconds, resolves walls, blocks and car-car hits. Returns the bumps. */
    List<Bump> step(List<Car> cars, double dt) {
        List<Bump> bumps = new ArrayList<>();
        for (Car c : cars) {
            c.x += c.vx() * dt;
            c.z += c.vz() * dt;
            double decay = Math.exp(-3.5 * dt);
            c.knockX *= decay;
            c.knockZ *= decay;
            walls(c);
            cells(c);
        }
        for (int i = 0; i < cars.size(); i++) {
            for (int j = i + 1; j < cars.size(); j++) {
                Car a = cars.get(i), b = cars.get(j);
                double dx = b.x - a.x, dz = b.z - a.z, d = Math.hypot(dx, dz);
                if (d >= 2 * RADIUS) continue;
                double nx = d < 1e-6 ? 1 : dx / d, nz = d < 1e-6 ? 0 : dz / d;
                double overlap = 2 * RADIUS - d;
                a.x -= nx * overlap / 2;
                a.z -= nz * overlap / 2;
                b.x += nx * overlap / 2;
                b.z += nz * overlap / 2;
                // Closing speed along the line between the two cars.
                double byA = a.vx() * nx + a.vz() * nz, byB = -(b.vx() * nx + b.vz() * nz), closing = byA + byB;
                if (closing <= 0) continue;
                double knock = 1.8 + closing * .9;
                a.knockX -= nx * knock * b.push;
                a.knockZ -= nz * knock * b.push;
                b.knockX += nx * knock * a.push;
                b.knockZ += nz * knock * a.push;
                a.speed *= .35;
                b.speed *= .35;
                walls(a);
                walls(b);
                bumps.add(new Bump(a, b, (a.x + b.x) / 2, (a.z + b.z) / 2, closing, byA, byB, nx, nz));
            }
        }
        return bumps;
    }

    private void walls(Car c) {
        if (c.x < minX + RADIUS) { c.x = minX + RADIUS; bounceX(c, 1); }
        if (c.x > maxX - RADIUS) { c.x = maxX - RADIUS; bounceX(c, -1); }
        if (c.z < minZ + RADIUS) { c.z = minZ + RADIUS; bounceZ(c, 1); }
        if (c.z > maxZ - RADIUS) { c.z = maxZ - RADIUS; bounceZ(c, -1); }
    }

    private static void bounceX(Car c, int away) {
        double vx = c.vx();
        if (vx * away < 0) c.knockX += -vx * 1.5 * 1 + away * .4;
        c.speed *= .5;
    }

    private static void bounceZ(Car c, int away) {
        double vz = c.vz();
        if (vz * away < 0) c.knockZ += -vz * 1.5 + away * .4;
        c.speed *= .5;
    }

    /** Push a car out of solid cells (unit squares centred on whole coordinates). */
    private void cells(Car c) {
        int x0 = (int) Math.floor(c.x - RADIUS + .5), x1 = (int) Math.floor(c.x + RADIUS + .5);
        int z0 = (int) Math.floor(c.z - RADIUS + .5), z1 = (int) Math.floor(c.z + RADIUS + .5);
        for (int bx = x0; bx <= x1; bx++) {
            for (int bz = z0; bz <= z1; bz++) {
                if (!blocked.contains(cell(bx, bz))) continue;
                double px = Math.clamp(c.x, bx - .5, bx + .5), pz = Math.clamp(c.z, bz - .5, bz + .5);
                double dx = c.x - px, dz = c.z - pz, d = Math.hypot(dx, dz);
                if (d >= RADIUS) continue;
                double nx, nz;
                if (d < 1e-6) {
                    // Centre inside the cell: leave by the nearest face.
                    double ox = c.x - bx, oz = c.z - bz;
                    if (Math.abs(ox) > Math.abs(oz)) { nx = Math.signum(ox); nz = 0; }
                    else { nx = 0; nz = oz == 0 ? 1 : Math.signum(oz); }
                    d = 0;
                } else {
                    nx = dx / d;
                    nz = dz / d;
                }
                c.x += nx * (RADIUS - d);
                c.z += nz * (RADIUS - d);
                double into = c.vx() * nx + c.vz() * nz;
                if (into < 0) {
                    c.knockX -= nx * into * 1.5;
                    c.knockZ -= nz * into * 1.5;
                    c.speed *= .5;
                }
            }
        }
    }

    /** Steering toward a point for an NPC car: -1, 0 or 1. */
    static int steerToward(Car car, double tx, double tz) {
        double want = RideMath.yaw(tx - car.x, tz - car.z);
        double diff = ((want - car.yaw) % 360 + 540) % 360 - 180;
        return Math.abs(diff) < 8 ? 0 : diff > 0 ? 1 : -1;
    }
}
