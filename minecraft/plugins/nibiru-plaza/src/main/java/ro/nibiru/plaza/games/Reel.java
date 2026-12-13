package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** IncaUnu, think and run: read the film strip, and when the shutter closes run to the picture that was missing. */
public final class Reel extends Game {

    static final String[] SYMBOLS = {"apple", "diamond", "sunflower", "slime_ball", "amethyst_shard"};
    /** The same letter is the same picture. The strip repeats, so the gap can always be worked out. */
    static final String[] PATTERNS = {"ABABAB", "AABAAB", "ABBABB", "ABCABC", "AABBAABB", "ABACABAC"};

    /** @param strip symbols in order; {@code gap} the missing one; {@code choices} three symbols, one of them right */
    record Cut(List<Integer> strip, int gap, List<Integer> choices) {
        int answer() {
            return strip.get(gap);
        }
    }

    static Cut cut(int level, Random random) {
        while (true) {
            String pattern = PATTERNS[random.nextInt(Math.min(PATTERNS.length, 2 + level))];
            List<Integer> symbols = new ArrayList<>(List.of(0, 1, 2, 3, 4));
            java.util.Collections.shuffle(symbols, random);
            List<Integer> strip = pattern.chars().mapToObj(c -> symbols.get(c - 'A')).toList();
            // Never the first two pictures: the eye needs something to start from.
            int gap = 2 + random.nextInt(strip.size() - 2);
            // The most tempting wrong answers are pictures of the same strip, but never one that also makes a pattern.
            List<Integer> wrong = symbols.stream().filter(s -> s != (int) strip.get(gap) && !fits(strip, gap, s)).limit(2).toList();
            if (wrong.size() < 2 || !fits(strip, gap, strip.get(gap))) continue;
            List<Integer> choices = new ArrayList<>(wrong);
            choices.add(strip.get(gap));
            java.util.Collections.shuffle(choices, random);
            return new Cut(strip, gap, choices);
        }
    }

    /** True when the strip with this picture in the gap repeats with a period of 2 to 4. */
    static boolean fits(List<Integer> strip, int gap, int choice) {
        for (int period = 2; period <= 4; period++) {
            boolean ok = true;
            for (int i = period; i < strip.size() && ok; i++) {
                int a = i == gap ? choice : strip.get(i), b = i - period == gap ? choice : strip.get(i - period);
                ok = a == b;
            }
            if (ok) return true;
        }
        return false;
    }

    private enum Step {READ, RUN, REST}

    private final List<Prop> strip = new ArrayList<>(), floor = new ArrayList<>();
    private final List<Integer> solved = new ArrayList<>();
    private Prop sign;
    private Step step = Step.REST;
    Cut cut;
    private double until = 0.8;
    private int cuts, right;
    private Runner first;

    @Override
    public int length() {
        return 50;
    }

    static double choiceU(int i) {
        return -3.1 + 3.1 * i;
    }

    static double choiceV(int cuts) {
        return cuts % 2 == 0 ? -2.6 : 1.4;
    }

    private static double frameU(int i, int n) {
        return (i - (n - 1) / 2.0) * Math.min(1.4, 8.4 / n);
    }

    int choiceAt(Runner r) {
        for (int i = 0; i < 3; i++) if (Math.abs(r.u - choiceU(i)) <= 1.25 && Math.abs(r.v - choiceV(cuts)) <= 1.25) return i;
        return -1;
    }

    @Override
    protected void start() {
        sign = court.text("", 0, 3.7, 4.1, 1.4);
    }

    @Override
    protected void tick() {
        switch (step) {
            case REST -> {
                if (now >= until && length() - now > 5) read();
            }
            case READ -> {
                if (now >= until) shutter();
            }
            case RUN -> {
                for (Runner r : runners) {
                    int at = choiceAt(r);
                    if (first == null && at >= 0 && cut.choices.get(at) == cut.answer()) first = r;
                }
                if (now >= until) solve();
            }
        }
    }

    private void read() {
        step = Step.READ;
        strip.forEach(Prop::remove);
        strip.clear();
        cut = cut(cuts, random);
        int n = cut.strip.size();
        double size = Math.min(1.15, 7 / (double) n);
        for (int i = 0; i < n; i++) {
            double u = frameU(i, n);
            strip.add(i == cut.gap ? court.text("<yellow><b>?", u, 2.1, 4, 2.6) : court.item(SYMBOLS[cut.strip.get(i)], u, 2.4, 4, size));
        }
        until = now + mix(4, 2.8, cuts / 6.0) + (n > 6 ? 0.7 : 0);
        sign.look("<#51f3e5><b>Ce lipseste?");
        first = null;
        court.sound("block.piston.extend", 0.5, 1.6);
        court.note(3);
    }

    private void shutter() {
        step = Step.RUN;
        until = now + mix(3.2, 2.3, cuts / 6.0);
        strip.forEach(Prop::remove);
        strip.clear();
        for (int i = 0; i < cut.strip.size(); i++) strip.add(court.block("black_concrete", frameU(i, cut.strip.size()), 2, 4, 0.7, 0.8, 0.1));
        for (int i = 0; i < 3; i++) {
            floor.add(court.panel(choiceU(i), choiceV(cuts), 2.4, 2.4, i == 0 ? "light_blue_concrete" : i == 1 ? "magenta_concrete" : "yellow_concrete"));
            floor.add(court.item(SYMBOLS[cut.choices.get(i)], choiceU(i), 2.6, choiceV(cuts), 1));
        }
        sign.look("<yellow><b>Fugi la el!");
        court.sound("block.iron_trapdoor.close", 0.8, 0.8);
        court.note(7);
    }

    private void solve() {
        step = Step.REST;
        until = now + 1.2;
        boolean any = false;
        for (Runner r : runners) {
            int at = choiceAt(r);
            if (at >= 0 && cut.choices.get(at) == cut.answer()) {
                any = true;
                gain(r, r == first ? 3 : 2, r == first ? "Primul la film!" : "Cadru gasit!");
            } else miss(r, at < 0 ? "Ai ramas fara loc in sala!" : "Alt film! Nu era asta.");
        }
        strip.forEach(Prop::remove);
        strip.clear();
        strip.add(court.item(SYMBOLS[cut.answer()], 0, 2.4, 4, 1.8));
        sign.look(any ? "<green><b>Montaj perfect!" : "<gray>Era asta.");
        floor.forEach(Prop::remove);
        floor.clear();
        marks.add(any);
        if (any) {
            right++;
            solved.add(cut.answer());
        }
        cuts++;
    }

    @Override
    public double progress() {
        return Math.min(1, right / 5.0);
    }

    @Override
    public int par(int team) {
        return 15;
    }

    @Override
    protected String hint(Runner who) {
        return switch (step) {
            case READ -> "Ce imagine lipseste din film?";
            case RUN -> "Fugi pe imaginea care lipsea!";
            case REST -> "Se schimba rola...";
        };
    }

    private Prop recap;

    @Override
    protected void finale(double t, boolean full) {
        if (t > 4.5 || !beat(t, 0.4)) return;
        // Every picture the team found, quickly one after the other.
        if (!solved.isEmpty()) {
            if (recap != null) recap.remove();
            recap = court.item(SYMBOLS[solved.get((beats() - 1) % solved.size())], 0, 2.4, 3.5, 2);
            court.note(beats() - 1);
        }
        if (full) court.spark(Spark.CONFETTI, between(-3.5, 3.5), 3.5, between(-3, 3), 25, 0.6);
    }
}
