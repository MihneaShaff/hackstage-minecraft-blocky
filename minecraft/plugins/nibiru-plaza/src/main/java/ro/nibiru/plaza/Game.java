package ro.nibiru.plaza;

import ro.nibiru.plaza.Court.Spark;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;

/**
 * The rules of one round. A new object for every round; {@link Round} calls it with the seconds since the round began,
 * taken from the clock, so a slow server never makes a round longer.
 */
public abstract class Game {

    protected Court court;
    /** Who plays right now. People who walk away disappear from it. */
    protected List<Runner> runners = List.of();
    protected Random random = new Random();
    protected double now;
    /** One mark per shot, turn, lace and so on, shown on the screen: true = it worked. */
    protected final List<Boolean> marks = new ArrayList<>();

    private BiConsumer<Runner, String> shout = (r, s) -> {
    };

    final void ready(Court court, List<Runner> runners, Random random, BiConsumer<Runner, String> shout) {
        this.court = court;
        this.runners = runners;
        this.random = random;
        this.shout = shout;
    }

    /** Seconds of a round. */
    public abstract int length();

    protected abstract void start();

    protected abstract void tick();

    /** The player swung an arm or pressed use. */
    protected void click(Runner who) {
    }

    /** The player walked away or left the server; the things they carried must go. */
    protected void left(Runner who) {
    }

    /** What the whole team reached, 0 to 1. At 1 the big ending plays and everybody gets the bonus. */
    public abstract double progress();

    /** The score that earns one player all the points when {@code team} people play. */
    public abstract int par(int team);

    /** What to do right now, the end of the action bar. Short. */
    protected abstract String hint(Runner who);

    /** The ending, every tick of the results, with the seconds since it began. The things of the round are gone. */
    protected void finale(double t, boolean full) {
    }

    /** A second line for the big screen, or empty. */
    public String board() {
        return "";
    }

    public final List<Boolean> marks() {
        return marks;
    }

    // ---- what the games share -------------------------------------------------------------------------------------

    /** Points with the next note of the scale: the longer the streak, the higher it sounds. */
    protected final void gain(Runner who, int points, String says) {
        who.score += points;
        who.streak++;
        court.note(who, Math.min(14, 3 + who.streak));
        shout.accept(who, "<green>+" + points + (says.isEmpty() ? "" : "</green> <white>" + says));
    }

    protected final void miss(Runner who, String says) {
        who.streak = 0;
        court.thud(who);
        shout.accept(who, "<#ff8a8a>" + says);
    }

    protected final void tell(Runner who, String says) {
        shout.accept(who, says);
    }

    protected final double between(double from, double to) {
        return from + random.nextDouble() * (to - from);
    }

    protected static double mix(double a, double b, double k) {
        return a + (b - a) * Math.clamp(k, 0, 1);
    }

    /** How far the round is, 0 to 1. */
    protected final double pace() {
        return Math.clamp(now / length(), 0, 1);
    }

    private int fired;

    /** For endings: true once for every {@code every} seconds that passed since the ending began. */
    protected final boolean beat(double t, double every) {
        if (t < fired * every) return false;
        fired++;
        return true;
    }

    /** The beats so far, for a tune that climbs. */
    protected final int beats() {
        return fired;
    }

    /** Sparks on both sides of the screen, then a rain over the middle. */
    protected final void shower(double t, boolean full, Spark kind) {
        if (t > 4.5 || !beat(t, full ? 0.25 : 0.6)) return;
        court.spark(kind, between(-3.5, 3.5), between(2, 4), between(-3, 4), full ? 14 : 5, 0.5);
        if (full && beats() <= 15) court.note(beats() - 1);
    }
}
