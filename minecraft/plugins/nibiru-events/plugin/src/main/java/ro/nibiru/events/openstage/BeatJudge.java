package ro.nibiru.events.openstage;

/**
 * Decides whether a click was on the beat. Only the first click around each beat counts, so hammering the button lands
 * early every time and earns nothing.
 */
final class BeatJudge {

    enum Hit {
        PERFECT, GOOD, MISS, IGNORED
    }

    private static final double PERFECT_MS = 90;
    private static final double GOOD_MS = 170;

    private final double beatMillis;
    private long lastBeat = -1;

    /** @param beatMillis length of a beat; from 135 BPM up every second one counts, as people nod */
    BeatJudge(double beatMillis) {
        this.beatMillis = beatMillis < 60_000 / 135.0 ? beatMillis * 2 : beatMillis;
    }

    double beatMillis() {
        return beatMillis;
    }

    /** @param millis into the song, as the player heard it */
    Hit judge(double millis) {
        long beat = Math.round(millis / beatMillis);
        if (beat <= lastBeat) return Hit.IGNORED;
        lastBeat = beat;
        double off = Math.abs(millis - beat * beatMillis);
        return off <= Math.min(PERFECT_MS, beatMillis * 0.16) ? Hit.PERFECT : off <= Math.min(GOOD_MS, beatMillis * 0.3) ? Hit.GOOD : Hit.MISS;
    }

    /** The same question for an effect, which may share a beat with a note. */
    boolean onBeat(double millis) {
        return Math.abs(millis - Math.round(millis / beatMillis) * beatMillis) <= Math.min(GOOD_MS, beatMillis * 0.3);
    }
}
