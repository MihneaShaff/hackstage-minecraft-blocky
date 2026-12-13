package ro.nibiru.events.rides;

/**
 * Pure motion math for the Lunapark rides: every position is a function of the seconds since the ride started
 * (read from the clock), never of a tick count. Unit tests: RideMathTest. Docs: docs/RIDES.md.
 */
final class RideMath {
    static final double G = 9.81;

    private RideMath() {
    }

    /** 0..1 with zero slope at both ends. */
    static double smooth(double x) {
        double t = Math.clamp(x, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Integral of {@link #smooth} from 0 to x (x clamped to 0..1). */
    static double smoothArea(double x) {
        double t = Math.clamp(x, 0, 1);
        return t * t * t - t * t * t * t / 2;
    }

    /** Minecraft yaw (degrees) of a horizontal direction: yaw 0 faces +Z, yaw -90 faces +X. */
    static double yaw(double dx, double dz) {
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    // ------------------------------------------------------------------ spinning rides (carousel, swing ride)

    /**
     * Angular speed (rad/s) of a ride that spins up over {@code ramp} seconds, holds {@code omega} and spins down
     * over the last {@code ramp} seconds of {@code run}.
     */
    static double spinSpeed(double t, double run, double ramp, double omega) {
        if (t <= 0 || t >= run) return 0;
        double r = Math.min(ramp, run / 2);
        if (t < r) return omega * smooth(t / r);
        if (t > run - r) return omega * smooth((run - t) / r);
        return omega;
    }

    /** Angle (rad) turned after {@code t} seconds: the exact integral of {@link #spinSpeed}. */
    static double spinAngle(double t, double run, double ramp, double omega) {
        double r = Math.min(ramp, run / 2);
        if (t <= 0) return 0;
        double up = omega * r * smoothArea(t / r);
        if (t <= r) return up;
        double full = omega * r / 2;
        if (t <= run - r) return full + omega * (t - r);
        double before = full + omega * (run - 2 * r);
        if (t >= run) return before + full;
        // Spin-down mirrors the spin-up: area left = area of the up-ramp over the remaining time.
        return before + full - omega * r * smoothArea((run - t) / r);
    }

    /** The moment of a spinning run that slows down from the speed it has at {@code t} (t itself once slowing). */
    static double spinDownFrom(double t, double run, double ramp) {
        double r = Math.min(ramp, run / 2);
        return Math.max(t, run - Math.min(Math.max(t, 0), r));
    }

    /** Carousel horse height offset: 0..amplitude, each horse a quarter period after the previous. */
    static double bob(double t, int horse, double amplitude, double period) {
        return amplitude * (.5 + .5 * Math.sin(2 * Math.PI * t / period + horse * Math.PI / 2));
    }

    /**
     * Chair swing tilt from vertical (rad) at angular speed omega: tan(phi) = omega^2 R / g, where the radius
     * R = pivot + chain sin(phi) itself grows with the tilt (solved by iteration). Never less than {@code rest}.
     */
    static double swingTilt(double omega, double pivot, double chain, double rest) {
        double phi = rest;
        for (int i = 0; i < 30; i++) {
            double next = Math.atan(omega * omega * (pivot + chain * Math.sin(phi)) / G);
            phi = Math.max(rest, next);
        }
        return phi;
    }

    // ------------------------------------------------------------------ Ferris wheel

    /** The Ferris wheel advances one gondola per step: it dwells (boarding) and then moves. */
    record Wheel(int gondolas, double dwell, double move) {
        double period() {
            return dwell + move;
        }

        /** Seconds for a full turn. */
        double turn() {
            return gondolas * period();
        }

        /** Steps done {@code t} seconds after it started (fractional while moving). */
        double steps(double t) {
            if (t <= 0) return 0;
            long step = (long) Math.floor(t / period());
            double phase = t - step * period();
            return step + (phase < dwell ? 0 : smooth((phase - dwell) / move));
        }

        boolean dwelling(double t) {
            double phase = Math.max(0, t) % period();
            return phase < dwell;
        }

        /** Seconds until the next dwell starts (0 while dwelling). */
        double untilDwell(double t) {
            return dwelling(t) ? 0 : period() - Math.max(0, t) % period();
        }

        /** Angle (rad) of a gondola after {@code steps}: gondola {@code steps mod n} is at the bottom (3pi/2). */
        double angle(int gondola, double steps) {
            return 1.5 * Math.PI + 2 * Math.PI * (gondola - steps) / gondolas;
        }

        /** The gondola at the bottom after a whole number of steps. */
        int bottom(long steps) {
            return (int) Math.floorMod(steps, (long) gondolas);
        }
    }

    // ------------------------------------------------------------------ drop tower

    /**
     * Drop tower: lifted to {@code height} with an eased climb over {@code lift} seconds, holds for {@code pause},
     * falls freely to {@code brake} blocks above the base, then a magnetic brake stops it exactly at the base.
     */
    record Drop(double height, double lift, double pause, double brake) {
        double fallTime() {
            return Math.sqrt(2 * (height - brake) / G);
        }

        /** Speed (blocks/s) when the brake engages. */
        double brakeSpeed() {
            return G * fallTime();
        }

        double brakeTime() {
            // Uniform deceleration v^2 / (2 * brake) from brakeSpeed to 0 over brake blocks.
            return brake <= 0 ? 0 : 2 * brake / brakeSpeed();
        }

        double dropAt() {
            return lift + pause;
        }

        double duration() {
            return dropAt() + fallTime() + brakeTime();
        }

        /** Height above the base after {@code t} seconds of the run. */
        double at(double t) {
            if (t <= 0) return 0;
            if (t < lift) return height * smooth(t / lift);
            if (t < dropAt()) return height;
            double f = t - dropAt();
            if (f < fallTime()) return height - G * f * f / 2;
            double b = f - fallTime();
            if (b >= brakeTime()) return 0;
            double v = brakeSpeed(), a = v / brakeTime();
            return brake - (v * b - a * b * b / 2);
        }

        /** Whole seconds left before the drop while holding at the top (0 otherwise). */
        int countdown(double t) {
            return t >= lift && t < dropAt() ? (int) Math.ceil(dropAt() - t) : 0;
        }
    }
}
