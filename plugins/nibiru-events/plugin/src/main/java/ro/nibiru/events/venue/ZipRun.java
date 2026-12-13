package ro.nibiru.events.venue;

/** The timetable of one line: distance along the cable for every moment since boarding. Immutable, worked out once. */
final class ZipRun {
    /** The rider hangs still for a moment, then the push-off speed builds up over EASE seconds. */
    static final double HOLD = .6, EASE = .9;
    private static final double STEP = .01;
    private final double[] travelled;

    ZipRun(Cable line) {
        var table = new double[20*60*5];
        double d = line.board(), end = line.arrive();
        int n = 0;
        while (n < table.length-1) {
            table[n++] = d;
            if (d >= end) break;
            double t = n*STEP-HOLD;
            d = Math.min(end, d + line.speed(d)*Math.clamp(t/EASE, 0, 1)*STEP);
        }
        travelled = java.util.Arrays.copyOf(table, n);
    }

    double seconds() {
        return (travelled.length-1)*STEP;
    }

    double distance(double seconds) {
        double i = Math.clamp(seconds/STEP, 0, travelled.length-1);
        int a = (int) i, b = Math.min(a+1, travelled.length-1);
        return travelled[a] + (travelled[b]-travelled[a])*(i-a);
    }

    /**
     * Ride time for this server tick. It follows the clock, but a late or early tick is made up over the next ones
     * (at most 20 ms each), so the harness never twitches.
     */
    static double follow(double last, double clock) {
        double next = last+.05;
        return next + Math.clamp((clock-next)*.2, -.02, .02);
    }
}
