package ro.nibiru.plaza.games;

import ro.nibiru.plaza.Court.Prop;
import ro.nibiru.plaza.Court.Spark;
import ro.nibiru.plaza.Game;
import ro.nibiru.plaza.Runner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Transilvampira, dance the code: four pads light up in an order; step on them in that order, or backwards after the fangs. */
public final class Vault extends Game {

    static final double PAD = 2.6, HALF = 1.15;
    private static final String[] DIM = {"red_terracotta", "blue_terracotta", "yellow_terracotta", "lime_terracotta"};
    private static final String[] LIT = {"red_concrete", "light_blue_concrete", "yellow_concrete", "lime_concrete"};
    private static final int[] TONE = {0, 4, 7, 10};

    private static final class Feet {
        int at, pad = -1;
        boolean done;
    }

    final List<Integer> code = new ArrayList<>();
    private final Prop[] pads = new Prop[4];
    private final double[] litUntil = new double[4];
    private final Map<Runner, Feet> feet = new HashMap<>();
    private Prop sign;
    boolean backwards, open;
    private boolean fangs;
    private int turn, shown, solved;
    private double began, doneAt;

    @Override
    public int length() {
        return 50;
    }

    static double padU(int pad) {
        return pad % 2 == 0 ? -PAD : PAD;
    }

    static double padV(int pad) {
        return pad < 2 ? PAD : -PAD;
    }

    static int padAt(double u, double v) {
        for (int i = 0; i < 4; i++) if (Math.abs(u - padU(i)) <= HALF && Math.abs(v - padV(i)) <= HALF) return i;
        return -1;
    }

    /** The order to step in. */
    List<Integer> wanted() {
        return backwards ? code.reversed() : code;
    }

    @Override
    protected void start() {
        for (int i = 0; i < 4; i++) pads[i] = court.panel(padU(i), padV(i), HALF * 2, HALF * 2, DIM[i]);
        sign = court.text("", 0, 2.7, 3.8, 1.6);
        next(1.2);
    }

    private void next(double wait) {
        code.clear();
        int size = Math.min(6, 3 + turn / 2);
        while (code.size() < size) {
            int p = random.nextInt(4);
            if (code.isEmpty() || code.getLast() != p) code.add(p);
        }
        backwards = turn % 3 == 2;
        fangs = open = false;
        shown = 0;
        doneAt = -1;
        feet.clear();
        began = now + wait;
        sign.look("<#9980ff><b>Priveste!");
    }

    private double step() {
        return mix(0.6, 0.45, turn / 6.0);
    }

    private double showTime() {
        return code.size() * step() + (backwards ? 0.9 : 0.2);
    }

    private double limit() {
        return 2.5 + code.size() * 1.5;
    }

    @Override
    protected void tick() {
        for (int i = 0; i < 4; i++) if (litUntil[i] > 0 && now >= litUntil[i]) {
            pads[i].look(DIM[i]);
            litUntil[i] = 0;
        }
        if (!open) {
            while (shown < code.size() && now >= began + shown * step()) {
                int p = code.get(shown++);
                light(p, step() * 0.7);
                court.note(TONE[p]);
            }
            if (backwards && !fangs && now >= began + code.size() * step()) {
                fangs = true;
                sign.look("<red><b>COLTII! Invers!");
                court.sound("entity.bat.takeoff", 1, 0.7);
                court.spark(Spark.SMOKE, 0, 2.6, 3.6, 14, 0.6);
            }
            if (now >= began + showTime()) {
                open = true;
                began = now;
                sign.look(backwards ? "<red><b>De la coada la cap!" : "<green><b>Acum voi!");
            }
            return;
        }
        for (Runner r : runners) walk(r, feet.computeIfAbsent(r, k -> new Feet()));
        boolean all = runners.stream().allMatch(r -> feet.get(r).done);
        if (all || now > began + limit() || doneAt > 0 && now > doneAt + 2.5) {
            boolean ok = doneAt > 0;
            marks.add(ok);
            if (ok) solved++;
            else {
                court.thud(null);
                runners.forEach(r -> r.streak = 0);
            }
            turn++;
            next(ok ? 0.9 : 1.2);
        }
    }

    private void walk(Runner r, Feet f) {
        int pad = padAt(r.u, r.v);
        if (pad == f.pad || f.done) return;
        f.pad = pad;
        if (pad < 0) return;
        if (wanted().get(f.at) == pad) {
            f.at++;
            light(pad, 0.3);
            court.note(TONE[pad]);
            if (f.at < code.size()) return;
            f.done = true;
            boolean first = doneAt < 0;
            if (first) {
                doneAt = now;
                // One more spire lights up at the back.
                double u = -3 + 2 * Math.min(3, solved);
                court.block("ochre_froglight", u, 0.1, 4.2, 0.5, 2.6, 0.5);
                court.spark(Spark.COIN, u, 2.8, 4, 16, 0.3);
            }
            gain(r, first ? 4 : 3, first ? "Primul la seif!" : "Cifru corect!");
        } else {
            if (f.at > 0) miss(r, "Gresit! De la capat.");
            f.at = wanted().getFirst() == pad ? 1 : 0;
        }
    }

    private void light(int pad, double seconds) {
        pads[pad].look(LIT[pad]);
        litUntil[pad] = now + seconds;
        court.spark(Spark.GLOW, padU(pad), 0.4, padV(pad), 5, 0.6);
    }

    @Override
    public double progress() {
        return Math.min(1, solved / 4.0);
    }

    @Override
    public int par(int team) {
        return 15;
    }

    @Override
    protected String hint(Runner who) {
        if (!open) return fangs ? "Coltii: calci ordinea invers!" : "Tine minte ordinea!";
        Feet f = feet.get(who);
        return f != null && f.done ? "Seif deschis! Stai asa." : "Calca patratele in ordine" + (backwards ? " <red>inversa" : "") + " <gray>" + (f == null ? 0 : f.at) + "/" + code.size();
    }

    @Override
    protected void finale(double t, boolean full) {
        shower(t, full, Spark.COIN);
    }
}
