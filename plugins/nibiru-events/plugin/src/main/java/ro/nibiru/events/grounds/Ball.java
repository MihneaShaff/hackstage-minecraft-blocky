package ro.nibiru.events.grounds;

/**
 * Football physics on the pitch, relative to its centre: block units, seconds. Goal lines at x = +-12, side boards at
 * z = +-7. Gravity, a bounce that loses energy, rolling friction on the ground and light drag in the air.
 * A swept crossing test stops a fast chip scoring through the crossbar. The basketball matches use the static helpers.
 */
final class Ball {
    static final double LINE = 12, SIDE = 7, RADIUS = .25;
    double x, y = RADIUS, z, vx, vy, vz;

    static int missingSide(boolean west, boolean east) {
        if (west == east) return 0;
        return west ? 1 : -1;
    }

    void kick(double yawDegrees, boolean chip, boolean tap) {
        double yaw = Math.toRadians(yawDegrees);
        double speed = tap ? 7 : chip ? 13 : 17;
        vx = -Math.sin(yaw) * speed;
        vz = Math.cos(yaw) * speed;
        vy = chip ? 7 : tap ? 1 : 2;
    }

    int step(double dt) {
        double next = x + vx*dt;
        if (Math.abs(next) >= LINE && vx != 0) {
            double t = (Math.copySign(LINE, next) - x) / vx;
            if (Math.abs(z + vz*t) <= 2.5 - RADIUS && y + vy*t - 10*t*t <= 2.75 - RADIUS)
                return next > 0 ? 1 : -1;
            next = Math.copySign(2*LINE - Math.abs(next), next);
            vx *= -.72;
        }
        x = next;
        z += vz*dt;
        if (Math.abs(z) > SIDE) {
            z = Math.copySign(2*SIDE - Math.abs(z), z);
            vz *= -.72;
        }
        y += vy*dt - 10*dt*dt;
        vy -= 20*dt;
        if (y <= RADIUS) {
            y = RADIUS;
            vy = vy < -2 ? -.43*vy : 0;
        }
        double drag = Math.exp(-(y == RADIUS ? 1.12 : .15)*dt);
        vx *= drag;
        vz *= drag;
        if (Math.hypot(vx,vz) < .06) vx = vz = 0;
        return 0;
    }

    /** Minecraft yaw (degrees) of a movement on the ground, for a ball pushed by walking into it. */
    static double yaw(double dx, double dz) {
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    static boolean walkingInto(double dx, double dz, double toBallX, double toBallZ) {
        return dx*dx + dz*dz > .0004 && dx*toBallX + dz*toBallZ > 0;
    }

    boolean resting() {
        return vx == 0 && vz == 0 && vy == 0 && y == RADIUS;
    }

    static double power(long ms) {
        return 1 - Math.abs((ms % 2000) / 1000.0 - 1);
    }

    static int basket(double aim, double power, double distance) {
        double error = Math.abs(power - Math.min(.95, distance / 16));
        return aim >= .985 && error <= .12 ? distance >= 7 ? 3 : 2 : 0;
    }

}
