package ro.nibiru.events.rides;

/** The rules of "Busculada" without any Minecraft in them: what a hit is worth, the combo, the boost. docs/BUMPER-GAME.md. */
final class Smash {
    /** Slower than this is a nudge and scores nothing (blocks per second towards the other). */
    static final double NUDGE = 2;

    private Smash() {}

    /**
     * Points for ramming a car at {@code speed} blocks per second. {@code angle} lies between the way the hitter moves and
     * the way the other car looks: 0 from behind, 90 into the side, 180 head-on. The side is worth half as much again.
     */
    static int car(double speed, double angle) {
        if (speed < NUDGE) return 0;
        return (int) Math.round((4 + speed * 1.2) * (1 + .5 * Math.abs(Math.sin(Math.toRadians(angle)))));
    }

    /** In a head-on crash both may score; a car that was just hit gets nothing for being in the way. */
    static boolean rammed(double own, double other) {
        return own >= NUDGE && own >= .6 * other;
    }

    static int tourist(double speed, boolean golden) {
        if (speed < NUDGE) return 0;
        int points = (int) Math.round(10 + speed);
        return golden ? 3 * points : points;
    }

    /** Points for the bank: the score in small change, a bonus for the podium, never more than {@code max} a round. */
    static int bank(int score, int place, int scorePerPoint, int max) {
        if (score <= 0) return 0;
        int bonus = place == 1 ? 5 : place == 2 ? 3 : place == 3 ? 2 : 0;
        return Math.min(max, score / Math.max(1, scorePerPoint) + bonus);
    }

    /** Hits that follow each other quickly multiply, up to five times. */
    static final class Combo {
        static final double WINDOW = 3;
        static final int MOST = 5;
        private double last = Double.NEGATIVE_INFINITY;
        private int count;

        /** A hit at {@code now} seconds. Returns its multiplier. */
        int hit(double now) {
            count = now - last <= WINDOW ? Math.min(MOST, count + 1) : 1;
            last = now;
            return count;
        }

        /** The multiplier that is still alive, 1 when there is none. */
        int alive(double now) {
            return now - last <= WINDOW ? count : 1;
        }

        void reset() {
            count = 0;
            last = Double.NEGATIVE_INFINITY;
        }
    }

    /** A short push that needs a full charge, and charges again by itself. */
    static final class Boost {
        static final double LASTS = 1.1, CHARGE = 4, POWER = 1.75;
        private double left, charge = 1;

        boolean press() {
            if (charge < 1) return false;
            charge = 0;
            left = LASTS;
            return true;
        }

        void step(double dt) {
            if (left > 0) {
                left = Math.max(0, left - dt);
                return;
            }
            charge = Math.min(1, charge + dt / CHARGE);
        }

        boolean on() {
            return left > 0;
        }

        double power() {
            return on() ? POWER : 1;
        }

        double charge() {
            return charge;
        }

        void reset() {
            left = 0;
            charge = 1;
        }
    }
}
