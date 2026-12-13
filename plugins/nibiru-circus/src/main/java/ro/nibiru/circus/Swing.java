package ro.nibiru.circus;

/** The rules of the hammer and the trapeze: seconds in, numbers out. */
final class Swing {

    /** Half the width of the golden zone, and of the good zone around it. */
    static final double GOLD = .07, GOOD = .2;

    private Swing() {
    }

    /** The hammer's marker runs to the end of the bar and back (0..1); every bell in a row makes it faster. */
    static double marker(int streak, double t) {
        double turn = period(streak), x = (Math.max(0, t) % turn) / turn * 2;
        return x <= 1 ? x : 2 - x;
    }

    static double period(int streak) {
        return Math.max(.9, 1.9 - .2 * streak);
    }

    /** 3 rings the bell, 2 is a good blow, 1 a tickle: the animations hit_1 to hit_3 of the tower. */
    static int strength(double marker, double zone) {
        double off = Math.abs(marker - zone);
        return off <= GOLD ? 3 : off <= GOOD ? 2 : 1;
    }

    /** A bell pays 2, plus 1 for each bell in a row before it (up to 3 more). */
    static int hammerPoints(int strength, int streak) {
        return strength == 3 ? 2 + Math.min(3, streak) : strength == 2 ? 1 : 0;
    }

    // ---- trapeze ----

    static final double ROUND = 3.2, START = 16, TOP = 48;

    /** Degrees from hanging straight down. */
    static double angle(double height, double t) {
        return height * Math.sin(2 * Math.PI * t / ROUND);
    }

    /** True around the lowest point, when a push helps. */
    static boolean push(double t) {
        return Math.abs(Math.sin(2 * Math.PI * t / ROUND)) < .5;
    }

    /** The new height after a push: in the rhythm higher, out of it lower. */
    static double pushed(double height, double t) {
        return Math.clamp(height + (push(t) ? 6 : -4), START / 2, TOP);
    }

    static int trapezePoints(double best) {
        return best >= TOP - 4 ? 3 : best >= 30 ? 2 : 1;
    }
}
