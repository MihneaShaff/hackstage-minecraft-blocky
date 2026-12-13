package ro.nibiru.events.openstage;

import java.util.HashSet;
import java.util.Set;
import ro.nibiru.events.openstage.BeatJudge.Hit;

/** The crowd meter of one show and what comes out of it at the end. */
final class ShowScore {

    /** @param score 0..100 @param stars 1..5 */
    record Result(int score, int stars, int hits, int bestStreak) {
        int tip(int most) {
            return (int) Math.round(most * score / 100.0);
        }
    }

    private double meter = 25;
    private double meterSum;
    private int seconds;
    private int perfect;
    private int good;
    private int miss;
    private int streak;
    private int bestStreak;
    private int cheers;
    private final Set<String> kinds = new HashSet<>();

    void note(Hit hit) {
        switch (hit) {
            case PERFECT -> {
                perfect++;
                add(3.5);
                streak++;
            }
            case GOOD -> {
                good++;
                add(2);
                streak++;
            }
            case MISS -> {
                miss++;
                add(-2.5);
                streak = 0;
            }
            case IGNORED -> {
            }
        }
        bestStreak = Math.max(bestStreak, streak);
    }

    /** A flame, a pose...: more fun on the beat, and more when it is the first of its kind. */
    void effect(String kind, boolean onBeat) {
        add((onBeat ? 5 : 1.5) + (kinds.add(kind) ? 3 : 0));
    }

    /** A real viewer shouts. */
    void cheer() {
        cheers++;
        add(1);
    }

    /** Once a second: a crowd left alone calms down, a wild one faster. */
    void second() {
        add(-1.5 - meter * 0.02);
        meterSum += meter;
        seconds++;
    }

    private void add(double change) {
        meter = Math.clamp(meter + change, 0, 100);
    }

    double meter() {
        return meter;
    }

    int streak() {
        return streak;
    }

    /** @param beats in the song @param allKinds how many different effects there are */
    Result result(int beats, int allKinds) {
        int judged = perfect + good + miss;
        double crowd = seconds == 0 ? 0 : Math.min(1, meterSum / seconds / 80);
        double accuracy = judged == 0 ? 0 : (perfect + 0.75 * good) / judged * Math.min(1, judged / Math.max(1, beats * 0.4));
        double variety = allKinds == 0 ? 1 : Math.min(1, kinds.size() / (double) allKinds);
        int score = (int) Math.round(Math.min(100, 55 * crowd + 25 * accuracy + 20 * variety + Math.min(10, cheers * 0.5)));
        return new Result(score, score >= 85 ? 5 : score >= 70 ? 4 : score >= 50 ? 3 : score >= 25 ? 2 : 1, perfect + good, bestStreak);
    }
}
