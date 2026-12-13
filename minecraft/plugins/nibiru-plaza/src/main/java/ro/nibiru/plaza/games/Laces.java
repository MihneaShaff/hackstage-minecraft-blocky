package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Talpici, trace: run the lace through ten eyelets, left and right, up and back, before the next colour arrives. */
public final class Laces extends Game {

    static final double SIDE = 2.6, REACH = 0.95;
    static final int EYES = 10;
    private static final String[] COLOUR = {"white_concrete", "yellow_concrete", "light_blue_concrete", "pink_concrete", "lime_concrete"};

    private static final class Trail {
        int at;
        Prop mark;
        double sparkAt;
    }

    private final Map<Runner, Trail> trails = new HashMap<>();
    private final Prop[] holes = new Prop[EYES];
    private final List<Prop> lace = new ArrayList<>(), knot = new ArrayList<>();
    private int laces, done;
    private double began, doneAt = -1;

    @Override
    public int length() {
        return 45;
    }

    /** The order of a real shoe: across and up, then across and back down. */
    static double eyeU(int eye) {
        int row = eye < 5 ? eye : 9 - eye;
        return (row % 2 == 0) == eye < 5 ? -SIDE : SIDE;
    }

    static double eyeV(int eye) {
        int row = eye < 5 ? eye : 9 - eye;
        return -3.4 + row * 1.7;
    }

    private double limit() {
        return 15 - Math.min(3, laces);
    }

    private String colour() {
        return COLOUR[laces % COLOUR.length];
    }

    @Override
    protected void start() {
        for (int i = 0; i < EYES; i++) holes[i] = court.panel(eyeU(i), eyeV(i), 1.1, 1.1, "purple_concrete");
        began = 0;
    }

    @Override
    protected void tick() {
        for (Runner r : runners) {
            Trail t = trails.computeIfAbsent(r, k -> new Trail());
            if (t.at >= EYES) continue;
            if (t.mark == null) t.mark = court.only(r, court.block(colour(), eyeU(t.at), 0.05, eyeV(t.at), 0.8, 0.35, 0.8));
            if (now >= t.sparkAt) { // a line of sparks from the runner to their next eyelet
                t.sparkAt = now + 0.2;
                for (int i = 1; i <= 5; i++)
                    court.spark(r, Spark.GLOW, mix(r.u, eyeU(t.at), i / 5.0), 0.3, mix(r.v, eyeV(t.at), i / 5.0), 1, 0.02);
            }
            if (r.near(eyeU(t.at), eyeV(t.at), REACH)) touch(r, t);
        }
        boolean all = runners.stream().allMatch(r -> trails.get(r).at >= EYES);
        if (all || now - began > limit() || doneAt > 0 && now > doneAt + 5) next();
    }

    private void touch(Runner r, Trail t) {
        int eye = t.at++;
        if (lace.size() < eye) lace.add(court.ribbon(eyeU(eye - 1), eyeV(eye - 1), eyeU(eye), eyeV(eye), 0.28, colour()));
        holes[eye].look(colour());
        r.score++;
        r.streak++;
        court.note(r, eye);
        if (t.at < EYES) {
            t.mark.to(eyeU(t.at), 0.05, eyeV(t.at), 0);
            return;
        }
        t.mark.remove();
        boolean first = doneAt < 0;
        if (first) {
            doneAt = now;
            done++;
            double turn = done * 0.9;
            knot.add(court.block(colour(), 0.7 * Math.sin(turn), 2.9 + done * 0.28, 0.7 * Math.cos(turn), 0.9, 0.25, 0.9));
        }
        gain(r, first ? 5 : 4, first ? "Primul nod!" : "Legat fundita!");
    }

    private void next() {
        boolean ok = doneAt > 0;
        marks.add(ok);
        if (!ok) {
            court.thud(null);
            runners.forEach(r -> {
                r.streak = 0;
                tell(r, "<#ff8a8a>S-a deznodat! Alta culoare.");
            });
        } else court.note(12);
        trails.values().forEach(t -> {
            if (t.mark != null) t.mark.remove();
        });
        trails.clear();
        lace.forEach(Prop::remove);
        lace.clear();
        for (Prop h : holes) h.look("purple_concrete");
        laces++;
        began = now;
        doneAt = -1;
    }

    @Override
    protected void left(Runner who) {
        Trail t = trails.remove(who);
        if (t != null && t.mark != null) t.mark.remove();
    }

    @Override
    public double progress() {
        return Math.min(1, done / 3.0);
    }

    @Override
    public int par(int team) {
        return 38;
    }

    @Override
    protected String hint(Runner who) {
        Trail t = trails.get(who);
        int at = t == null ? 0 : t.at;
        return at >= EYES ? "Legat! Urmeaza alta culoare." : "Alearga la gaura luminata <gray>" + at + "/" + EYES;
    }

    @Override
    protected void finale(double t, boolean full) {
        if (!full || t > 1.2) {
            shower(Math.max(0, t - 1.2), full, Spark.CONFETTI);
            return;
        }
        // The knot snaps tight: the sparks run to the middle.
        double r = 3.5 * (1 - t / 1.2);
        for (int i = 0; i < 6; i++) court.spark(Spark.GLOW, r * Math.sin(i * Math.PI / 3 + t * 4), 2.6, r * Math.cos(i * Math.PI / 3 + t * 4), 2, 0.05);
    }
}
