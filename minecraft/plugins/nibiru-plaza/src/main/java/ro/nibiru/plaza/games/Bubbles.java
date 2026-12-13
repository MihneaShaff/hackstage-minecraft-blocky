package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Bulbuc, jump: two shadows slide over the floor, where they meet a bubble hangs; be in the air at that moment. */
public final class Bubbles extends Game {

    static final double REACH = 1.35, AIR = 0.35, EARLY = 0.3, LATE = 0.4, PERFECT = 0.15, GLIDE = 1.6;

    private static final class Bubble {
        double u, v, at;
        final List<Prop> props = new ArrayList<>();
        final Set<Runner> popped = new HashSet<>();
    }

    private final List<Bubble> bubbles = new ArrayList<>();
    private double next = 3.2;
    int made, clean;

    @Override
    public int length() {
        return 45;
    }

    @Override
    protected void start() {
    }

    @Override
    protected void tick() {
        if (now >= next - GLIDE && next < length() - 0.5) {
            int n = runners.size() <= 2 ? 1 : runners.size() <= 4 ? 2 : 3;
            for (int i = 0; i < n; i++) make(i, n);
            next += mix(2.7, 1.8, pace());
        }
        for (Bubble b : List.copyOf(bubbles)) {
            if (now >= b.at - EARLY) {
                for (Runner r : runners)
                    if (r.y >= AIR && r.near(b.u, b.v, REACH) && b.popped.add(r)) pop(b, r);
            }
            if (now > b.at + LATE) gone(b);
        }
    }

    private void make(int i, int n) {
        Bubble b = new Bubble();
        b.at = next;
        b.u = n == 1 ? between(-3, 3) : mix(-3, 3, (i + between(0.15, 0.85)) / n);
        b.v = between(-3, 3);
        int ms = (int) (GLIDE * 1000);
        for (int side : new int[]{-1, 1})
            b.props.add(court.panel(side * 4.2, b.v, 1.1, 1.1, "cyan_concrete").to(b.u, 0, b.v, ms));
        b.props.add(court.block("light_blue_stained_glass", b.u, 3.6, b.v, 0.9, 0.9, 0.9).to(b.u, 2.1, b.v, ms));
        bubbles.add(b);
        made++;
        court.spark(Spark.BUBBLE, -4.2, 1.5, b.v, 6, 0.3);
        court.spark(Spark.BUBBLE, 4.2, 1.5, b.v, 6, 0.3);
    }

    private void pop(Bubble b, Runner r) {
        boolean perfect = Math.abs(now - b.at) <= PERFECT;
        if (b.popped.size() == 1) {
            clean++;
            court.spark(Spark.BUBBLE, b.u, 2.4, b.v, 40, 0.5);
            court.sound("block.bubble_column.bubble_pop", 1, 1.2);
            b.props.removeLast().remove();
        }
        gain(r, perfect ? 2 : 1, perfect ? "Poc perfect!" : "Poc!");
    }

    private void gone(Bubble b) {
        bubbles.remove(b);
        b.props.forEach(Prop::remove);
        marks.add(!b.popped.isEmpty());
        if (marks.size() > 12) marks.removeFirst();
        if (b.popped.isEmpty()) {
            court.thud(null);
            court.spark(Spark.SMOKE, b.u, 1.8, b.v, 6, 0.2);
            runners.forEach(r -> r.streak = 0);
        }
    }

    @Override
    public double progress() {
        return Math.min(1, clean / 14.0 / (runners.size() <= 2 ? 1 : runners.size() <= 4 ? 1.8 : 2.4));
    }

    @Override
    public int par(int team) {
        return 18;
    }

    @Override
    protected String hint(Runner who) {
        return "Sari cand umbrele se ating!";
    }

    @Override
    protected void finale(double t, boolean full) {
        if (t > 4.5 || !beat(t, 0.15)) return;
        double high = full ? Math.min(4.2, 0.5 + t * 2.2) : 1;
        for (int side : new int[]{-1, 1}) court.spark(Spark.BUBBLE, side * 3.6, high, 3.4, full ? 22 : 6, 0.35);
        if (full && beats() % 2 == 0 && beats() <= 28) court.note(beats() / 2);
    }
}
