package ro.nibiru.events.fair;

/** The high striker: a power meter that swings, and a puck thrown up the scale. Seconds in, 0..1 out. */
final class Strike {
    /** From here on the puck reaches the bell. */
    static final double BELL = .93;
    /** Seconds of one swing of the meter (empty, full, empty) for the three blows of a round: each is harder. */
    static final double[] SWING = {2.0, 1.6, 1.3};

    private Strike() {}

    static double power(int blow, double t) {
        return t <= 0 ? 0 : (1-Math.cos(2*Math.PI*t/SWING[blow]))/2;
    }

    /** How much longer the puck takes on a taller tower than on the one at the zipline (13.4 blocks), as under the same gravity. */
    static double slow(double height) {
        return Math.max(1,Math.sqrt(height/13.4));
    }

    static double rise(double power) {
        return .35 + .45*Math.min(power,BELL);
    }

    /** Height of the puck {@code t} seconds after the blow: thrown up, then it falls back. 1 is the bell. */
    static double height(double power, double t) {
        double top = power >= BELL ? 1 : power/BELL*.97, up = rise(power);
        if (t <= 0 || t >= 2*up) return 0;
        double s = (t-up)/up;
        return top*(1-s*s);
    }

    static int points(double power) {
        return power >= BELL ? 5 : power >= .75 ? 3 : power >= .5 ? 2 : 1;
    }
}
