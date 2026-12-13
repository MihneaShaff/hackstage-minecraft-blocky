package ro.nibiru.events.rides;

/**
 * Roller rink laps. Fed with the skater's position relative to the rink centre and the clock time; a lap is a
 * full turn (either direction) around the centre while staying on the track band. Cutting through the infield,
 * leaving the track or a jump of more than a radian between two samples (a teleport) restarts the lap.
 */
final class LapCounter {
    enum Result { NONE, STARTED, LAP, CUT }

    private final double inner, outer;
    private final long minimumMs;
    private boolean running;
    private double angle, swept;
    private long start;
    private long last, best;
    private int laps;

    LapCounter(double inner, double outer, long minimumMs) {
        this.inner = inner;
        this.outer = outer;
        this.minimumMs = minimumMs;
    }

    boolean onTrack(double dx, double dz) {
        double d = Math.hypot(dx, dz);
        return d >= inner && d <= outer;
    }

    Result update(long now, double dx, double dz) {
        if (!onTrack(dx, dz)) {
            boolean was = running;
            running = false;
            return was && Math.hypot(dx, dz) < inner ? Result.CUT : Result.NONE;
        }
        double a = Math.atan2(dz, dx);
        if (!running) {
            running = true;
            angle = a;
            swept = 0;
            start = now;
            return Result.STARTED;
        }
        double delta = a - angle;
        if (delta > Math.PI) delta -= 2 * Math.PI;
        if (delta < -Math.PI) delta += 2 * Math.PI;
        angle = a;
        if (Math.abs(delta) > 1) {
            swept = 0;
            start = now;
            return Result.STARTED;
        }
        swept += delta;
        if (Math.abs(swept) < 2 * Math.PI) return Result.NONE;
        long time = now - start;
        swept -= Math.signum(swept) * 2 * Math.PI;
        start = now;
        if (time < minimumMs) return Result.NONE;
        last = time;
        laps++;
        if (best == 0 || time < best) best = time;
        return Result.LAP;
    }

    /** Milliseconds of the lap in progress (0 when not on the track). */
    long current(long now) {
        return running ? now - start : 0;
    }

    long last() {
        return last;
    }

    long best() {
        return best;
    }

    int laps() {
        return laps;
    }

    /** Lap time as seconds with one decimal ("14.2s"). */
    static String format(long ms) {
        return ms / 1000 + "." + (ms % 1000) / 100 + "s";
    }
}
